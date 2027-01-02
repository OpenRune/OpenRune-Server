package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.spells.runes.combo.ComboRune
import org.rsmod.api.table.FurnitureRow
import org.rsmod.content.skills.construction.NexusLayout
import org.rsmod.content.skills.construction.PohNexus
import org.rsmod.content.skills.construction.servants.ObjCount
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Isolated
class PortalPaymentTest {
    private val player = Player()
    private val backpack = Inventory("inv.inv", 28).also { it.owner = player }

    @Test
    fun `exact runes are used before combination runes`() {
        hold(AIR to 300, DUST to 300, LAW to 100)

        assertEquals(mapOf(AIR to 300, LAW to 100), payment(AIR to 300, LAW to 100))
    }

    @Test
    fun `a combination rune covers only one of its two runes`() {
        hold(DUST to 100)
        assertNull(payment(AIR to 100, EARTH to 100))

        hold(DUST to 200)
        assertEquals(mapOf(DUST to 200), payment(AIR to 100, EARTH to 100))
    }

    @Test
    fun `combination runes are shared out so every shortage is covered`() {
        hold(DUST to 100, LAVA to 100)
        assertEquals(mapOf(DUST to 100, LAVA to 100), payment(EARTH to 100, AIR to 100))
        assertEquals(mapOf(DUST to 100, LAVA to 100), payment(EARTH to 100, FIRE to 100))
        assertNull(payment(EARTH to 101, AIR to 100))
    }

    @Test
    fun `bank notes pay for items that do not stack`() {
        val note = ServerCacheManager.getItem(BASALT)!!.certlink
        backpack.set(0, InvObj(BASALT))
        backpack.set(1, InvObj(ServerCacheManager.getItem(note)!!.internalName, 99))

        val cost = portalPayment(backpack, needs(BASALT to 100), COMBOS)!!
        assertTrue(takeAll(player, backpack, cost))
        assertTrue(backpack.objs.all { it == null })
    }

    @Test
    fun `a payment that no longer fits the backpack takes nothing`() {
        hold(AIR to 300, LAW to 100)
        val cost = portalPayment(backpack, needs(AIR to 300, LAW to 100), COMBOS)!!
        hold(AIR to 300, LAW to 99)

        assertFalse(takeAll(player, backpack, cost))
        assertEquals(300, backpack.count(AIR))
        assertEquals(99, backpack.count(LAW))
    }

    @Test
    fun `new nexus teleports are paid for once and saved`() {
        hold(LAW to 2500, AIR to 6500, FIRE to 1000, EARTH to 1000)
        slotTeleports(VARROCK, LUMBRIDGE)

        assertTrue(buyShownTeleports(player, backpack))
        assertEquals(listOf(500, 500, 0, 0), listOf(LAW, AIR, FIRE, EARTH).map(backpack::count))
        assertEquals(listOf(VARROCK, LUMBRIDGE), PohNexus.saved(player).teleports)

        assertTrue(buyShownTeleports(player, backpack))
        assertEquals(listOf(500, 500, 0, 0), listOf(LAW, AIR, FIRE, EARTH).map(backpack::count))
    }

    @Test
    fun `a nexus payment that falls short takes and saves nothing`() {
        hold(LAW to 2000, AIR to 6000, FIRE to 1000, EARTH to 999, DUST to 1000)
        slotTeleports(VARROCK, LUMBRIDGE)

        assertFalse(buyShownTeleports(player, backpack))
        assertEquals(
            listOf(2000, 6000, 1000, 999, 1000),
            listOf(LAW, AIR, FIRE, EARTH, DUST).map(backpack::count),
        )
        assertEquals(emptyList<Int>(), PohNexus.saved(player).teleports)
    }

    @Test
    fun `a room at the end of a staircase takes its price and materials together or neither`() {
        val cost = stairCost(FurnitureRow.getRow("dbrow.poh_stairs_marble"), coins = 15_000)
        val materials = List(5) { PLANK to 1 } + List(5) { MARBLE to 1 }
        val objs = listOf(PLANK, MARBLE, COINS)

        hold(*materials.toTypedArray(), COINS to 14_999)
        assertFalse(takeAll(player, backpack, cost))
        assertEquals(listOf(5, 5, 14_999), objs.map(backpack::count))

        hold(*materials.toTypedArray(), COINS to 15_001)
        assertTrue(takeAll(player, backpack, cost))
        assertEquals(listOf(0, 0, 1), objs.map(backpack::count))
    }

    private fun slotTeleports(vararg teleports: Int) {
        val slots = PohNexus.shown(player).slots.indices.map { teleports.getOrElse(it) { 0 } }
        PohNexus.show(player, NexusLayout(slots, leftClick = 0))
    }

    private fun hold(vararg objs: Pair<String, Int>) {
        for (slot in backpack.indices) {
            backpack.set(slot, objs.getOrNull(slot)?.let { (obj, count) -> InvObj(obj, count) })
        }
    }

    private fun payment(vararg needs: Pair<String, Int>): Map<String, Int>? =
        portalPayment(backpack, needs(*needs), COMBOS)?.associate {
            ServerCacheManager.getItem(it.obj)!!.internalName to it.count
        }

    private fun needs(vararg needs: Pair<String, Int>): List<ObjCount> =
        needs.map { (obj, count) -> ObjCount(obj.asRSCM(RSCMType.OBJ), count) }

    private companion object {
        const val AIR = "obj.airrune"
        const val EARTH = "obj.earthrune"
        const val FIRE = "obj.firerune"
        const val LAW = "obj.lawrune"
        const val DUST = "obj.dustrune"
        const val LAVA = "obj.lavarune"
        const val BASALT = "obj.basalt"
        const val PLANK = "obj.plank_mahogany"
        const val MARBLE = "obj.marble_block"
        const val COINS = "obj.coins"

        const val VARROCK = 1
        const val LUMBRIDGE = 2

        val COMBOS: List<ComboRune>
            get() = listOf(combo(DUST, AIR, EARTH), combo(LAVA, EARTH, FIRE))

        private fun combo(rune: String, first: String, second: String): ComboRune =
            ComboRune(
                ServerCacheManager.getItem(rune)!!,
                ServerCacheManager.getItem(first)!!,
                ServerCacheManager.getItem(second)!!,
            )

        @JvmStatic
        @BeforeAll
        fun installTransactions() {
            ServerCacheManager.init(240).close()
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }
    }
}
