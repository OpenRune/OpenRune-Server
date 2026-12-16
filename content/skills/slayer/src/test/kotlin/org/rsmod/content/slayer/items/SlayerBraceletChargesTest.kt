package org.rsmod.content.slayer.items

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.random.GameRandom
import org.rsmod.content.slayer.expeditiousBraceletCharges
import org.rsmod.content.slayer.slaughterBraceletCharges
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class SlayerBraceletChargesTest {
    @Test
    fun `expeditious bracelet starts full and crumbles only on its final proc`() {
        verifyCharges(
            ExpeditiousBracelet.ITEM,
            "expeditious bracelet",
            Player::expeditiousBraceletCharges,
            ExpeditiousBracelet::checkCharges,
        ) { player -> ExpeditiousBracelet.rollExtraKill(player, AlwaysProc) == 1 }
    }

    @Test
    fun `slaughter bracelet starts full and crumbles only on its final proc`() {
        val type = checkNotNull(ServerCacheManager.getNpc("npc.goblin".asRSCM(RSCMType.NPC)))
        val npc = Npc(type, CoordGrid(3222, 3218, 0))
        verifyCharges(
            BraceletOfSlaughter.ITEM,
            "bracelet of slaughter",
            Player::slaughterBraceletCharges,
            BraceletOfSlaughter::checkCharges,
        ) { player -> BraceletOfSlaughter.rollSkipTaskDecrement(player, npc, AlwaysProc) }
    }

    private fun verifyCharges(
        item: String,
        name: String,
        charges: kotlin.reflect.KMutableProperty1<Player, Int>,
        checkCharges: (Player) -> Unit,
        proc: (Player) -> Boolean,
    ) {
        val client = RecordingClient()
        val bracelet = InvObj(item)
        val hands = Wearpos.Hands.slot
        val player = Player().apply {
            this.client = client
            worn = inventory("inv.worn").apply { this[hands] = bracelet }
            inv = inventory("inv.inv").apply {
                for (slot in indices) this[slot] = InvObj("obj.spade")
                this[0] = bracelet
            }
        }
        val inventoryBefore = player.inv.toList()

        assertEquals(0, charges.get(player))
        checkCharges(player)
        assertEquals("Your $name has 30 charges left.", client.messages.single())
        assertEquals(0, charges.get(player))
        assertEquals(bracelet, player.worn[hands])

        assertTrue(proc(player))
        assertEquals(29, charges.get(player))
        assertEquals(bracelet, player.worn[hands])

        charges.set(player, 1)
        assertTrue(proc(player))
        assertNull(player.worn[hands])
        assertEquals(30, charges.get(player))
        assertFalse(proc(player))
        assertEquals(inventoryBefore, player.inv.toList())
    }

    private fun inventory(name: String): Inventory {
        val type = checkNotNull(ServerCacheManager.getInventory(name.asRSCM(RSCMType.INV)))
        return Inventory(type, arrayOfNulls(type.size))
    }

    private object AlwaysProc : GameRandom {
        override fun of(maxExclusive: Int): Int = 0
        override fun of(minInclusive: Int, maxInclusive: Int): Int = minInclusive
        override fun randomDouble(): Double = 0.0
    }

    private class RecordingClient : Client<Any, Any> {
        val messages = mutableListOf<String>()

        override fun write(message: Any) {
            if (message is MessageGame) messages += message.message
        }

        override fun close() {}
        override fun read(player: Player) {}
        override fun flush() {}
        override fun flushHighPriority() {}
        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private val restore = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun setup() {
            ServerCacheManager.init(242).close()
            val previousStorage = InvVirtualStorageHolder.instance
            restore += { InvVirtualStorageHolder.instance = previousStorage }
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val previous = field.get(null)
                restore += { field.set(null, previous) }
            }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun tearDown() {
            restore.asReversed().forEach { it() }
            restore.clear()
        }
    }
}
