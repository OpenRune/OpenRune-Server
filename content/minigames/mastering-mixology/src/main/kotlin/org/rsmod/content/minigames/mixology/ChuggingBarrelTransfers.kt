package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import org.rsmod.api.inv.storage.mutate
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.interfaces.bank.bankAddSlot
import org.rsmod.content.interfaces.bank.growBankMainTab
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.objtx.Transaction
import org.rsmod.objtx.TransactionInventory
import org.rsmod.api.invtx.set

internal object BarrelLoadouts {
    const val COUNT = 4
    const val FULL = 100
    const val NO_POTION = -1

    val POTIONS =
        listOf(
            listOf(
                "varp.prepot_device_loadout_0_slot_0_potion",
                "varp.prepot_device_loadout_0_slot_1_potion",
                "varp.prepot_device_loadout_0_slot_2_potion",
                "varp.prepot_device_loadout_0_slot_3_potion",
                "varp.prepot_device_loadout_0_slot_4_potion",
            ),
            listOf(
                "varp.prepot_device_loadout_1_slot_0_potion",
                "varp.prepot_device_loadout_1_slot_1_potion",
                "varp.prepot_device_loadout_1_slot_2_potion",
                "varp.prepot_device_loadout_1_slot_3_potion",
                "varp.prepot_device_loadout_1_slot_4_potion",
            ),
            listOf(
                "varp.prepot_device_loadout_2_slot_0_potion",
                "varp.prepot_device_loadout_2_slot_1_potion",
                "varp.prepot_device_loadout_2_slot_2_potion",
                "varp.prepot_device_loadout_2_slot_3_potion",
                "varp.prepot_device_loadout_2_slot_4_potion",
            ),
            listOf(
                "varp.prepot_device_loadout_3_slot_0_potion",
                "varp.prepot_device_loadout_3_slot_1_potion",
                "varp.prepot_device_loadout_3_slot_2_potion",
                "varp.prepot_device_loadout_3_slot_3_potion",
                "varp.prepot_device_loadout_3_slot_4_potion",
            ),
        )

    val CAPS =
        listOf(
            listOf(
                "varbit.prepot_device_loadout_0_slot_0_cap",
                "varbit.prepot_device_loadout_0_slot_1_cap",
                "varbit.prepot_device_loadout_0_slot_2_cap",
                "varbit.prepot_device_loadout_0_slot_3_cap",
                "varbit.prepot_device_loadout_0_slot_4_cap",
            ),
            listOf(
                "varbit.prepot_device_loadout_1_slot_0_cap",
                "varbit.prepot_device_loadout_1_slot_1_cap",
                "varbit.prepot_device_loadout_1_slot_2_cap",
                "varbit.prepot_device_loadout_1_slot_3_cap",
                "varbit.prepot_device_loadout_1_slot_4_cap",
            ),
            listOf(
                "varbit.prepot_device_loadout_2_slot_0_cap",
                "varbit.prepot_device_loadout_2_slot_1_cap",
                "varbit.prepot_device_loadout_2_slot_2_cap",
                "varbit.prepot_device_loadout_2_slot_3_cap",
                "varbit.prepot_device_loadout_2_slot_4_cap",
            ),
            listOf(
                "varbit.prepot_device_loadout_3_slot_0_cap",
                "varbit.prepot_device_loadout_3_slot_1_cap",
                "varbit.prepot_device_loadout_3_slot_2_cap",
                "varbit.prepot_device_loadout_3_slot_3_cap",
                "varbit.prepot_device_loadout_3_slot_4_cap",
            ),
        )
}

internal data class LoadoutSlot(val potion: Int, val cap: Int)

internal fun Player.loadoutSlot(loadout: Int, slot: Int): LoadoutSlot {
    val potion = vars[BarrelLoadouts.POTIONS[loadout][slot]]
    val cap = vars[BarrelLoadouts.CAPS[loadout][slot]]
    return LoadoutSlot(potion, if (cap <= 0) BarrelLoadouts.FULL else cap)
}

/** Mirrors `prepot_device_loadouts_set_slot`: one slot per potion, a cap of 100 is stored as 0. */
internal fun Player.setLoadoutSlot(loadout: Int, slot: Int, potion: Int, cap: Int) {
    if (potion != BarrelLoadouts.NO_POTION) {
        for (other in 0 until ChuggingBarrel.SLOTS) {
            if (other != slot && loadoutSlot(loadout, other).potion == potion) {
                writeLoadoutSlot(loadout, other, BarrelLoadouts.NO_POTION, 0)
            }
        }
    }
    writeLoadoutSlot(loadout, slot, potion, cap)
}

internal fun Player.swapLoadoutSlots(loadout: Int, first: Int, second: Int) {
    val a = loadoutSlot(loadout, first)
    val b = loadoutSlot(loadout, second)
    writeLoadoutSlot(loadout, first, b.potion, b.cap)
    writeLoadoutSlot(loadout, second, a.potion, a.cap)
}

internal fun Player.clearUnsetLoadoutPotions() {
    for (name in BarrelLoadouts.POTIONS.flatten()) {
        if (vars[name] == 0) VarPlayerIntMapSetter.set(this, name, BarrelLoadouts.NO_POTION)
    }
}

private fun Player.writeLoadoutSlot(loadout: Int, slot: Int, potion: Int, cap: Int) {
    val stored = cap.coerceIn(0, BarrelLoadouts.FULL).let { if (it >= BarrelLoadouts.FULL) 0 else it }
    VarPlayerIntMapSetter.set(this, BarrelLoadouts.POTIONS[loadout][slot], potion)
    VarPlayerIntMapSetter.set(
        this,
        BarrelLoadouts.CAPS[loadout][slot],
        if (potion == BarrelLoadouts.NO_POTION) 0 else stored,
    )
}

internal fun Player.saveLoadout(loadout: Int) {
    val barrel = chuggingBarrel()
    for (slot in 0 until ChuggingBarrel.SLOTS) {
        val obj = barrel[slot]
        if (obj == null) {
            writeLoadoutSlot(loadout, slot, BarrelLoadouts.NO_POTION, 0)
        } else {
            writeLoadoutSlot(loadout, slot, obj.id, minOf(obj.count, BarrelLoadouts.FULL))
        }
    }
}

/**
 * Takes up to [doses] of the barrel's [slot] into the potion store (when [store] holds that potion)
 * or the bank, decanted into full potions. Returns the doses moved; 0 means nothing changed.
 */
internal fun Player.depositFromBarrel(
    families: PotionFamilies,
    store: PotionStore?,
    slot: Int,
    doses: Int,
): Int {
    val barrel = chuggingBarrel()
    val obj = barrel[slot] ?: return 0
    val family = families.of(obj.id)?.family ?: return 0
    val take = minOf(doses, obj.count)
    if (take <= 0) return 0

    val entry = store?.find(family.oneDose)?.first
    if (entry != null) {
        val stored = storedDoses(entry)
        val moved = minOf(take, Int.MAX_VALUE - stored)
        if (moved <= 0) return 0
        val result = invTransaction(barrel) { delete(select(barrel), obj.id, moved, slot) }
        if (!result.success) return 0
        store.mutate(this) { VarPlayerIntMapSetter.set(this, entry.doses, stored + moved) }
        return moved
    }

    val adds = ArrayList<Pair<Int, Int>>()
    val full = take / family.maxDoses
    val partial = take % family.maxDoses
    if (full > 0) adds += family.obj(family.maxDoses) to full
    if (partial > 0) adds += family.obj(partial) to 1
    return if (exchangeWithBank(barrel, adds) { from, _ -> delete(from, obj.id, take, slot) }) take else 0
}

private fun Inventory.slotOf(families: PotionFamilies, family: PotionFamily): Int? =
    indices.firstOrNull { this[it]?.let { obj -> families.of(obj.id)?.family } === family }

/** Stores up to [vials] potions matching the one in inventory [slot]. Returns the doses moved. */
internal fun Player.storeInBarrel(families: PotionFamilies, slot: Int, vials: Int, keepVials: Boolean): Int {
    val clicked = inv[slot] ?: return 0
    val first = families.of(clicked.id) ?: return 0
    val family = first.family
    val barrel = chuggingBarrel()
    val target = barrel.slotOf(families, family)
    if (target == null && barrel.indices.none { barrel[it] == null }) return 0
    var stored = target?.let { barrel[it]?.count } ?: 0
    var moved = 0
    var left = vials
    for (source in inv.indices) {
        if (left <= 0) break
        val obj = inv[source] ?: continue
        if (obj.id != clicked.id) continue
        if (stored + first.doses > ChuggingBarrel.MAX_DOSES) break
        val result =
            invTransaction(inv, barrel) {
                val from = select(inv)
                delete(from, obj.id, 1, source)
                if (keepVials) add(from, family.vial, 1, slot = source)
                add(select(barrel), family.oneDose, first.doses)
            }
        if (!result.success) break
        stored += first.doses
        moved += first.doses
        left--
    }
    return moved
}

/** Tops the barrel's [family] up by at most [room] doses from the inventory. Returns the doses moved. */
internal fun Player.fillBarrelFromInv(
    families: PotionFamilies,
    family: PotionFamily,
    room: Int,
    keepVials: Boolean,
): Int {
    val barrel = chuggingBarrel()
    var left = room
    var moved = 0
    for (slot in inv.indices) {
        if (left <= 0) break
        val obj = inv[slot] ?: continue
        val held = families.of(obj.id) ?: continue
        if (held.family !== family) continue
        val take = minOf(left, held.doses)
        val remaining = held.doses - take
        val leftover =
            when {
                remaining > 0 -> family.obj(remaining)
                keepVials -> family.vial
                else -> null
            }
        val result =
            invTransaction(inv, barrel) {
                val from = select(inv)
                delete(from, obj.id, 1, slot)
                leftover?.let { add(from, it, 1, slot = slot) }
                add(select(barrel), family.oneDose, take)
            }
        if (!result.success) continue
        left -= take
        moved += take
    }
    return moved
}

/**
 * Withdraws up to [requested] doses of the barrel's [slot] into the inventory, topping up partial
 * potions first. Returns the doses moved; 0 means nothing changed.
 */
internal fun Player.withdrawFromBarrel(families: PotionFamilies, slot: Int, requested: Int): Int {
    val barrel = chuggingBarrel()
    val stored = barrel[slot] ?: return 0
    val family = families.of(stored.id)?.family ?: return 0
    var left = minOf(requested, stored.count)
    val changes = ArrayList<Triple<Int, Int?, Int>>()
    for (target in inv.indices) {
        if (left <= 0) break
        val held = inv[target]?.let { families.of(it.id) } ?: continue
        if (held.family !== family || held.doses >= family.maxDoses) continue
        val take = minOf(left, family.maxDoses - held.doses)
        changes += Triple(target, inv[target]!!.id, family.obj(held.doses + take))
        left -= take
    }
    for (target in inv.indices) {
        if (left <= 0) break
        if (inv[target] != null) continue
        val take = minOf(left, family.maxDoses)
        changes += Triple(target, null, family.obj(take))
        left -= take
    }
    val moved = minOf(requested, stored.count) - left
    if (moved <= 0) return 0
    val result =
        invTransaction(barrel, inv) {
            delete(select(barrel), stored.id, moved, slot)
            val into = select(inv)
            for ((target, removed, added) in changes) {
                removed?.let { delete(into, it, 1, target) }
                add(into, added, 1, slot = target)
            }
        }
    return if (result.success) moved else 0
}

internal enum class FillOutcome {
    Filled,
    BarrelFull,
    NoneStored,
}

internal data class FillResult(val outcome: FillOutcome, val moved: Int = 0)

/** Tops the barrel's [family] up by [requested] doses from the potion store or the bank. */
internal fun Player.fillBarrel(
    families: PotionFamilies,
    store: PotionStore?,
    family: PotionFamily,
    requested: Int,
): FillResult {
    val barrel = chuggingBarrel()
    val target = barrel.indices.firstOrNull { barrel[it]?.let { obj -> families.of(obj.id)?.family } === family }
    if (target == null && barrel.indices.none { barrel[it] == null }) {
        return FillResult(FillOutcome.BarrelFull)
    }
    val stored = target?.let { barrel[it]?.count } ?: 0
    val room = minOf(requested, ChuggingBarrel.MAX_DOSES - stored)
    if (room <= 0) return FillResult(FillOutcome.BarrelFull)

    val entry = store?.find(family.oneDose)?.first
    val moved =
        if (entry != null) fillFromPotionStore(store, entry, family, room) else fillFromBank(families, family, room)
    return if (moved > 0) FillResult(FillOutcome.Filled, moved) else FillResult(FillOutcome.NoneStored)
}

private fun Player.fillFromPotionStore(
    store: PotionStore,
    entry: PotionStoreEntry,
    family: PotionFamily,
    room: Int,
): Int {
    val barrel = chuggingBarrel()
    val available = storedDoses(entry)
    val take = minOf(room, available)
    if (take <= 0) return 0
    val result = invTransaction(barrel) { add(select(barrel), family.oneDose, take) }
    if (!result.success) return 0
    store.mutate(this) { VarPlayerIntMapSetter.set(this, entry.doses, available - take) }
    return take
}

private fun Player.fillFromBank(families: PotionFamilies, family: PotionFamily, room: Int): Int {
    val bank = invMap.getOrPut("inv.bank")
    val barrel = chuggingBarrel()
    val smash = vars[AUTO_SMASH_VIALS] == 1
    val placehold = vars[LEAVE_PLACEHOLDERS] == 1
    var remaining = room
    for (slot in bank.indices.toList()) {
        if (remaining <= 0) break
        val obj = bank[slot] ?: continue
        val held = families.of(obj.id) ?: continue
        if (held.family !== family) continue
        val potions = minOf(obj.count, (remaining + held.doses - 1) / held.doses)
        val taken = minOf(remaining, potions * held.doses)
        val partial = potions * held.doses - taken
        val emptied = potions - if (partial > 0) 1 else 0
        val adds = ArrayList<Pair<Int, Int>>()
        if (partial > 0) adds += family.obj(partial) to 1
        if (!smash && emptied > 0) adds += family.vial to emptied
        val moved =
            exchangeWithBank(barrel, adds) { into, fromBank ->
                delete(fromBank, obj.id, potions, slot, placehold = placehold)
                add(into, family.oneDose, taken)
            }
        if (moved) remaining -= taken
    }
    return room - remaining
}

/**
 * One transaction over [other] and the bank: [change] edits [other] (and may delete from the
 * bank), then each of [adds] goes into the bank where [bankAddSlot] plans it.
 */
private fun Player.exchangeWithBank(
    other: Inventory,
    adds: List<Pair<Int, Int>>,
    change: Transaction<InvObj>.(other: TransactionInventory<InvObj>, bank: TransactionInventory<InvObj>) -> Unit,
): Boolean {
    val bank = invMap.getOrPut("inv.bank")
    var appends = 0
    val planned =
        adds.map { (obj, count) ->
            val slot = bankAddSlot(obj, appends) ?: return false
            if (slot.appendsToMain) appends++
            Triple(obj, count, slot.slot)
        }
    val result =
        invTransaction(other, bank) {
            val into = select(bank)
            change(select(other), into)
            for ((obj, count, slot) in planned) add(into, obj, count, slot = slot)
        }
    if (!result.success) return false
    growBankMainTab(appends)
    return true
}

/**
 * Makes the barrel match [loadout]: other potions go back, each loadout potion is topped up or
 * trimmed to its cap, and the barrel's slots follow the loadout's order. Returns the potions that
 * could not be filled to their cap, or null when the bank had no room to take potions back.
 */
internal fun Player.loadLoadout(
    families: PotionFamilies,
    store: PotionStore?,
    loadout: Int,
): List<PotionFamily>? {
    val barrel = chuggingBarrel()
    val targets =
        (0 until ChuggingBarrel.SLOTS).map { slot ->
            val entry = loadoutSlot(loadout, slot)
            if (entry.potion == BarrelLoadouts.NO_POTION) null
            else families.of(entry.potion)?.family?.let { it to entry.cap }
        }
    val wanted = targets.mapNotNull { it?.first }.toSet()

    for (slot in barrel.indices) {
        val obj = barrel[slot] ?: continue
        val family = families.of(obj.id)?.family
        if (family != null && family in wanted) continue
        if (depositFromBarrel(families, store, slot, obj.count) < obj.count) return null
    }

    val short = ArrayList<PotionFamily>()
    for (target in targets) {
        val (family, cap) = target ?: continue
        val slot = barrel.indices.firstOrNull { barrel[it]?.let { obj -> families.of(obj.id)?.family } === family }
        val current = slot?.let { barrel[it]?.count } ?: 0
        if (current > cap) {
            if (depositFromBarrel(families, store, slot!!, current - cap) < current - cap) return null
        } else if (current < cap) {
            val result = fillBarrel(families, store, family, cap - current)
            if (result.moved < cap - current) short += family
        }
    }

    for ((index, target) in targets.withIndex()) {
        val family = target?.first ?: continue
        val at = barrel.indices.firstOrNull { barrel[it]?.let { obj -> families.of(obj.id)?.family } === family }
        if (at != null && at != index) {
            val moving = barrel[at]
            barrel.set(at, barrel[index])
            barrel.set(index, moving)
        }
    }
    return short
}

internal fun potionName(objId: Int): String = ServerCacheManager.getItem(objId)?.name ?: "potion"

private const val AUTO_SMASH_VIALS = "varbit.auto_smash_vials"
private const val LEAVE_PLACEHOLDERS = "varbit.bank_leaveplaceholders"
