package org.rsmod.game.proj

import dev.openrune.types.NpcServerType
import dev.openrune.types.ProjAnimType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

class ProjAnimStartTest {
    /** The target stands east of the npc, three tiles from its nearest edge. */
    @ParameterizedTest
    @CsvSource("1, 0", "2, 0", "3, 1", "4, 1", "5, 2", "7, 3")
    fun `a large npc fires from its centre without changing the flight time`(size: Int, offset: Int) {
        val type = ProjAnimType(delay = 30, lengthAdjustment = 10, stepMultiplier = 5)
        val npc = Npc(NpcServerType(id = 1, name = "Shooter", size = size), CoordGrid(3200, 3200))
        val tile = CoordGrid(3200 + size + 2, 3200)
        val player = Player().apply { coords = tile }

        val projectiles =
            listOf(
                ProjAnim.fromNpcToPlayer(npc, player, spotanim = 0, type),
                ProjAnim.fromNpcToCoord(npc, tile, spotanim = 0, type),
            )

        for (projectile in projectiles) {
            assertEquals(CoordGrid(3200 + offset, 3200 + offset), projectile.startCoord)
            assertEquals(30 + 10 + 3 * 5, projectile.endTime)
        }
    }
}
