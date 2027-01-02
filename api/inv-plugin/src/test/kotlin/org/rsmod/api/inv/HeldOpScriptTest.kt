package org.rsmod.api.inv

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import io.mockk.Called
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.rsmod.api.player.interact.HeldInteractions
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.ui.IfOverlayButton
import org.rsmod.api.player.ui.IfOverlayDrag
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.InventoryBackingAccess
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.ui.Component
import org.rsmod.plugin.scripts.ScriptContext

@OptIn(InventoryBackingAccess::class)
class HeldOpScriptTest {
    private val events = EventBus()
    private val interactions = mockk<HeldInteractions>(relaxed = true)
    private val launcher = mockk<ProtectedAccessLauncher>(relaxed = true)
    private val component = ServerCacheManager.fromComponent("component.inventory:items")
    private val inventory = Inventory("inv.inv")
    private val player = Player().apply { inv = inventory }
    private val original = checkNotNull(ServerCacheManager.getItem("obj.black_bead"))
    private val replacement = InvObj("obj.coins", 25)

    init {
        with(HeldOpScript(events, interactions, launcher)) {
            ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
        }
        inventory.restoreSlot(8, replacement)
        inventory.clearModifiedSlots()
    }

    @Test
    fun `stale drop neither dispatches an operation nor removes the replacement`() {
        assertRejectedClick(IfButtonOp.Op7, original)
    }

    @Test
    fun `click without an item id cannot operate on an occupied slot`() {
        assertRejectedClick(IfButtonOp.Op2, null)
    }

    @Test
    fun `stale examine does not describe the replacement`() {
        assertRejectedClick(IfButtonOp.Op10, original)
    }

    @Test
    fun `drag from a replaced source resends both slots without moving items`() {
        drag(null, 12, original.id)
        assertRejectedDrag(8, 12)
    }

    @Test
    fun `drag to a destination that is no longer empty resends both slots without swapping`() {
        inventory.restoreSlot(12, InvObj(original))
        inventory.clearModifiedSlots()
        drag(null, 12, replacement.id)
        assertRejectedDrag(8, 12)
        assertEquals(InvObj(original), inventory[12])
    }

    @Test
    fun `drag from an empty source cannot move the destination item`() {
        inventory.restoreSlot(8, null)
        inventory.restoreSlot(12, replacement)
        inventory.clearModifiedSlots()

        drag(replacement.id, 12, null)

        assertEquals(null, inventory[8])
        assertEquals(replacement, inventory[12])
        assertEquals(listOf(8, 12), inventory.modifiedSlots.stream().toArray().toList())
        verify { launcher wasNot Called }
    }

    @Test
    fun `drag ignores an out of range destination`() {
        drag(null, inventory.size, replacement.id)
        assertRejectedDrag()
    }

    private fun assertRejectedClick(op: IfButtonOp, item: ItemServerType?) {
        val context = ProtectedAccessContextFactory.empty()
        assertTrue(ProtectedAccessLauncher.withProtectedAccess(player, context) {
            assertTrue(events.publish(this, IfOverlayButton(component, 8, item, op)))
        })
        assertEquals(replacement, inventory[8])
        assertEquals(listOf(8), inventory.modifiedSlots.stream().toArray().toList())
        verify { launcher wasNot Called }
        verify { interactions wasNot Called }
    }

    private fun drag(selectedObj: Int?, targetSlot: Int, targetObj: Int?) {
        val items = Component(component.packed)
        assertTrue(events.publish(IfOverlayDrag(player, 8, selectedObj, targetSlot, targetObj, items, items)))
    }

    private fun assertRejectedDrag(vararg slots: Int) {
        assertEquals(replacement, inventory[8])
        assertEquals(slots.toList(), inventory.modifiedSlots.stream().toArray().toList())
        verify { launcher wasNot Called }
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun loadCache() {
            val revision = File("game.yml").useLines { lines ->
                lines.first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            }
            ServerCacheManager.init(revision).close()
        }
    }
}
