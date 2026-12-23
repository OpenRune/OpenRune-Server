package org.rsmod.content.areas.misc.fossilisland

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class HoopSnakesTest {
    @Test
    fun GameTestState.`a stunned snake can be picked up once`() =
        runInjectedGameTest(HoopSnakes::class, null, HoopSnakes::class) { snakes ->
            val snake = stunnedSnake()
            carry()
            run { with(snakes) { pickUp(snake) } }
            assertEquals(1, player.inv.count(SNAKE))
            run { with(snakes) { pickUp(snake) } }
            assertEquals(1, player.inv.count(SNAKE))
        }

    @Test
    fun GameTestState.`a snake that is awake stays where it is`() =
        runInjectedGameTest(HoopSnakes::class, null, HoopSnakes::class) { snakes ->
            val snake = stunnedSnake()
            snake.resetTransmog()
            carry()
            run { with(snakes) { pickUp(snake) } }
            assertEquals(0, player.inv.count(SNAKE))
        }

    @Test
    fun GameTestState.`a snake picked up with a full inventory lands on the ground`() =
        runInjectedGameTest(Deps::class, null, HoopSnakes::class) { deps ->
            player.observerUUID = 1
            val snake = stunnedSnake()
            carry(*Array(28) { InvObj("obj.logs") })
            run { with(deps.snakes) { pickUp(snake) } }
            assertEquals(28, player.inv.count("obj.logs"))
            assertEquals(1, deps.objRepo.findAll(player.coords).count())
        }

    @Test
    fun GameTestState.`rolling and releasing take exactly the clicked snake`() =
        runInjectedGameTest(HoopSnakes::class, null, HoopSnakes::class) { snakes ->
            stunnedSnake()
            player.facingDir = Direction.East
            carry(InvObj(SNAKE), InvObj(SNAKE), InvObj("obj.logs"))
            repeat(2) { run { with(snakes) { rollForward(slot = 1) } } }
            assertEquals(1 to null, player.inv.count(SNAKE) to player.inv[1])
            run { with(snakes) { release(slot = 2) } }
            assertEquals(1, player.inv.count("obj.logs"))
            repeat(2) { run { with(snakes) { release(slot = 0) } } }
            assertEquals(1, player.inv.occupiedSpace())
        }

    private fun GameTestScope.stunnedSnake(): Npc {
        allocZoneCollision(PLAYER)
        allocZoneCollision(PLAYER.translate(8, 0))
        player.placeAt(PLAYER)
        val snake = spawnNpc(PLAYER.translate(0, 1), npcType("npc.fossil_hoopsnake"))
        snake.transmog(npcType("npc.fossil_hoopsnake_stunned"), Int.MAX_VALUE)
        advance(ticks = 1)
        return snake
    }

    private fun npcType(npc: String): NpcServerType = checkNotNull(ServerCacheManager.getNpc(npc))

    private fun GameTestScope.carry(vararg objs: InvObj) {
        player.clearInv()
        for ((slot, obj) in objs.withIndex()) player.inv[slot] = obj
    }

    private fun GameTestScope.run(block: suspend ProtectedAccess.() -> Unit) {
        player.ifClose()
        advance(ticks = 1)
        player.withProtectedAccess(block)
        advance(ticks = 1)
    }

    class Deps @Inject constructor(val snakes: HoopSnakes, val objRepo: ObjRepository)

    private companion object {
        const val SNAKE = "obj.fossil_hoopsnake"
        val PLAYER = CoordGrid(3680, 3760)
    }
}
