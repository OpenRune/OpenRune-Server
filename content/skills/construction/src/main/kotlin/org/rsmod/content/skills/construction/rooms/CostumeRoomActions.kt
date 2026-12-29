package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import org.rsmod.api.enums.CostumeEnums
import org.rsmod.api.invtx.invTransfer
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.UpdateInventory
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfOpen
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.construction.ConstructionCostumeUnitRow
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CostumeRoomActions @Inject constructor(private val pohInstance: PohInstance) : PluginScript() {

    /** The chest a player looks into, and which of its lists of costumes they picked. */
    private class OpenUnit(val storage: String, val costumes: Int)

    private val openUnits = HashMap<PlayerUid, OpenUnit>()
    private val storable = HashMap<Int, Set<Int>>()

    override fun ScriptContext.startup() {
        for (row in ConstructionCostumeUnitRow.all()) {
            for (costumes in row.costumes) storable[costumes] = storableObjs(costumes)
            for (unit in row.unitsGamevals) {
                val id = PohLocResolver.requireLocId(unit, op = 1, action = "Open costume storage")
                onProtectedEvent<LocEvents.Op1>(id) { chooseCostumes(row) }
            }
        }

        onIfOpen("interface.poh_costumes") {
            val unit = openUnits[player.uid] ?: return@onIfOpen
            player.showStored(unit)
            player.runClientScript(CS2_COSTUMES_INIT, unit.costumes, 1, 1)
        }
        onIfClose("interface.poh_costumes") { openUnits.remove(player.uid) }
        onIfModalButton("component.poh_costumes:items") { it.obj?.let { obj -> gridToggle(obj) } }
        onIfModalButton("component.poh_costumes_side:items") { it.obj?.let { obj -> deposit(obj) } }
        onIfModalButton("component.inventory:items") { it.obj?.let { obj -> deposit(obj) } }
        onIfModalButton("component.poh_costumes:depositall") { depositAll() }
    }

    private suspend fun ProtectedAccess.chooseCostumes(row: ConstructionCostumeUnitRow) {
        if (!pohInstance.isOwner(player)) {
            // UNVERIFIED: wording
            mes("Only the house owner can use that.")
            return
        }
        val storage = checkNotNull(ServerCacheManager.getInventory(row.storage)).gameval
        val picked =
            if (row.costumes.size == 1) {
                0
            } else {
                // UNVERIFIED: how the tiers are offered
                menu("Select a tier", hotkeys = true, choices = row.costumes.map(::nameOf))
            }
        val costumes = row.costumes.getOrNull(picked) ?: return
        openCostumeUnit(OpenUnit(storage, costumes))
    }

    private fun nameOf(costumes: Int): String =
        CostumeEnums.costume_names.first { it.key.id == costumes }.value.orEmpty()

    private fun ProtectedAccess.openCostumeUnit(unit: OpenUnit) {
        openUnits[player.uid] = unit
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

    /** Every piece of the sets in [costumes], in all the versions the cache lists for it. */
    internal fun storableObjs(costumes: Int): Set<Int> = buildSet {
        for (shown in enum<Int, ItemServerType>(costumes).values.filterNotNull()) {
            val pieces = CostumeEnums.costume_sets[shown]?.values ?: listOf(shown)
            for (piece in pieces.filterNotNull()) {
                add(piece.id)
                CostumeEnums.costume_variants[piece]?.values?.forEach { if (it != null) add(it.id) }
                CostumeEnums.costume_skirts[piece]?.let { add(it.id) }
            }
        }
    }

    private fun ProtectedAccess.deposit(obj: ItemServerType) {
        val unit = openUnits[player.uid] ?: return
        if (obj.id !in storable.getValue(unit.costumes)) {
            mes("You can't store that here.")
            return
        }
        val backing = player.invMap.getOrPut(unit.storage)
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
        player.showStored(unit)
    }

    private fun ProtectedAccess.gridToggle(obj: ItemServerType) {
        val unit = openUnits[player.uid] ?: return
        val backing = player.invMap.getOrPut(unit.storage)
        if (backing.count(obj.internalName) > 0) withdraw(obj) else deposit(obj)
    }

    private fun ProtectedAccess.withdraw(obj: ItemServerType) {
        val unit = openUnits[player.uid] ?: return
        val backing = player.invMap.getOrPut(unit.storage)
        val name = obj.internalName
        if (backing.count(name) <= 0) {
            return
        }
        if (!moveOne(backing, inv, obj.id)) {
            mes("You don't have enough inventory space to take that.")
            return
        }
        player.showStored(unit)
    }

    private fun ProtectedAccess.depositAll() {
        val unit = openUnits[player.uid] ?: return
        val storable = storable.getValue(unit.costumes)
        val backing = player.invMap.getOrPut(unit.storage)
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
            player.showStored(unit)
        }
    }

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

    /** The window counts what is stored in the copy of `poh_costumes` it gets as another player's. */
    private fun Player.showStored(unit: OpenUnit) {
        val stored = invMap.getOrPut(unit.storage)
        val display = invMap.getOrPut("inv.poh_costumes")
        display.fillNulls()
        for (slot in stored.indices) display[slot] = stored[slot]
        UpdateInventory.updateInvFullOther(this, display)
    }

    private companion object {
        private val CS2_COSTUMES_INIT: Int by lazy {
            "clientscript.[clientscript,poh_costumes_init]".asRSCM(RSCMType.CLIENTSCRIPT)
        }
    }
}
