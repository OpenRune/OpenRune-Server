package org.rsmod.content.quest.area.asgarnia.icemountain

import org.rsmod.api.player.scene.SceneBlock
import org.rsmod.api.player.scene.SceneMontage
import org.rsmod.api.player.scene.SceneView
import org.rsmod.api.player.scene.SceneWindow
import org.rsmod.game.region.zone.RegionZoneFlag

/** The map windows of the training montage, as the recorded rebuild packets lay them out. */
object BimWorkoutScene {
    val VARROCK: SceneWindow =
        SceneWindow(
            RegionZoneFlag.Flag1,
            listOf(
                SceneBlock(372, 429, zoneWidth = 7, zoneLength = 5, destX = 6, destZ = 0),
                SceneBlock(
                    sourceX = 400,
                    sourceZ = 424,
                    zoneWidth = 8,
                    zoneLength = 7,
                    destX = 6,
                    destZ = 5,
                    rotation = 1,
                ),
            ),
        )
    val VARROCK_VIEW: SceneView = SceneView(6, 6)

    val VILLAGE: SceneWindow =
        SceneWindow(
            RegionZoneFlag.Flag2,
            listOf(SceneBlock(373, 426, zoneWidth = 15, zoneLength = 8, destX = 6, destZ = 24)),
        )
    val VILLAGE_EAST_VIEW: SceneView = SceneView(17, 25)
    val VILLAGE_WEST_VIEW: SceneView = SceneView(12, 25)

    val PALACE: SceneWindow =
        SceneWindow(
            RegionZoneFlag.Flag3,
            listOf(
                SceneBlock(
                    sourceX = 400,
                    sourceZ = 424,
                    zoneWidth = 8,
                    zoneLength = 12,
                    destX = 27,
                    destZ = 26,
                    rotation = 1,
                ),
            ),
        )
    val PALACE_SOUTH_VIEW: SceneView = SceneView(27, 32)
    val PALACE_NORTH_VIEW: SceneView = SceneView(32, 32)

    val MONTAGE: SceneMontage = SceneMontage(VARROCK, VILLAGE, PALACE)
}

/** One camera shot, with everything in it pinned to the tick of the recording it happened on. */
class BimShot(private val ticks: Int) {
    private val beats = sortedMapOf<Int, MutableList<suspend () -> Unit>>()

    fun at(vararg at: Int, beat: suspend () -> Unit) {
        for (tick in at) {
            require(tick in 0 until ticks) { "Beat at $tick is outside the shot's $ticks ticks." }
            beats.getOrPut(tick) { mutableListOf() } += beat
        }
    }

    suspend fun play(nextTick: suspend () -> Unit) {
        for (tick in 0 until ticks) {
            beats[tick]?.forEach { it() }
            nextTick()
        }
    }
}
