package org.rsmod.content.interfaces.bank

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvChangeEventsScript
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.invtx.PlayerInvChangedEvent
import org.rsmod.api.invtx.set
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.interfaces.bank.util.BankTransforms
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class BankTransformsTest {
    @Test
    fun `inventories created after login belong to the player`() {
        val player = player()
        val bag = player.invMap.getOrPut("inv.toa_midraidloot_bag")
        assertEquals(player, bag.owner)
    }

    @Test
    fun `bank slot shifts commit together and do not change shifted item quantities`() {
        val player = player()
        val bank = player.invMap.getOrPut("inv.bank")
        val oak = checkNotNull(ServerCacheManager.getItem("obj.oak_logs"))
        val willow = checkNotNull(ServerCacheManager.getItem("obj.willow_logs"))
        val maple = checkNotNull(ServerCacheManager.getItem("obj.maple_logs"))
        val yew = checkNotNull(ServerCacheManager.getItem("obj.yew_logs"))
        bank.set(0, InvObj(oak))
        bank.set(1, InvObj(willow))
        bank.set(2, InvObj(maple))
        VarPlayerIntMapSetter.set(player, BankTab.Main.sizeVarBit, 3)

        val events = ArrayList<PlayerInvChangedEvent>()
        bus.subscribeUnbound(PlayerInvChangedEvent::class.java) { events += this }

        assertTrue(BankTransforms.transform(player, bank, 0, yew))
        assertEquals(InvObj(willow), bank[0])
        assertEquals(InvObj(maple), bank[1])
        assertEquals(InvObj(yew), bank[2])
        assertEquals(1, events.size)
        assertEquals(
            mapOf(oak.id to -1, yew.id to 1),
            events.single().deltas.associate { it.obj to it.delta },
        )
    }

    @OptIn(InternalApi::class)
    private fun player() =
        Player().apply {
            uuid = 894L
            slotId = 1
            assignUid()
            val type = checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM()))
            inv = Inventory(type, arrayOfNulls(28))
        }

    companion object {
        private val RESTORED = mutableListOf<() -> Unit>()
        private lateinit var bus: EventBus

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision = Files.readAllLines(root.resolve("game.yml"))
                .first { it.startsWith("revision:") }
                .substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name)
                field.isAccessible = true
                val old = field.get(null)
                RESTORED += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            RESTORED += { InvVirtualStorageHolder.instance = oldStorage }
            bus = EventBus()
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(bus, CheatCommandMap(), EngineQueueCache()).startup()
            }
            with(InvChangeEventsScript(bus)) {
                ScriptContext(bus, CheatCommandMap(), EngineQueueCache()).startup()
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
