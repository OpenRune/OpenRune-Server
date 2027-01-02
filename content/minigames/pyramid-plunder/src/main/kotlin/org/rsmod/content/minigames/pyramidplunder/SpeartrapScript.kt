package org.rsmod.content.minigames.pyramidplunder

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerCoordsChanged
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.api.table.PyramidPlunderRoomRow
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SpeartrapScript
@Inject
constructor(
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val invisibleLevels: InvisibleLevels,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(SPEARTRAP) { pass(it.loc) }
        onPlayerCoordsChanged { stepOnto(player, lastKnownCoords) }
        onPlayerQueue(SPRUNG_QUEUE) { springTrap() }
    }

    private suspend fun ProtectedAccess.pass(loc: BoundLocInfo) {
        val room = player.plunderRoom ?: return
        val trap = room.speartrap()
        if (!player.speartrapArmed) {
            arriveDelay()
            cross(trap)
            return
        }
        faceLoc(loc)
        spam("You carefully try to temporarily deactivate the trap mechanism.")
        arriveDelay()
        soundSynth("synth.ntk_stone_door_locked")
        anim(DISARM_ANIM)
        delay(DISARM_TICKS)
        anim(DISARM_ANIM)
        delay(DISARM_TICKS)
        if (!statRandom(THIEVING, SUCCESS_LOW, SUCCESS_HIGH, invisibleLevels)) {
            spam("You fail to deactivate the trap.")
            locAnim(worldRepo, loc, RELEASE_ANIM)
            soundSynth(TRAP_SYNTH)
            strike(room)
            return
        }
        spam("You deactivate the trap!")
        soundSynth("synth.disarm_trap")
        cross(trap)
        player.speartrapArmed = false
        TrainingXpSource.note(player, "thieving:pyramid_speartrap")
        statAdvance(THIEVING, TRAP_XP)
    }

    /** Steps over the invisible wall first, then off the trap. */
    private suspend fun ProtectedAccess.cross(trap: SpeartrapCrossing) {
        val across = trap.across(coords)
        teleport(trap.lastLane(across), TeleportType.Exempt)
        delay(1)
        teleport(across, TeleportType.Exempt)
        delay(1)
    }

    private fun stepOnto(player: Player, from: CoordGrid) {
        val trap = player.plunderRoom?.speartrap() ?: return
        if (!player.speartrapArmed || player.pendingTeleport) return
        if (player.coords in trap && from !in trap) player.strongQueue(SPRUNG_QUEUE, 1)
    }

    /** The spears hit two ticks after the step onto the trap, which holds the player until then. */
    private suspend fun ProtectedAccess.springTrap() {
        val room = player.plunderRoom ?: return
        player.abortRoute()
        delay(1)
        val spears = room.speartrap().spears(coords)
        soundArea(worldRepo, spears, TRAP_SYNTH)
        locRepo.findExact(spears, ServerCacheManager.getObject(SPEARTRAP)!!)?.let {
            locAnim(worldRepo, it, RELEASE_ANIM)
        }
        strike(room)
    }

    private fun ProtectedAccess.strike(room: PyramidPlunderRoomRow) {
        hurt(room.hazardDamage)
        say("Ouch!")
        soundSynth("synth.fall_land", delay = FALL_SOUND_DELAY)
        stumbleBack(room.speartrap().pushedBack(coords))
    }

    private fun PyramidPlunderRoomRow.speartrap() =
        SpeartrapCrossing(trapSouthWest, trapNorthEast, entry)

    private companion object {
        const val SPEARTRAP = "loc.ntk_speartrap_inmotion"
        const val SPRUNG_QUEUE = "queue.pyramid_plunder_speartrap"
        const val DISARM_ANIM = "seq.human_pickuptable"
        const val RELEASE_ANIM = "seq.speartrap_release"
        const val TRAP_SYNTH = "synth.speartrap"
        const val DISARM_TICKS = 2
        const val FALL_SOUND_DELAY = 10
        const val TRAP_XP = 10.0
        const val SUCCESS_LOW = 160
        const val SUCCESS_HIGH = 250
    }
}
