package org.rsmod.content.other.setup

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.util.Wearpos
import io.mockk.mockk
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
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
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.spells.autocast.MagicSpellbookManager
import org.rsmod.api.table.AdminGearSetRow
import org.rsmod.content.interfaces.bank.bankCapacity
import org.rsmod.content.skills.magic.runepouch.RunePouch
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.InventoryBackingAccess
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@OptIn(dev.openrune.types.util.UncheckedType::class, InventoryBackingAccess::class)
class GearSwapTest {
    private val gear = GearSwap(EventBus(), mockk<MagicSpellbookManager>(relaxed = true))
    private val player = player()
    private val bank: Inventory
        get() = player.invMap.getOrPut("inv.bank")

    private val melee = set("dbrow.admin_gear_melee_1")
    private val magic = set("dbrow.admin_gear_magic_1")

    @Test
    fun `everything worn and carried ends up in the bank`() {
        player.worn.restoreSlot(Wearpos.RightHand.slot, InvObj("obj.dragon_scimitar", 1))
        player.worn.restoreSlot(Wearpos.Quiver.slot, InvObj("obj.rune_arrow", 250))
        player.inv.restoreSlot(0, InvObj("obj.coins", 1000))
        player.inv.restoreSlot(5, InvObj("obj.cert_shark", 40))
        player.inv.restoreSlot(6, InvObj("obj.lobster", 1))
        player.inv.restoreSlot(7, InvObj("obj.lobster", 1))
        bank.restoreSlot(0, InvObj("obj.coins", 5))
        player.bankMainTab = 1

        assertEquals(GearSwap.Result.Worn, gear.wear(player, melee))

        assertEquals(1005L, bank.total("obj.coins"))
        assertEquals(40L, bank.total("obj.shark"))
        assertEquals(2L, bank.total("obj.lobster"))
        assertEquals(1L, bank.total("obj.dragon_scimitar"))
        assertEquals(250L, bank.total("obj.rune_arrow"))
        assertEquals(bank.lastOccupiedSlot(), player.bankMainTab)
        assertNull(player.inv.objs.firstOrNull { it?.id == "obj.lobster".asRSCM() })
        assertHolds(melee)
    }

    @Test
    fun `a full bank changes nothing`() {
        player.bankCapacity = 2
        player.inv.restoreSlot(0, InvObj("obj.coins", 1000))
        player.inv.restoreSlot(1, InvObj("obj.lobster", 1))
        player.worn.restoreSlot(Wearpos.RightHand.slot, InvObj("obj.dragon_scimitar", 1))

        assertUnchanged(GearSwap.Result.BankFull, melee)
    }

    @Test
    fun `a bank stack that would overflow changes nothing`() {
        bank.restoreSlot(0, InvObj("obj.coins", Int.MAX_VALUE - 10))
        player.bankMainTab = 1
        player.inv.restoreSlot(0, InvObj("obj.coins", 11))

        assertUnchanged(GearSwap.Result.BankFull, melee)
    }

    @Test
    fun `an item the bank refuses changes nothing`() {
        val unbankable =
            ServerCacheManager.getItemTypes().first {
                it.param(org.rsmod.api.config.refs.params.no_bank) != 0 && !it.stackable
            }
        player.inv.restoreSlot(0, InvObj("obj.coins", 1000))
        player.inv.restoreSlot(1, InvObj(unbankable.id, 1))

        assertUnchanged(GearSwap.Result.Unbankable(unbankable.name), melee)
    }

    @Test
    fun `runes in the pouch are banked before the set fills it`() {
        RunePouch.setSlot(player, 0, "obj.lawrune", 300)

        assertEquals(GearSwap.Result.Worn, gear.wear(player, magic))

        assertEquals(300L, bank.total("obj.lawrune"))
        assertEquals(0, RunePouch.storedAmount(player, "obj.lawrune"))
        for ((rune, count) in magic.pouch) {
            assertEquals(count, RunePouch.storedAmount(player, rune.gameval))
        }
    }

    @Test
    fun `a pouch stays as it is when its runes do not fit or the set brings none`() {
        RunePouch.setSlot(player, 0, "obj.lawrune", 300)
        assertEquals(GearSwap.Result.Worn, gear.wear(player, melee))
        assertEquals(300, RunePouch.storedAmount(player, "obj.lawrune"))

        player.bankCapacity = 1
        assertEquals(GearSwap.Result.BankFull, gear.wear(player, magic))
        assertEquals(300, RunePouch.storedAmount(player, "obj.lawrune"))
        assertHolds(melee)
    }

    @Test
    fun `every set fits and the previous one is banked in full`() {
        for (next in AdminGearSetRow.all()) {
            val carried = (player.inv.objs + player.worn.objs).objAmounts()
            val before = carried.keys.associateWith { bank.total(it) }

            val result = gear.wear(player, next)
            assertEquals(GearSwap.Result.Worn, result, "${next.name} ${next.number}")

            assertHolds(next)
            for ((id, amount) in carried) {
                assertEquals(before.getValue(id) + amount, bank.total(id), "obj $id")
            }
            assertEquals(bank.lastOccupiedSlot(), player.bankMainTab)
        }
    }

    @Test
    fun `chargeable weapons arrive charged`() {
        gear.wear(player, magic)
        assertTrue(checkNotNull(player.worn[Wearpos.RightHand.slot]).vars > 0)
    }

    private fun assertUnchanged(expected: GearSwap.Result, set: AdminGearSetRow) {
        val before = listOf(player.inv, player.worn, bank).map { it.objs.toList() }
        val tab = player.bankMainTab

        assertEquals(expected, gear.wear(player, set))

        assertEquals(before, listOf(player.inv, player.worn, bank).map { it.objs.toList() })
        assertEquals(tab, player.bankMainTab)
    }

    private fun assertHolds(set: AdminGearSetRow) {
        val name = "${set.name} ${set.number}"
        val worn = set.worn.map { it.id to 1 } + set.ammo.map { (obj, count) -> obj.id to count }
        assertEquals(worn.amounts(), player.worn.amounts(), name)
        val inv = set.inv.map { (obj, count) -> obj.id to count }
        assertEquals(inv.amounts(), player.inv.amounts(), name)
    }

    private fun Inventory.total(obj: String): Long = total(obj.asRSCM())

    private fun Inventory.total(id: Int): Long = amounts()[id] ?: 0L

    private fun Inventory.amounts(): Map<Int, Long> = objs.objAmounts()

    private fun List<InvObj?>.objAmounts(): Map<Int, Long> =
        filterNotNull().map { it.id to it.count }.amounts()

    private fun List<Pair<Int, Int>>.amounts(): Map<Int, Long> =
        groupBy({ it.first }) { it.second.toLong() }.mapValues { it.value.sum() }

    private fun set(row: String): AdminGearSetRow = AdminGearSetRow.getRow(row)

    @OptIn(InternalApi::class)
    private fun player(): Player =
        Player().apply {
            client = mockk(relaxed = true)
            uuid = 4321L
            observerUUID = uuid
            slotId = 1
            assignUid()
            inv = Inventory("inv.inv", 28)
            worn = Inventory("inv.worn", 14)
            bankCapacity = 800
        }

    companion object {
        private val restored = mutableListOf<() -> Unit>()

        private var Player.bankMainTab by intVarBit("varbit.bank_tab_main")

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(243).close()
            val fields =
                listOf(
                    "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                    "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
                )
            for ((owner, name) in fields) {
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
