package org.rsmod.content.areas.misc.fossilisland

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.BasType
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Agility shortcuts and cave mouths of Fossil Island. */
class FossilIslandPaths : PluginScript() {
    private val ropeClimb: BasType by lazy {
        val climbing = "seq.human_climbing".asRSCM(RSCMType.SEQ)
        BasType(
            readyAnim = "seq.human_climbing_ready".asRSCM(RSCMType.SEQ),
            turnOnSpot = climbing,
            walkForward = climbing,
            walkBack = climbing,
            walkLeft = climbing,
            walkRight = climbing,
            running = climbing,
        )
    }

    override fun ScriptContext.startup() {
        onOpLoc1("loc.fossil_shortcut_basecamp_a") { crawl(NORTH_OF_HOLE) }
        onOpLoc1("loc.fossil_shortcut_basecamp_b") { crawl(SOUTH_OF_HOLE) }
        onOpLoc1("loc.fossil_volcano_agility_rope_top") { climbDown() }
        onOpLoc1("loc.fossil_volcano_agility_rope_bottom") { climbUp() }
        onOpLoc1("loc.fossil_zipwire_start") { ride() }

        onOpLoc1("loc.fossil_wyvern_cave_entrance") { walkThrough(WYVERN_CAVE) }
        onOpLoc1("loc.fossil_wyvern_cave_exit") { walkThrough(WYVERN_CAVE_MOUTH) }
        onOpLoc1("loc.fossil_cave_stairs_2_lower") { walkThrough(CAVE_STAIRS_TOP) }
        onOpLoc1("loc.fossil_cave_stairs_2_top_dummy") { walkThrough(CAVE_STAIRS_BOTTOM) }

        onOpNpc1("npc.fossil_dog_tray") { petDog() }
    }

    private suspend fun ProtectedAccess.walkThrough(target: CoordGrid) {
        arriveDelay()
        telejump(target, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.crawl(target: CoordGrid) {
        if (!hasAgility(HOLE_AGILITY)) {
            return
        }
        arriveDelay()
        anim("seq.human_pickupfloor")
        delay(1)
        spam("You climb through the tunnel.")
        telejump(target, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.climbDown() {
        if (!hasAgility(ROPE_AGILITY)) {
            return
        }
        delay(1)
        faceDirection(Direction.East)
        delay(1)
        anim("seq.death_human_climbing_down", delay = 10)
        soundSynth("synth.climbing_loop", loops = 6, delay = 13)
        exactMove(ROPE_TOP, ROPE_BOTTOM, 10, 120, FACE_EAST, TeleportType.Exempt)
        vars["varbit.fossil_task_rope_shortcut"] = 1
        delay(4)
        resetAnim()
    }

    private suspend fun ProtectedAccess.climbUp() {
        if (!hasAgility(ROPE_AGILITY)) {
            return
        }
        delay(1)
        faceDirection(Direction.East)
        delay(1)
        soundSynth("synth.climbing_loop", loops = 6, delay = 10)
        try {
            player.bas = ropeClimb
            rebuildAppearance()
            forcedWalk(ROPE_TOP, crossTiles = ROPE_TOP.x - ROPE_BOTTOM.x)
            vars["varbit.fossil_task_rope_shortcut"] = 1
        } finally {
            player.bas = null
            rebuildAppearance()
        }
    }

    private suspend fun ProtectedAccess.ride() {
        if (!hasAgility(ZIP_LINE_AGILITY)) {
            return
        }
        anim("seq.agility_shortcut_wall_jumpdown", delay = 10)
        delay(1)
        anim("seq.zipline_slide")
        soundSynth("synth.bite")
        soundSynth("synth.deathslide_first", delay = 15)
        for ((from, to) in ZIP_LINE.zipWithNext()) {
            val last = to == ZIP_LINE.last()
            if (last) {
                soundSynth("synth.jump2")
            }
            exactMove(from, to, 0, if (last) 15 else 30, FACE_NORTH, TeleportType.Exempt)
            delay(1)
        }
        telejump(ZIP_LINE_END, TeleportType.Exempt)
        anim("seq.agility_shortcut_wall_jumpdown2")
    }

    private suspend fun ProtectedAccess.petDog() {
        mes("You pet the dog...")
        anim("seq.human_pickupfloor")
        delay(2)
        mes("He stretches out even further on the warm ground.")
    }

    /** UNVERIFIED: the refusal, which no recording shows; the levels are the wiki's. */
    private fun ProtectedAccess.hasAgility(level: Int): Boolean {
        if (stat("stat.agility") >= level) {
            return true
        }
        mes("You need an Agility level of $level to do that.")
        return false
    }

    private companion object {
        const val HOLE_AGILITY = 70
        const val ROPE_AGILITY = 64
        const val ZIP_LINE_AGILITY = 74

        const val FACE_NORTH = 1024
        const val FACE_EAST = 1536

        val NORTH_OF_HOLE = CoordGrid(3713, 3830, 0)
        val SOUTH_OF_HOLE = CoordGrid(3715, 3815, 0)
        val ROPE_TOP = CoordGrid(3784, 3821, 0)
        val ROPE_BOTTOM = CoordGrid(3778, 3821, 0)
        val WYVERN_CAVE = CoordGrid(3604, 10231, 0)
        val WYVERN_CAVE_MOUTH = CoordGrid(3746, 3779, 0)
        val CAVE_STAIRS_TOP = CoordGrid(3633, 10261, 0)
        val CAVE_STAIRS_BOTTOM = CoordGrid(3633, 10264, 0)

        val ZIP_LINE = listOf(3884, 3885, 3887, 3890, 3893, 3895, 3897).map { CoordGrid(3765, it, 1) }
        val ZIP_LINE_END = CoordGrid(3765, 3898, 0)
    }
}
