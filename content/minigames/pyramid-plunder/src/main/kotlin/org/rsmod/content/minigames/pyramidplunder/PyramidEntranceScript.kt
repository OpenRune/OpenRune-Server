package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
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
        for ((index, door) in ENTRANCES.withIndex()) {
            onOpLoc1(door.loc) { search(index, door, it.loc) }
        }
        onOpLoc1("loc.ntk_antechamber_exit") {
            arriveDelay()
            telejump(PlunderRooms.OUTSIDE, TeleportType.Exempt)
        }
    }

    private suspend fun ProtectedAccess.search(index: Int, door: Entrance, loc: BoundLocInfo) {
        arriveDelay()
        faceLoc(loc)
        val guarded = index == doors.pyramidDoor()
        if (guarded && statBase(THIEVING) < PlunderRooms.first.level) {
            mes("You need a Thieving level of ${PlunderRooms.first.level} to open this door.")
            return
        }
        // UNVERIFIED: the wiki covers the odds, damage and message, not the animations and timing.
        anim(SEARCH_ANIM)
        delay(SEARCH_TICKS)
        if (!guarded) {
            enter(door, emptyChamber(index))
            return
        }
        if (!statRandom(THIEVING, SUCCESS_LOW, SUCCESS_HIGH, invisibleLevels)) {
            punchedAway(door)
            return
        }
        statAdvance(THIEVING, ENTRANCE_XP)
        enter(door, GUARDIAN_CHAMBER)
    }

    private suspend fun ProtectedAccess.enter(door: Entrance, chamber: CoordGrid) {
        showDoor(door, DOOR_OPEN)
        delay(1)
        showDoor(door, DOOR_CLOSED)
        telejump(chamber, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.punchedAway(door: Entrance) {
        showDoor(door, DOOR_PUNCHING)
        soundSynth("synth.ntk_door_with_mummy")
        CombatEffects.stun(player, STUN_TICKS)
        spotanim("spotanim.stunned_thieving", height = STUN_SPOTANIM_HEIGHT)
        mes(
            "A mysterious bandaged hand punches you away from the door.  Ouch!",
            ChatType.GameMessage,
        )
        queueHit(delay = 1, type = HitType.Typeless, damage = random.of(PUNCH_DAMAGE))
        delay(PUNCH_TICKS)
        showDoor(door, DOOR_CLOSED)
    }

    private fun ProtectedAccess.showDoor(door: Entrance, state: Int) {
        VarPlayerIntMapSetter.set(player, door.stateVarbit, state)
    }

    private fun emptyChamber(index: Int): CoordGrid = EMPTY_CHAMBERS[index % EMPTY_CHAMBERS.size]

    private class Entrance(val loc: String, val stateVarbit: String)

    private companion object {
        const val SEARCH_ANIM = "seq.human_openchest"
        const val SEARCH_TICKS = 2
        const val SUCCESS_LOW = 160
        const val SUCCESS_HIGH = 250
        const val ENTRANCE_XP = 20.0
        const val STUN_TICKS = 8
        const val STUN_SPOTANIM_HEIGHT = 124
        const val PUNCH_TICKS = 3
        val PUNCH_DAMAGE = 1..4

        const val DOOR_CLOSED = 0
        const val DOOR_PUNCHING = 1
        const val DOOR_OPEN = 2

        val ENTRANCES =
            listOf(
                Entrance("loc.ntk_pyramid_door_north_multi", "varbit.ntk_outside_door1_state"),
                Entrance("loc.ntk_pyramid_door_east_multi", "varbit.ntk_outside_door2_state"),
                Entrance("loc.ntk_pyramid_door_south_multi", "varbit.ntk_outside_door3_state"),
                Entrance("loc.ntk_pyramid_door_west_multi", "varbit.ntk_outside_door4_state"),
            )

        val GUARDIAN_CHAMBER = CoordGrid(1934, 4420, 3)
        val EMPTY_CHAMBERS =
            listOf(CoordGrid(1934, 4450, 2), CoordGrid(1968, 4420, 2), CoordGrid(1968, 4450, 3))
    }
}
