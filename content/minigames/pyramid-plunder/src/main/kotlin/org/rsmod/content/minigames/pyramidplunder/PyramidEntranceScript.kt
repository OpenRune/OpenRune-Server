package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.stats.levelmod.InvisibleLevels
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PyramidEntranceScript
@Inject
constructor(
    private val doors: PlunderDoors,
    private val random: GameRandom,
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
        arriveDelay()
        faceLoc(loc)
        val guarded = door == doors.pyramidDoor()
        if (guarded && statBase(THIEVING) < PlunderRooms.first.level) {
            // UNVERIFIED: the wiki gives the level but no message.
            mes("You need a Thieving level of ${PlunderRooms.first.level} to open this door.")
            return
        }
        spam("You use your thieving skills to search the stone panel.")
        repeat(SEARCH_TICKS) { tick ->
            anim("seq.human_pickuptable")
            if (tick % 2 == 0) soundSynth("synth.ntk_stone_door_locked")
            delay(1)
        }
        if (!guarded) {
            // UNVERIFIED: only the guardian's door is known to open like this.
            enter(door, emptyChamber(door))
            return
        }
        if (!statRandom(THIEVING, SUCCESS_LOW, SUCCESS_HIGH, invisibleLevels)) {
            punchedAway(door)
            return
        }
        statAdvance(THIEVING, ENTRANCE_XP)
        enter(door, GUARDIAN_CHAMBER)
    }

    private fun ProtectedAccess.enter(door: Int, chamber: CoordGrid) {
        spam("You find a door! You open it successfully.")
        player.setPyramidDoor(door, PYRAMID_DOOR_OPEN)
        telejump(chamber, TeleportType.Exempt)
    }

    // UNVERIFIED: the wiki covers the odds, damage and message, not the presentation and timing.
    private suspend fun ProtectedAccess.punchedAway(door: Int) {
        player.setPyramidDoor(door, PYRAMID_DOOR_PUNCHING)
        soundSynth("synth.ntk_door_with_mummy")
        CombatEffects.stun(player, STUN_TICKS)
        spotanim("spotanim.stunned_thieving", height = STUN_SPOTANIM_HEIGHT)
        mes(
            "A mysterious bandaged hand punches you away from the door.  Ouch!",
            ChatType.GameMessage,
        )
        queueHit(delay = 1, type = HitType.Typeless, damage = random.of(PUNCH_DAMAGE))
        delay(PUNCH_TICKS)
        player.setPyramidDoor(door, PYRAMID_DOOR_CLOSED)
    }

    private fun emptyChamber(index: Int): CoordGrid = EMPTY_CHAMBERS[index % EMPTY_CHAMBERS.size]

    private companion object {
        const val SEARCH_TICKS = 3
        const val SUCCESS_LOW = 160
        const val SUCCESS_HIGH = 250
        const val ENTRANCE_XP = 20.0
        const val STUN_TICKS = 8
        const val STUN_SPOTANIM_HEIGHT = 124
        const val PUNCH_TICKS = 3
        val PUNCH_DAMAGE = 1..4

        val DOORS =
            listOf(
                "loc.ntk_pyramid_door_north_multi",
                "loc.ntk_pyramid_door_east_multi",
                "loc.ntk_pyramid_door_south_multi",
                "loc.ntk_pyramid_door_west_multi",
            )

        val GUARDIAN_CHAMBER = CoordGrid(1934, 4420, 3)
        val EMPTY_CHAMBERS =
            listOf(CoordGrid(1934, 4450, 2), CoordGrid(1968, 4420, 2), CoordGrid(1968, 4450, 3))
    }
}
