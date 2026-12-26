package org.rsmod.api.inv

import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.player.interact.HeldInteractions
import org.rsmod.api.player.output.UpdateInventory.resendSlot
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.ui.IfOverlayButton
import org.rsmod.api.player.ui.IfOverlayDrag
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onIfOverlayDrag
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.HeldOp
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class HeldOpScript
@Inject
internal constructor(
    private val eventBus: EventBus,
    private val interactions: HeldInteractions,
    private val protectedAccess: ProtectedAccessLauncher,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onIfOverlayButton("component.inventory:items") { opHeldButton(it) }
        onIfOverlayDrag("component.inventory:items") { dragHeldButton() }
    }

    private suspend fun ProtectedAccess.opHeldButton(event: IfOverlayButton) {
        val slot = event.comsub
        val expectedId = event.obj?.id
        val inventory = player.inv
        if (slot !in inventory.indices || !inventory.matchesHeldItem(slot, expectedId)) {
            return
        }
        if (event.op == IfButtonOp.Op10) {
            interactions.examine(player, inventory, slot)
            return
        }
        val heldOp = event.op.toHeldOp() ?: throw IllegalStateException("Op not supported: $event")
        player.opHeld(slot, expectedId, heldOp)
    }

    private fun Player.opHeld(invSlot: Int, expectedId: Int?, op: HeldOp) {
        ifClose(eventBus)
        if (isAccessProtected) {
            resendSlot(inv, 0)
            return
        }
        protectedAccess.launch(this) {
            clearPendingAction()
            if (inv.matchesHeldItem(invSlot, expectedId)) {
                interactions.interact(this, inv, invSlot, op)
            }
        }
    }

    private fun Inventory.matchesHeldItem(slot: Int, expectedId: Int?): Boolean {
        if (expectedId != null && this[slot]?.id == expectedId) {
            return true
        }
        resendSlot(this, slot)
        return false
    }

    private fun IfOverlayDrag.dragHeldButton() {
        val fromSlot = selectedSlot ?: return
        val intoSlot = targetSlot ?: return
        val inventory = player.inv
        if (fromSlot !in inventory.indices || intoSlot !in inventory.indices ||
            !matchesDrag(inventory, fromSlot, intoSlot)
        ) {
            return
        }
        player.ifClose(eventBus)
        if (player.isAccessProtected) {
            resendSlot(inventory, 0)
            return
        }
        protectedAccess.launch(player) {
            if (matchesDrag(inventory, fromSlot, intoSlot)) {
                invMoveToSlot(inventory, inventory, fromSlot, intoSlot)
            }
        }
    }

    private fun IfOverlayDrag.matchesDrag(inventory: Inventory, fromSlot: Int, intoSlot: Int): Boolean {
        // The inventory drag script swaps the displayed items before the client sends the packet.
        if (targetObj != null && inventory[fromSlot]?.id == targetObj &&
            inventory[intoSlot]?.id == selectedObj
        ) {
            return true
        }
        resendSlot(inventory, fromSlot)
        resendSlot(inventory, intoSlot)
        return false
    }

    private fun IfButtonOp.toHeldOp(): HeldOp? =
        when (this) {
            IfButtonOp.Op2 -> HeldOp.Op1
            IfButtonOp.Op3 -> HeldOp.Op2
            IfButtonOp.Op4 -> HeldOp.Op3
            IfButtonOp.Op6 -> HeldOp.Op4
            IfButtonOp.Op7 -> HeldOp.Op5
            else -> null
        }
}
