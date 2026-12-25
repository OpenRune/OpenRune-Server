package org.rsmod.content.bosses.cerberus

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossEncounter
import org.rsmod.api.bosses.runtime.clearOwnedLocs
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.spawnOwnedLoc
import org.rsmod.api.bosses.runtime.startEncounter
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.content.travel.maptransports.MapTransportTable
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.interact.InteractionPlayer
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

// Regeneration can lift her off 0 hitpoints during her death animation.
private const val DYING = "varn.cerberus_dying"

@OptIn(InternalApi::class)
internal fun Npc.isGone(): Boolean =
    !isSlotAssigned || hidden || hitpoints <= 0 || vars[DYING] > 0

/** Her sitting, standing and returning between fights, and the ways in and out of her chamber. */
@Singleton
class CerberusLair
@Inject
constructor(
    private val deps: BossDeps,
    private val npcDeath: NpcDeath,
    private val transports: MapTransportTable,
    private val interactions: AiPlayerInteractions,
) {
    fun register(ctx: ScriptContext, spec: BossSpec) {
        with(ctx) {
            for (type in spec.npcTypes) {
                onAiTimer(type) { tick(npc, spec) }
                val npcType = ServerCacheManager.getNpc(type) ?: error("No npc: $type")
                onNpcQueue(npcType, "queue.death") {
                    npc.vars[DYING] = 1
                    npcDeath.deathWithDrops(this, npc.cerberusCentre)
                    deps.clearOwnedLocs(npc)
                }
            }
            onOpLoc1(FLAMES) { crossFlames(it.loc) }
            onOpLoc2(FLAMES) { crossFlames(it.loc) }
            onOpLoc1(WINCH) { turnWinch(it.loc) }
            onOpLoc2(WINCH) { peek() }
        }
    }

    internal fun visitorReport(): String =
        CerberusRoom.entries.joinToString("<br>") { room ->
            when (val count = deps.playerList.count { room.containsVisitor(it.coords) }) {
                0 -> "No adventurers are in the ${room.caveName} cave."
                1 -> "One adventurer is in the ${room.caveName} cave."
                else -> "$count adventurers are in the ${room.caveName} cave."
            }
        }

    private fun tick(npc: Npc, spec: BossSpec) {
        if (npc.isGone()) return
        val encounter = deps.encounter(npc)
        when (encounter.currentPhaseName) {
            Cerberus.PHASE_SITTING -> watch(npc, encounter)
            Cerberus.PHASE_FIGHTING -> guard(npc, encounter)
            Cerberus.PHASE_RETURNING -> goBack(npc, spec)
        }
    }

    private fun watch(npc: Npc, encounter: BossEncounter) {
        npc.ignoreCombatInteractions = true
        val standsAt = npc.vars[POSTURE_AT]
        if (standsAt > 0) {
            if (deps.mapClock.cycle >= standsAt) stand(npc, encounter)
            return
        }
        npc.vars[LAIR_TICKS]++
        if (npc.vars[LAIR_TICKS] % WATCH_INTERVAL == 0 && isChamberOccupied(npc)) {
            npc.anim("seq.cerberus_idle_to_stand")
            npc.vars[POSTURE_AT] = deps.mapClock.cycle + STAND_TICKS
        }
    }

    private fun stand(npc: Npc, encounter: BossEncounter) {
        npc.vars[POSTURE_AT] = 0
        npc.vars[LAIR_TICKS] = 0
        npc.resetAnim()
        encounter.transitionTo(Cerberus.PHASE_FIGHTING, deps.mapClock.cycle)
        npc.ignoreCombatInteractions = false
        npc.defaultMode()
        val visitors = deps.playerList.filter { isInChamber(npc, it) && it.isValidTarget() }
        deps.random.pickOrNull(visitors)?.let { npc.apPlayer2(it, interactions) }
        encounter.nextAttackTick = deps.mapClock.cycle + FIRST_ATTACK_DELAY
        for (tile in CerberusRoom.flameTiles(npc.spawnCoords)) {
            deps.spawnOwnedLoc(npc, tile, FLAMES, FLAMES_ANGLE, blockPlayersOnly = false)
        }
    }

    /** Stops her fighting through the flames, and sends her back once nobody is left to guard against. */
    private fun guard(npc: Npc, encounter: BossEncounter) {
        val target = (npc.interaction as? InteractionPlayer)?.target
        if (target != null && isInChamber(npc, target)) {
            npc.vars[LAIR_TICKS] = 0
            return
        }
        if (target != null) npc.defaultMode()
        npc.setHunt(npc.type.huntRange)
        if (isChamberOccupied(npc)) {
            npc.vars[LAIR_TICKS] = 0
            return
        }
        npc.vars[LAIR_TICKS]++
        if (npc.vars[LAIR_TICKS] < ABANDON_TICKS) return
        npc.vars[LAIR_TICKS] = 0
        npc.ignoreCombatInteractions = true
        npc.defaultMode()
        encounter.interrupt(deps.mapClock.cycle)
        encounter.transitionTo(Cerberus.PHASE_RETURNING, deps.mapClock.cycle)
    }

    private fun goBack(npc: Npc, spec: BossSpec) {
        val sitsAt = npc.vars[POSTURE_AT]
        when {
            sitsAt > 0 -> if (deps.mapClock.cycle >= sitsAt) sit(npc, spec)
            npc.coords == npc.spawnCoords -> {
                npc.anim("seq.cerberus_stand_to_sit")
                npc.vars[POSTURE_AT] = deps.mapClock.cycle + SIT_TICKS
            }
            ++npc.vars[LAIR_TICKS] > RETURN_LIMIT -> npc.telejump(deps.collision, npc.spawnCoords)
            else -> npc.walk(npc.spawnCoords)
        }
    }

    @OptIn(InternalApi::class)
    private fun sit(npc: Npc, spec: BossSpec) {
        npc.setRespawnValues()
        deps.startEncounter(npc, spec)
    }

    private fun isInChamber(npc: Npc, player: Player): Boolean =
        CerberusRoom.inChamber(npc.spawnCoords, player.coords)

    private fun isChamberOccupied(npc: Npc): Boolean =
        deps.playerList.any { isInChamber(npc, it) && it.isValidTarget() }

    private suspend fun ProtectedAccess.crossFlames(flames: BoundLocInfo) {
        val step = if (player.coords.z < flames.coords.z) 1 else -1
        val beyond: CoordGrid = flames.coords.translate(0, step)
        arriveDelay()
        faceSquare(beyond)
        delay(1)
        teleport(beyond, TeleportType.Exempt)
        queueHit(1, HitType.Typeless, FLAMES_DAMAGE, modifier = NoopPlayerHitModifier)
    }

    private suspend fun ProtectedAccess.turnWinch(winch: BoundLocInfo) {
        arriveDelay()
        faceLoc(winch)
        delay(1)
        anim("seq.human_turn_iron_winch")
        soundSynth("synth.squeaky_valve", delay = 5)
        fadeOverlay(0, FADE_CLEAR, 0, FADE_BLACK, FADE_CLIENT_CYCLES)
        mesboxNp(ENTER_TEXT)
        delay(1)
        minimapHideMap()
        delay(1)
        with(transports) { travel(winch.id, op = 1) }
        delay(1)
        minimapReset()
        fadeOverlay(0, FADE_BLACK, 0, FADE_CLEAR, FADE_CLIENT_CYCLES)
        closeFadeOverlay()
        mesbox(ENTER_TEXT)
    }

    // UNVERIFIED: that the winch shows the report as Key Master dialogue.
    private suspend fun ProtectedAccess.peek() {
        startDialogue {
            chatNpcSpecific(KeyMaster.REPORT_TITLE, KeyMaster.KEY_MASTER, neutral, visitorReport())
        }
    }

    private companion object {
        private const val FLAMES = "loc.hellhound_firewall"
        private const val WINCH = "loc.hellhound_winch"
        private const val LAIR_TICKS = "varn.cerberus_lair_ticks"
        private const val POSTURE_AT = "varn.cerberus_posture_at"

        private const val WATCH_INTERVAL = 4
        private const val STAND_TICKS = 3
        private const val FIRST_ATTACK_DELAY = 2

        // UNVERIFIED: she is known to stay up for at least 25 ticks.
        private const val ABANDON_TICKS = 50
        private const val SIT_TICKS = 3
        private const val RETURN_LIMIT = 40

        private const val FLAMES_ANGLE = 3
        private const val FLAMES_DAMAGE = 5

        private const val ENTER_TEXT = "You enter the Firey Dungeon."
        private const val FADE_CLEAR = 255
        private const val FADE_BLACK = 0
        private const val FADE_CLIENT_CYCLES = 50
    }
}
