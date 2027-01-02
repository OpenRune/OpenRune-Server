package org.rsmod.api.player.protect

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.mockk
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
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
import org.rsmod.api.repo.EntityLifecycleProcess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ProtectedAccessInvAddOrDropTest {
    private val clock = MapClock(100)
    private val objs = ObjRepository(clock, ObjRegistry(ZoneUpdateMap()))
    private val lifecycle =
        EntityLifecycleProcess(
            npcRepo = mockk(relaxed = true),
            locRepo = mockk(relaxed = true),
            objRepo = objs,
            conRepo = mockk(relaxed = true),
        )
    private val owner = player(104L)
    private val other = player(105L)
    private val access =
        ProtectedAccess(owner, GameCoroutine("drop-test"), ProtectedAccessContextFactory.empty())

    @Test
    fun `an untradeable item that falls is never shown to another player`() {
        assertFalse(access.invAddOrDrop(objs, UNTRADEABLE))

        assertEquals(emptyList<Int>(), shownTicks(UNTRADEABLE))
    }

    @Test
    fun `a tradeable item that falls is shown to another player after 100 ticks`() {
        assertFalse(access.invAddOrDrop(objs, TRADEABLE))

        assertEquals((100 until LIFESPAN).toList(), shownTicks(TRADEABLE))
    }

    @Test
    fun `a reveal the caller gives is kept`() {
        assertFalse(access.invAddOrDrop(objs, TRADEABLE, reveal = Int.MAX_VALUE))

        assertEquals(emptyList<Int>(), shownTicks(TRADEABLE))
    }

    private fun shownTicks(obj: String): List<Int> {
        val shown = mutableListOf<Int>()
        for (tick in 0 until LIFESPAN) {
            val dropped = objs.findAll(TILE).single()
            assertEquals(obj.asRSCM(RSCMType.OBJ) to 1, dropped.type to dropped.count)
            assertTrue(dropped.isVisibleTo(owner))
            assertEquals(List(28) { InvObj(HELD) }, owner.inv.objs.toList())
            if (dropped.isVisibleTo(other)) shown += tick
            clock.tick()
            lifecycle.process()
        }
        assertEquals(0, objs.findAll(TILE).count())
        return shown
    }

    private fun player(id: Long) =
        Player().apply {
            uuid = id
            observerUUID = id
            coords = TILE
            inv = Inventory("inv.inv", 28)
            for (slot in 0 until 28) inv.set(slot, InvObj(HELD))
        }

    private companion object {
        private val TILE = CoordGrid(3200, 3200, 0)
        private const val UNTRADEABLE = "obj.baxtorian_book_waterfall_quest"
        private const val TRADEABLE = "obj.lobster"
        private const val HELD = "obj.bronze_dagger"
        private const val LIFESPAN = 200
        private val RESTORED = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
            for ((owner, name) in
                listOf(
                    "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                    "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
                )) {
                val field =
                    Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                RESTORED += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            RESTORED += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            RESTORED.asReversed().forEach { it() }
            RESTORED.clear()
        }
    }
}
