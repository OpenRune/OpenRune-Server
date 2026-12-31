package org.rsmod.content.bosses.whisperer

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.IdentityHashMap
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossEncounter
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.config.refs.params
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.hit.HitType
import org.rsmod.game.hit.Hitmark
import org.rsmod.map.CoordGrid

/** The running fights and what all of the Whisperer's attacks share: timing, realms and sanity. */
@Singleton
internal class WhispererFights
@Inject
constructor(
    val deps: BossDeps,
    private val instances: InstanceManager,
    private val protectedAccess: ProtectedAccessLauncher,
    private val interactions: AiPlayerInteractions,
) {
    private val fights: MutableMap<Npc, WhispererFight> = IdentityHashMap()

    fun begin(boss: Npc, difficulty: Difficulty): WhispererFight {
        val first = deps.random.pick(Special.FIRST)
        return WhispererFight(boss, difficulty, first).also { fights[boss] = it }
    }

    fun of(boss: Npc): WhispererFight? = fights[boss]

    fun against(player: Player): WhispererFight? {
        val session = instances.sessionForPlayer(player) ?: return null
        return fights.values.firstOrNull { instances.instanceForNpc(it.boss) == session.id }
    }

    fun end(boss: Npc) {
        val fight = fights.remove(boss) ?: return
        fight.action++
        fight.cancelSpecial?.invoke()
        fight.cancelSpecial = null
    }

    fun encounter(fight: WhispererFight): BossEncounter = deps.encounter(fight.boss)

    fun enraging(fight: WhispererFight): Boolean = encounter(fight).lethalHandled

    /** Runs [step] unless she has started another action by then. */
    fun later(fight: WhispererFight, ticks: Int, step: () -> Unit) {
        val action = fight.action
        deps.worldQueues.add(ticks) {
            if (fight.action == action && fight.boss.isSlotAssigned) step()
        }
    }

    fun startAction(fight: WhispererFight) {
        fight.action++
        fight.chaseStart = null
        encounter(fight).busyUntil = Int.MAX_VALUE
    }

    /** Jumping to another tile drops her target, so she needs it back before she can go on. */
    fun engage(boss: Npc, target: Player) {
        if (boss.isSlotAssigned && target.isValidTarget()) boss.apPlayer2(target, interactions)
    }

    /** Lets the attack loop pick a volley [ticks] from now. */
    fun resumeAttacks(fight: WhispererFight, target: Player, ticks: Int) {
        engage(fight.boss, target)
        fight.boss.movementLocked = false
        encounter(fight).busyUntil = deps.mapClock.cycle + ticks
        encounter(fight).nextAttackTick = deps.mapClock.cycle + ticks
    }

    fun chargeBar(fight: WhispererFight, ticks: Int) {
        for (step in 1..ticks) {
            later(fight, step) {
                val bar = ServerCacheManager.getHealthBar(CHARGE_HEADBAR)!!
                val fill = bar.segments * (ticks - step) / ticks
                fight.boss.removeHeadbar(fight.boss.visHeadbar(params.headbar).id)
                fight.boss.showHeadbar(Headbar.fromNoSource(bar.id, bar.id, fill, fill, 0, 0))
                if (step == ticks) clearChargeBar(fight.boss)
            }
        }
    }

    fun clearChargeBar(boss: Npc) {
        boss.removeHeadbar(CHARGE_HEADBAR.asRSCM(RSCMType.HEADBAR))
    }

    fun energizeFragment(target: Player) {
        target.canSwitchRealms = true
        target.setFragmentActive(true)
        target.mes(FRAGMENT_PULSE_MESSAGE)
        target.soundSynth(FRAGMENT_PULSE_SYNTH)
    }

    fun drainFragment(target: Player) {
        if (!target.canSwitchRealms) return
        target.canSwitchRealms = false
        target.mes(FRAGMENT_DRAINED_MESSAGE, ChatType.Spam)
        if (!target.inShadowRealm) target.setFragmentActive(false)
    }

    fun resolver(player: Player): (CoordGrid) -> CoordGrid {
        val session = instances.sessionForPlayer(player)
        return { coords -> session?.let { instances.resolveCoord(it, coords) } ?: coords }
    }

    fun isInShadow(player: Player): Boolean {
        val session = instances.sessionForPlayer(player) ?: return false
        return instances.isShadowRealm(session, player.coords)
    }

    fun isInShadow(boss: Npc): Boolean {
        val session = instances.instanceForNpc(boss)?.let(instances::sessionForId) ?: return false
        return instances.isShadowRealm(session, boss.coords)
    }

    fun playersWith(boss: Npc): List<Player> {
        val instanceId = instances.instanceForNpc(boss) ?: return emptyList()
        return deps.playerList.filter { instances.sessionForPlayer(it)?.id == instanceId }
    }

    /**
     * Fades [target] over to the other realm, and the boss along with them; they arrive one tick
     * later. Call it from the world queue, whose delays run out within the tick they were set in.
     */
    @OptIn(InternalApi::class)
    fun moveToRealm(boss: Npc, target: Player, shadow: Boolean, withBoss: Boolean = true) {
        if (isInShadow(target) == shadow) return
        val dx = if (shadow) -REALM_OFFSET_X else REALM_OFFSET_X
        val dest = target.coords.translate(dx, 0)
        target.inShadowRealm = shadow
        if (withBoss) boss.resetFaceEntity()
        protectedAccess.launchLenient(target) {
            fadeTeleport(dest, fadeTicks = 2) {
                if (!withBoss) return@fadeTeleport
                if (boss.isSlotAssigned && isInShadow(boss) != shadow) {
                    boss.telejumpRealm(deps.collision, dx)
                }
                refaceNextTick(boss, player)
            }
        }
    }

    private fun refaceNextTick(boss: Npc, target: Player) {
        deps.worldQueues.add(1) {
            if (boss.isSlotAssigned && target.isValidTarget()) boss.facePlayer(target)
        }
    }

    fun mapSpot(spot: String, coords: CoordGrid, delay: Int = 0) {
        val type = SpotanimType(spot.asRSCM(RSCMType.SPOTANIM))
        deps.worldRepo.spotanimMap(type, coords, delay = delay)
    }

    /** The damage left after prayers and other protection. */
    fun hit(boss: Npc, target: Player, type: HitType, damage: Int, penetration: Int = 0): Int {
        val modifier = deps.playerHitModifier
        return target.queueHit(boss, 1, type, damage, modifier, penetration = penetration).damage
    }

    /** A hit that costs as much sanity as health, and the perfect kill with it. */
    fun hitWithSanity(boss: Npc, target: Player, damage: Int) {
        spoilPerfectKill(boss)
        hit(boss, target, HitType.Typeless, damage)
        drainSanity(target, damage)
    }

    fun spoilPerfectKill(boss: Npc) {
        boss.vars[WhispererVarns.IMPERFECT_KILL] = 1
    }

    fun drainSanity(target: Player, amount: Int, showHitmark: Boolean = true) {
        if (amount <= 0) return
        if (showHitmark) showSanityHitmark(target, SANITY_DRAIN_HITMARK, amount)
        val before = target.sanity
        target.sanity = (before - amount).coerceAtLeast(0)
        if (before > 0 && target.sanity == 0) loseMind(target)
    }

    fun restoreSanity(target: Player, amount: Int, showHitmark: Boolean = true) {
        if (showHitmark) showSanityHitmark(target, SANITY_RESTORE_HITMARK, amount)
        target.sanity = (target.sanity + amount).coerceAtMost(SANITY_MAX)
    }

    private fun showSanityHitmark(target: Player, hitmark: String, amount: Int) {
        val id = hitmark.asRSCM(RSCMType.HITMARK)
        target.showHitmark(Hitmark.fromNoSource(id, id, id, amount, 0))
    }

    private fun loseMind(target: Player) {
        target.mes(INSANITY_MESSAGE)
        deps.worldQueues.add(INSANITY_FIRST_HIT) { insanityHit(target, INSANITY_DAMAGE_STEP) }
    }

    private fun insanityHit(target: Player, damage: Int) {
        if (!target.isValidTarget() || target.sanity > 0) return
        if (instances.sessionForPlayer(target) == null) return
        target.queueHit(1, HitType.Typeless, damage, deps.playerHitModifier)
        deps.worldQueues.add(INSANITY_HIT_INTERVAL) {
            insanityHit(target, damage + INSANITY_DAMAGE_STEP)
        }
    }

    private companion object {
        private const val CHARGE_HEADBAR = "headbar.charge_80"

        private const val FRAGMENT_PULSE_MESSAGE =
            "<col=ff289d>Your blackstone fragment pulses with dark energy..."
        private const val FRAGMENT_PULSE_SYNTH = "synth.mta_deposit_orb"
        private const val FRAGMENT_DRAINED_MESSAGE =
            "<col=ff3045>Your blackstone fragment loses all its energy."

        private const val SANITY_DRAIN_HITMARK = "hitmark.sanity_drain"
        private const val SANITY_RESTORE_HITMARK = "hitmark.sanity_restore"

        private const val INSANITY_MESSAGE =
            "<col=ef1020>The darkness of the Shadow Realm begins to consume your mind!"
        private const val INSANITY_FIRST_HIT = 3
        private const val INSANITY_HIT_INTERVAL = 2
        private const val INSANITY_DAMAGE_STEP = 10
    }
}
