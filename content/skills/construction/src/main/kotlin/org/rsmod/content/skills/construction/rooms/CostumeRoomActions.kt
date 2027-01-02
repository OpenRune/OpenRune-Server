package org.rsmod.content.skills.construction.rooms

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.config.refs.params
import org.rsmod.api.enums.CostumeEnums
import org.rsmod.api.invtx.invTransfer
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.UpdateInventory
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.construction.ConstructionCostumeUnitRow
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

private val Player.storesWholeSets by boolVarBit("varbit.poh_costumes_mode")
private var Player.treasureTier by intVarp("varp.poh_costumes_treasure_tier")
private var Player.shownCostumes by intVarp("varp.poh_costumes_shown")
private var Player.lastOfferedTier by intVarp("varp.if2")

class CostumeRoomActions
@Inject
constructor(private val pohInstance: PohInstance, private val locRepo: LocRepository) :
    PluginScript() {

    /** The furniture a player looks into, and which of its lists of costumes it shows. */
    private class OpenUnit(
        val row: ConstructionCostumeUnitRow,
        val tier: Int,
        val costumes: Int,
        val sets: List<CostumeSet>,
    )

    private val openUnits = HashMap<PlayerUid, OpenUnit>()
    private lateinit var costumeSets: Map<Int, List<CostumeSet>>

    override fun ScriptContext.startup() {
        val rows = ConstructionCostumeUnitRow.all()
        costumeSets = rows.flatMap { it.costumes }.distinct().associateWith(CostumeSets::of)
        for (row in rows) {
            for ((tier, closed) in row.unitsGamevals.withIndex()) bindUnit(row, tier, closed)
        }
        onIfClose("interface.poh_costumes") { openUnits.remove(player.uid) }
        onIfModalButton("component.poh_costumes:items") { clickList(it) }
        onIfModalButton("component.poh_costumes:tier") { chooseTreasure(it.op) }
        onIfModalButton("component.poh_costumes:depositall") { storeAll() }
        onIfModalButton("component.poh_costumes_side:items") { clickBackpack(it) }
    }

    private fun ScriptContext.bindUnit(row: ConstructionCostumeUnitRow, tier: Int, closed: String) {
        val opened = row.openedGamevals[tier]
        val search = PohLocResolver.requireLocId(opened, op = 1, action = "Search costumes")
        onProtectedEvent<LocEvents.Op1>(search) { search(row, tier) }
        if (opened == closed) return

        val open = PohLocResolver.requireLocId(closed, op = 1, action = "Open costumes")
        onProtectedEvent<LocEvents.Op1>(open) {
            swing(it.loc, opened, row.openAnimGameval, "synth.door_open")
            delay(2)
            search(row, tier)
        }
        val close = PohLocResolver.requireLocId(opened, op = 2, action = "Close costumes")
        onProtectedEvent<LocEvents.Op2>(close) {
            swing(it.loc, closed, row.closeAnimGameval, "synth.door_close")
        }
    }

    private fun ProtectedAccess.swing(loc: BoundLocInfo, into: String, seq: String, synth: String) {
        anim(seq)
        soundSynth(synth, delay = SOUND_DELAY)
        locRepo.change(loc, into, Int.MAX_VALUE)
    }

    private fun ProtectedAccess.search(row: ConstructionCostumeUnitRow, tier: Int) {
        val list = player.treasureTier.coerceAtMost(row.costumes.lastIndex)
        show(row, tier, row.costumes[list])
    }

    private fun ProtectedAccess.show(row: ConstructionCostumeUnitRow, tier: Int, costumes: Int) {
        val host = pohInstance.hostOf(player) ?: return
        val owner = host === player
        player.lastOfferedTier = if (row.costumes.size == 1) -1 else row.costumes.lastIndex
        if (owner) openForOwner() else ifOpenMainModal("interface.poh_costumes", -1, -2)
        ifSetEvents(
            "component.poh_costumes:items",
            0..LAST_LIST_SLOT,
            IfEvent.Op1,
            IfEvent.Op10,
        )
        openUnits[player.uid] = OpenUnit(row, tier, costumes, costumeSets.getValue(costumes))
        showStored(row)
        val scrollToTop = player.shownCostumes != costumes
        player.shownCostumes = costumes
        runClientScript(
            COSTUMES_INIT.asRSCM(RSCMType.CLIENTSCRIPT),
            costumes,
            if (owner) 1 else 0,
            if (scrollToTop) 1 else 0,
        )
    }

    private fun ProtectedAccess.openForOwner() {
        ifOpenMainSidePair("interface.poh_costumes", "interface.poh_costumes_side", -1, -2)
        interfaceInvInit(
            inv = inv,
            target = "component.poh_costumes_side:items",
            objRowCount = 4,
            objColCount = 7,
            op1 = "Store<col=ff9040>",
        )
        ifSetEvents(
            "component.poh_costumes_side:items",
            inv.indices,
            IfEvent.Op1,
            IfEvent.Op10,
        )
    }

    /** The window counts what is in the copy of `poh_costumes` it gets as another player's. */
    private fun ProtectedAccess.showStored(row: ConstructionCostumeUnitRow) {
        val stored = pohInstance.hostOf(player)?.costumeStorage(row) ?: return
        val display = player.invMap.getOrPut("inv.poh_costumes")
        display.fillNulls()
        for (slot in stored.indices) display.set(slot, stored[slot])
        UpdateInventory.updateInvFullOther(player, display)
    }

    private suspend fun ProtectedAccess.chooseTreasure(op: IfButtonOp) {
        val unit = openUnits[player.uid] ?: return
        val lists = unit.row.costumes
        val list =
            if (op == IfButtonOp.Op1) {
                ifClose()
                chooseTreasureTier(lists.map(::treasureName))
            } else {
                op.slot - FIRST_TREASURE_OP
            }
        val costumes = lists.getOrNull(list) ?: return
        player.treasureTier = list
        show(unit.row, unit.tier, costumes)
    }

    private suspend fun ProtectedAccess.chooseTreasureTier(names: List<String>): Int =
        when (names.size) {
            2 -> choice2(names[0], 0, names[1], 1, title = "Select an option")
            3 -> choice3(names[0], 0, names[1], 1, names[2], 2, title = "Select an option")
            // UNVERIFIED: how all six are offered, which is more than the chatbox holds
            else -> menu("Select an option", hotkeys = false, choices = names)
        }

    private fun treasureName(costumes: Int): String =
        CostumeEnums.costume_names
            .first { it.key.id == costumes }
            .value
            .orEmpty()
            .substringAfter(": ")
            .substringBefore(" rewards")

    private fun ProtectedAccess.clickList(button: IfModalButton) {
        val unit = openUnits[player.uid] ?: return
        val obj = button.obj
        if (button.op == IfButtonOp.Op10) {
            val shown = player.invMap.getOrPut("inv.poh_costumes")
            shown.indices.firstOrNull { shown[it]?.id == obj?.id }?.let { objExamine(shown, it) }
            return
        }
        if (!pohInstance.isOwner(player)) return
        val storage = player.costumeStorage(unit.row)
        if (obj != null) {
            if (obj.internalName !in storage) return
            if (!moveOne(storage, inv, obj.id)) {
                mes("Your inventory is too full to take it.")
                return
            }
        } else if (button.comsub % LINE_SIZE == 0) {
            val set = unit.sets.getOrNull(button.comsub / LINE_SIZE) ?: return
            val stored = set.storedIn(storage)
            if (stored.isEmpty()) return
            if (stored.count { moveOne(storage, inv, it.id) } == 0) {
                mes("You don't have enough inventory space to take anything.")
                return
            }
        }
        showStored(unit.row)
    }

    private fun ProtectedAccess.clickBackpack(button: IfModalButton) {
        if (button.op == IfButtonOp.Op10) {
            objExamine(inv, button.comsub)
            return
        }
        val unit = openUnits[player.uid] ?: return
        val obj = button.obj ?: return
        val set = unit.sets.firstOrNull { set -> set.pieces.any { it.id == obj.id } }
        if (set == null) {
            mes("That item does not belong in here.")
            return
        }
        val storage = player.costumeStorage(unit.row)
        if (!unit.hasRoomFor(set, storage)) {
            if (set.isHooded) {
                mes("You'll need a better cape rack to store capes of accomplishment.")
            } else {
                // UNVERIFIED: wording
                mes("The ${unit.row.container} can't hold any more sets.")
            }
            return
        }
        val stored = store(if (player.storesWholeSets) set.pieces else listOf(obj), storage)
        if (stored.isEmpty()) return
        soundSynth(stored.first().param(params.equipment_sound))
        showStored(unit.row)
    }

    private suspend fun ProtectedAccess.storeAll() {
        val unit = openUnits[player.uid] ?: return
        if (!pohInstance.isOwner(player)) return
        ifClose()
        mesboxNp("Searching...")
        anim("seq.human_pickuptable")
        val storage = player.costumeStorage(unit.row)
        var storedSets = 0
        for (set in unit.sets) {
            if (!unit.hasRoomFor(set, storage)) continue
            val stored = store(set.pieces, storage)
            if (stored.isEmpty()) continue
            soundSynth(stored.first().param(params.equipment_sound), delay = SOUND_DELAY)
            if (++storedSets % SETS_PER_TICK == 0) delay(1)
        }
        delay(2)
        if (storedSets == 0) mesbox("Your items do not belong in here.") else delay(1)
        show(unit.row, unit.tier, unit.costumes)
    }

    private fun OpenUnit.hasRoomFor(set: CostumeSet, storage: Inventory): Boolean {
        val limit = row.limits[tier]
        val isLimited = set.isHooded || !row.limitsOnlyHooded
        if (limit == NO_LIMIT || !isLimited || set.storedIn(storage).isNotEmpty()) return true
        val limited = sets.filter { it.isHooded || !row.limitsOnlyHooded }
        return limited.count { it.storedIn(storage).isNotEmpty() } < limit
    }

    /** Puts one of each of [pieces] into [storage] that is not in there yet. */
    internal fun ProtectedAccess.store(
        pieces: List<ItemServerType>,
        storage: Inventory,
    ): List<ItemServerType> =
        pieces.filter { it.internalName !in storage && moveOne(inv, storage, it.id) }

    internal fun ProtectedAccess.moveOne(from: Inventory, into: Inventory, objId: Int): Boolean {
        val slot = from.indices.firstOrNull { from[it]?.id == objId } ?: return false
        return player
            .invTransfer(from = from, fromSlot = slot, count = 1, into = into, strict = true)
            .success
    }

    private companion object {
        const val COSTUMES_INIT = "clientscript.[clientscript,poh_costumes_init]"
        const val LINE_SIZE = 44
        const val LAST_LIST_SLOT = 8191
        const val FIRST_TREASURE_OP = 2
        const val NO_LIMIT = -1
        const val SOUND_DELAY = 15
        const val SETS_PER_TICK = 4
    }
}
