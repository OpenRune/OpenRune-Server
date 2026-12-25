package org.rsmod.content.travel.eagles

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onGameStartup
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.loc.LocLayerConstants

/** The ways on foot into and out of the eyries, apart from the Feldip Hills vine. */
class EyrieEntranceScript @Inject constructor(private val locRepo: LocRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onGameStartup { moveGuardWall() }
        onOpLoc1("loc.eaglepeak_new_cave_entrance_open") { walkInto(PEAK_INSIDE) }
        onOpLoc1("loc.eaglepeak_human_exitmid") { walkInto(PEAK_OUTSIDE) }
        onOpLoc1("loc.eaglepeak_gate") { passStoneDoor(it.loc) }
        onOpLoc1("loc.eaglepeak_gate_mirror") { passStoneDoor(it.loc) }
        onOpLoc1("loc.eaglepeak_cavein_desert") { walkInto(DESERT_INSIDE) }
        onOpLoc1("loc.eaglepeak_desert_cave_exit") { walkInto(DESERT_OUTSIDE) }
        onOpLoc1("loc.eaglepeak_desert_cave_exit_big") { walkInto(DESERT_OUTSIDE) }
        onOpLoc1("loc.eaglepeak_ice_cave_entrance_big") { walkInto(HANDHOLDS_TOP) }
        onOpNpc1("npc.eaglepeak_desert_boulder") { pushBoulder(it.npc) }
        onApNpc1("npc.eaglepeak_eagle_guard") { approachEagle(it.npc) }
        onOpNpc1("npc.eaglepeak_eagle_guard") { walkPastEagle(it.npc) }
        onOpLoc1("loc.hunting_polar_climbing_rocks") { climbHandholds() }
        onOpLoc1("loc.hunting_polar_climbing_rocks_inactive") { climbHandholds() }
    }

    private suspend fun ProtectedAccess.walkInto(dest: CoordGrid) {
        arriveDelay()
        delay(1)
        telejump(dest)
    }

    private suspend fun ProtectedAccess.passStoneDoor(door: BoundLocInfo) {
        arriveDelay()
        soundSynth("synth.peak_eagle_door")
        val far = if (coords.x < door.coords.x) door.coords else door.coords.translateX(-1)
        teleport(far)
    }

    /** The boulder only gives way from the desert side until it has been pushed once. */
    private suspend fun ProtectedAccess.pushBoulder(boulder: Npc) {
        arriveDelay()
        val fromDesert = coords.z < boulder.coords.z
        if (vars[BOULDER_VARBIT] == 0) {
            if (!fromDesert) {
                mes("The boulder won't move from this side. You'll have to push it from outside.")
                return
            }
            if (stat("stat.strength") < BOULDER_STRENGTH) {
                mes("You need a Strength level of $BOULDER_STRENGTH to push the boulder.")
                return
            }
        }
        faceEntitySquare(boulder)
        anim("seq.eaglepeak_desert_boulder_push")
        delay(PUSH_TICKS)
        vars[BOULDER_VARBIT] = 1
        val z = if (fromDesert) boulder.coords.z + boulder.size else boulder.coords.z - 1
        teleport(CoordGrid(boulder.coords.x, z, boulder.coords.level))
        resetAnim()
    }

    /**
     * The map's unseen wall runs along the eagle's front edge, where it hides the eagle from players
     * on the south side. One row further back it still stops them walking through.
     */
    private fun moveGuardWall() {
        for (tile in GUARD_WALL) {
            val wall = locRepo.findAll(tile).single { it.layer == LocLayerConstants.WALL }
            locRepo.del(wall, Int.MAX_VALUE)
            locRepo.add(wall.copy(coords = tile.translateZ(1)), Int.MAX_VALUE)
        }
    }

    /** The ground south of the eagle can't be stood on, so the player stops two tiles short. */
    private suspend fun ProtectedAccess.approachEagle(eagle: Npc) {
        if (!isWithinDistance(eagle, GUARD_REACH)) {
            apRange(GUARD_REACH)
            return
        }
        walkPastEagle(eagle)
    }

    private suspend fun ProtectedAccess.walkPastEagle(eagle: Npc) {
        arriveDelay()
        faceEntitySquare(eagle)
        if (EAGLE_BEAK !in player.worn || EAGLE_CAPE !in player.worn) {
            mes("The eagle pecks at you and won't let you past.")
            queueHit(delay = 1, type = HitType.Typeless, damage = random.of(1, PECK_MAX))
            return
        }
        val fromSouth = coords.z <= GUARD_SOUTH_Z
        val x = coords.x.coerceIn(eagle.coords.x, eagle.coords.x + eagle.size - 1)
        val z = if (fromSouth) GUARD_NORTH_Z else GUARD_SOUTH_Z
        mes("You edge cautiously past the eagle; it doesn't seem to object.")
        teleport(CoordGrid(x, z, eagle.coords.level))
    }

    private suspend fun ProtectedAccess.climbHandholds() {
        arriveDelay()
        val climbingUp = coords.x < HANDHOLDS_TOP.x
        if (climbingUp && stat("stat.agility") < HANDHOLDS_AGILITY) {
            mes("You need an Agility level of $HANDHOLDS_AGILITY to climb these rocks.")
            return
        }
        anim("seq.human_climbing")
        delay(2)
        teleport(if (climbingUp) HANDHOLDS_TOP else HANDHOLDS_BOTTOM)
        resetAnim()
    }

    private companion object {
        private val PEAK_OUTSIDE = CoordGrid(2328, 3496, 0)
        private val PEAK_INSIDE = CoordGrid(1994, 4983, 3)
        private val DESERT_OUTSIDE = CoordGrid(3405, 3159, 0)
        private val DESERT_INSIDE = CoordGrid(3420, 9562, 0)
        private val HANDHOLDS_BOTTOM = CoordGrid(2740, 3830, 1)
        private val HANDHOLDS_TOP = CoordGrid(2744, 3830, 1)
        private const val BOULDER_VARBIT = "varbit.eaglepeak_unblocked_desert"
        private const val BOULDER_STRENGTH = 45
        private const val PUSH_TICKS = 7
        private const val HANDHOLDS_AGILITY = 35
        private const val EAGLE_BEAK = "obj.hunting_fake_beak"
        private const val EAGLE_CAPE = "obj.hunting_eagle_cape"
        private const val PECK_MAX = 3
        private const val GUARD_REACH = 2
        private const val GUARD_SOUTH_Z = 4953
        private const val GUARD_NORTH_Z = 4958
        private val GUARD_WALL =
            listOf(CoordGrid(2007, 4955, 3), CoordGrid(2008, 4955, 3), CoordGrid(2009, 4955, 3))
    }
}
