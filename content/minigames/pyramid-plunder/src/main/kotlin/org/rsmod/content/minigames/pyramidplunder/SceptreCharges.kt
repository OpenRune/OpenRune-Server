package org.rsmod.content.minigames.pyramidplunder

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.VarBitType
import dev.openrune.types.enums.enum
import jakarta.inject.Singleton
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isType
import org.rsmod.utils.bits.getBits
import org.rsmod.utils.bits.withBits
import org.rsmod.api.invtx.set

/** The pharaoh's sceptre keeps its charges on the item and turns inert with the last one. */
@Singleton
class SceptreCharges {
    private val bits = checkNotNull(ServerCacheManager.getVarObj("varobj.charges_16383")).bits

    private val diaryCapacities: Map<Int, VarBitType> =
        enum<Int, VarBitType>("pharaohs_sceptre_diary_charges").filterValuesNotNull().backing

    fun isSceptre(obj: InvObj?): Boolean = obj != null && SCEPTRES.any(obj::isType)

    fun charges(obj: InvObj?): Int =
        if (obj == null || CHARGED_SCEPTRES.none(obj::isType)) 0 else obj.vars.getBits(bits)

    /** The Desert Diary lets the sceptre hold more charges with every tier. */
    fun capacity(player: Player): Int =
        diaryCapacities
            .filter { (_, completed) -> player.vars[completed] != 0 }
            .keys
            .maxOrNull() ?: BASE_CAPACITY

    /** The carried or wielded sceptre that a recharge would go to: one with room, if there is. */
    fun find(player: Player): CarriedSceptre? {
        val sceptres =
            listOf(player.inv, player.worn).flatMap { inv ->
                inv.indices.filter { isSceptre(inv[it]) }.map { CarriedSceptre(inv, it) }
            }
        return sceptres.firstOrNull { charges(it.obj) < capacity(player) } ?: sceptres.firstOrNull()
    }

    /**
     * Trades artefacts for a full sceptre and returns how many charges that added, or null when
     * the player lacks the artefacts. Leftover charges are not worth a discount.
     */
    fun recharge(player: Player, sceptre: CarriedSceptre, offering: SceptreOffering): Int? {
        val carried = PlunderArtefacts.carried(player.inv, noted = true, offering.artefacts)
        val payment = PlunderArtefacts.split(carried, offering.count) ?: return null
        val left = charges(sceptre.obj)
        val capacity = capacity(player)
        if (!isSceptre(sceptre.obj) || left >= capacity) return null
        val paid = player.invTransaction(player.inv) { deleteAll(select(player.inv), payment) }
        if (!paid.success) return null
        set(sceptre.inv, sceptre.slot, capacity)
        return capacity - left
    }

    /** Uses up one charge, or returns false when there is none. */
    fun spend(inv: Inventory, slot: Int): Boolean {
        val left = charges(inv[slot])
        if (left == 0) return false
        set(inv, slot, left - 1)
        return true
    }

    fun clear(inv: Inventory, slot: Int) {
        if (charges(inv[slot]) > 0) set(inv, slot, 0)
    }

    private fun set(inv: Inventory, slot: Int, charges: Int) {
        val vars = checkNotNull(inv[slot]).vars.withBits(bits, charges)
        inv.set(slot, InvObj(if (charges == 0) UNCHARGED else CHARGED, 1, vars))
    }

    companion object {
        const val UNCHARGED = "obj.pharaohs_sceptre"
        const val CHARGED = "obj.pharaohs_sceptre_charged"
        val CHARGED_SCEPTRES = listOf(CHARGED, "obj.pharaohs_sceptre_charged_initial")
        val SCEPTRES = CHARGED_SCEPTRES + UNCHARGED
        private const val BASE_CAPACITY = 3
    }
}

class CarriedSceptre(val inv: Inventory, val slot: Int) {
    val obj: InvObj?
        get() = inv[slot]
}
