package org.rsmod.api.registry.npc

import dev.openrune.types.NpcServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

class NpcResizeTest {
    @Test
    fun `a npc that grew leaves no collision behind when it dies and respawns small`() {
        val collision = CollisionFlagMap()
        val registry = NpcRegistry(NpcList(), collision, EventBus())
        val spawn = CoordGrid(3203, 3203, 0)
        collision.allocateIfAbsent(spawn.x, spawn.z, spawn.level)
        val npc = Npc(NpcServerType(id = 1, name = "Fungi", size = 1, hitpoints = 10), spawn)

        registry.add(npc)
        assertEquals(1, collision.blockedTiles(spawn))

        npc.resize(collision, 2)
        assertEquals(2, npc.size)
        assertEquals(4, collision.blockedTiles(spawn))

        registry.despawn(npc)
        assertEquals(0, collision.blockedTiles(spawn))

        registry.respawn(npc)
        assertEquals(1, npc.size)
        assertEquals(1, collision.blockedTiles(spawn))
    }

    private fun CollisionFlagMap.blockedTiles(around: CoordGrid): Int =
        (-2..2).sumOf { dx ->
            (-2..2).count { dz ->
                val flags = this[around.x + dx, around.z + dz, around.level]
                flags and CollisionFlag.BLOCK_NPCS != 0
            }
        }
}
