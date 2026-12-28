package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerCoordsChanged
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.table.PyramidPlunderRoomRow
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SpeartrapScript
@Inject
constructor(private val random: GameRandom, private val invisibleLevels: InvisibleLevels) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.ntk_speartrap_inmotion") { pass(it.loc) }
        onPlayerCoordsChanged { springTrap(player, lastKnownCoords) }
    }

    private suspend fun ProtectedAccess.pass(trap: BoundLocInfo) {
        val room = player.plunderRoom ?: return
        arriveDelay()
        if (player.speartrapArmed) {
            faceLoc(trap)
            spam("You carefully try to temporarily deactivate the trap mechanism.")
            soundSynth("synth.ntk_stone_door_locked")
            anim(DISARM_ANIM)
            delay(DISARM_TICKS)
            anim(DISARM_ANIM)
            delay(DISARM_TICKS)
            if (!statRandom(THIEVING, SUCCESS_LOW, SUCCESS_HIGH, invisibleLevels)) {
                // UNVERIFIED: the wiki covers the odds and damage, not when a failure strikes.
                soundSynth(TRAP_SYNTH)
                queueHit(delay = 1, type = HitType.Typeless, damage = random.of(FAIL_DAMAGE))
                return
            }
            spam("You deactivate the trap!")
            soundSynth("synth.disarm_trap")
            cross(room.speartrap())
            player.speartrapArmed = false
            statAdvance(THIEVING, TRAP_XP)
            return
        }
        cross(room.speartrap())
    }

    /** Steps over the invisible wall first, then off the trap. */
    private suspend fun ProtectedAccess.cross(trap: SpeartrapCrossing) {
        val across = trap.across(coords)
        teleport(trap.lastLane(across), TeleportType.Exempt)
        delay(1)
        teleport(across, TeleportType.Exempt)
        delay(1)
    }

    /** Walking onto an armed trap hurts more the deeper the room. */
    private fun springTrap(player: Player, from: CoordGrid) {
        val room = player.plunderRoom ?: return
        if (!player.speartrapArmed || player.pendingTeleport) return
        val trap = room.speartrap()
        if (player.coords !in trap || from in trap) return
        player.soundSynth(TRAP_SYNTH)
        // UNVERIFIED: the wiki only says that this damage grows with each room.
        val damage = random.of(FAIL_DAMAGE) + room.number - 1
        player.queueHit(
            delay = 1,
            type = HitType.Typeless,
            damage = damage,
            modifier = NoopPlayerHitModifier,
        )
    }

    private fun PyramidPlunderRoomRow.speartrap() =
        SpeartrapCrossing(trapSouthWest, trapNorthEast, entry)

    private companion object {
        const val DISARM_ANIM = "seq.human_pickuptable"
        const val DISARM_TICKS = 2
        const val TRAP_SYNTH = "synth.speartrap"
        const val TRAP_XP = 10.0
        const val SUCCESS_LOW = 160
        const val SUCCESS_HIGH = 250
        val FAIL_DAMAGE = 1..4
    }
}
