package org.rsmod.content.skills.sailing

import dev.openrune.definition.type.widget.IfEvent
import org.rsmod.api.player.output.UpdateInventory
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.sailing.SailingDockRow
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

/** What the boat selection interface was opened for (`sailing_boat_selection_type`). */
public enum class BoatSelectionMode(public val value: Int) {
    Customise(2),
    Board(3),
    Recover(5),
    Destroy(9),
    BankCargo(11),
}

/**
 * The boat selection interface (934): choosing which boat to board at a gangplank, customise at a
 * shipwright, recover, or have the crew bank the cargo of. As OSRS does, it sets the mode and the
 * dock's row, sends the bank and every cargo hold, opens as the main modal with script 8621,
 * and the client answers with a pause button on 934:5 whose subcomponent is the boat's slot.
 */
public object BoatSelection {
    public const val INTERFACE: String = "interface.sailing_boat_selection"
    private const val BOATS = "component.sailing_boat_selection:boats_click_layer"
    private const val MODE = "varbit.sailing_boat_selection_type"
    private const val CURRENT_DOCK = "varp.sailing_boat_selection_current_dock"
    private const val SCRIPT_INIT = 8621
    private const val SCRIPT_RESTORE_CHAT_INPUT = 2158

    /** Opens the selection and waits for a boat: its slot, or null if the choice isn't one. */
    public suspend fun ProtectedAccess.selectBoat(mode: BoatSelectionMode, port: SailingPort): Int? {
        VarPlayerIntMapSetter.set(player, MODE, mode.value)
        VarPlayerIntMapSetter.set(player, CURRENT_DOCK, dockRow(port))
        for (inventory in inventories(player)) {
            UpdateInventory.updateInvFull(player, inventory)
        }
        ifOpenMainModal(INTERFACE, colour = -1, transparency = -3)
        runClientScript(SCRIPT_INIT)
        ifSetEvents(BOATS, 1..PlayerBoats.MAX_BOATS, IfEvent.PauseButton, IfEvent.Op1)
        val input = pauseButton()
        ifClose()
        if (!input.isComponentType(BOATS) || input.subcomponent !in 1..PlayerBoats.MAX_BOATS) {
            return null
        }
        return input.subcomponent
    }

    /** Resets what opening set, once it closes by any route. */
    public fun reset(player: Player) {
        for (inventory in inventories(player)) {
            UpdateInventory.updateInvStopTransmit(player, inventory)
        }
        VarPlayerIntMapSetter.set(player, MODE, 0)
        VarPlayerIntMapSetter.set(player, CURRENT_DOCK, -1)
        player.runClientScript(SCRIPT_RESTORE_CHAT_INPUT)
    }

    /**
     * What the interface reads: the bank, whose coins count towards a recovery fee, and the hold of
     * every boat slot, owned or not.
     */
    private fun inventories(player: Player): List<Inventory> =
        listOf(player.invMap.getOrPut("inv.bank")) + (1..PlayerBoats.MAX_BOATS).map { CargoHold.inventory(player, it) }

    /** The port's `sailing_dock` row, which the interface marks as where the player is. */
    private fun dockRow(port: SailingPort): Int = SailingDockRow.all().firstOrNull { it.dockId == port.portId }?.rowId ?: -1
}
