package org.rsmod.content.bosses.moons

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.EnumMap
import java.util.IdentityHashMap
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bossbar.plugin.BossHpBarScript
import org.rsmod.api.bosses.runtime.Angles
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.PersonalHpTracker
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.combat.commons.types.MeleeAttackType
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.projAnimSpecific
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.output.spotanimMapPrivate
import org.rsmod.api.player.stat.statHeal
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenFullOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.MusicRow
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.EntityExactMove
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.hit.HitType
import org.rsmod.game.hit.Hitmark
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid

interface BlueHooks {
    fun onColdGain(fight: MoonsFight, before: Int, after: Int)

    fun left(player: Player, loggedOut: Boolean = false)
}

class MoonsFight(val player: Player, val moon: Moon) {
    var burns: Int
        get() = player.vars[BURN]
        set(value) = VarPlayerIntMapSetter.set(player, BURN, value.coerceAtMost(BURNS_MAX))

    var subdued: Boolean
        get() = player.vars[SUBDUED] == 1
        set(value) = VarPlayerIntMapSetter.set(player, SUBDUED, if (value) 1 else 0)

    var coldLocked: Boolean
        get() = player.vars[COLD_LOCKED] == 1
        set(value) = VarPlayerIntMapSetter.set(player, COLD_LOCKED, if (value) 1 else 0)

    var relightSide: Int
        get() = player.vars[RELIGHT_SIDE] - 1
        set(value) = VarPlayerIntMapSetter.set(player, RELIGHT_SIDE, value + 1)

    var freezeTarget: Int
        get() = player.vars[FREEZE_TARGET] - 1
        set(value) = VarPlayerIntMapSetter.set(player, FREEZE_TARGET, value + 1)

    val burnCooling: Boolean
        get() = player.timerActive(BURN_TIMER)

    val parryActive: Boolean
        get() = player.timerActive(PARRY_TIMER)

    fun startBurnCooldown(ticks: Int) = player.softTimer(BURN_TIMER, ticks)

    fun startParry(window: Int) = player.softTimer(PARRY_TIMER, window + 1)

    fun clearParry() = player.clearSoftTimer(PARRY_TIMER)

    init {
        burns = 0
        subdued = false
        coldLocked = false
        relightSide = NONE
        freezeTarget = NONE
        player.clearSoftTimer(BURN_TIMER)
        player.clearSoftTimer(PARRY_TIMER)
    }

    @OptIn(InternalApi::class)
    private fun Player.timerActive(timer: String): Boolean {
        val packed = softTimerMap[timer.asRSCM(RSCMType.TIMER).toShort()] ?: return false
        return currentMapClock < softTimerMap.extractExpiry(packed)
    }

    companion object {
        const val BURNS_MAX = 8
        const val NONE = -1
        const val BURN_TIMER = "timer.pmoon_burn"
        const val PARRY_TIMER = "timer.pmoon_parry"
        const val BURN = "varbit.pmoon_fight_burn"
        const val SUBDUED = "varbit.pmoon_fight_subdued"
        const val COLD_LOCKED = "varbit.pmoon_fight_cold_locked"
        const val RELIGHT_SIDE = "varbit.pmoon_fight_relight_side"
        const val FREEZE_TARGET = "varbit.pmoon_fight_freeze_target"
    }
}

/**
 * Who is fighting which Moon. The Moon is one shared npc per arena whose hp is locked and whose
 * ambient spec cycles whether or not anyone is inside; each player's progress is their pool in
 * the encounter's [PersonalHpTracker] plus a [MoonsFight].
 */
@Singleton
class MoonsFights
@Inject
constructor(
    private val deps: BossDeps,
    private val eventBus: EventBus,
    private val bossBar: BossHpBarScript,
    private val music: MusicPlayer,
) {
    private val npcs = EnumMap<Moon, Npc>(Moon::class.java)
    private val focus = EnumMap<Moon, Int>(Moon::class.java)
    private val focusSince = EnumMap<Moon, Int>(Moon::class.java)
    private val fights = IdentityHashMap<Player, MoonsFight>()
    private val jaguars = EnumMap<Moon, MutableList<Npc>>(Moon::class.java)

    fun register(moon: Moon, npc: Npc) {
        npcs[moon] = npc
        focus[moon] = Moon.NEW_MOON
    }

    fun moonOf(npc: Npc): Moon? = npcs.entries.firstOrNull { it.value === npc }?.key

    fun npc(moon: Moon): Npc? = npcs[moon]

    fun of(player: Player): MoonsFight? = fights[player]

    fun focus(moon: Moon): Int = focus[moon] ?: Moon.NEW_MOON

    fun playersIn(moon: Moon): List<Player> = fights.values.filter { it.moon == moon }.map { it.player }

    fun tracker(moon: Moon): PersonalHpTracker? = npcs[moon]?.let { deps.encounter(it).personalHp }

    var blueHooks: BlueHooks? = null

    fun begin(player: Player, moon: Moon) {
        if (fights[player]?.moon == moon) return
        end(player)
        blueHooks?.left(player)
        val npc = npcs[moon] ?: return
        val tracker = tracker(moon) ?: return
        fights[player] = MoonsFight(player, moon)
        tracker.add(player)

        val current = focus(moon)
        player.set("varbit.pmoon_boss_in_combat", 1)
        player.set("varbit.pmoon_boss_current_focus", current)
        player.set("varbit.pmoon_boss_last_focus", current)
        player.set("varbit.pmoon_boss_condition", 0)
        player.set("varbit.pmoon_boss_hide_npc", 0)
        player.set("varbit.pmoon_boss_blue_wearprevent", 0)
        player.set("varbit.pmoon_boss_ad_hp", 0)
        player.set("varbit.pmoon_boss_icicle_state", 0)
        bossBar.onOpen(player, npc)
        bossBar.onUpdate(player, npc, Moon.MAX_HITPOINTS, Moon.MAX_HITPOINTS)
        player.set("varp.pmoon_inside", 1)
        player.ifOpenOverlay(HUD, HUD_TARGET, eventBus)
        music.unlockAndPlay(player, MusicRow.getRow(MUSIC))
    }

    fun portalOpen(player: Player, model: Int, colour: Int) {
        player.ifOpenFullOverlay(PORTAL_OVERLAY, eventBus)
        player.runClientScript(PORTAL_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT), model, colour)
    }

    fun portalClose(player: Player) {
        player.runClientScript(PORTAL_REMOVE_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT))
        deps.worldQueues.add(1) {
            if (player.isSlotAssigned) player.ifCloseOverlay(PORTAL_OVERLAY, eventBus)
        }
    }

    /** [quiet] skips everything sent to the client, for a player who is logging out. */
    fun end(player: Player, quiet: Boolean = false) {
        val fight = fights.remove(player) ?: return
        if (fight.moon == Moon.Blue) blueHooks?.left(player, loggedOut = quiet)
        player.bound = false
        fight.clearParry()
        val moon = fight.moon
        tracker(moon)?.remove(player)
        if (!quiet) {
            player.ifCloseOverlay(HUD, eventBus)
            player.set("varbit.pmoon_boss_in_combat", 0)
            player.set("varbit.pmoon_boss_condition", 0)
            player.set("varbit.pmoon_boss_hide_npc", 0)
            npcs[moon]?.let { bossBar.onClose(player, it) }
            player.set("varp.pmoon_inside", 0)
        }
    }

    fun setPlayerFocus(player: Player, value: Int) {
        player.set("varbit.pmoon_boss_last_focus", player.vars[CURRENT_FOCUS])
        player.set(CURRENT_FOCUS, value)
    }

    fun setFocus(moon: Moon, next: Int) {
        val previous = focus(moon)
        focus[moon] = next
        focusSince[moon] = deps.mapClock.cycle
        npcs[moon]?.faceSquare(moon.glyph(next))
        for (player in playersIn(moon)) {
            player.set("varbit.pmoon_boss_last_focus", previous)
            player.set("varbit.pmoon_boss_current_focus", next)
        }
    }

    fun addCondition(fight: MoonsFight, amount: Int) {
        val player = fight.player
        val before = player.vars[CONDITION]
        val after = (before + amount).coerceIn(0, MAX_CONDITION)
        player.set(CONDITION, after)
        if (fight.moon == Moon.Blue && amount > 0) blueHooks?.onColdGain(fight, before, after)
    }

    /**
     * Starts the Moon's three-hit chain for [player]. Each hit is resolved on its own tick against
     * where the player stands then, so stepping onto the glyph mid-chain takes the remaining hits;
     * once a hit misses, the rest of the chain does.
     */
    fun standardAttack(npc: Npc, player: Player) {
        val fight = fights[player]
        if (fight == null || fight.subdued) return
        val chain = HitChain()
        chainHit(fight, npc, 0, chain)
        for (index in 1 until CHAIN_MAX_HITS.size) {
            deps.worldQueues.add(index) { chainHit(fight, npc, index, chain) }
        }
    }

    private class HitChain(var missed: Boolean = false, var messaged: Boolean = false)

    private fun chainHit(fight: MoonsFight, npc: Npc, index: Int, chain: HitChain) {
        val player = fight.player
        val moon = fight.moon
        if (fights[player] !== fight || fight.subdued) return
        if (!moon.onGlyph(focus(moon), player.coords)) return
        val landed =
            !chain.missed && deps.accuracy.rollMeleeAccuracy(npc, player, MeleeAttackType.Slash, deps.random)
        chain.missed = !landed
        val damage = if (landed) deps.random.of(1, CHAIN_MAX_HITS[index]) else 0
        val hit = player.finishNpcHit(npc, CHAIN_HIT_DELAY, HitType.Typeless, damage, deps.playerHitModifier)
        if (landed) {
            addCondition(fight, moon.chainCurse(index, hit.damage))
            if (!chain.messaged) {
                chain.messaged = true
                moon.attackMessage?.let(player::spam)
            }
            if (moon == Moon.Blood) {
                val last = index == CHAIN_MAX_HITS.lastIndex
                val heal = if (last) BLOOD_FINAL_HEAL + deps.random.of(0, hit.damage) else hit.damage * (index + 1)
                bloodHeal(fight, npc, heal, last)
            }
        }
        strain(fight, CHAIN_STRAIN)
    }

    /** What an attack costs the Moon itself: its remaining health divided by [divisor], at least 1. */
    fun strain(fight: MoonsFight, divisor: Int) {
        val tracker = tracker(fight.moon) ?: return
        val hitpoints = tracker.of(fight.player)?.hitpoints ?: return
        val cost = (hitpoints / divisor).coerceAtLeast(1)
        tracker.set(fight.player, (hitpoints - cost).coerceAtLeast(1))
    }

    fun strainAll(moon: Moon, divisor: Int) {
        for (fight in active(moon)) strain(fight, divisor)
    }

    private fun active(moon: Moon): List<MoonsFight> =
        fights.values.filter { it.moon == moon && !it.subdued }

    private fun bloodHeal(fight: MoonsFight, npc: Npc, amount: Int, scream: Boolean) {
        if (fight.subdued || amount <= 0) return
        val player = fight.player
        tracker(fight.moon)?.heal(player, amount)
        player.soundSynth(BLOOD_HEAL_SYNTH)
        val centre = fight.moon.centre
        val target = if (player.vars["varbit.pmoon_boss_hide_npc"] == 1) 0 else npc.slotId + 1
        player.projAnimSpecific(bloodProjectile(player.coords, centre, target, 60, 350, 60, 135))
        if (scream) {
            player.projAnimSpecific(
                bloodProjectile(player.coords, centre, target, 12, 12, 40, 0, BLOOD_SCREAM_SPOTANIM, progress = 50)
            )
        }
        deps.worldQueues.add(HEAL_HITSPLAT_DELAY) {
            if (fights[player] !== fight || !npc.isValidTarget()) return@add
            showHeal(player, npc, amount)
            player.soundSynth(HEAL_SYNTH)
        }
    }

    fun showHeal(player: Player, npc: Npc, amount: Int) {
        val hitmark = HEAL_HITMARK.asRSCM(RSCMType.HITMARK)
        npc.showHitmark(Hitmark.fromPlayerSource(hitmark, hitmark, null, amount, 0, player.slotId))
    }

    /**
     * Burns [player] every other tick for standing off the active glyph. The damage doubles with every
     * second burn of the fight, from 1 up to 16, and does not start over on the glyph.
     */
    fun burnOffGlyph(npc: Npc, player: Player) {
        val fight = fights[player] ?: return
        if (fight.subdued || fight.burnCooling) return
        val moon = fight.moon
        if (moon.onGlyph(player.vars[CURRENT_FOCUS], player.coords)) return
        if (deps.mapClock.cycle - focusChangedAt(moon) < BURN_GRACE) return
        val damage = 1 shl (fight.burns / 2)
        val hit = player.queueHit(npc, 1, HitType.Typeless, damage, deps.playerHitModifier)
        fight.burns++
        fight.startBurnCooldown(BURN_PERIOD)
        addCondition(fight, moon.chainCurse(0, hit.damage))
        if (moon == Moon.Blood) bloodHeal(fight, npc, hit.damage, scream = false)
    }

    private fun focusChangedAt(moon: Moon): Int = focusSince[moon] ?: 0

    private fun bloodStrike(fight: MoonsFight, npc: Npc, damage: IntRange, heal: Int, hitDelay: Int = 1) {
        val hit =
            fight.player.finishNpcHit(
                npc,
                hitDelay,
                HitType.Typeless,
                deps.random.of(damage),
                deps.playerHitModifier,
            )
        bloodHeal(fight, npc, hit.damage * heal, scream = false)
    }

    /** Hurts everyone on [pools] who is not in [struck] yet: a wave of pools hits a player once. */
    fun poolHit(pools: Set<CoordGrid>, damage: IntRange, hitDelay: Int, struck: MutableSet<Player>) {
        val npc = npcs[Moon.Blood] ?: return
        for (fight in active(Moon.Blood)) {
            if (fight.player.coords !in pools || !struck.add(fight.player)) continue
            bloodStrike(fight, npc, damage, POOL_HEAL_MULTIPLIER, hitDelay)
        }
    }

    fun sap(npc: Npc) {
        val moon = moonOf(npc) ?: return
        for (fight in active(moon)) {
            val player = fight.player
            player.finishNpcHit(npc, 1, HitType.Typeless, SAP_DAMAGE, deps.playerHitModifier)
            val jaguar = jaguarAt(moon, player.vars[CURRENT_FOCUS]) ?: continue
            val body = jaguar.coords.translate(1, 1)
            player.projAnimSpecific(bloodProjectile(player.coords, body, jaguar.slotId + 1, 70, 50, 50, 160))
        }
    }

    fun jaguarSpawned(moon: Moon, jaguar: Npc) {
        jaguars.getOrPut(moon) { mutableListOf() } += jaguar
        jaguar.ignoreCombatInteractions = true
        jaguar.anim(JAGUAR_SPAWN_SEQ)
        deps.worldQueues.add(JAGUAR_SPAWN_TICKS) { if (jaguar.isValidTarget()) jaguar.anim(JAGUAR_IDLE_SEQ) }
        jaguar.faceSquare(moon.centre)
    }

    private fun jaguarAt(moon: Moon, index: Int): Npc? {
        val (dx, dz) = Moon.JAGUAR_OFFSETS[index]
        val coords = moon.southWest.translate(dx, dz)
        return liveJaguars(moon).firstOrNull { it.coords == coords }
    }

    private fun liveJaguars(moon: Moon): List<Npc> {
        val live = jaguars[moon]?.filter { it.isValidTarget() }.orEmpty()
        jaguars[moon] = live.toMutableList()
        return live
    }

    /** The jaguars swing together; whoever still stands in front of one when it lands is hit. */
    fun jaguarAttack(npc: Npc) {
        val moon = moonOf(npc) ?: return
        liveJaguars(moon).forEach { it.anim(JAGUAR_MELEE_SEQ) }
        deps.worldQueues.add(1) {
            for (fight in active(moon)) {
                fight.player.soundSynth(JAGUAR_ATTACK_SYNTH)
                val reached = Moon.JAGUAR_OFFSETS.indices.any { fight.player.coords in moon.jaguarReach(it) }
                if (reached) bloodStrike(fight, npc, JAGUAR_DAMAGE, JAGUAR_HEAL_MULTIPLIER)
            }
        }
    }

    fun jaguarsLeave(npc: Npc) {
        val leaving = moonOf(npc)?.let(::liveJaguars) ?: return
        for (jaguar in leaving) {
            jaguar.hideAllOps()
            jaguar.anim(JAGUAR_LEAVE_SEQ)
        }
        deps.worldQueues.add(1) { leaving.filter { it.isValidTarget() }.forEach { it.anim(JAGUAR_MELEE_SEQ) } }
    }

    /**
     * Hurting a jaguar costs the Moon nothing. The one made from [player]'s blood gives a fifth of the
     * damage back, until all of the sapped blood has returned.
     */
    fun jaguarHit(jaguar: Npc, player: Player, damage: Int) {
        val fight = fights[player] ?: return
        val sapped = player.vars[AD_HP]
        if (jaguarAt(fight.moon, player.vars[CURRENT_FOCUS]) !== jaguar || sapped <= 0) {
            player.mes(NO_BLOOD_MESSAGE)
            return
        }
        if (damage <= 0) return
        val back = (damage / JAGUAR_BLOOD_DIVISOR).coerceIn(1, sapped)
        player.set(AD_HP, sapped - back)
        player.statHeal("stat.hitpoints", back, 0)
        val hitmark = HEAL_HITMARK.asRSCM(RSCMType.HITMARK)
        player.showHitmark(Hitmark.fromNoSource(hitmark, hitmark, hitmark, back, delay = 0))
        val target = -(player.slotId + 1)
        player.projAnimSpecific(bloodProjectile(jaguar.coords, player.coords, target, 30, 70, 30, 135))
    }

    private fun bloodProjectile(
        from: CoordGrid,
        to: CoordGrid,
        targetIndex: Int,
        startHeight: Int,
        endHeight: Int,
        endTime: Int,
        angle: Int,
        spotanim: String = BLOOD_HEAL_SPOTANIM,
        progress: Int = 0,
    ) =
        ProjAnim(
            spotanim = spotanim.asRSCM(RSCMType.SPOTANIM),
            startHeight = startHeight,
            endHeight = endHeight,
            startTime = 0,
            endTime = endTime,
            angle = angle,
            progress = progress,
            sourceIndex = 0,
            targetIndex = targetIndex,
            startCoord = from,
            endCoord = to,
        )

    fun rainThrow(npc: Npc) {
        val moon = moonOf(npc) ?: return
        for (fight in active(moon)) {
            val player = fight.player
            val from = player.coords
            val dest =
                (1..THROW_ATTEMPTS)
                    .map {
                        from.translate(
                            deps.random.of(-THROW_RANGE, THROW_RANGE),
                            deps.random.of(-THROW_RANGE, THROW_RANGE),
                        )
                    }
                    .firstOrNull { it != from && moon.inRain(it) && !deps.collision.isWalkBlocked(it) }
                    ?: continue
            throwTo(player, dest)
        }
    }

    fun throwTo(player: Player, dest: CoordGrid) {
        val from = player.coords
        player.anim(THROW_SEQ)
        player.spotanim(THROW_SPOTANIM, height = THROW_SPOTANIM_HEIGHT, slot = THROW_SPOTANIM_SLOT)
        player.soundSynth(THROW_SYNTH)
        PathingEntityCommon.teleport(player, deps.collision, dest)
        player.pendingExactMove =
            EntityExactMove(
                deltaX1 = from.x - dest.x,
                deltaZ1 = from.z - dest.z,
                deltaX2 = 0,
                deltaZ2 = 0,
                clientDelay1 = 0,
                clientDelay2 = THROW_CLIENT_CYCLES,
                direction = Angles.bearing(from, dest),
            )
    }

    fun throwToOffset(moon: Moon, offset: Pair<Int, Int>) {
        val dest = moon.southWest.translate(offset.first, offset.second)
        for (fight in active(moon)) throwTo(fight.player, dest)
    }

    fun arrival(moon: Moon): CoordGrid = moon.landing(focus(moon))

    fun damagePool(player: Player, damage: Int) {
        val fight = fights[player] ?: return
        if (damage > 0 && !fight.subdued && tracker(fight.moon)?.damage(player, damage) == true) subdue(player)
    }

    /** Runs once for the player whose pool reached 0; the shared npc itself never dies. */
    fun subdue(player: Player) {
        val fight = fights[player] ?: return
        if (fight.subdued) return
        fight.subdued = true
        val moon = fight.moon
        val camp = campAfter(player, moon)
        player.set(moon.deadVarbit, 1)
        player.set(moon.killsVarp, player.vars[moon.killsVarp] + 1)
        player.set("varbit.pmoon_boss_hide_npc", 1)
        player.spotanimMapPrivate(moon.deathSpotanim.asRSCM(RSCMType.SPOTANIM), moon.centre, height = 0)

        deps.worldQueues.add(LEAVE_SOUND_DELAY) {
            if (fights[player] !== fight) return@add
            player.soundSynth(PORTAL_SYNTH)
            portalOpen(player, Moon.LEAVE_PORTAL_MODEL, Moon.LEAVE_PORTAL_COLOUR)
        }
        deps.worldQueues.add(LEAVE_DELAY) {
            if (fights[player] !== fight) return@add
            end(player)
            PathingEntityCommon.telejump(player, deps.collision, camp)
            portalClose(player)
            sendFarewell(player, moon)
        }
    }

    private fun sendFarewell(player: Player, moon: Moon) {
        player.spam("Eyatlalli's voice echoes through the surrounding earth...")
        val allSubdued = Moon.entries.all { player.isSubdued(it) }
        val line =
            if (allSubdued) "Thank you, iknil. The Moons are sufficiently distracted. You should now return to me."
            else {
                "Thank you, iknil. The ${moon.label} of Peril is sufficiently distracted. " +
                    "You should now proceed on to the next one."
            }
        player.mes("Eyatlalli|$line", ChatType.NpcSay)
    }

    private fun campAfter(player: Player, moon: Moon): CoordGrid {
        val bloodDead = player.isSubdued(Moon.Blood)
        val blueDead = player.isSubdued(Moon.Blue)
        return when (moon) {
            Moon.Eclipse -> if (bloodDead) Moon.STREAMBOUND_CAMP else Moon.EARTHBOUND_CAMP
            Moon.Blue -> if (bloodDead) Moon.STREAMBOUND_CAMP else Moon.ANCIENT_PRISON_CAMP
            Moon.Blood -> if (blueDead) Moon.ANCIENT_PRISON_CAMP else Moon.EARTHBOUND_CAMP
        }
    }

    companion object {
        const val HUD = "interface.pmoon_hud"
        const val MUSIC = "dbrow.music_perilous_moons"
        const val PORTAL_OVERLAY = "interface.gotr_overlay"
        const val PORTAL_SCRIPT = "clientscript.[clientscript,script5984]"
        const val PORTAL_REMOVE_SCRIPT = "clientscript.[clientscript,script5985]"
        const val HUD_TARGET = "component.toplevel_osrs_stretch:overlay_hud"
        const val PORTAL_SYNTH = "synth.varlamore_pm_passageway_teleport_08"
        const val CONDITION = "varbit.pmoon_boss_condition"
        const val CURRENT_FOCUS = "varbit.pmoon_boss_current_focus"
        const val JAGUAR_NPC = "npc.pmoon_boss_jaguar"
        val ICICLE_NPCS =
            listOf("npc.pmoon_boss_icicle_1", "npc.pmoon_boss_icicle_2", "npc.pmoon_boss_icicle_3")
        const val AD_HP = "varbit.pmoon_boss_ad_hp"
        const val NO_BLOOD_MESSAGE = "This jaguar doesn't possess any of your blood!"
        const val SAP_DAMAGE = 15
        const val JAGUAR_BLOOD_DIVISOR = 5
        const val JAGUAR_HEAL_MULTIPLIER = 3
        const val POOL_HEAL_MULTIPLIER = 2
        const val JAGUAR_SPAWN_SEQ = "seq.npc_lynx_combat_spawn"
        const val JAGUAR_SPAWN_TICKS = 2
        const val JAGUAR_IDLE_SEQ = "seq.npc_lynx_combat_idle"
        const val JAGUAR_MELEE_SEQ = "seq.blood_jaguar_combat_melee"
        const val JAGUAR_LEAVE_SEQ = "seq.blood_jaguar_combat_death"
        const val JAGUAR_ATTACK_SYNTH = "synth.jaguar_attack_01"
        const val THROW_SEQ = "seq.human_troll_flyback_merge"
        const val THROW_SPOTANIM = "spotanim.stunned_thieving"
        const val THROW_SPOTANIM_HEIGHT = 124
        const val THROW_SPOTANIM_SLOT = 2
        const val THROW_SYNTH = "synth.myarm_flyback"

        // UNVERIFIED: the longest of twelve recorded throws.
        const val THROW_RANGE = 7
        const val THROW_ATTEMPTS = 12
        const val THROW_CLIENT_CYCLES = 60
        const val MAX_CONDITION = 127
        const val CHAIN_STRAIN = 100
        const val CHAIN_HIT_DELAY = 2
        const val HEAL_SYNTH = "synth.varl_pm_blood_heal_04"
        const val BLOOD_HEAL_SYNTH = "synth.varl_pm_blood_healing_projectiles_05"
        const val BLOOD_HEAL_SPOTANIM = "spotanim.fx_wardens_charging01"
        const val BLOOD_SCREAM_SPOTANIM = "spotanim.banshee_scream"
        const val HEAL_HITMARK = "hitmark.heal"
        const val HEAL_HITSPLAT_DELAY = 3
        const val BURN_GRACE = 3
        const val BURN_PERIOD = 2
        const val BLOOD_FINAL_HEAL = 30
        const val LEAVE_SOUND_DELAY = 5
        const val LEAVE_DELAY = 7
        val CHAIN_MAX_HITS = listOf(4, 8, 20)
        val JAGUAR_DAMAGE = 5..9

        fun Player.isSubdued(moon: Moon): Boolean = vars[moon.deadVarbit] != 0

        fun Player.set(variable: String, value: Int) = VarPlayerIntMapSetter.set(this, variable, value)
    }
}
