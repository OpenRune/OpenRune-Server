package org.rsmod.content.other.special.weapons.ether

import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import kotlin.math.max
import org.rsmod.api.invtx.set
import org.rsmod.api.obj.charges.ObjChargeManager
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

/** The ether held by an [EtherWeapon]: a deposit that activates it, and one charge per attack. */
class EtherCharges @Inject constructor(private val charges: ObjChargeManager) {
    fun stored(obj: InvObj?): Int = charges.getCharges(obj, ETHER_VAROBJ)

    fun usable(obj: InvObj?): Int = max(0, stored(obj) - DEPOSIT)

    fun room(obj: InvObj?): Int = MAX_USABLE - usable(obj)

    fun store(inventory: Inventory, slot: Int, ether: Int) {
        val obj = inventory[slot] ?: return
        val form = EtherWeapon.formOf(obj) ?: return
        val type = if (ether == 0) form.uncharged else form.charged
        inventory.set(slot, InvObj(type, vars = obj.vars))
        charges.setValue(inventory, slot, ETHER_VAROBJ, ether)
    }

    fun drain(inventory: Inventory, slot: Int): Int {
        val ether = stored(inventory[slot].takeIf { EtherWeapon.formOf(it) != null })
        store(inventory, slot, 0)
        return ether
    }

    fun canSpend(access: ProtectedAccess, weapon: EtherWeapon): Boolean {
        if (usable(access.player.righthand) > 0) {
            return true
        }
        // UNVERIFIED: the reminder. The chainmaces have had one since December 2025.
        val reminder =
            if (weapon in EtherWeapon.CHAINMACES) " Uncharge it to continue using it." else ""
        access.mes("There is not enough revenant ether left powering your ${weapon.noun}.$reminder")
        return false
    }

    fun spend(access: ProtectedAccess, weapon: EtherWeapon): Boolean {
        if (!canSpend(access, weapon)) {
            return false
        }
        val worn = access.player.worn
        val slot = Wearpos.RightHand.slot
        val left = usable(worn[slot]) - 1
        store(worn, slot, DEPOSIT + left)
        access.warnWhenLow(left)
        return true
    }

    private fun ProtectedAccess.warnWhenLow(left: Int) {
        // UNVERIFIED: quoted by players, not seen in a recording.
        when (left) {
            1_000,
            500 -> mes("Your weapon has ${left.formatAmount} charges remaining.")
            100,
            50 -> mes("<col=ef1020>Your weapon only has $left charges left.</col>")
            0 -> mes("<col=ef1020>Your weapon has run out of revenant ether.</col>")
        }
    }

    companion object {
        const val DEPOSIT = 1_000
        const val MAX_USABLE = 16_000

        private const val ETHER_VAROBJ = "varobj.tumeken_charges"
    }
}
