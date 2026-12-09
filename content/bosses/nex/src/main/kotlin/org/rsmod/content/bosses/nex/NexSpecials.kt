package org.rsmod.content.bosses.nex

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sign
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.removeOwnedLoc
import org.rsmod.api.bosses.runtime.spawnOwnedLoc
import org.rsmod.api.bosses.runtime.spawnOwnedNpc
import org.rsmod.api.bosses.runtime.suppressAttacks
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.bonus.WornBonuses
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.lockOverheads
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statSub
import dev.openrune.util.Wearpos
import org.rsmod.game.inv.isType
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.EntityTinting
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.hit.HitType as EngineHitType
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.map.CoordGrid

class PrisonState(val centre: CoordGrid, val locs: List<CoordGrid>, val victims: MutableList<Player>) {
    var broken = false
}

@Singleton
class NexSpecials
@Inject
constructor(
    private val fight: NexFight,
    private val deps: BossDeps,
    private val interactions: AiPlayerInteractions,
    private val bonuses: WornBonuses,
) {
    private val prisons = java.util.IdentityHashMap<NexState, PrisonState>()

    private val now: Int
        get() = deps.mapClock.cycle

    fun register() {
        val registry = deps.extensionRegistry
        registry.register(NexExternals.CALL_MAGE) { ctx ->
            fight.callMage(ctx.npc, ctx.params as String, ctx.targetOrNull)
        }
        registry.register(NexExternals.TRACK_MAGE) { ctx -> fight.trackMage(ctx.npc, ctx.params as String) }
        registry.register(NexExternals.BEGIN_FIGHT) { ctx -> fight.stateOf(ctx.npc)?.let(fight::beginFight) }
        registry.register(NexExternals.FINISH_DEATH) { ctx -> fight.stateOf(ctx.npc)?.let(fight::finishDeath) }
        registry.register(NexExternals.VIRUS) { ctx -> fight.stateOf(ctx.npc)?.let(::virus) }
        registry.register(NexExternals.DASH) { ctx -> fight.stateOf(ctx.npc)?.let(::dash) }
        registry.register(NexExternals.SMASH) { ctx -> fight.stateOf(ctx.npc)?.let(::smash) }
        registry.register(NexExternals.DARKNESS) { ctx -> fight.stateOf(ctx.npc)?.let(::darkness) }
        registry.register(NexExternals.SIPHON) { ctx -> fight.stateOf(ctx.npc)?.let(::siphon) }
        registry.register(NexExternals.SACRIFICE) { ctx -> fight.stateOf(ctx.npc)?.let(::sacrifice) }
        registry.register(NexExternals.PRISON) { ctx ->
            val state = fight.stateOf(ctx.npc)
            val tile = ctx.tile
            if (state != null && tile != null) prison(state, tile)
        }
        registry.register(NexExternals.WRATH_VISUALS) { ctx -> fight.stateOf(ctx.npc)?.let(::wrathVisuals) }
        registry.register(NexExternals.CONTAIN_HOLD) { ctx ->
            val player = ctx.target
            player.mes(SPIKED)
            player.lockOverheads(CONTAIN_PRAYER_LOCK_TICKS)
            player.mes(INJURED)
            player.anim("seq.agilityarena_player_spikedback")
            player.soundSynth("synth.nex2021_iceprison_impact", delay = 20)
            hold(player, CONTAIN_HOLD_TICKS)
        }
        fight.tickHooks += ::tickEffects
        fight.phaseEndHooks += ::endEffects
    }

    private fun tickEffects(state: NexState, players: List<Player>) {
        tickVirus(state, players)
        tickDarkness(state, players)
        tickPrison(state)
    }

    private fun endEffects(state: NexState) {
        state.infected.clear()
        endDarkness(state, fight.playersInArena(state))
        for (reaver in state.reavers) {
            fight.absorbContributions(state, reaver)
            if (reaver.isSlotAssigned) deps.npcRepo.del(reaver, Int.MAX_VALUE)
        }
        state.reavers.clear()
        state.siphonUntil = 0
        state.boss.movementLocked = false
        breakPrison(state)
    }

    fun sacrificeImpact(player: Player) {
        player.spotanim("spotanim.spell_blood_siphon_impact", 0, 0, 0)
        player.soundSynth("synth.nex2021_sacrifice_attack_impact")
        drain(player, player.stat("stat.prayer") / 3)
    }

    private fun drain(player: Player, amount: Int) {
        player.statSub("stat.prayer", amount, 0)
    }

    private fun hold(player: Player, ticks: Int) {
        player.frozen = true
        player.routeDestination.clear()
        player.timer("timer.combat_freeze", ticks)
    }

    private fun distance(state: NexState, player: Player): Int =
        state.boss.edgeDistanceTo(player.coords)

    // ---- virus -------------------------------------------------------------------------------

    private fun virus(state: NexState) {
        val players = fight.playersInArena(state)
        val furthest = players.maxOfOrNull { distance(state, it) } ?: return
        val target =
            players
                .filter { distance(state, it) == furthest }
                .minBy { bonuses.defensiveMagicBonus(it) }
        infect(state, target, VIRUS_START)
    }

    private fun infect(state: NexState, player: Player, message: String) {
        state.infected[player.slotId] = now
        deps.worldQueues.add(1) { player.mes(message) }
    }

    private fun protectedFromVirus(player: Player): Boolean =
        VIRUS_MASKS.any { player.worn[Wearpos.Hat.slot].isType(it) }

    private fun tickVirus(state: NexState, players: List<Player>) {
        if (state.infected.isEmpty()) return
        val bySlot = players.associateBy { it.slotId }
        val iterator = state.infected.entries.iterator()
        val spreads = mutableListOf<Player>()
        while (iterator.hasNext()) {
            val (slot, start) = iterator.next()
            val player = bySlot[slot]
            val end = if (player != null && protectedFromVirus(player)) VIRUS_MASKED_TICKS else VIRUS_TICKS
            val elapsed = now - start
            if (player == null || elapsed >= end) {
                iterator.remove()
                player?.mes(VIRUS_END)
                continue
            }
            if (elapsed !in VIRUS_COUGHS) continue
            cough(player)
            spreads += players.filter { it !== player && it.coords.chebyshevDistance(player.coords) <= 1 }
        }
        for (other in spreads) {
            if (protectedFromVirus(other)) continue
            if (other.slotId in state.infected) {
                state.infected[other.slotId] = now
            } else {
                infect(state, other, VIRUS_SPREAD)
            }
        }
    }

    private fun cough(player: Player) {
        player.say("*Cough*")
        player.spotanim("spotanim.darkbow_smoke_arrow_impact", height = 160)
        player.soundSynth("synth.nex2021_player_smoked")
        val spectral = player.worn[Wearpos.LeftHand.slot].isType("obj.spectral")
        drain(player, if (spectral) VIRUS_DRAIN / 2 else VIRUS_DRAIN)
        val melee =
            maxOf(
                bonuses.offensiveStabBonus(player),
                bonuses.offensiveSlashBonus(player),
                bonuses.offensiveCrushBonus(player),
            )
        val ranged = bonuses.offensiveRangedBonus(player)
        val magic = bonuses.offensiveMagicBonus(player)
        val drained =
            when {
                melee >= ranged && melee >= magic -> listOf("stat.attack", "stat.strength")
                ranged >= magic -> listOf("stat.ranged")
                else -> listOf("stat.magic")
            }
        CombatEffects.statDrain(player, drained, VIRUS_DRAIN)
    }

    // ---- smoke dash --------------------------------------------------------------------------

    private class Aisle(
        val endDx: Int,
        val endDz: Int,
        val angle: Int,
        val dx: IntRange,
        val dz: IntRange,
    )

    private fun dash(state: NexState) {
        val boss = state.boss
        val aisle = AISLES.random()
        val home = boss.spawnCoords
        val end = home.translate(aisle.endDx, aisle.endDz)
        state.actionLockUntil = now + DASH_ACTION_TICKS
        boss.clearInteraction()
        boss.resetFaceEntity()
        boss.movementLocked = true
        deps.suppressAttacks(boss, DASH_SUPPRESS_TICKS)
        deps.worldQueues.add(DASH_TURN_TICK) {
            if (live(state)) boss.faceSquare(end.translate(1, 1))
        }
        deps.worldQueues.add(DASH_ESCAPE_TICK) {
            if (!live(state)) return@add
            boss.say("NO ESCAPE!")
            state.immuneUntil = now + (DASH_STOP_TICK - DASH_ESCAPE_TICK)
            boss.faceSquare(end.translate(1, 1))
        }
        deps.worldQueues.add(DASH_MOVE_TICK) {
            if (!live(state)) return@add
            val victims = fight.playersInArena(state).filter { inAisle(home, aisle, it) }
            PathingEntityCommon.exactMove(boss, end, home, 0, DASH_GLIDE_CYCLES, aisle.angle, deps.collision)
            deps.worldQueues.add(1) { if (live(state)) for (player in victims) throwOut(state, player, home, aisle) }
        }
        deps.worldQueues.add(DASH_STOP_TICK) {
            if (!live(state)) return@add
            boss.resetAnim()
            fight.releaseMovement(state)
            fight.playersInArena(state).minByOrNull { boss.edgeDistanceTo(it.coords) }?.let(boss::facePlayer)
        }
    }

    private fun live(state: NexState): Boolean = state.boss.isSlotAssigned && !state.dying

    private fun inAisle(home: CoordGrid, aisle: Aisle, player: Player): Boolean {
        val c = player.coords
        return c.level == home.level && c.x - home.x in aisle.dx && c.z - home.z in aisle.dz
    }

    private fun throwOut(state: NexState, player: Player, home: CoordGrid, aisle: Aisle) {
        if (!player.isValidTarget()) return
        val towardX = sign((-aisle.endDx).toDouble()).toInt()
        val towardZ = sign((-aisle.endDz).toDouble()).toInt()
        var land: CoordGrid? = null
        for (step in THROW_TILES downTo 0) {
            val tile = home.translate(towardX * step, towardZ * step)
            if (!deps.collision.isWalkBlocked(tile)) {
                land = tile
                break
            }
        }
        if (land != null) {
            player.anim("seq.human_troll_flyback", 0, 0)
            PathingEntityCommon.exactMove(
                player,
                player.coords,
                land,
                THROW_START_CYCLES,
                THROW_END_CYCLES,
                aisle.angle,
                deps.collision,
            )
        }
        deps.worldQueues.add(1) {
            if (!live(state) || !player.isValidTarget()) return@add
            player.mes("<col=ff289d>Nex dashes into you and knocks you out of the way!</col>")
            player.queueHit(
                state.boss,
                1,
                EngineHitType.Typeless,
                deps.random.of(DASH_MAX_HIT + 1),
                deps.playerHitModifier,
            )
        }
    }

    // ---- shadow smash ------------------------------------------------------------------------

    private fun smash(state: NexState) {
        val boss = state.boss
        val tiles = fight.playersInArena(state).map { it.coords }.distinct()
        for (tile in tiles) deps.spawnOwnedLoc(boss, tile, "loc.nex_shadow_smash", 0, false)
        deps.worldQueues.add(SMASH_ERUPT_TICKS) {
            if (!boss.isSlotAssigned || state.dying) return@add
            val players = fight.playersInArena(state)
            for (tile in tiles) {
                deps.removeOwnedLoc(boss, tile)
                deps.worldRepo.spotanimMap(SpotanimType("spotanim.shadow_barrage_impact".asRSCM(RSCMType.SPOTANIM)), tile)
                deps.worldRepo.soundArea(tile, "synth.nex2021_shadow_smash_attack_aftermath", radius = 4)
            }
            for (player in players) {
                if (player.coords !in tiles) continue
                player.mes("<col=a53fff>Nex's shadow consumes you!</col>")
                player.queueHit(boss, 1, EngineHitType.Typeless, deps.random.of(SMASH_MAX_HIT + 1), deps.playerHitModifier)
            }
        }
    }

    // ---- embrace darkness --------------------------------------------------------------------

    private fun darkness(state: NexState) {
        state.darknessStart = now
        state.darknessShade.clear()
        state.darknessEngulf.clear()
        for (player in fight.playersInArena(state)) player.mes(DARKNESS_BEGINS, ChatType.Spam)
    }

    private fun tickDarkness(state: NexState, players: List<Player>) {
        if (state.darknessStart < 0) return
        if (now - state.darknessStart >= DARKNESS_TICKS) {
            endDarkness(state, players)
            return
        }
        for (player in players) {
            val wanted = shadeFor(distance(state, player))
            val current = state.darknessShade[player.slotId] ?: SHADE_FAR
            val next =
                when {
                    current > wanted -> maxOf(wanted, current - SHADE_STEP)
                    else -> minOf(wanted, current + SHADE_STEP)
                }
            state.darknessShade[player.slotId] = next
            player.runClientScript(DARKNESS_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT), next)
            val close = if (next == SHADE_DARKEST) (state.darknessEngulf[player.slotId] ?: 0) + 1 else 0
            state.darknessEngulf[player.slotId] = close
            if (close < ENGULF_AFTER_TICKS) continue
            if (close == ENGULF_AFTER_TICKS) player.mes(DARKNESS_ENGULFS)
            player.soundSynth("synth.nex2021_shadow_presence_damage_impact")
            val damage = ENGULF_MIN + deps.random.of(ENGULF_MAX - ENGULF_MIN + 1)
            player.queueHit(state.boss, 1, EngineHitType.Typeless, damage, deps.playerHitModifier)
        }
    }

    private fun endDarkness(state: NexState, players: List<Player>) {
        if (state.darknessStart < 0) return
        state.darknessStart = -1
        for (player in players) {
            player.runClientScript(DARKNESS_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT), SHADE_CLEAR)
            player.mes(DARKNESS_RECEDES, ChatType.Spam)
        }
        state.darknessShade.clear()
        state.darknessEngulf.clear()
    }

    private fun shadeFor(distance: Int): Int =
        when {
            distance <= 1 -> SHADE_DARKEST
            distance <= 2 -> SHADE_CLOSE
            distance <= 4 -> SHADE_MID
            else -> SHADE_FAR
        }

    // ---- blood siphon ------------------------------------------------------------------------

    private fun siphon(state: NexState) {
        val boss = state.boss
        val players = fight.playersInArena(state)
        for (old in state.reavers) {
            if (!old.isSlotAssigned) continue
            val heal = "spotanim.nex_soulsplit_projanim".asRSCM(RSCMType.SPOTANIM)
            deps.bossProjectile(heal, old.coords, state.centre, 120, 120, 0, 60, 6)
            fight.healBoss(boss, old.hitpoints)
            fight.absorbContributions(state, old)
            deps.npcRepo.del(old, Int.MAX_VALUE)
        }
        state.reavers.clear()
        val count = minOf(MAX_REAVERS, maxOf(1, ceil(players.size / 3.0).toInt()))
        val centre = state.centre
        val free =
            (-REAVER_SPREAD..REAVER_SPREAD)
                .flatMap { dx -> (-REAVER_SPREAD..REAVER_SPREAD).map { dz -> centre.translate(dx, dz) } }
                .filter { !deps.collision.isWalkBlocked(it) }
                .shuffled()
        for (tile in free.take(count)) {
            val reaver = deps.spawnOwnedNpc(boss, REAVER, tile, REAVER_LIFETIME) ?: continue
            state.reavers += reaver
            reaver.spotanim("spotanim.nex_summon", 0, 0, 0)
            reaver.apRangeOverride = REAVER_RANGE
            players.randomOrNull()?.let { reaver.apPlayer2(it, interactions) }
            deps.worldRepo.soundArea(tile, "synth.lore_summon", radius = 8)
        }
        state.siphonUntil = now + SIPHON_TICKS
        state.actionLockUntil = now + SIPHON_SUPPRESS_TICKS
        boss.clearInteraction()
        boss.resetFaceEntity()
        boss.movementLocked = true
        deps.suppressAttacks(boss, SIPHON_SUPPRESS_TICKS)
        deps.worldQueues.add(SIPHON_TICKS) {
            if (live(state)) {
                boss.resetAnim()
                fight.releaseMovement(state)
            }
        }
    }

    // ---- blood sacrifice ---------------------------------------------------------------------

    private fun sacrifice(state: NexState) {
        val boss = state.boss
        val victim = fight.playersInArena(state).randomOrNull() ?: return
        victim.mes(SACRIFICE_MARKED)
        victim.tint(SACRIFICE_TINT)
        deps.worldRepo.soundArea(state.centre, "synth.nex2021_sacrifice_start", radius = 15)
        victim.soundSynth("synth.nex2021_sacrifice_player_marked")
        deps.worldQueues.add(SACRIFICE_TICKS) {
            if (!live(state) || !victim.isValidTarget()) return@add
            if (distance(state, victim) >= SACRIFICE_SAFE_DISTANCE) {
                victim.mes(SACRIFICE_ESCAPED)
                deps.encounter(boss).nextAttackTick = now + SACRIFICE_ESCAPED_ATTACK_IN
                return@add
            }
            victim.mes(SACRIFICE_FAILED)
            deps.encounter(boss).nextAttackTick = now + SACRIFICE_FAILED_ATTACK_IN
            boss.anim("seq.nex_alternate_cast_attack", 0, 0)
            deps.worldRepo.soundArea(state.centre, "synth.nex2021_sacrifice_cast", radius = 15)
            val victims = fight.playersInArena(state).filter {
                it === victim || it.coords.chebyshevDistance(victim.coords) <= 1
            }
            var healed = 0
            var healIn = 1
            for (player in victims) {
                val splash = player !== victim
                if (splash) player.mes(SACRIFICE_UNLEASHED)
                val spot = "spotanim.nex_blood_siphon_proj".asRSCM(RSCMType.SPOTANIM)
                val travel = maxOf(1, distance(state, player)) * SACRIFICE_CYCLES_PER_TILE
                deps.bossProjectile(spot, state.centre, player.coords, 50, 40, SACRIFICE_LAUNCH, travel, 5, 84, player)
                val landsIn = maxOf(1, ceil((SACRIFICE_LAUNCH + travel) / 30.0).toInt())
                healIn = maxOf(healIn, landsIn)
                state.sacrificeImpacts += player.slotId
                val max = if (splash) SACRIFICE_SPLASH_MAX else SACRIFICE_MAX_HIT
                val landed =
                    player.finishNpcHit(boss, landsIn, EngineHitType.Magic, deps.random.of(max + 1), deps.playerHitModifier, 100)
                healed += landed.damage
            }
            deps.worldQueues.add(healIn) {
                if (live(state)) fight.healBoss(boss, healed)
            }
            deps.worldQueues.add(SACRIFICE_STALE_TICKS) {
                for (player in victims) state.sacrificeImpacts.remove(player.slotId)
            }
        }
    }

    // ---- ice prison --------------------------------------------------------------------------

    private fun prison(state: NexState, centre: CoordGrid) {
        val boss = state.boss
        breakPrison(state)
        val ring = ringTiles(centre, 1).filter { !deps.collision.isWalkBlocked(it) }
        val players = fight.playersInArena(state)
        val victims = players.filter { it.coords == centre }.toMutableList()
        for (player in players) {
            if (player.coords in ring) shoveOut(player, centre)
        }
        val placed = mutableListOf<CoordGrid>()
        for (tile in ring) {
            deps.spawnOwnedLoc(boss, tile, "loc.nex_icicle_2", 0, true)
            placed += tile
        }
        deps.spawnOwnedLoc(boss, centre, "loc.invisible_type8_blocking", 0, true)
        placed += centre
        val prison = PrisonState(centre, placed, victims)
        prisons[state] = prison
        deps.worldRepo.soundArea(centre, "synth.nex2021_ice_spawn", radius = 8)
        for (player in victims) {
            hold(player, PRISON_TICKS + 1)
            player.lockOverheads(PRISON_TICKS)
            player.mes(PRISON_TRAPPED)
            player.mes(INJURED)
        }
        deps.worldQueues.add(PRISON_TICKS) {
            if (prisons[state] !== prison || prison.broken) return@add
            for (player in prison.victims) {
                if (!player.isValidTarget() || player.coords != centre) continue
                player.mes(PRISON_SHATTERS)
                player.soundSynth("synth.nex2021_iceprison_impact_02")
                CombatEffects.unfreeze(player)
                if (live(state)) {
                    player.queueHit(
                        boss,
                        1,
                        EngineHitType.Ranged,
                        deps.random.of(PRISON_MAX_HIT + 1),
                        deps.playerHitModifier,
                        penetration = 50,
                    )
                }
            }
            breakPrison(state)
        }
    }

    private fun shoveOut(player: Player, centre: CoordGrid) {
        val dx = sign((player.coords.x - centre.x).toDouble()).toInt()
        val dz = sign((player.coords.z - centre.z).toDouble()).toInt()
        val dest = player.coords.translate(dx, dz)
        if (deps.collision.isWalkBlocked(dest)) return
        PathingEntityCommon.exactMove(player, player.coords, dest, 0, THROW_END_CYCLES / 2, 0, deps.collision)
    }

    private fun tickPrison(state: NexState) {
        if (prisons[state] == null || live(state)) return
        breakPrison(state)
    }

    fun breakPrison(state: NexState) {
        val prison = prisons.remove(state) ?: return
        prison.broken = true
        for (tile in prison.locs) deps.removeOwnedLoc(state.boss, tile)
    }

    fun tryBreakPrison(player: Player, loc: CoordGrid, bonus: Int, salamander: Boolean): Boolean {
        val state = fight.allStates().firstOrNull { prisons[it]?.locs?.contains(loc) == true } ?: return false
        val prison = prisons[state] ?: return false
        if (player in prison.victims) {
            player.mes(PRISON_FROZEN)
            return true
        }
        val chance = if (salamander) 1.0 else 0.25 + minOf(1.0, bonus / PRISON_BONUS_SCALE) * 0.75
        if (deps.random.of(1000) >= (chance * 1000).toInt()) {
            player.mes(PRISON_FAIL)
            return true
        }
        player.mes(PRISON_SUCCESS)
        deps.worldRepo.soundArea(prison.centre, "synth.nex2021_ice_destroyed", radius = 8)
        for (victim in prison.victims) {
            CombatEffects.unfreeze(victim)
            victim.mes(PRISON_FREED)
        }
        breakPrison(state)
        return true
    }

    private fun ringTiles(centre: CoordGrid, radius: Int): List<CoordGrid> {
        val tiles = mutableListOf<CoordGrid>()
        for (dx in -radius..radius) {
            for (dz in -radius..radius) {
                if (maxOf(abs(dx), abs(dz)) == radius) tiles += centre.translate(dx, dz)
            }
        }
        return tiles
    }

    // ---- drag (smoke) ------------------------------------------------------------------------

    fun drag(state: NexState, player: Player) {
        val centre = state.centre
        val dx = sign((centre.x - player.coords.x).toDouble()).toInt()
        val dz = sign((centre.z - player.coords.z).toDouble()).toInt()
        val reach = distance(state, player)
        if (reach !in DRAG_MIN..DRAG_MAX) return
        for (step in (reach - 1) downTo 1) {
            val dest = CoordGrid(player.coords.x + dx * step, player.coords.z + dz * step, player.coords.level)
            if (!deps.collision.isWalkBlocked(dest)) {
                player.mes(DRAGGED)
                player.anim("seq.human_levitate", 0, 0)
                player.soundSynth("synth.surok_teleport")
                val angle = faceAngle(player.coords, centre)
                PathingEntityCommon.exactMove(player, player.coords, dest, 0, THROW_CYCLES, angle, deps.collision)
                deps.worldQueues.add(1) {
                    if (!player.isValidTarget()) return@add
                    val praying = PRAYER_VARBITS.any { player.vars[it] != 0 }
                    player.lockOverheads(DRAG_LOCK_TICKS)
                    if (praying) player.mes(INJURED)
                }
                return
            }
        }
    }

    private fun wrathVisuals(state: NexState) {
        val centre = state.centre
        deps.worldRepo.spotanimMap(SpotanimType("spotanim.nex_mushroom_cloud_spotanim".asRSCM(RSCMType.SPOTANIM)), centre)
        deps.worldRepo.soundArea(centre, "synth.nex2021_death_small_explosion_01", delay = 60, radius = 15)
        deps.worldRepo.soundArea(centre, "synth.nex2021_death_small_explosion_02", delay = 90, radius = 15)
        val projectile = "spotanim.nex_mushroom_cloud_projanim".asRSCM(RSCMType.SPOTANIM)
        val small = SpotanimType("spotanim.nex_mushroom_cloud_spotanim_small".asRSCM(RSCMType.SPOTANIM))
        for ((dx, dz, delay) in WRATH_BLASTS) {
            val tile = centre.translate(dx, dz)
            if (deps.collision.isWalkBlocked(tile)) continue
            if (abs(dx) == 3 || abs(dz) == 3) deps.bossProjectile(projectile, centre, tile, 0, 0, 0, delay, 32)
            deps.worldRepo.spotanimMap(small, tile, 0, delay)
        }
    }

    private companion object {
        val PRAYER_VARBITS =
            listOf(
                "varbit.prayer_protectfrommelee",
                "varbit.prayer_protectfrommissiles",
                "varbit.prayer_protectfrommagic",
            )
        val WRATH_BLASTS =
            listOf(
                Triple(-3, -3, 4),
                Triple(0, -3, 8),
                Triple(3, -3, 12),
                Triple(-3, 0, 16),
                Triple(3, 0, 20),
                Triple(-3, 3, 24),
                Triple(0, 3, 28),
                Triple(3, 3, 32),
                Triple(-2, -2, 36),
                Triple(2, -2, 36),
                Triple(-2, 2, 36),
                Triple(2, 2, 36),
            )
        val VIRUS_MASKS =
            listOf(
                "obj.gasmask",
                "obj.slayer_facemask",
                "obj.slayer_helm",
                "obj.slayer_helm_i",
                "obj.slayer_helm_black",
                "obj.slayer_helm_i_black",
                "obj.slayer_helm_green",
                "obj.slayer_helm_i_green",
                "obj.slayer_helm_red",
                "obj.slayer_helm_i_red",
                "obj.slayer_helm_purple",
                "obj.slayer_helm_i_purple",
                "obj.slayer_helm_turquoise",
                "obj.slayer_helm_i_turquoise",
                "obj.slayer_helm_hydra",
                "obj.slayer_helm_i_hydra",
                "obj.slayer_helm_twisted",
                "obj.slayer_helm_i_twisted",
                "obj.slayer_helm_araxyte",
                "obj.slayer_helm_i_araxyte",
                "obj.slayer_helm_hooded",
                "obj.slayer_helm_i_hooded",
                "obj.slayer_helm_jad",
                "obj.slayer_helm_i_jad",
                "obj.slayer_helm_zuk",
                "obj.slayer_helm_i_zuk",
                "obj.slayer_helm_verzik",
                "obj.slayer_helm_i_verzik",
                "obj.league_6_slayer_helm1",
                "obj.league_6_slayer_helm1_i",
                "obj.league_6_slayer_helm2",
                "obj.league_6_slayer_helm2_i",
            )
        const val VIRUS_START = "<col=a53fff>You become surrounded by smoke clouds!</col>"
        const val VIRUS_SPREAD = "<col=a53fff>Someone has spread some smoke clouds to you!</col>"
        const val VIRUS_END = "<col=229628>The smoke clouds around you dissipate.</col>"
        const val VIRUS_TICKS = 11
        const val VIRUS_MASKED_TICKS = 5
        val VIRUS_COUGHS = setOf(2, 5, 8)
        const val VIRUS_DRAIN = 4
        const val DASH_GLIDE_CYCLES = 60
        const val DASH_SUPPRESS_TICKS = 12
        const val DASH_ACTION_TICKS = 12
        const val DASH_TURN_TICK = 2
        const val DASH_ESCAPE_TICK = 5
        const val DASH_MOVE_TICK = 6
        const val DASH_STOP_TICK = 9
        const val THROW_START_CYCLES = 30
        const val THROW_END_CYCLES = 80
        val AISLES =
            listOf(
                Aisle(10, 0, 512, 2..10, 0..2),
                Aisle(0, -10, 1024, 0..2, -10..0),
                Aisle(0, 10, 0, 0..2, 2..12),
                Aisle(-10, 0, 1536, -10..0, 0..2),
            )
        const val DASH_MAX_HIT = 50
        const val THROW_TILES = 3
        const val THROW_CYCLES = 30
        const val SMASH_ERUPT_TICKS = 4
        const val SMASH_MAX_HIT = 50
        const val DARKNESS_TICKS = 31
        const val ENGULF_AFTER_TICKS = 7
        const val ENGULF_MIN = 9
        const val ENGULF_MAX = 17
        const val SHADE_CLEAR = 255
        const val SHADE_CLOSE = 100
        const val SHADE_MID = 150
        const val SHADE_FAR = 200
        const val DARKNESS_BEGINS = "<col=ff289d>Darkness begins to surround Nex.</col>"
        const val DARKNESS_ENGULFS = "<col=ff289d>The darkness starts to engulf you!</col>"
        const val DARKNESS_RECEDES = "<col=229628>The darkness recedes.</col>"
        const val SHADE_DARKEST = 50
        const val SHADE_STEP = 40
        const val DARKNESS_SCRIPT = "clientscript.[clientscript,script5313]"
        const val MAX_REAVERS = 8
        const val REAVER_SPREAD = 7
        const val REAVER_RANGE = 8
        const val REAVER_LIFETIME = 500
        const val SIPHON_TICKS = 8
        const val SIPHON_SUPPRESS_TICKS = 10
        const val SACRIFICE_TICKS = 6
        const val SACRIFICE_MARKED = "<col=ff3045>Nex has marked you for a blood sacrifice! RUN!</col>"
        const val SACRIFICE_ESCAPED = "<col=229628>You managed to escape from Nex's blood sacrifice.</col>"
        const val SACRIFICE_FAILED = "<col=ff3045>You failed to escape from Nex's blood sacrifice!</col>"
        const val SACRIFICE_UNLEASHED = "<col=ff3045>Nex unleashes a blood sacrifice!</col>"
        val SACRIFICE_TINT = EntityTinting(0, 210, 0, 6, 28, 112)
        const val INJURED = "You've been injured and can't use protection prayers!"
        const val DRAGGED = "<col=ff3045>Nex draws you in...</col>"
        const val SPIKED = "<col=a53fff>Nex's icicles spike you to the spot!</col>"
        const val PRISON_TRAPPED = "<col=ff289d>You've been trapped in an ice prison!</col>"
        const val PRISON_SHATTERS = "<col=ff289d>The ice prison shatters and pierces your flesh!</col>"
        const val PRISON_FROZEN = "<col=ff289d>You're frozen and unable to free yourself!</col>"
        const val PRISON_FAIL = "<col=ff289d>You fail to destroy the icicle!</col>"
        const val PRISON_SUCCESS = "<col=ff289d>You manage to destroy the icicle!</col>"
        const val PRISON_FREED = "<col=229628>You've been freed from the ice prison!</col>"
        const val SACRIFICE_SAFE_DISTANCE = 7
        const val SACRIFICE_MAX_HIT = 80
        const val SACRIFICE_SPLASH_MAX = 12
        const val SACRIFICE_LAUNCH = 46
        const val SACRIFICE_CYCLES_PER_TILE = 10
        const val SACRIFICE_ESCAPED_ATTACK_IN = 1
        const val SACRIFICE_FAILED_ATTACK_IN = 4
        const val SACRIFICE_STALE_TICKS = 12
        const val CONTAIN_HOLD_TICKS = 10
        const val CONTAIN_PRAYER_LOCK_TICKS = 5
        const val PRISON_TICKS = 8
        const val PRISON_MAX_HIT = 75
        const val PRISON_BONUS_SCALE = 130.0
        const val DRAG_MIN = 2
        const val DRAG_MAX = 6
        const val DRAG_LOCK_TICKS = 5
    }
}
