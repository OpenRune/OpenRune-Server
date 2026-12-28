package org.rsmod.content.travel.waterbirth

import dev.openrune.rscm.RSCM.asRSCM
import jakarta.inject.Inject
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The ways in and out of the Waterbirth Island Dungeon that the transport tables miss: the two
 * island entrances, the iron ladder down to the first sublevel, the pressure-pad doors, the
 * crevice shortcut, the Kings' ladder and the fifth sublevel's ladder up into the Lighthouse.
 */
class WaterbirthDungeonScript
@Inject
constructor(private val playerList: PlayerList, private val objRepo: ObjRepository) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.dagannoth_caveentrance_rock") { climb(ROCK_CAVE, anim = false) }
        onOpLoc1("loc.dagannoth_rocky_steps") { climb(ROCK_CAVE_OUTSIDE, anim = false) }
        onOpLoc1("loc.dagannoth_caveentrance_ice") { enterIceCave(it.loc) }
        for (ladder in LADDER_ROOM_LADDERS) {
            onOpLoc1(ladder) { chooseLadder() }
            onOpLoc2(ladder) { climb(ICE_CAVE_OUTSIDE) }
            onOpLoc3(ladder) { climb(FIRST_SUBLEVEL) }
        }
        onOpLoc1("loc.dagexp_entrance_ladder") { climb(LADDER_ROOM) }
        onOpLoc1("loc.dagannoth_crevice") { squeezeThroughCrevice() }
        onOpLoc1("loc.dagexp_bossroomladder_down_normal") { climb(KINGS_LAIR) }
        onOpLoc1("loc.dagexp_bossroomladder_up") { climb(KINGS_LADDER_TOP) }
        onOpLoc1("loc.dagexp_exit_ladder") { climbToLighthouse() }
        for (door in PRESSURE_DOORS) {
            onOpLoc1(door) { openPressureDoor(it.loc) }
        }
    }

    private suspend fun ProtectedAccess.climb(dest: CoordGrid, anim: Boolean = true) {
        arriveDelay()
        if (anim) {
            anim("seq.human_reachforladdertop")
        }
        delay(1)
        telejump(dest)
    }

    private suspend fun ProtectedAccess.enterIceCave(cave: BoundLocInfo) {
        if (cave.coords.chebyshevDistance(ICE_CAVE_OUTSIDE) > NEARBY) {
            mes("Nothing interesting happens.")
            return
        }
        climb(LADDER_ROOM, anim = false)
    }

    private suspend fun ProtectedAccess.chooseLadder() {
        val up = choice2("Climb up.", true, "Climb down.", false, title = "Climb up or down?")
        climb(if (up) ICE_CAVE_OUTSIDE else FIRST_SUBLEVEL)
    }

    private suspend fun ProtectedAccess.squeezeThroughCrevice() {
        if (stat("stat.agility") < CREVICE_AGILITY) {
            mes("You need an Agility level of $CREVICE_AGILITY to squeeze through the crevice.")
            return
        }
        if (coords.level != CREVICE_ENTRY_LEVEL) {
            mes(
                "You try to go up the crevice, but it's slippery and you slide back down. " +
                    "Looks like this is one way only."
            )
            return
        }
        arriveDelay()
        anim("seq.human_pipesqueeze")
        delay(2)
        telejump(CREVICE_EXIT)
        statAdvance("stat.agility", CREVICE_XP)
    }

    private suspend fun ProtectedAccess.climbToLighthouse() {
        climb(LIGHTHOUSE_BASEMENT)
        if (coords == LIGHTHOUSE_BASEMENT) {
            publish(PlayerActivityEvent(player, "lighthouse:Waterbirth"))
        }
    }

    /**
     * From the west a door only opens while both of its pressure pads are held down, by the
     * player on one and another player, a pet rock or Scrambled!'s egg on the other. From the
     * east it just opens.
     */
    private suspend fun ProtectedAccess.openPressureDoor(door: BoundLocInfo) {
        arriveDelay()
        val south = CoordGrid(door.coords.x - 1, door.coords.z, door.coords.level)
        val north = south.translateZ(2)
        val middle = south.translateZ(1)
        if (coords.x > door.coords.x) {
            teleport(middle)
            return
        }
        val otherPad =
            when (coords) {
                south -> north
                north -> south
                else -> {
                    mes("The door won't open while the pressure pads are empty.")
                    return
                }
            }
        if (!isHeldDown(otherPad)) {
            mes("The door won't open while one of the pressure pads is empty.")
            return
        }
        teleport(middle.translateX(2))
    }

    private fun isHeldDown(pad: CoordGrid): Boolean =
        playerList.any { it.coords == pad } ||
            objRepo.findAll(pad).any { it.type in PAD_WEIGHT_IDS }

    private companion object {
        private val ROCK_CAVE = CoordGrid(2442, 10146, 0)
        private val ROCK_CAVE_OUTSIDE = CoordGrid(2523, 3740, 0)
        private val ICE_CAVE_OUTSIDE = CoordGrid(2544, 3741, 0)
        private val LADDER_ROOM = CoordGrid(2545, 10143, 0)
        private val FIRST_SUBLEVEL = CoordGrid(1799, 4406, 3)
        private val CREVICE_EXIT = CoordGrid(1862, 4406, 1)
        private const val CREVICE_ENTRY_LEVEL = 3
        private val KINGS_LAIR = CoordGrid(2899, 4450, 0)
        private val KINGS_LADDER_TOP = CoordGrid(1912, 4367, 0)
        private val LIGHTHOUSE_BASEMENT = CoordGrid(2510, 10019, 0)
        private const val NEARBY = 8
        private const val CREVICE_AGILITY = 81
        private const val CREVICE_XP = 10.0
        private val PAD_WEIGHT_IDS: Set<Int> by lazy {
            setOf("obj.vt_useless_rock".asRSCM(), "obj.scrambled_egg".asRSCM())
        }
        private val LADDER_ROOM_LADDERS =
            listOf("loc.dagannoth_ladder_base_ext2", "loc.dagannoth_ladder_base")
        private val PRESSURE_DOORS =
            listOf(
                "loc.dagannoth_pressure_door",
                "loc.dagannoth_pressure_door2",
                "loc.dagannoth_pressure_door3",
            )
    }
}
