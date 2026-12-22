package org.rsmod.content.skills.construction.rooms

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.EnumHelper
import org.rsmod.api.invtx.invTransfer
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.UpdateInventory
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfOpen
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.construction.ConstructionCostumeUnitRow
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CostumeRoomActions : PluginScript() {

    private val activeUnit = HashMap<Int, ConstructionCostumeUnitRow>()

    override fun ScriptContext.startup() {
        for (row in ConstructionCostumeUnitRow.all()) {
            for (id in PohLocResolver.resolveLocIds(row.locPrefix)) {
                onProtectedEvent<LocEvents.Op1>(id) { openCostumeUnit(row) }
            }
        }

        onIfOpen("interface.poh_costumes") {
            val row = activeUnit[player.slotId] ?: return@onIfOpen
            player.renderCostumeUnit(row)
        }
        onIfClose("interface.poh_costumes") {
            activeUnit.remove(player.slotId)
            player.onCostumeUnitClose()
        }
        onIfModalButton("component.poh_costumes:items") { it.obj?.let { obj -> gridToggle(obj) } }
        onIfModalButton("component.poh_costumes_side:items") { it.obj?.let { obj -> deposit(obj) } }
        onIfModalButton("component.inventory:items") { it.obj?.let { obj -> deposit(obj) } }
        onIfModalButton("component.poh_costumes:depositall") { depositAll() }
    }

    private fun ProtectedAccess.openCostumeUnit(row: ConstructionCostumeUnitRow) {
        activeUnit[player.slotId] = row
        copyBackingToDisplay(row)
        ifOpenMainSidePair("interface.poh_costumes", "interface.poh_costumes_side", -1, -2)
        interfaceInvInit(
            inv = inv,
            target = "component.poh_costumes_side:items",
            objRowCount = 4,
            objColCount = 7,
            op1 = "Store<col=ff9040>",
        )
        ifSetEvents(
            "component.poh_costumes:items",
            0..8191,
            IfEvent.Op1,
            IfEvent.Op2,
            IfEvent.Op3,
            IfEvent.Op4,
            IfEvent.Op5,
            IfEvent.Op10,
        )
        ifSetEvents(
            "component.poh_costumes_side:items",
            inv.indices,
            IfEvent.Op1,
            IfEvent.Op2,
            IfEvent.Op3,
            IfEvent.Op4,
            IfEvent.Op5,
            IfEvent.Op10,
        )
    }

    private fun enumValuesInt(enumId: Int): List<Int> {
        val enum = runCatching { EnumHelper.of(enumId) }.getOrNull() ?: return emptyList()
        return enum.enum.values.values.mapNotNull { (it as? Number)?.toInt() }
    }

    private fun enumMapInt(enumId: Int): Map<Int, Int> {
        val enum = runCatching { EnumHelper.of(enumId) }.getOrNull() ?: return emptyMap()
        val out = HashMap<Int, Int>()
        for ((k, v) in enum.enum.values) {
            val key = (k as? Number)?.toInt() ?: continue
            val value = (v as? Number)?.toInt() ?: continue
            out[key] = value
        }
        return out
    }

    private fun storableObjIds(row: ConstructionCostumeUnitRow): Set<Int> {
        val pieces3077 = enumMapInt(3077)
        val alt3304 = enumMapInt(3304)
        val alt3303 = enumMapInt(3303)
        val result = HashSet<Int>()
        for (displayId in enumValuesInt(row.itemSetEnum.toInt())) {
            val pieceIds = pieces3077[displayId]?.let { enumValuesInt(it) } ?: listOf(displayId)
            for (piece in pieceIds) {
                result += piece
                alt3304[piece]?.let { result += enumValuesInt(it) }
                alt3303[piece]?.let { result += it }
            }
        }
        return result
    }

    private fun ProtectedAccess.deposit(obj: ItemServerType) {
        val row = activeUnit[player.slotId] ?: return
        if (obj.id !in storableObjIds(row)) {
            mes("You can't store that here.")
            return
        }
        val backing = player.invMap.getOrPut(row.backingInv)
        val name = obj.internalName
        if (inv.count(name) <= 0) {
            return
        }
        if (backing.count(name) > 0) {
            return
        }
        if (!moveOne(inv, backing, obj.id)) {
            mes("There isn't enough space to store that.")
            return
        }
        copyBackingToDisplay(row)
        player.renderCostumeUnit(row)
    }

    private fun ProtectedAccess.gridToggle(obj: ItemServerType) {
        val row = activeUnit[player.slotId] ?: return
        val backing = player.invMap.getOrPut(row.backingInv)
        if (backing.count(obj.internalName) > 0) withdraw(obj) else deposit(obj)
    }

    private fun ProtectedAccess.withdraw(obj: ItemServerType) {
        val row = activeUnit[player.slotId] ?: return
        val backing = player.invMap.getOrPut(row.backingInv)
        val name = obj.internalName
        if (backing.count(name) <= 0) {
            return
        }
        if (!moveOne(backing, inv, obj.id)) {
            mes("You don't have enough inventory space to take that.")
            return
        }
        copyBackingToDisplay(row)
        player.renderCostumeUnit(row)
    }

    private fun ProtectedAccess.depositAll() {
        val row = activeUnit[player.slotId] ?: return
        val storable = storableObjIds(row)
        val backing = player.invMap.getOrPut(row.backingInv)
        var changed = false
        for (slot in inv.indices) {
            val item = inv[slot] ?: continue
            if (item.id !in storable) {
                continue
            }
            if (backing.count(getInvObj(item).internalName) > 0) {
                continue
            }
            if (!moveOne(inv, backing, item.id, fromSlot = slot)) {
                mes("There isn't enough space to store that.")
                break
            }
            changed = true
        }
        if (changed) {
            copyBackingToDisplay(row)
            player.renderCostumeUnit(row)
        }
    }

    /**
     * Moves exactly one of [objId] between two inventories as a single strict transaction, so a
     * destination with no room leaves the item where it was rather than consuming it.
     */
    internal fun ProtectedAccess.moveOne(
        from: Inventory,
        into: Inventory,
        objId: Int,
        fromSlot: Int? = null,
    ): Boolean {
        val slot = fromSlot ?: from.indices.firstOrNull { from[it]?.id == objId } ?: return false
        return player.invTransfer(from = from, fromSlot = slot, count = 1, into = into, strict = true)
            .success
    }

    private fun ProtectedAccess.copyBackingToDisplay(row: ConstructionCostumeUnitRow) {
        val backing = player.invMap.getOrPut(row.backingInv)
        val display = player.invMap.getOrPut("inv.poh_costumes")
        display.fillNulls()
        for (slot in backing.indices) {
            val obj = backing[slot] ?: continue
            if (slot < display.size) display[slot] = obj
        }
    }

    private fun Player.renderCostumeUnit(row: ConstructionCostumeUnitRow) {
        val display = invMap.getOrPut("inv.poh_costumes")
        val enumId = row.itemSetEnum.toInt()

        startInvTransmit(display)
        startInvTransmit(inv)
        UpdateInventory.updateInvFull(this, display)

        runClientScript(CS2_COSTUMES_INIT, enumId, 1, 1)
    }

    private fun Player.onCostumeUnitClose() {
        val display = invMap.getOrPut("inv.poh_costumes")
        stopInvTransmit(display)
    }

    private companion object {
        private val CS2_COSTUMES_INIT: Int by lazy {
            "clientscript.[clientscript,poh_costumes_init]".asRSCM(RSCMType.CLIENTSCRIPT)
        }
    }
}
