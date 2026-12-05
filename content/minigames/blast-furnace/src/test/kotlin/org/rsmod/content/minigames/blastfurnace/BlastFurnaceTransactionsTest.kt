package org.rsmod.content.minigames.blastfurnace

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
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
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.beltTicks
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.coffer
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.depositCoffer
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.depositOres
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.dispenserState
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.furnaceTick
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.smeltPot
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.takeBars
import org.rsmod.content.minigames.blastfurnace.BlastFurnace.withdrawCoffer
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class BlastFurnaceTransactionsTest {
    private val xpMods = XpModifiers(emptySet())

    @Test
    fun `putting ore on the belt moves every piece into the pot`() {
        val player = player(smithing = 99)
        repeat(10) { player.inv[it] = InvObj("obj.iron_ore") }
        repeat(18) { player.inv[10 + it] = InvObj("obj.coal") }
        player.depositOres()
        assertEquals(0, player.inv.physicalCount("obj.iron_ore"))
        assertEquals(0, player.inv.physicalCount("obj.coal"))
        assertEquals(10, BlastFurnace.pot(player)["obj.iron_ore"])
        assertEquals(18, BlastFurnace.pot(player)["obj.coal"])
        assertEquals(BlastFurnace.BELT_TICKS, player.beltTicks)
    }

    @Test
    fun `ore past the pot's room stays in the inventory`() {
        val player = player(smithing = 99)
        player.setVar("varbit.blast_furnace_gold_ore", 20)
        repeat(12) { player.inv[it] = InvObj("obj.gold_ore") }
        val plan = player.depositOres()
        assertEquals(mapOf("obj.gold_ore" to 8), plan.amounts)
        assertEquals(4, player.inv.physicalCount("obj.gold_ore"))
        assertEquals(28, BlastFurnace.pot(player)["obj.gold_ore"])
    }

    @Test
    fun `a second put with nothing left moves nothing`() {
        val player = player(smithing = 99)
        repeat(3) { player.inv[it] = InvObj("obj.silver_ore") }
        player.depositOres()
        val again = player.depositOres()
        assertEquals(emptyMap<String, Int>(), again.amounts)
        assertEquals(3, BlastFurnace.pot(player)["obj.silver_ore"])
    }

    @Test
    fun `smelting fills the dispenser and gives the regular smelting xp`() {
        val player = player(smithing = 99)
        player.setVar("varbit.blast_furnace_iron_ore", 4)
        player.setVar("varbit.blast_furnace_coal", 4)
        val made = player.smeltPot(xpMods)
        assertEquals(mapOf("obj.steel_bar" to 4), made)
        assertEquals(4, BlastFurnace.dispenser(player)["obj.steel_bar"])
        assertEquals(BlastFurnace.DISPENSER_POURING, player.dispenserState)
        assertEquals(XP_99 + 4 * 175, player.statMap.getFineXP("stat.smithing"))
    }

    @Test
    fun `the furnace only smelts once the ore has ridden the belt and the coffer is paid`() {
        val player = player(smithing = 99)
        player.inv[0] = InvObj("obj.gold_ore")
        player.depositOres()
        player.coffer = 0
        repeat(BlastFurnace.BELT_TICKS + 2) { player.furnaceTick(xpMods) }
        assertEquals(0, BlastFurnace.dispenser(player)["obj.gold_bar"])
        player.coffer = 1_000
        player.furnaceTick(xpMods)
        assertEquals(1, BlastFurnace.dispenser(player)["obj.gold_bar"])
        assertEquals(1_000 - BlastFurnace.COFFER_COST_PER_TICK, player.coffer)
    }

    @Test
    fun `taking bars is limited by free slots and never duplicates`() {
        val player = player(smithing = 99)
        player.setVar("varbit.blast_furnace_steel_bars", 10)
        player.dispenserState = BlastFurnace.DISPENSER_COOLED
        for (slot in 0 until 24) player.inv[slot] = InvObj("obj.spade")
        assertEquals(4, player.takeBars("obj.steel_bar", 28))
        assertEquals(4, player.inv.physicalCount("obj.steel_bar"))
        assertEquals(6, BlastFurnace.dispenser(player)["obj.steel_bar"])
        assertEquals(0, player.takeBars("obj.steel_bar", 28))
        assertEquals(4, player.inv.physicalCount("obj.steel_bar"))
        assertEquals(6, BlastFurnace.dispenser(player)["obj.steel_bar"])
    }

    @Test
    fun `taking the last bars empties the dispenser`() {
        val player = player(smithing = 99)
        player.setVar("varbit.blast_furnace_gold_bars", 2)
        player.dispenserState = BlastFurnace.DISPENSER_COOLED
        assertEquals(2, player.takeBars("obj.gold_bar", 5))
        assertEquals(0, player.takeBars("obj.gold_bar", 5))
        assertEquals(2, player.inv.physicalCount("obj.gold_bar"))
        assertEquals(BlastFurnace.DISPENSER_EMPTY, player.dispenserState)
    }

    @Test
    fun `coffer deposits move no more than is held`() {
        val player = player(smithing = 1)
        player.inv[0] = InvObj("obj.coins", 5_000)
        assertEquals(5_000, player.depositCoffer(10_000))
        assertEquals(0, player.inv.physicalCount("obj.coins"))
        assertEquals(5_000, player.coffer)
        assertEquals(0, player.depositCoffer(1))
        assertEquals(5_000, player.coffer)
    }

    @Test
    fun `coffer withdrawals stop at the coin stack limit`() {
        val player = player(smithing = 1)
        player.coffer = 100
        player.inv[0] = InvObj("obj.coins", Int.MAX_VALUE - 40)
        assertEquals(40, player.withdrawCoffer(100))
        assertEquals(Int.MAX_VALUE, player.inv.physicalCount("obj.coins"))
        assertEquals(60, player.coffer)
        assertEquals(0, player.withdrawCoffer(100))
        assertEquals(60, player.coffer)
    }

    @Test
    fun `withdrawing into a full inventory moves nothing`() {
        val player = player(smithing = 1)
        player.coffer = 100
        for (slot in player.inv.indices) player.inv[slot] = InvObj("obj.spade")
        assertEquals(0, player.withdrawCoffer(100))
        assertEquals(100, player.coffer)
    }

    @Test
    fun `a full coffer takes no more coins`() {
        val player = player(smithing = 1)
        player.coffer = Int.MAX_VALUE - 10
        player.inv[0] = InvObj("obj.coins", 50)
        assertEquals(10, player.depositCoffer(50))
        assertEquals(Int.MAX_VALUE, player.coffer)
        assertEquals(40, player.inv.physicalCount("obj.coins"))
    }

    private fun Player.setVar(varbit: String, value: Int) =
        VarPlayerIntMapSetter.set(this, varbit, value)

    @OptIn(InternalApi::class)
    private fun player(smithing: Int) =
        Player().apply {
            client = SilentClient()
            uuid = 1_067L
            slotId = 1
            assignUid()
            inv = Inventory(invType("inv.inv"), arrayOfNulls(28))
            worn = Inventory(invType("inv.worn"), arrayOfNulls(14))
            if (smithing == 99) {
                statMap.setFineXP("stat.smithing", XP_99)
                statMap.setBaseLevel("stat.smithing", 99.toByte())
                statMap.setCurrentLevel("stat.smithing", 99.toByte())
            }
        }

    private fun invType(name: String) =
        checkNotNull(ServerCacheManager.getInventory(name.asRSCM()))

    private class SilentClient : Client<Any, Any> {
        override fun write(message: Any) {}

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private const val XP_99 = 130_344_310
        private val RESTORED = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
            for ((owner, name) in
                listOf(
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
