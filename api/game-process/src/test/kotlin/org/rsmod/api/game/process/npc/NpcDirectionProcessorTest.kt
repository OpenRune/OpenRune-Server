package org.rsmod.api.game.process.npc

import dev.openrune.types.NpcServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.npc.NoopNpcInfo
import org.rsmod.game.entity.npc.NpcInfoProtocol
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

class NpcDirectionProcessorTest {
    private val players = PlayerList()
    private val processor = NpcDirectionProcessor(players, NpcList())
    private var direction: Direction? = null
    private val npc =
        Npc(NpcServerType(id = 1, name = "test_npc", size = 3), SPAWN).apply {
            slotId = 1
            infoProtocol =
                object : NpcInfoProtocol by NoopNpcInfo {
                    override fun setDirection(direction: Int) {
                        this@NpcDirectionProcessorTest.direction = Direction[direction]
                    }
                }
        }

    @Test
    fun `a respawned npc keeps looking the way it did when it died`() {
        npc.lastProcessedCoord = SPAWN
        npc.coords = SPAWN.translate(0, 1)
        npc.pendingStepCount = 1
        processor.process(npc)
        assertEquals(Direction.North, direction)

        val killer = Player().apply { slotId = 1 }
        killer.coords = npc.coords.translate(3, 0)
        players[1] = killer
        npc.facePlayer(killer)
        processor.process(npc)
        assertEquals(Direction.SouthEast, direction)

        npc.pendingStepCount = 0
        npc.coords = SPAWN
        npc.setRespawnValues()
        processor.process(npc)
        assertEquals(Direction.SouthEast, direction)
        assertEquals(Direction.SouthEast, npc.facingDirection)
    }

    private companion object {
        val SPAWN = CoordGrid(3200, 3200)
    }
}
