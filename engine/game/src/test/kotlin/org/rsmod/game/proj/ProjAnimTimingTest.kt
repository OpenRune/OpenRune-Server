package org.rsmod.game.proj

import dev.openrune.types.NpcServerType
import dev.openrune.types.ProjAnimType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

class ProjAnimTimingTest {
    private val npcArrow =
        ProjAnimType(delay = 41, stepMultiplier = 5, minEndTime = 60, roundImpactUp = true)
    private val npcSpell =
        ProjAnimType(delay = 51, stepMultiplier = 10, minEndTime = 90, roundImpactUp = true)
    private val custom = ProjAnimType(delay = 32, lengthAdjustment = 14, stepMultiplier = 10)

    @Test
    fun `short flights last until the minimum end time`() {
        assertEquals(listOf(60, 60, 60, 61, 66), (1..5).map { npcArrow.end(it) })
        assertEquals(listOf(90, 90, 90, 91, 101), (1..5).map { npcSpell.end(it) })
        assertEquals(listOf(56, 66, 76, 86, 96), (1..5).map { custom.end(it) })
    }

    /** Ticks between an npc's swing and the hitsplat, as recorded for each end time. */
    @Test
    fun `shared npc projectiles land on the recorded tick`() {
        val recorded = mapOf(60 to 2, 70 to 2, 71 to 3, 90 to 3, 91 to 3, 101 to 4, 142 to 5, 182 to 6)
        for ((endTime, ticks) in recorded) {
            assertEquals(ticks + 1, projAnim(endTime, roundImpactUp = true).serverCycles, "$endTime")
        }
    }

    @Test
    fun `other projectiles land on the tick they finish in`() {
        val recorded = mapOf(49 to 1, 56 to 1, 66 to 2, 86 to 2, 91 to 3)
        for ((endTime, ticks) in recorded) {
            assertEquals(ticks + 1, projAnim(endTime, roundImpactUp = false).serverCycles, "$endTime")
        }
    }

    /** A wyrm covers three tiles, so its nearest edge is two tiles closer to the east than the west. */
    @Test
    fun `a projectile measured from its origin ignores the size of the npc`() {
        val fromEdge = ProjAnimType(delay = 30, lengthAdjustment = 16, stepMultiplier = 3)
        val fromOrigin = fromEdge.copy(originDistance = true)
        val wyrm = Npc(NpcServerType(id = 1, name = "Wyrm", size = 3), CoordGrid(3200, 3200))

        fun flights(type: ProjAnimType): List<Int> =
            listOf(CoordGrid(3195, 3200), CoordGrid(3205, 3200)).map { coords ->
                val target = Player().apply { this.coords = coords }
                ProjAnim.fromNpcToPlayer(wyrm, target, spotanim = 0, type).endTime
            }

        assertEquals(listOf(61, 55), flights(fromEdge))
        assertEquals(listOf(61, 61), flights(fromOrigin))
    }

    private fun ProjAnimType.end(distance: Int): Int = ProjAnim.calculateEndTime(this, distance)

    private fun projAnim(endTime: Int, roundImpactUp: Boolean): ProjAnim =
        ProjAnim(
            spotanim = 0,
            startHeight = 0,
            endHeight = 0,
            startTime = 0,
            endTime = endTime,
            angle = 0,
            progress = 0,
            sourceIndex = 0,
            targetIndex = 0,
            startCoord = CoordGrid.ZERO,
            endCoord = CoordGrid.ZERO,
            roundImpactUp = roundImpactUp,
        )
}
