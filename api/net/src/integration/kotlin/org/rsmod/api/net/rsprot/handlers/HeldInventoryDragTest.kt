package org.rsmod.api.net.rsprot.handlers

import dev.openrune.ServerCacheManager
import dev.openrune.types.aconverted.interf.IfButtonOp
import net.rsprot.protocol.game.incoming.buttons.IfButtonD
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.inv.HeldOpScript
import org.rsmod.api.inv.InvOpenScript
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

class HeldInventoryDragTest {
    @Test
    fun GameTestState.`matching drags swap occupied slots and accept both empty target ids`() =
        runInjectedGameTest(IfButtonDHandler::class, null, InvOpenScript::class, HeldOpScript::class) { handler ->
            player.ifOpenOverlay("interface.inventory", "component.toplevel_osrs_stretch:side3")
            val items = ServerCacheManager.fromComponent("component.inventory:items")
            val component = CombinedId(items.interfaceId, items.component)
            val salmon = checkNotNull(ServerCacheManager.getItem("obj.salmon"))
            val shark = checkNotNull(ServerCacheManager.getItem("obj.shark"))
            val blank = checkNotNull(ServerCacheManager.getItem("obj.blankobject"))
            val inventory = player.inv
            inventory.set(0, InvObj(salmon))
            inventory.set(1, InvObj(shark))

            // The client sends the item IDs from the redrawn inventory slots.
            client.queue(handler, IfButtonD(component, 0, shark.id, component, 1, salmon.id))
            advance()
            assertEquals(listOf(InvObj(shark), InvObj(salmon), null, null), inventory.objs.take(4))

            client.queue(handler, IfButtonD(component, 1, blank.id, component, 2, salmon.id))
            advance()
            assertEquals(listOf(InvObj(shark), null, InvObj(salmon), null), inventory.objs.take(4))

            client.queue(handler, IfButtonD(component, 2, -1, component, 3, salmon.id))
            advance()
            assertEquals(listOf(InvObj(shark), null, null, InvObj(salmon)), inventory.objs.take(4))
            assertEquals(2, inventory.occupiedSpace())
        }

    @Test
    fun GameTestState.`matching drop moves only the selected item to the ground`() =
        runInjectedGameTest(ObjRepository::class, null, InvOpenScript::class, HeldOpScript::class) { objects ->
            player.ifOpenOverlay("interface.inventory", "component.toplevel_osrs_stretch:side3")
            player.observerUUID = 1L
            val items = ServerCacheManager.fromComponent("component.inventory:items")
            val salmon = InvObj("obj.salmon")
            val shark = InvObj("obj.shark")
            player.inv.set(0, salmon)
            player.inv.set(1, shark)

            player.ifButton(items, comsub = 0, op = IfButtonOp.Op7, obj = salmon.id)
            advance()

            assertEquals(listOf(null, shark), player.inv.objs.take(2))
            assertEquals(1, objects.findAll(player.coords).filter { it.type == salmon.id }.sumOf { it.count })
        }
}
