package org.rsmod.content.quest.area.taverley.witchshouse

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.obj.Obj
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class WitchsHouseBallTest {
    private val objRegistry = ObjRegistry(ZoneUpdateMap())
    private val objRepo = ObjRepository(MapClock(100), objRegistry)

    @Test
    fun `taking the ball moves exactly one ball off the ground`() {
        val player = player()
        val ball = spawnBall()
        assertEquals(BallTake.Taken, player.takeBall(objRepo, ball))
        assertEquals(1, player.inv.count(BALL))
        assertEquals(0, groundBalls())
    }

    @Test
    fun `a full inventory leaves the ball on the ground`() {
        val player = player()
        for (slot in 0 until INV_SIZE) player.inv[slot] = InvObj(BONES, 1)
        val ball = spawnBall()
        assertEquals(BallTake.NoSpace, player.takeBall(objRepo, ball))
        assertEquals(0, player.inv.count(BALL))
        assertEquals(1, groundBalls())
        assertEquals(INV_SIZE, player.inv.count(BONES))
    }

    @Test
    fun `a ball taken by someone else first gives nothing`() {
        val first = player()
        val second = player()
        val ball = spawnBall()
        assertEquals(BallTake.Taken, first.takeBall(objRepo, ball))
        assertEquals(BallTake.Gone, second.takeBall(objRepo, ball))
        assertEquals(1, first.inv.count(BALL))
        assertEquals(0, second.inv.count(BALL))
        assertEquals(0, groundBalls())
    }

    @Test
    fun `a repeated take on the same tick only gives one ball`() {
        val player = player()
        val ball = spawnBall()
        player.takeBall(objRepo, ball)
        assertEquals(BallTake.Gone, player.takeBall(objRepo, ball))
        assertEquals(1, player.inv.count(BALL))
    }

    private fun spawnBall(): Obj = objRepo.add(BALL, SHED_TILE, duration = 100)

    private fun groundBalls(): Int =
        objRegistry.findAll(SHED_TILE).filter { it.type == BALL.asRSCM(RSCMType.OBJ) }.sumOf { it.count }

    @OptIn(InternalApi::class)
    private fun player() =
        Player().apply {
            inv = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())), arrayOfNulls(INV_SIZE))
            coords = SHED_TILE
        }

    companion object {
        private const val INV_SIZE = 28
        private const val BALL = "obj.ball"
        private const val BONES = "obj.bones"
        private val SHED_TILE = CoordGrid(2935, 3460, 0)
        private val restored = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                restored += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            restored += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}
