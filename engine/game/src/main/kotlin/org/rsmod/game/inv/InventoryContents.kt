package org.rsmod.game.inv

/**
 * Read-only view of an inventory's slots. Slot writes go through inventory transactions.
 */
public class InventoryContents internal constructor(private val slots: Array<InvObj?>) :
    AbstractList<InvObj?>() {
    override val size: Int
        get() = slots.size

    override fun get(index: Int): InvObj? = slots[index]

    public fun copyOf(): Array<InvObj?> = slots.copyOf()

    public fun copyOf(newSize: Int): Array<InvObj?> = slots.copyOf(newSize)

    public fun copyOfRange(fromIndex: Int, toIndex: Int): Array<InvObj?> =
        slots.copyOfRange(fromIndex, toIndex)

    public fun contentEquals(other: Array<InvObj?>): Boolean = slots.contentEquals(other)

    public fun contentEquals(other: InventoryContents): Boolean = slots.contentEquals(other.slots)

    public fun contentEquals(other: Collection<InvObj?>): Boolean =
        size == other.size && indices.all { this[it] == other.elementAt(it) }
}