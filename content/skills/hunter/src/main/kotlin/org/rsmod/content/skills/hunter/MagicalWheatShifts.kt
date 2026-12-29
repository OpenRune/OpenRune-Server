package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.table.hunter.HunterWheatShiftsRow
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MagicalWheatShifts
@Inject
constructor(
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val random: GameRandom,
) : PluginScript() {
    private var tick = 0
    private var groups = emptyList<List<Pair>>()

    override fun ScriptContext.startup() {
        onEvent<GameLifecycle.LateCycle> { tick() }
    }

    private fun tick() {
        if (tick == 0) {
            groups = HunterWheatShiftsRow.all().map(::pairs)
            for (pair in groups.flatten()) pair.grown.block()
        }
        for (pairs in groups) {
            val phase = tick % (pairs.size * SHIFT_TICKS + PAUSE_TICKS)
            if (phase % SHIFT_TICKS == 0) pairs.getOrNull(phase / SHIFT_TICKS)?.shift()
        }
        tick++
    }

    private fun pairs(row: HunterWheatShiftsRow): List<Pair> {
        val surround = row.surround.id
        return row.grown.chunked(2).zip(row.wilted.chunked(2)) { grown, wilted ->
            Pair(stretch(grown, surround), stretch(wilted, surround))
        }
    }

    private fun stretch(tiles: List<CoordGrid>, surround: Int): Stretch {
        val (from, to) = tiles
        val dx = to.x - from.x
        val dz = to.z - from.z
        val ends =
            listOf(from.translate(-dx, -dz), to.translate(dx, dz)).map {
                checkNotNull(locRepo.findExact(it, LocShape.GroundDecor)) { "No wheat at $it" }
            }
        return Stretch(tiles, if (dx == 0) LocAngle.East else LocAngle.North, ends, surround)
    }

    private fun Pair.shift() {
        val wilting = grown
        // UNVERIFIED: that either of the two grows as often (20 of 34 shifts recorded grew the other one)
        val growing = if (random.randomBoolean()) wilted else grown
        wilting.ends.forEach(::place)
        wilting.fill(WILTING)
        worldQueues.add(ANIM_TICKS) { wilting.animate(WILTING, WILT_SEQ, WILT_SYNTH) }
        worldQueues.add(WILT_TICKS) {
            wilting.fill(GROUND)
            growing.fill(GROWING)
        }
        worldQueues.add(WILT_TICKS + ANIM_TICKS) { growing.animate(GROWING, GROW_SEQ, GROW_SYNTH) }
        worldQueues.add(WILT_TICKS + GROW_TICKS) {
            growing.block()
            if (growing === wilted) {
                wilted = grown
                grown = growing
            }
        }
    }

    private fun Stretch.block() {
        fill(WALL)
        for (end in ends) place(end.copy(entity = LocEntity(surround, end.shapeId, end.angleId)))
    }

    private fun Stretch.fill(loc: String) = locs(loc).forEach(::place)

    private fun Stretch.animate(loc: String, seq: String, synth: String) {
        for (info in locs(loc)) worldRepo.locAnim(info, seq)
        worldRepo.soundArea(tiles.first(), synth, radius = SOUND_RADIUS)
    }

    private fun Stretch.locs(loc: String): List<LocInfo> {
        val entity = LocEntity(loc.asRSCM(RSCMType.LOC), LocShape.GroundDecor.id, angle.id)
        return tiles.map { LocInfo(ends.first().layer, it, entity) }
    }

    private fun place(loc: LocInfo) {
        locRepo.add(loc, Int.MAX_VALUE)
    }

    private class Pair(var grown: Stretch, var wilted: Stretch)

    private class Stretch(
        val tiles: List<CoordGrid>,
        val angle: LocAngle,
        val ends: List<LocInfo>,
        val surround: Int,
    )

    // UNVERIFIED: the ticks, locs, animations and sounds on a normal world (Leagues capture only)
    private companion object {
        const val WALL = "loc.ii_maze_wheat_block_moveable1"
        const val WILTING = "loc.ii_maze_wheat_noblock_wilt_anim"
        const val GROWING = "loc.ii_maze_wheat_noblock_grow_anim"
        const val GROUND = "loc.ii_wheatgrnd2"
        const val WILT_SEQ = "seq.ii_wheat_wilt"
        const val GROW_SEQ = "seq.ii_wheat_grow"
        const val WILT_SYNTH = "synth.ii_wheat_wilt"
        const val GROW_SYNTH = "synth.ii_wheat_growing"
        const val SOUND_RADIUS = 10

        const val SHIFT_TICKS = 15
        const val PAUSE_TICKS = 9
        const val ANIM_TICKS = 1
        const val WILT_TICKS = 11
        const val GROW_TICKS = 4
    }
}
