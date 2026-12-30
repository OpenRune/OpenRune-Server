package org.rsmod.content.raids.cox.rooms

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import org.rsmod.api.player.ironman.IronmanRestrictions
import org.rsmod.api.player.ironman.isSoloIronman
import org.rsmod.api.player.ironman.isUltimateIronman
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.player.stat.constructionLvl
import org.rsmod.api.player.stopInvTransmit
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc5
import org.rsmod.content.interfaces.bank.BankTab
import org.rsmod.content.interfaces.bank.scripts.BankInvScript
import org.rsmod.content.interfaces.bank.selectedTab
import org.rsmod.content.raids.cox.layout.CoxMap
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxStorage
import org.rsmod.content.raids.cox.raid.CoxStorage.coxPrivateStore
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.type.getInvObj
import org.rsmod.game.type.getOrNull
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.objtx.isOk
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The storage units (see [CoxStorage]). Cache interfaces raids_storage_private (271), _shared
 * (550) and _side (551): the private list draws inventory 583 slot by slot, the shared list one
 * entry per row of enum 1666 counting inventory 582, and both put Withdraw, -5, -10, -All, -X and
 * Examine on ops 1-5 and 10; the side panel donates on the same ops. Ops on the units: tiny
 * Private, Build; others Shared, Private, Upgrade; massive no Upgrade; the mountain's unit only
 * Private. The build menu is the POH creation menu, one row a tier.
 */
class CoxStorageScript
@Inject
constructor(private val raids: CoxRaids, private val bankInv: BankInvScript) : PluginScript() {
    private val sharedItems: List<String> =
        enum<Int, ItemServerType>(SHARED_ITEMS_ENUM).let { rows ->
            rows.keys.sorted().map { rows[it]?.internalName ?: "" }
        }

    override fun ScriptContext.startup() {
        for ((index, tier) in CoxStorage.TIERS.withIndex()) {
            onOpLoc2(tier.loc) { openPrivate() }
            if (index > 0) onOpLoc1(tier.loc) { openShared() }
            if (index < CoxStorage.TIERS.lastIndex) onOpLoc5(tier.loc) { build() }
        }
        onOpLoc2(MOUNTAIN_UNIT) { openPrivate() }

        onIfClose(PRIVATE_INTERFACE) { player.stopInvTransmit(player.coxPrivateStore) }
        onIfClose(SHARED_INTERFACE) { player.invMap[CoxStorage.SHARED_STORE]?.let(player::stopInvTransmit) }

        onIfModalButton("component.raids_storage_private:items") { withdrawPrivate(it) }
        onIfModalButton("component.raids_storage_shared:items") { withdrawShared(it) }
        onIfModalButton("component.raids_storage_side:items") { deposit(it) }
        onIfModalButton("component.raids_storage_side:dismiss") {
            VarPlayerIntMapSetter.set(player, WARNING_DISMISSED, 1)
        }
        onIfModalButton("component.raids_storage_private:withdraw") { withdrawAll() }
        onIfModalButton("component.raids_storage_private:bank") { depositOrBankAll() }
        onIfModalButton("component.raids_storage_private:shared") {
            if (PRIVATE_INTERFACE in player.ui) openShared()
        }
        onIfModalButton("component.raids_storage_shared:private") {
            if (SHARED_INTERFACE in player.ui) openPrivate()
        }
    }

    private fun ProtectedAccess.raid(): CoxRaid? = raids.inside(player)

    // ---------------------------------------------------------------- opening

    private fun ProtectedAccess.openPrivate() {
        val raid = raid()
        if (raid?.buildingStorage == true) {
            mes(
                if (raid.storageTier == 0) "This storage unit is being built!"
                else "This storage unit is being upgraded!"
            )
            return
        }
        val store = player.coxPrivateStore
        if (raid == null) CoxStorage.clearRaidItems(store, raids.raidItemIds)
        VarPlayerIntMapSetter.set(player, USING_PRIVATE, 1)
        ifOpenMainSidePair(PRIVATE_INTERFACE, SIDE_INTERFACE)
        player.startInvTransmit(store)
        val capacity = if (raid == null) "N/A" else CoxStorage.TIERS[raid.storageTier].personal.toString()
        ifSetText("component.raids_storage_private:capacity", capacity)
        ifSetHide("component.raids_storage_private:shared", raid == null || raid.storageTier == 0)
        ifSetEvents("component.raids_storage_private:items", 0 until store.size, *ITEM_OPS)
        ifSetEvents("component.raids_storage_side:items", 0..27, *ITEM_OPS)
    }

    private fun ProtectedAccess.openShared() {
        val raid = raid() ?: return
        if (raid.buildingStorage) {
            mes("This storage unit is being upgraded!")
            return
        }
        if (raid.storageTier == 0) return
        val store = raid.sharedStorage
        VarPlayerIntMapSetter.set(player, USING_PRIVATE, 0)
        VarPlayerIntMapSetter.set(player, IRON_SHARING, if (raid.teamSize <= 1) 1 else 0)
        ifOpenMainSidePair(SHARED_INTERFACE, SIDE_INTERFACE)
        player.invMap[CoxStorage.SHARED_STORE]?.let { if (it !== store) player.stopInvTransmit(it) }
        if (CoxStorage.SHARED_STORE !in player.invMap) player.startInvTransmit(store)
        ifSetText(
            "component.raids_storage_shared:capacity",
            CoxStorage.TIERS[raid.storageTier].shared.toString(),
        )
        ifSetEvents("component.raids_storage_shared:items", 0 until sharedItems.size, *ITEM_OPS)
        ifSetEvents("component.raids_storage_side:items", 0..27, *ITEM_OPS)
    }

    // ---------------------------------------------------------------- moving items

    /** The open store: the private one wherever it was opened, the raid's shared one inside. */
    private fun ProtectedAccess.openStore(): Pair<Inventory, CoxRaid?>? {
        val raid = raid()
        if (PRIVATE_INTERFACE in player.ui) return player.coxPrivateStore to raid
        if (SHARED_INTERFACE in player.ui && raid != null) return raid.sharedStorage to raid
        return null
    }

    private suspend fun ProtectedAccess.deposit(event: IfModalButton) {
        val clicked = inv[event.comsub] ?: return
        if (event.op == IfButtonOp.Op10) {
            objExamine(inv, event.comsub)
            return
        }
        val (store, raid) = openStore() ?: return
        if (raid == null) {
            mes("You can't store items now.")
            return
        }
        val count = amount(event.op, inv.count(getInvObj(clicked).internalName))
        depositObj(store, raid, event.comsub, count, quiet = false)
    }

    /** Moves up to [count] of the obj in [slot] of the inventory into [store]. */
    private fun ProtectedAccess.depositObj(
        store: Inventory,
        raid: CoxRaid,
        slot: Int,
        count: Int,
        quiet: Boolean,
    ): Boolean {
        val clicked = inv[slot] ?: return false
        val type = getInvObj(clicked)
        if (player.isUltimateIronman) {
            if (!quiet) mes("You can't store items in the storage unit.")
            return false
        }
        if (type.internalName == KINDLING) {
            if (!quiet) mes("You can't store kindling.")
            return false
        }
        val shared = store === raid.sharedStorage
        if (shared && type.internalName !in sharedItems) {
            if (!quiet) mes("The shared storage unit cannot hold that item.")
            return false
        }
        val tier = CoxStorage.TIERS[raid.storageTier]
        val capacity = if (shared) tier.shared else tier.personal
        val stackable = type.isStackable
        var left = CoxStorage.room(store, capacity, clicked.id, stackable, count)
        if (left <= 0) {
            if (!quiet) {
                mes(
                    if (shared) "The shared storage is full."
                    else "Not enough space in your private storage."
                )
            }
            return false
        }
        val slots = listOf(slot) + inv.indices.filter { it != slot && inv[it]?.id == clicked.id }
        for (from in slots) {
            if (left <= 0) break
            val obj = inv[from] ?: continue
            if (obj.id != clicked.id) continue
            val take = minOf(left, obj.count)
            if (!invMoveFromSlot(from = inv, into = store, fromSlot = from, count = take, strict = false)[0].isOk()) {
                break
            }
            left -= take
        }
        return true
    }

    private suspend fun ProtectedAccess.withdrawPrivate(event: IfModalButton) {
        if (PRIVATE_INTERFACE !in player.ui) return
        val store = player.coxPrivateStore
        val clicked = store[event.comsub] ?: return
        if (event.op == IfButtonOp.Op10) {
            objExamine(store, event.comsub)
            return
        }
        val total = store.count(getInvObj(clicked).internalName)
        withdrawObj(store, clicked.id, amount(event.op, total), firstSlot = event.comsub)
    }

    private suspend fun ProtectedAccess.withdrawShared(event: IfModalButton) {
        val raid = raid() ?: return
        if (SHARED_INTERFACE !in player.ui) return
        val name = sharedItems.getOrNull(event.comsub)?.takeIf { it.isNotEmpty() } ?: return
        val store = raid.sharedStorage
        val slot = store.indices.firstOrNull { store[it]?.id == name.asRSCM(RSCMType.OBJ) } ?: return
        if (event.op == IfButtonOp.Op10) {
            objExamine(store, slot)
            return
        }
        if (player.isUltimateIronman || (player.isSoloIronman && raid.teamSize > 1)) {
            mes("As an Ironman you cannot retrieve items once you have donated them to the party.")
            return
        }
        withdrawObj(store, store[slot]!!.id, amount(event.op, store.count(name)), firstSlot = slot)
    }

    /** Moves up to [count] of [obj] out of [store], the clicked slot first. */
    private fun ProtectedAccess.withdrawObj(store: Inventory, obj: Int, count: Int, firstSlot: Int): Boolean {
        var left = count
        val slots = listOf(firstSlot) + store.indices.filter { it != firstSlot && store[it]?.id == obj }
        for (from in slots) {
            if (left <= 0) break
            val held = store[from] ?: continue
            if (held.id != obj) continue
            val take = minOf(left, held.count)
            val result = invMoveFromSlot(from = store, into = inv, fromSlot = from, count = take, strict = false)
            val after = store[from]?.takeIf { it.id == obj }?.count ?: 0
            val moved = held.count - after
            left -= moved
            if (!result[0].isOk() || moved < take) {
                mes("Not enough space in your inventory.")
                return false
            }
        }
        return true
    }

    private fun ProtectedAccess.withdrawAll() {
        if (PRIVATE_INTERFACE !in player.ui) return
        val store = player.coxPrivateStore
        if (store.occupiedSpace() == 0) {
            mes("There's nothing to withdraw.")
            return
        }
        for (slot in store.indices) {
            val obj = store[slot] ?: continue
            if (!withdrawObj(store, obj.id, obj.count, slot)) return
        }
    }

    /** Inside: the whole inventory into the private storage. On the mountain: all of it to the bank. */
    private fun ProtectedAccess.depositOrBankAll() {
        if (PRIVATE_INTERFACE !in player.ui) return
        val raid = raid()
        val store = player.coxPrivateStore
        if (raid != null) {
            var warned = false
            for (slot in inv.indices) {
                val obj = inv[slot] ?: continue
                if (!depositObj(store, raid, slot, obj.count, quiet = warned)) warned = true
            }
            return
        }
        if (IronmanRestrictions.blockUimBank(player)) return
        val previous = selectedTab
        if (previous != BankTab.Main) selectedTab = BankTab.Main
        try {
            for (slot in store.indices) {
                val obj = store[slot] ?: continue
                with(bankInv) { invDeposit(slot, obj.count, store) }
            }
        } finally {
            if (previous != BankTab.Main) selectedTab = previous
        }
        if (store.occupiedSpace() > 0) mes("Not enough space in your bank.")
    }

    private suspend fun ProtectedAccess.amount(op: IfButtonOp, total: Int): Int =
        when (op) {
            IfButtonOp.Op1 -> 1
            IfButtonOp.Op2 -> 5
            IfButtonOp.Op3 -> 10
            IfButtonOp.Op4 -> total
            IfButtonOp.Op5 -> countDialog().coerceAtLeast(0)
            else -> 0
        }

    // ---------------------------------------------------------------- building

    private fun ProtectedAccess.hasHammer(): Boolean {
        val weapon = getOrNull(player.righthand)?.internalName
        return HAMMERS.any { it in inv || it == weapon }
    }

    private suspend fun ProtectedAccess.build() {
        val raid = raid() ?: return
        if (raid.buildingStorage) {
            mes(
                if (raid.storageTier == 0) "This storage unit is being built!"
                else "This storage unit is being upgraded!"
            )
            return
        }
        if (!hasHammer()) {
            mesbox("You need a hammer to build anything here.")
            return
        }
        val current = raid.storageTier
        val held = inv.count(PLANK)
        val level = player.constructionLvl
        ifOpenMainModal(BUILD_MENU)
        for (index in 1 until CoxStorage.TIERS.size) {
            val tier = CoxStorage.TIERS[index]
            val built = index <= current
            val planks = (index - current) * CoxStorage.PLANKS_PER_TIER
            val canBuild = !built && level >= tier.level && held >= planks
            val text =
                "${TIER_NAMES[index]}|" +
                    (if (built) "Built" else "Mallignum root plank: $planks") + "<br><br><br>"
            runClientScript(
                BUILD_ENTRY_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT),
                index,
                icon(current, index).asRSCM(RSCMType.OBJ),
                tier.level,
                text,
                if (canBuild) 1 else 0,
            )
        }
        val rows = CoxStorage.TIERS.size - 1
        runClientScript(BUILD_LAYOUT_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT), rows, 0)
        ifSetEvents(BUILD_CONTENTS, 1..rows, IfEvent.PauseButton)
        val input = pauseButton()
        ifClose()
        if (!input.isComponentType(BUILD_CONTENTS) || input.subcomponent !in 1..rows) return
        upgrade(raid, input.subcomponent)
    }

    private fun icon(current: Int, target: Int): String =
        STORAGE_ICONS[target to current] ?: STORAGE_ICONS.getValue(target to 0)

    private fun ProtectedAccess.upgrade(raid: CoxRaid, index: Int) {
        if (raid.destroyed || raids.inside(player) !== raid) return
        if (raid.buildingStorage) {
            mes("Someone else is already building a storage unit.")
            return
        }
        val current = raid.storageTier
        if (index <= current) return
        val tier = CoxStorage.TIERS[index]
        if (player.constructionLvl < tier.level) {
            mes("You need a Construction level of at least ${tier.level} to build this.")
            return
        }
        val planks = (index - current) * CoxStorage.PLANKS_PER_TIER
        if (inv.count(PLANK) < planks) {
            mes("You need at least $planks mallignum root planks to build this.")
            return
        }
        if (!hasHammer()) return
        if (invDel(inv, PLANK, planks).failure) return
        val tiers = index - current
        statAdvance("stat.construction", tiers * CoxStorage.XP_PER_TIER)
        anim(BUILD_SEQ)
        soundSynth(BUILD_SYNTH)
        raids.addPoints(raid, player, tiers * CoxStorage.POINTS_PER_TIER)
        raid.buildingStorage = true
        raids.deps.worldQueues.add(BUILD_TICKS) {
            raid.buildingStorage = false
            if (raid.destroyed) return@add
            raid.storageTier = index
            replaceUnits(raid, tier.loc)
        }
    }

    /** Every storage unit in the raid becomes the built tier. */
    private fun replaceUnits(raid: CoxRaid, loc: String) {
        val units = raid.storageUnits ?: findUnits(raid).also { raid.storageUnits = it }
        for (unit in units) {
            raids.deps.locRepo.add(unit.coords, loc, Int.MAX_VALUE, unit.angle, unit.shape)
        }
    }

    private fun findUnits(raid: CoxRaid): List<LocInfo> {
        val origin = raids.world(raid, CoordGrid(0, 0, 0))
        val ids = CoxStorage.TIERS.map { it.loc.asRSCM(RSCMType.LOC) }.toSet()
        val found = mutableListOf<LocInfo>()
        for (level in 0..3) {
            for (zx in 0 until CoxMap.INSTANCE_ZONES) {
                for (zz in 0 until CoxMap.INSTANCE_ZONES) {
                    val zone = ZoneKey.from(CoordGrid(origin.x + zx * 8, origin.z + zz * 8, level))
                    found += raids.deps.locRepo.findAll(zone).filter { it.id in ids }
                }
            }
        }
        return found
    }

    private companion object {
        const val PRIVATE_INTERFACE = "interface.raids_storage_private"
        const val SHARED_INTERFACE = "interface.raids_storage_shared"
        const val SIDE_INTERFACE = "interface.raids_storage_side"
        const val MOUNTAIN_UNIT = "loc.raids_storage_lobby"
        const val SHARED_ITEMS_ENUM = "raids_storage_shared_items"
        const val USING_PRIVATE = "varbit.raids_usingprivatestorage"
        const val WARNING_DISMISSED = "varbit.raids_sharedstorage_warning_dismissed"
        const val IRON_SHARING = "varbit.raids_client_ironsharing_permitted"
        const val KINDLING = "obj.raids_wood"
        const val PLANK = "obj.raids_plank"
        const val BUILD_MENU = "interface.poh_furniture_creation"
        const val BUILD_CONTENTS = "component.poh_furniture_creation:contents"
        const val BUILD_ENTRY_SCRIPT = "clientscript.poh_furniture_creation_entry_old"
        const val BUILD_LAYOUT_SCRIPT = "clientscript.[clientscript,script1406]"
        const val BUILD_SEQ = "seq.human_poh_build"
        const val BUILD_SYNTH = "synth.poh_build_wood"
        const val BUILD_TICKS = 2

        val ITEM_OPS =
            arrayOf(IfEvent.Op1, IfEvent.Op2, IfEvent.Op3, IfEvent.Op4, IfEvent.Op5, IfEvent.Op10)
        val TIER_NAMES =
            listOf(
                "Tiny storage unit",
                "Small storage unit",
                "Medium storage unit",
                "Large storage unit",
                "Massive storage unit",
            )
        val HAMMERS =
            setOf(
                "obj.hammer",
                "obj.imcando_hammer",
                "obj.imcando_hammer_offhand",
                "obj.dragon_warhammer",
                "obj.dragon_warhammer_ornament",
                "obj.bh_dragon_warhammer_corrupted",
                "obj.elder_maul",
                "obj.elder_maul_ornament",
            )

        /** The creation menu's icon for a tier, by (target, current): the upgrade icons show the step. */
        val STORAGE_ICONS =
            mapOf(
                (1 to 0) to "obj.raids_storage_1",
                (2 to 0) to "obj.raids_storage_2",
                (3 to 0) to "obj.raids_storage_3",
                (4 to 0) to "obj.raids_storage_4",
                (2 to 1) to "obj.raids_storage_2from1",
                (3 to 1) to "obj.raids_storage_3from1",
                (3 to 2) to "obj.raids_storage_3from2",
                (4 to 1) to "obj.raids_storage_4from1",
                (4 to 2) to "obj.raids_storage_4from2",
                (4 to 3) to "obj.raids_storage_4from3",
            )
    }
}
