package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.VarBitType
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.enums.EnumTypeMap
import dev.openrune.types.varp.VarpServerType
import org.rsmod.api.enums.NamedEnums
import org.rsmod.api.enums.PotionstoreEnums
import org.rsmod.api.inv.storage.VirtualStorage
import org.rsmod.api.inv.storage.VirtualStorageTracking
import org.rsmod.api.inv.storage.mutate
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.PotionStorageRow
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.game.type.uncert

internal class PotionStoreEntry(
    val index: Int,
    val doses: VarpServerType,
    val vialSize: VarBitType?,
    private val byDose: Map<Int, Int>,
) {
    val base: Int = byDose.getValue(1)
    val maxDose: Int = byDose.keys.max()

    fun obj(dose: Int): Int = byDose.getValue(dose)
}

internal enum class WithdrawResult {
    Withdrawn,
    PartlyWithdrawn,
    NothingStored,
    NoVials,
    NoSpace,
}

internal class PotionStore(val potions: List<PotionStoreEntry>) : VirtualStorage {
    val vial: Int = VIAL.asRSCM(RSCMType.OBJ)

    override val storeName: String = "potion_store"

    override fun snapshot(player: Player): Map<Int, Int> {
        val totals = LinkedHashMap<Int, Int>()
        var occupiedVials = 0
        for (potion in potions) {
            val doses = player.storedDoses(potion)
            if (doses <= 0) {
                continue
            }
            val size = player.vialSize(potion)
            val full = doses / size
            val remainder = doses % size
            occupiedVials += full + if (remainder > 0) 1 else 0
            if (full > 0) {
                val obj = potion.obj(size)
                totals[obj] = (totals[obj] ?: 0) + full
            }
            if (remainder > 0) {
                val obj = potion.obj(remainder)
                totals[obj] = (totals[obj] ?: 0) + 1
            }
        }
        val emptyVials = (player.storedVials() - occupiedVials).coerceAtLeast(0)
        if (emptyVials > 0) {
            totals[vial] = emptyVials
        }
        return totals
    }

    private val byObj: Map<Int, Pair<PotionStoreEntry, Int>> =
        buildMap {
            for (potion in potions) {
                for (dose in 1..potion.maxDose) put(potion.obj(dose), potion to dose)
            }
        }

    fun find(obj: Int): Pair<PotionStoreEntry, Int>? = byObj[obj]

    fun at(index: Int): PotionStoreEntry? = potions.getOrNull(index)

    companion object {
        const val VIALS = "varp.potionstore_vials"
        const val VIAL = "obj.vial_empty"
        const val UNLOCKED = "varbit.mm_potion_storage_unlocked"
        const val CURRENT_TAB = "varbit.bank_currenttab"
        const val PREVIOUS_TAB = "varbit.potionstore_previous_tab"
        const val DEPOSIT_SETTING = "varbit.bank_depositpotion"
        const val TAB = 15
        const val COMPONENTS_PER_POTION = 5
        const val NO_FAVOURITE = -1

        val FAVOURITES =
            listOf(
                "varp.potionstore_favourite_1",
                "varp.potionstore_favourite_2",
                "varp.potionstore_favourite_3",
                "varp.potionstore_favourite_4",
                "varp.potionstore_favourite_5",
                "varp.potionstore_favourite_6",
                "varp.potionstore_favourite_7",
                "varp.potionstore_favourite_8",
            )

        fun load(): PotionStore {
            val rows = PotionStorageRow.all().associateBy { it.potion.id }
            val enums =
                NamedEnums.potionstore_potions.ordered() +
                    PotionstoreEnums.potionstore_unfinished.ordered()
            val potions =
                enums.mapIndexed { index, doses ->
                    val byDose =
                        doses.backing.entries
                            .filter { it.key >= 1 && it.value != null }
                            .associate { it.key to it.value!!.id }
                    val row =
                        checkNotNull(rows[byDose.getValue(1)]) {
                            "No potion_storage row for enum ${doses.id}"
                        }
                    PotionStoreEntry(
                        index = index,
                        doses = checkNotNull(ServerCacheManager.getVarp(row.doses)),
                        vialSize = row.vialSize?.let { checkNotNull(ServerCacheManager.getVarbit(it)) },
                        byDose = byDose,
                    )
                }
            return PotionStore(potions).also(VirtualStorageTracking::register)
        }

        private fun <T : Any> EnumTypeMap<Int, T>.ordered(): List<T> =
            backing.entries.sortedBy { it.key }.mapNotNull { it.value }
    }
}

internal fun Player.storedDoses(potion: PotionStoreEntry): Int = vars[potion.doses]

internal fun Player.storedVials(): Int = vars[PotionStore.VIALS]

internal fun Player.vialSize(potion: PotionStoreEntry): Int {
    val varbit = potion.vialSize ?: return 1
    return (vars[varbit] + 1).coerceIn(1, potion.maxDose)
}

internal fun Player.storedPotionCount(potion: PotionStoreEntry): Int {
    val doses = storedDoses(potion)
    val size = vialSize(potion)
    return doses / size + if (doses % size > 0) 1 else 0
}

internal fun Player.setVialSize(potion: PotionStoreEntry, dose: Int) {
    val varbit = potion.vialSize ?: return
    VarPlayerIntMapSetter.set(this, varbit, dose.coerceIn(1, potion.maxDose) - 1)
}

/** Returns false when nothing was stored, so the bank can deposit the obj as usual. */
internal fun Player.storePotion(
    store: PotionStore,
    from: Inventory,
    slot: Int,
    count: Int,
    lockedSlots: Set<Int> = emptySet(),
): Boolean {
    if (slot in lockedSlots) return false
    val obj = from[slot] ?: return false
    val type = getInvObj(obj)
    val uncerted = uncert(type)
    val held =
        if (type.isStackable) obj.count
        else from.indices.count { it !in lockedSlots && from[it]?.id == obj.id }
    val vials = storedVials()
    if (uncerted.id == store.vial) {
        val amount = minOf(count, held, Int.MAX_VALUE - vials)
        if (amount <= 0 || !deleteObj(from, obj.id, amount, lockedSlots)) return false
        store.mutate(this) { setVials(vials + amount) }
        return true
    }
    val (potion, dose) = store.find(uncerted.id) ?: return false
    val doses = storedDoses(potion)
    val amount = minOf(count, held, (Int.MAX_VALUE - doses) / dose, Int.MAX_VALUE - vials)
    if (amount <= 0 || !deleteObj(from, obj.id, amount, lockedSlots)) return false
    store.mutate(this) {
        if (doses == 0) setVialSize(potion, dose)
        VarPlayerIntMapSetter.set(this, potion.doses, doses + dose * amount)
        setVials(vials + amount)
    }
    return true
}

internal fun Player.withdrawPotion(
    store: PotionStore,
    potion: PotionStoreEntry,
    requested: Int,
): WithdrawResult {
    val doses = storedDoses(potion)
    if (doses <= 0 || requested <= 0) return WithdrawResult.NothingStored
    val vials = storedVials()
    if (vials <= 0) return WithdrawResult.NoVials
    val space = inv.freeSpace()
    if (space <= 0) return WithdrawResult.NoSpace

    val size = vialSize(potion)
    val full = doses / size
    val remainder = doses % size
    val available = full + if (remainder > 0) 1 else 0
    val count = minOf(requested, available, vials, space)
    val fullCount = minOf(count, full)
    val partial = if (count > full) remainder else 0

    val result =
        invTransaction(inv) {
            val into = select(inv)
            if (fullCount > 0) add(into, potion.obj(size), fullCount)
            if (partial > 0) add(into, potion.obj(partial), 1)
        }
    if (!result.success) return WithdrawResult.NoSpace

    store.mutate(this) {
        VarPlayerIntMapSetter.set(this, potion.doses, doses - fullCount * size - partial)
        setVials(vials - count)
    }
    val limitedBySpace = count == space && count < minOf(requested, available, vials)
    return if (limitedBySpace) WithdrawResult.PartlyWithdrawn else WithdrawResult.Withdrawn
}

internal fun Player.toggleFavourite(potion: PotionStoreEntry) {
    val slots = PotionStore.FAVOURITES.map { checkNotNull(ServerCacheManager.getVarp(it.asRSCM())) }
    val current = slots.firstOrNull { vars[it] == potion.base }
    if (current != null) {
        VarPlayerIntMapSetter.set(this, current, PotionStore.NO_FAVOURITE)
        return
    }
    val empty = slots.firstOrNull { vars[it] == PotionStore.NO_FAVOURITE } ?: return
    VarPlayerIntMapSetter.set(this, empty, potion.base)
}

internal fun Player.clearUnsetFavourites() {
    for (name in PotionStore.FAVOURITES) {
        val varp = checkNotNull(ServerCacheManager.getVarp(name.asRSCM()))
        if (vars[varp] == 0) VarPlayerIntMapSetter.set(this, varp, PotionStore.NO_FAVOURITE)
    }
}

private fun Player.deleteObj(
    from: Inventory,
    obj: Int,
    count: Int,
    lockedSlots: Set<Int>,
): Boolean =
    invTransaction(from) {
            val fromInv = select(from)
            // `delete` takes matching objs from any slot, so locked ones are hidden from it.
            val lockedObjs = lockedSlots.associateWith { fromInv.image[it] }
            lockedSlots.forEach { fromInv.image[it] = null }
            delete(fromInv, obj, count)
            lockedObjs.forEach { (lockedSlot, locked) -> fromInv.image[lockedSlot] = locked }
        }
        .success

private fun Player.setVials(value: Int) {
    VarPlayerIntMapSetter.set(this, checkNotNull(ServerCacheManager.getVarp(PotionStore.VIALS.asRSCM())), value)
}
