@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.util.UncheckedType
import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.sound.SynthSound
import org.rsmod.api.player.output.UpdateInventory
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatFacilities
import org.rsmod.content.skills.sailing.BoatNames
import org.rsmod.content.skills.sailing.BoatType
import org.rsmod.content.skills.sailing.CargoHold
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.Tool
import org.rsmod.content.skills.sailing.porttasks.PortTaskCargo
import org.rsmod.content.skills.sailing.porttasks.PortTasks
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * A boat's cargo hold: Open shows the hold beside the inventory, Deposit-all stores everything it
 * takes without opening it. Item ops withdraw or deposit 1, 5, 10, X or All, with op 1 using the
 * quantity chosen by the buttons; the deposit buttons store everything, cargo or salvage. The
 * hold is sent as another's inventory (its id plus 32768), which the cache's scripts read, and
 */
class CargoHoldScript @Inject constructor(private val boats: SailingBoats) : PluginScript() {
    override fun ScriptContext.startup() {
        val holds =
            BoatType.entries
                .flatMap { type -> BoatFacilities.hotspots(type).flatMap { it.allowed } }
                .filter { it.isCargoHold }
                .map { it.loc }
                .toSet()
        for (hold in holds) {
            val type = checkNotNull(ServerCacheManager.getObject(hold))
            onOpLoc1(type) { SailingScript.run { leaveHelmFor(boats.boatAboard(player)) }; open() }
            onOpLoc2(type) { SailingScript.run { leaveHelmFor(boats.boatAboard(player)) }; depositAll(Category.Everything) }
        }

        onIfModalButton("component.sailing_boat_cargohold:items") { withdraw(it) }
        onIfModalButton("component.sailing_boat_cargohold_side:items") { deposit(it) }
        onIfModalButton("component.sailing_boat_cargohold:tools") { takeTool(it.comsub) }
        onIfModalButton("component.sailing_boat_cargohold:depositall_inventory") { depositAll(Category.Everything) }
        onIfModalButton("component.sailing_boat_cargohold:depositall_cargo") { depositAll(Category.Cargo) }
        onIfModalButton("component.sailing_boat_cargohold:depositall_salvage") { depositAll(Category.Salvage) }
        onIfModalButton("component.sailing_boat_cargohold:toggle_stacks") {
            player.setVarbit(DRAW_STACKED, 1 - player.vars[DRAW_STACKED])
        }
        onIfModalButton("component.sailing_boat_cargohold_side:dismiss") { player.setVarbit(WARNING_DISMISSED, 1) }
        for ((button, mode) in QUANTITY_BUTTONS) {
            onIfModalButton("component.sailing_boat_cargohold:$button") { player.setVarbit(QUANTITY_MODE, mode) }
        }
        onIfClose("interface.sailing_boat_cargohold") {
            val boat = boats.boatAboard(player) ?: return@onIfClose
            UpdateInventory.updateInvStopTransmitOther(player, CargoHold.inventory(boat.owner, boat.slot))
        }
    }

    /** The boat the player stands on, if it has a cargo hold (not in the shipyard, where it only shows Modify). */
    private fun ProtectedAccess.holdBoat(): Boat? {
        val boat = boats.boatAboard(player) ?: return null
        return boat.takeIf { !it.inShipyard && capacity(it) > 0 }
    }

    private fun capacity(boat: Boat): Int = BoatFacilities.cargoCapacity(boat.owner, boat.slot, boat.type)

    private fun hold(boat: Boat): Inventory = CargoHold.inventory(boat.owner, boat.slot)

    private fun ProtectedAccess.open() {
        val boat = holdBoat() ?: return
        val hold = hold(boat)
        player.setVarbit(INV_VARP, hold.type.id)
        refresh(boat)
        sound(SOUND_OPEN)
        runClientScript(SCRIPT_MODAL_BACKGROUND, -1, -1)
        ifOpenMainSidePair("interface.sailing_boat_cargohold", "interface.sailing_boat_cargohold_side")
        ifSetEvents("component.sailing_boat_cargohold:items", 0..HOLD_GRID_SLOTS, *ITEM_EVENTS)
        ifSetEvents("component.sailing_boat_cargohold_side:items", 0..27, *ITEM_EVENTS)
        ifSetEvents("component.sailing_boat_cargohold:tools", 0..4, IfEvent.Op1)
        ifSetText("component.sailing_boat_cargohold:capacity", capacity(boat).toString())
        runClientScript(
            SCRIPT_STEELBORDER,
            "component.sailing_boat_cargohold:frame".asRSCM(RSCMType.COMPONENT),
            "Cargo Hold: ${BoatNames.of(boat.owner, boat.slot)}",
        )
    }

    /** Sends the hold, and which inventory slots its side panel lets the player deposit. */
    private fun ProtectedAccess.refresh(boat: Boat) {
        UpdateInventory.updateInvFullOther(player, hold(boat))
        var whitelist = 0
        for (slot in inv.indices) {
            val obj = inv[slot] ?: continue
            if (CargoHold.isStorable(obj.id) || Tool.of(obj.id)?.isDepositable(player) == true) {
                whitelist = whitelist or (1 shl slot)
            }
        }
        player.setVarbit(WHITELIST_VARP, whitelist)
    }

    private suspend fun ProtectedAccess.withdraw(event: IfModalButton) {
        val boat = holdBoat() ?: return
        val hold = hold(boat)
        val obj = hold[event.comsub] ?: return
        if (event.op == IfButtonOp.Op10) {
            objExamine(hold, event.comsub)
            return
        }
        if (PortTasks.isCrate(obj.id)) {
            withdrawCrate(boat, event.comsub, obj.id)
            return
        }
        val count = amount(event.op) ?: return
        val taken = CargoHold.take(hold, event.comsub, inv, count)
        if (taken == 0 && count > 0 && obj.count > 0) {
            mes("You don't have enough inventory space.")
        }
        refresh(boat)
    }

    /**
     * A courier crate comes out into the player's hands, one at a time, and the hold closes
     *.
     */
    private fun ProtectedAccess.withdrawCrate(boat: Boat, slot: Int, crate: Int) {
        if (PortTasks.heldCrate(player) != null || !PortTaskCargo.handsFree(player)) {
            mes("You cannot pick up any cargo as your hands are full.")
            return
        }
        val hold = hold(boat)
        val obj = hold[slot]?.takeIf { it.id == crate } ?: return
        hold[slot] = if (obj.count > 1) InvObj(crate, obj.count - 1) else null
        val taskSlot = PortTasks.slots(player).indexOfFirst { it?.task?.crate == crate }
        ifClose()
        anim(SEQ_PICKUP)
        for (sound in SOUNDS_TAKE_CRATE) {
            sound(sound)
        }
        PortTaskCargo.carry(player, crate, taskSlot)
    }

    private suspend fun ProtectedAccess.deposit(event: IfModalButton) {
        val boat = holdBoat() ?: return
        val obj = inv[event.comsub] ?: return
        if (event.op == IfButtonOp.Op10) {
            objExamine(inv, event.comsub)
            return
        }
        val tool = Tool.of(obj.id)
        if (tool != null && tool.isDepositable(player)) {
            invDel(inv, objName(obj.id), 1, slot = event.comsub)
            refresh(boat)
            return
        }
        if (!CargoHold.isStorable(obj.id)) {
            mes(CANNOT_STORE)
            return
        }
        val count = amount(event.op) ?: return
        val wanted = minOf(count, held(obj.id))
        if (CargoHold.store(hold(boat), capacity(boat), inv, obj.id, wanted) < wanted) {
            mes(HOLD_FULL)
        }
        refresh(boat)
    }

    /** The deposit buttons, and the hold's Deposit-all: everything it takes, or one category. */
    private fun ProtectedAccess.depositAll(category: Category) {
        val boat = holdBoat() ?: return
        val ids =
            inv.indices
                .mapNotNull { inv[it]?.id }
                .distinct()
                .filter {
                    (CargoHold.isStorable(it) || category == Category.Everything && Tool.of(it)?.isDepositable(player) == true) &&
                        category.matches(it)
                }
        if (ids.isEmpty()) {
            sound(SOUND_NOTHING)
            mes(category.nothing)
            return
        }
        for (id in ids) {
            val held = held(id)
            if (Tool.of(id)?.isDepositable(player) == true) {
                invDel(inv, objName(id), held)
                continue
            }
            if (CargoHold.store(hold(boat), capacity(boat), inv, id, held) < held) {
                mes(HOLD_FULL)
                break
            }
        }
        sound(SOUND_DEPOSIT_ALL)
        refresh(boat)
    }

    /**
     * Takes a tool from the tools compartment: refused while the player already keeps it (all of
     * it, for diving gear) in the inventory or the bank, or without room for what's missing.
     */
    private fun ProtectedAccess.takeTool(slot: Int) {
        holdBoat() ?: return
        val tool = Tool.at(slot) ?: return
        if (!tool.isUnlocked(player)) {
            return
        }
        if (tool == Tool.CurrentDuck) {
            val remaining = CurrentDuckScript.remainingSeconds(player)
            if (remaining > 0) {
                mes(
                    "You have a current duck out at sea. Either find it or wait $remaining seconds to collect " +
                        "another."
                )
                return
            }
        }
        val missing =
            if (tool.give.size == 1) {
                tool.give.takeIf { tool.accept.none { it in inv || it in worn || it in bank } }.orEmpty()
            } else {
                tool.give.filter { it !in inv && it !in worn && it !in bank }
            }
        if (missing.isEmpty()) {
            sound(SOUND_NOTHING)
            val where = if (tool.accept.any { it in inv || it in worn }) "inventory" else "bank"
            mes("You already have ${tool.text} in your $where.")
            return
        }
        if (inv.freeSpace() < missing.size) {
            sound(SOUND_NOTHING)
            val slots = if (missing.size == 1) "one free slot" else "two free slots"
            mes("You need $slots to take ${tool.text} from the tools compartment.")
            return
        }
        for (part in missing) {
            invAdd(inv, part)
        }
        mes("You collect ${tool.text} from the tools compartment.")
        sound(SOUND_TOOL)
        holdBoat()?.let { refresh(it) }
    }

    private fun objName(objId: Int): String = RSCM.getReverseMapping(RSCMType.OBJ, objId)

    /**
     * The amount an item op moves: op 1 the selected quantity, ops 2 to 6 are 1, 5, 10, X and
     * All. Null when the X prompt is dismissed.
     */
    private suspend fun ProtectedAccess.amount(op: IfButtonOp): Int? =
        when (op) {
            IfButtonOp.Op1 ->
                when (player.vars[QUANTITY_MODE]) {
                    1 -> 5
                    4 -> 10
                    2 -> Int.MAX_VALUE
                    3 -> countDialog().takeIf { it > 0 }
                    else -> 1
                }
            IfButtonOp.Op2 -> 1
            IfButtonOp.Op3 -> 5
            IfButtonOp.Op4 -> 10
            IfButtonOp.Op5 -> countDialog().takeIf { it > 0 }
            IfButtonOp.Op6 -> Int.MAX_VALUE
            else -> null
        }

    private fun ProtectedAccess.held(objId: Int): Int = inv.indices.sumOf { slot -> inv[slot]?.takeIf { it.id == objId }?.count ?: 0 }

    private fun ProtectedAccess.sound(synth: Int) {
        player.client.write(SynthSound(synth, 1, 0))
    }

    /**
     * What the deposit buttons store, by the item's cache category: port task cargo crates
     * (category 2294) or salvage (2296).
     */
    private enum class Category(val nothing: String, private val category: Int?) {
        Everything("You have nothing suitable to deposit.", null),
        Cargo("You have no cargo to deposit.", 2294),
        Salvage("You have no salvage to deposit.", 2296);

        fun matches(objId: Int): Boolean = category == null || ServerCacheManager.getItem(objId)?.category == category
    }

    /** Sets a varp or varbit by name and sends it to the client. */
    private fun Player.setVarbit(name: String, value: Int) {
        VarPlayerIntMapSetter.set(this, name, value)
    }

    private companion object {
        const val INV_VARP = "varp.sailing_boat_cargohold_inv"
        const val WHITELIST_VARP = "varp.sailing_boat_cargohold_side_whitelist"
        const val QUANTITY_MODE = "varbit.depositbox_mode"
        const val WARNING_DISMISSED = "varbit.sailing_boat_cargohold_warning_dismissed"
        const val DRAW_STACKED = "varbit.cargo_hold_draw_stacked"

        /** The 1, 5, 10, X and All buttons, and the `depositbox_mode` each sets. */
        val QUANTITY_BUTTONS = listOf("1" to 0, "5" to 1, "10" to 4, "x" to 3, "all" to 2)

        val ITEM_EVENTS =
            arrayOf(
                IfEvent.Op1,
                IfEvent.Op2,
                IfEvent.Op3,
                IfEvent.Op4,
                IfEvent.Op5,
                IfEvent.Op6,
                IfEvent.Op10,
            )

        const val HOLD_GRID_SLOTS = 239
        const val SCRIPT_MODAL_BACKGROUND = 917
        const val SCRIPT_STEELBORDER = 227
        const val SOUND_OPEN = 10907
        const val SOUND_DEPOSIT_ALL = 10905
        const val SOUND_NOTHING = 2277
        const val SOUND_TOOL = 2582
        val SOUNDS_TAKE_CRATE = intArrayOf(10903, 10908)
        const val SEQ_PICKUP = "seq.human_pickuptable"

        const val CANNOT_STORE = "The cargo hold cannot store that item."
        const val HOLD_FULL = "Your cargo hold is full."
    }
}
