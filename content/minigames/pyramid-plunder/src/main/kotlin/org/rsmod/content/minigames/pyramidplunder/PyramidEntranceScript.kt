package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PyramidEntranceScript
@Inject
constructor(
    private val doors: PlunderDoors,
    private val random: GameRandom,
    private val worldRepo: WorldRepository,
    private val invisibleLevels: InvisibleLevels,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for ((index, door) in DOORS.withIndex()) {
            onOpLoc1(door) { search(index, it.loc) }
        }
        onOpLoc1("loc.ntk_antechamber_exit") {
            arriveDelay()
            player.closePyramidDoors()
            telejump(PlunderRooms.OUTSIDE, TeleportType.Exempt)
        }
    }

    private suspend fun ProtectedAccess.search(door: Int, loc: BoundLocInfo) {
        faceLoc(loc)
        arriveDelay()
        val guarded = door == doors.pyramidDoor()
        if (guarded && statBase(THIEVING) < PlunderRooms.first.level) {
            // UNVERIFIED: only the tomb doors are known to say this.
            mesbox("You require a Thieving skill of ${PlunderRooms.first.level} to open this door.")
            return
        }
        spam("You use your thieving skills to search the stone panel.")
        repeat(SEARCH_TICKS) { tick ->
            anim("seq.human_pickuptable")
            if (tick % 2 == 0) soundSynth("synth.ntk_stone_door_locked")
            delay(1)
        }
        if (!guarded) {
            spam("You find a door! You open it.")
            telejump(emptyChamber(door), TeleportType.Exempt)
            return
        }
        if (!statRandom(THIEVING, SUCCESS_LOW, SUCCESS_HIGH, invisibleLevels)) {
            punchedAway(door, loc)
            return
        }
        spam("You find a door! You open it successfully.")
        TrainingXpSource.note(player, "thieving:pyramid_entrance")
        statAdvance(THIEVING, ENTRANCE_XP)
        player.setPyramidDoor(door, PYRAMID_DOOR_OPEN)
        telejump(GUARDIAN_CHAMBER, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.punchedAway(door: Int, loc: BoundLocInfo) {
        player.setPyramidDoor(door, PYRAMID_DOOR_PUNCHING)
        locAnim(worldRepo, loc, "seq.ntk_pyramid_door")
        soundArea(worldRepo, loc.coords, "synth.ntk_door_with_mummy")
        delay(PUNCH_TICKS)
        mes(
            "A mysterious bandaged hand punches you away from the door.  Ouch!",
            ChatType.GameMessage,
        )
        soundSynth("synth.wall_crushed")
        val (awayX, awayZ) = AWAY_FROM_DOOR[door]
        stumbleBack(coords.translate(awayX, awayZ))
        delay(1)
        spotanim("spotanim.stunned_thieving", height = STUN_SPOTANIM_HEIGHT)
        delay(STUN_TICKS)
        player.setPyramidDoor(door, PYRAMID_DOOR_CLOSED)
        hurt(random.of(PUNCH_DAMAGE))
    }

    private fun emptyChamber(index: Int): CoordGrid = EMPTY_CHAMBERS[index % EMPTY_CHAMBERS.size]

    private companion object {
        const val SEARCH_TICKS = 3
        const val SUCCESS_LOW = 160
        const val SUCCESS_HIGH = 250
        const val ENTRANCE_XP = 20.0
        const val PUNCH_TICKS = 2
        const val STUN_TICKS = 4
        const val STUN_SPOTANIM_HEIGHT = 124
        val PUNCH_DAMAGE = 1..4

        val DOORS =
            listOf(
                "loc.ntk_pyramid_door_north_multi",
                "loc.ntk_pyramid_door_east_multi",
                "loc.ntk_pyramid_door_south_multi",
                "loc.ntk_pyramid_door_west_multi",
            )

        val AWAY_FROM_DOOR = listOf(0 to 2, 2 to 0, 0 to -2, -2 to 0)

        val GUARDIAN_CHAMBER = CoordGrid(1934, 4420, 3)
        val EMPTY_CHAMBERS =
            listOf(CoordGrid(1934, 4450, 2), CoordGrid(1968, 4420, 2), CoordGrid(1968, 4450, 3))
    }
}
