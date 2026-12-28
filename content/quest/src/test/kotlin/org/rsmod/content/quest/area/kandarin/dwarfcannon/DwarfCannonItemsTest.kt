package org.rsmod.content.quest.area.kandarin.dwarfcannon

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
import org.rsmod.api.player.interact.LocInteractions
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.MOULD
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.NOTES
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.RAILING
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.REMAINS
import org.rsmod.content.quest.area.kandarin.dwarfcannon.DwarfCannonItems.TOOLKIT
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class DwarfCannonItemsTest {
    @Test
    fun `each repair uses exactly one railing and none can be used twice`() {
        val player = player()
        player.inv[0] = InvObj(RAILING, 2)
        assertTrue(DwarfCannonItems.useRailing(player))
        assertEquals(1, player.inv.count(RAILING))
        assertTrue(DwarfCannonItems.useRailing(player))
        assertFalse(DwarfCannonItems.useRailing(player))
        assertEquals(0, player.inv.count(RAILING))
    }

    @Test
    fun `the notes and mould arrive together or not at all`() {
        val player = player(freeSlots = 1)
        assertFalse(DwarfCannonItems.give(player, NOTES, MOULD))
        assertEquals(0, player.inv.count(NOTES))
        assertEquals(0, player.inv.count(MOULD))
        player.inv[0] = null
        assertTrue(DwarfCannonItems.give(player, NOTES, MOULD))
        assertEquals(1, player.inv.count(NOTES))
        assertEquals(1, player.inv.count(MOULD))
        assertEquals(26, player.inv.count(BONES))
    }

    @Test
    fun `a full inventory refuses the toolkit and keeps everything`() {
        val player = player(freeSlots = 0)
        assertFalse(DwarfCannonItems.give(player, TOOLKIT))
        assertEquals(28, player.inv.count(BONES))
    }

    @Test
    fun `handing in one half of the ammo kit takes nothing`() {
        for (held in listOf(NOTES, MOULD)) {
            val player = player()
            player.inv[0] = InvObj(held, 1)
            assertFalse(DwarfCannonItems.handInAmmoKit(player))
            assertEquals(1, player.inv.count(held))
        }
    }

    @Test
    fun `the ammo kit can only be handed in once`() {
        val player = player()
        player.inv[0] = InvObj(NOTES, 1)
        player.inv[1] = InvObj(MOULD, 1)
        assertTrue(DwarfCannonItems.handInAmmoKit(player))
        assertFalse(DwarfCannonItems.handInAmmoKit(player))
        assertEquals(0, player.inv.count(NOTES))
        assertEquals(0, player.inv.count(MOULD))
    }

    @Test
    fun `handing in remains takes every copy and nothing else`() {
        val player = player(freeSlots = 2)
        player.inv[26] = InvObj(REMAINS, 1)
        player.inv[27] = InvObj(REMAINS, 1)
        assertTrue(DwarfCannonItems.takeAll(player, REMAINS))
        assertFalse(DwarfCannonItems.takeAll(player, REMAINS))
        assertEquals(0, player.inv.count(REMAINS))
        assertEquals(26, player.inv.count(BONES))
    }

    @Test
    fun `the camp cannon and the remains follow the quest's varp`() {
        val player = player()
        assertEquals("loc.broken_multicannon", visible(player, "loc.mcannon_cannon_multiloc"))
        assertEquals(null, visible(player, "loc.mcannonremains_multiloc"))
        player.setVar("varbit.dwarf_cannon_progress", 3)
        assertEquals("loc.mcannonremains_location", visible(player, "loc.mcannonremains_multiloc"))
        player.setVar("varbit.dwarf_cannon_progress", 8)
        assertEquals("loc.dwarf_multicannon1", visible(player, "loc.mcannon_cannon_multiloc"))
    }

    @Test
    fun `a player's own cannon never clears repaired railings`() {
        val player = player()
        for ((_, varbit) in RAILINGS) player.setVar(varbit, 1)
        player.setVar("varbit.mcannon_firing", 1)
        assertEquals((1 shl 20) or 0x7E0, player.vars["varp.mcannonmulti"])
        player.setVar("varbit.mcannon_firing", 0)
        assertTrue(player.allRailingsFixed())
        player.setVar("varbit.dwarf_cannon_repairs", 0)
        assertEquals(0, player.vars["varp.mcannonmulti"])
    }

    private fun Player.setVar(name: String, value: Int) =
        VarPlayerIntMapSetter.set(this, name, value)

    private fun visible(player: Player, name: String): String? {
        val type = checkNotNull(ServerCacheManager.getObject(name.asRSCM(RSCMType.LOC)))
        val loc =
            BoundLocInfo(LocInfo(2, CoordGrid(2562, 3461, 0), LocEntity(type.id, 10, 2)), type)
        val vis = LocInteractions(mockk(), EventBus()).multiLoc(loc, type, player.vars)
        return vis?.let { checkNotNull(ServerCacheManager.getObject(it.id)).gameval }
    }

    @OptIn(InternalApi::class)
    private fun player(freeSlots: Int = 28) =
        Player().apply {
            inv = Inventory("inv.inv", 28)
            worn = Inventory("inv.worn", 14)
            for (slot in 0 until 28 - freeSlots) inv[slot] = InvObj(BONES, 1)
        }

    companion object {
        private const val BONES = "obj.bones"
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
