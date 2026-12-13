package org.rsmod.content.skills.fishing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.utils.bits.getBits
import org.rsmod.utils.bits.withBits

/**
 * Shared charge handling for the crystal and infernal harpoons. The charged variant is treated as
 * fresh (full charges) when its charge var is still zero, so items created before charges existed
 * migrate on first use instead of instantly degrading.
 */
object HarpoonCharges {
    const val CRYSTAL_MAX: Int = 20_000
    const val INFERNAL_MAX: Int = 5_000
    const val CRYSTAL: String = "obj.crystal_harpoon"
    const val CRYSTAL_INACTIVE: String = "obj.crystal_harpoon_inactive"
    const val INFERNAL: String = "obj.infernal_harpoon"
    const val INFERNAL_EMPTY: String = "obj.infernal_harpoon_empty"

    private const val CHARGE_VAROBJ = "varobj.charges_65535"
    private const val INFERNAL_DISABLED = "varbit.fishing_infernal_disabled"

    fun crystalCharges(player: Player): Int = charges(player, CRYSTAL, CRYSTAL_MAX)

    fun infernalCharges(player: Player): Int = charges(player, INFERNAL, INFERNAL_MAX)

    fun consumeCrystal(player: Player): Boolean =
        consume(player, CRYSTAL, CRYSTAL_INACTIVE, CRYSTAL_MAX)

    fun consumeInfernal(player: Player): Boolean =
        consume(player, INFERNAL, INFERNAL_EMPTY, INFERNAL_MAX)

    fun infernalCookingEnabled(player: Player): Boolean = player.vars[INFERNAL_DISABLED] == 0

    fun toggleInfernal(player: Player): Boolean {
        val enabled = infernalCookingEnabled(player)
        VarPlayerIntMapSetter.set(player, INFERNAL_DISABLED, if (enabled) 1 else 0)
        return !enabled
    }

    private fun charges(player: Player, internal: String, max: Int): Int {
        val (inventory, slot) = find(player, internal) ?: return 0
        val obj = inventory[slot] ?: return 0
        val stored = chargeBits(obj) ?: return 0
        return if (stored == 0) max else stored.coerceAtMost(max)
    }

    private fun consume(
        player: Player,
        charged: String,
        uncharged: String,
        max: Int,
    ): Boolean {
        val (inventory, slot) = find(player, charged) ?: return false
        val obj = inventory[slot] ?: return false
        val bits = chargeBits(obj) ?: return false
        val current = if (bits == 0) max else bits
        if (current <= 0) return false
        val next = current - 1
        val vars = obj.vars.withBits(varobjBits()!!, next)
        inventory[slot] =
            if (next == 0) {
                InvObj(uncharged, obj.count, vars)
            } else {
                obj.copy(vars = vars)
            }
        return true
    }

    private fun find(player: Player, internal: String): Pair<Inventory, Int>? {
        val id = internal.asRSCM(RSCMType.OBJ)
        val inventorySlot = player.inv.objs.indexOfFirst { it?.id == id }
        if (inventorySlot >= 0) return player.inv to inventorySlot
        val wornSlot = player.worn.objs.indexOfFirst { it?.id == id }
        if (wornSlot >= 0) return player.worn to wornSlot
        return null
    }

    private fun chargeBits(obj: InvObj): Int? {
        val bits = varobjBits() ?: return null
        return obj.vars.getBits(bits)
    }

    private fun varobjBits() =
        ServerCacheManager.getVarObj(CHARGE_VAROBJ.asRSCM(RSCMType.VAROBJ))?.bits
}
