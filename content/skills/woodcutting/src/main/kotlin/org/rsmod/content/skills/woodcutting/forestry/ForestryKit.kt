package org.rsmod.content.skills.woodcutting.forestry

import dev.openrune.types.InvScope
import dev.openrune.types.ItemServerType
import org.rsmod.api.enums.NamedEnums
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.invtx.transfer
import org.rsmod.api.player.back
import org.rsmod.api.player.output.mes
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isAnyType

object ForestryKit {
    internal const val KIT = "obj.forestry_kit"
    internal const val BASKET_OPEN = "obj.forestry_basket_open"
    internal const val BASKET_CLOSED = "obj.forestry_basket_closed"
    internal const val INVENTORY = "inv.forestry_kit"
    internal const val RATION = "obj.forestry_ration"
    internal const val ATTACHMENT = "obj.forestry_secateurs_attachment"

    // The kit scripts' named-object enum is labelled music_names in the server gamevals.
    // Non-stackable rows require the separate clothes or cape pouch.
    internal val ITEMS: Map<Int, ItemServerType> by lazy {
        NamedEnums.music_names.filterValuesNotNull().filter { it.value.isStackable }
            .associate { it.key to it.value }
    }

    private val LEAVES = setOf(
        "obj.leaves", "obj.leaves_oak", "obj.leaves_willow",
        "obj.leaves_maple", "obj.leaves_yew", "obj.leaves_magic",
    )

    internal fun isKit(obj: InvObj?): Boolean =
        obj != null && obj.count > 0 && obj.isAnyType(KIT, BASKET_CLOSED, BASKET_OPEN)

    fun hasAccess(player: Player): Boolean = isKit(player.back) || player.inv.any(::isKit)

    internal fun accepts(obj: InvObj): Boolean = ITEMS.values.any { it.id == obj.id }

    fun leafDestination(player: Player, item: String): Inventory? =
        if (item in LEAVES && hasAccess(player)) player.invMap.getOrPut(INVENTORY) else null

    fun fill(player: Player) = sweep(player, deposit = true)

    fun empty(player: Player) = sweep(player, deposit = false)

    private fun sweep(player: Player, deposit: Boolean) {
        if (!hasAccess(player)) return
        val kit = player.invMap.getOrPut(INVENTORY)
        val from = if (deposit) player.inv else kit
        val into = if (deposit) kit else player.inv
        val slots = from.indices.filter { from[it]?.let(::accepts) == true }
        if (slots.isEmpty()) {
            player.mes(
                if (deposit) "You have no items to store in your Forestry kit."
                else "Your Forestry kit is empty."
            )
            return
        }
        val result = player.invTransaction(from, into) {
            val source = select(from)
            val target = select(into)
            for (slot in slots) {
                transfer(source, slot, from.getValue(slot).count, target)
            }
        }
        if (!result.success) {
            player.mes(noSpace(deposit))
        } else {
            player.mes(if (deposit) "You fill your Forestry kit." else "You empty your Forestry kit.")
        }
    }

    internal fun noSpace(deposit: Boolean): String =
        if (deposit) "There isn't enough space in your Forestry kit."
        else "There isn't enough space in your inventory."

    internal fun hasOtherKit(player: Player, excludeSlot: Int? = null): Boolean {
        if (isKit(player.back)) return true
        if (player.inv.indices.any { it != excludeSlot && isKit(player.inv[it]) }) return true
        for (inventory in player.invMap.values) {
            if (inventory === player.inv || inventory.type.scope != InvScope.Perm) continue
            when (inventory.internalName) {
                "inv.gravestone_layout", "inv.collection_transmit" -> continue
            }
            if (inventory.any(::isKit)) return true
        }
        return false
    }

    internal fun destroy(player: Player, slot: Int, obj: InvObj, keepContents: Boolean): Boolean {
        if (player.inv[slot] !== obj || hasOtherKit(player, slot) != keepContents) return false
        val contents = if (keepContents) null else player.invMap[INVENTORY]
        return player.invTransaction(player.inv, contents) {
            delete(select(player.inv), obj.id, 1, slot)
            if (contents != null) {
                val kit = select(contents)
                for (index in contents.indices) {
                    val stored = contents[index] ?: continue
                    delete(kit, stored.id, stored.count, index)
                }
            }
        }.success
    }
}
