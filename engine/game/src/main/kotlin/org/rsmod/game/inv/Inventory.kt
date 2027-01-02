package org.rsmod.game.inv

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.InvStackType
import dev.openrune.types.InventoryServerType
import dev.openrune.types.ItemServerType
import dev.openrune.types.util.UncheckedType
import it.unimi.dsi.fastutil.ints.IntOpenHashSet
import java.util.BitSet
import org.rsmod.game.entity.Player
import org.rsmod.game.type.isAssociatedWith

private fun resolveType(gameval: String): InventoryServerType =
    ServerCacheManager.getInventory(gameval) ?: error("Unable to find inventory: $gameval")

public class Inventory(public val type: InventoryServerType, slots: Array<InvObj?>) :
    Iterable<InvObj?> {
    public constructor(type: InventoryServerType) : this(type, arrayOfNulls(type.size))

    public constructor(gameval: String) : this(resolveType(gameval))

    public constructor(gameval: String, size: Int) : this(resolveType(gameval), arrayOfNulls(size))

    private val slots: Array<InvObj?> = slots

    public val objs: InventoryContents = InventoryContents(this.slots)

    public var owner: Player? = null

    public val modifiedSlots: BitSet = BitSet()

    public val internalName: String = RSCM.getReverseMapping(RSCMType.INV, type.id)

    public val size: Int
        get() = slots.size

    public val indices: IntRange
        get() = slots.indices

    public fun isNotEmpty(): Boolean = !isEmpty()

    public fun isEmpty(): Boolean = slots.all { it == null }

    public fun isFull(): Boolean = slots.all { it != null }

    public fun freeSpace(): Int = slots.count { it == null }

    public fun occupiedSpace(): Int = slots.count { it != null }

    public fun hasFreeSpace(): Boolean = slots.any { it == null }

    public fun lastOccupiedSlot(): Int = indexOfLast { it != null } + 1

    /**
     * Maps and returns the indices (`slots`) of objs in the inventory that satisfy the given
     * [predicate].
     *
     * The [predicate] function is invoked for each slot with its index and the obj at that slot as
     * parameters.
     *
     * **Example Usage:** Find all slots with non-null objs
     *
     * ```
     * val occupiedSlots = inventory.mapSlots { _, obj -> obj != null }
     * ```
     *
     * @param predicate A lambda that takes the slot and the obj and returns `true` for slots to
     *   map.
     * @return A [Set] of slot indices where the objects satisfy the given [predicate].
     */
    public fun mapSlots(predicate: (Int, InvObj?) -> Boolean): Set<Int> =
        slots.mapSlotsTo(IntOpenHashSet(), predicate)

    public fun filterNotNull(predicate: (InvObj) -> Boolean): List<InvObj> =
        slots.mapNotNull { if (it != null && predicate(it)) it else null }

    public fun fillNulls() {
        val removed = ArrayList<InvObj>()
        for (i in slots.indices) {
            val previous = slots[i] ?: continue
            writeSlot(i, null)
            removed += previous
        }
        notifyCleared(removed)
    }

    public fun hasModifiedSlots(): Boolean = !modifiedSlots.isEmpty

    public fun clearModifiedSlots() {
        modifiedSlots.clear()
    }

    public fun getValue(slot: Int): InvObj =
        this[slot] ?: throw NoSuchElementException("Slot $slot is missing in the inv.")

    public operator fun get(slot: Int): InvObj? = slots.getOrNull(slot)

    /**
     * Writes a slot during login or save restore. Gameplay must use inventory transactions.
     */
    @InventoryBackingAccess
    public fun restoreSlot(slot: Int, obj: InvObj?) {
        writeSlot(slot, obj)
    }

    @InventoryBackingAccess
    public fun backingArray(): Array<InvObj?> = slots

    public fun sharesSlots(array: Array<InvObj?>): Boolean = slots === array

    @InventoryBackingAccess
    public fun commitSlot(slot: Int, obj: InvObj?) {
        writeSlot(slot, obj)
    }

    private fun writeSlot(slot: Int, obj: InvObj?) {
        slots[slot] = obj
        modifiedSlots.set(slot)
    }

    private fun notifyCleared(removed: List<InvObj>) {
        if (removed.isEmpty() || InventoryMutationObserverHolder.suppressed) {
            return
        }
        val player = owner ?: return
        InventoryMutationObserverHolder.instance?.onCleared(player, this, removed)
    }

    public operator fun contains(type: String): Boolean {
        if (type.startsWith("content.")) {
            val content = type.asRSCM(RSCMType.CONTENT)
            return slots.any { obj ->
                obj != null && ServerCacheManager.getItem(obj.id)?.contentGroup == content
            }
        }

        return physicalCount(type) > 0 || virtualCount(type) > 0
    }

    public operator fun contains(type: ItemServerType): Boolean =
        slots.any { type.isAssociatedWith(it) }

    public fun count(internal: String): Int = physicalCount(internal) + virtualCount(internal)

    /** Slots-only count; ignores [InvVirtualStorage]. */
    public fun physicalCount(internal: String): Int {
        val objType = ServerCacheManager.getItem(internal)
            ?: error("Unable to find item: $internal")

        val obj = slots.firstOrNull { it?.id == objType.id } ?: return 0
        val singleStack = type.stack == InvStackType.Always || objType.isStackable
        if (singleStack) {
            return obj.count
        }
        return individualCount(obj)
    }

    private fun virtualCount(internal: String): Int {
        val player = owner ?: return 0
        val storage = InvVirtualStorageHolder.instance ?: return 0
        return storage.additionalCount(player, this, internal)
    }

    public fun count(obj: InvObj, objType: ItemServerType): Int {
        val singleStack = type.stack == InvStackType.Always || objType.isStackable
        if (singleStack) {
            return obj.count
        }
        return individualCount(obj)
    }

    private fun individualCount(obj: InvObj): Int {
        var count = 0
        for (i in slots.indices) {
            val other = slots[i] ?: continue
            if (other.id == obj.id) {
                count += other.count
            }
        }
        return count
    }

    override fun iterator(): Iterator<InvObj?> = slots.iterator()

    override fun toString(): String = "Inventory(type=$type, objs=${(slots.mapNotNullEntries())})"

    public companion object {
        @OptIn(UncheckedType::class)
        public fun create(internal: String): Inventory {

            val type = ServerCacheManager.getInventory(internal)
                ?: error("Unable to find inventory: $internal")

            val objs = arrayOfNulls<InvObj>(type.size)
            if (type.stock.isNotEmpty()) {
                for (i in type.stock.indices) {
                    val copy = type.stock[i]
                    objs[i] = InvObj(copy.obj, copy.count)
                }
            }
            return Inventory(type, objs)
        }

        private inline fun <T : MutableCollection<Int>> Array<InvObj?>.mapSlotsTo(
            destination: T,
            predicate: (Int, InvObj?) -> Boolean,
        ): T {
            for (slot in indices) {
                val obj = this[slot]
                if (predicate(slot, obj)) {
                    destination.add(slot)
                }
            }
            return destination
        }

        private fun Array<InvObj?>.mapNotNullEntries(): List<Pair<Int, InvObj>> =
            mapIndexedNotNull { slot, obj ->
                obj?.let { slot to obj }
            }
    }
}
