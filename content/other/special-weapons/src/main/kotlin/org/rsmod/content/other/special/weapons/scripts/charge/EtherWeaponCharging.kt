package org.rsmod.content.other.special.weapons.scripts.charge

import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import kotlin.math.min
import org.rsmod.api.invtx.set
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.script.onOpWorn3
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.content.other.special.weapons.ether.EtherCharges
import org.rsmod.content.other.special.weapons.ether.EtherCharges.Companion.DEPOSIT
import org.rsmod.content.other.special.weapons.ether.EtherWeapon
import org.rsmod.content.other.special.weapons.ether.EtherWeapon.Companion.ETHER
import org.rsmod.content.other.special.weapons.ether.EtherWeapon.Form
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class EtherWeaponCharging
@Inject
constructor(private val ether: EtherCharges, private val objRepo: ObjRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        for (weapon in EtherWeapon.ALL) {
            for (form in weapon.forms) {
                bindCharges(weapon, form)
            }
            if (weapon.forms.size == 2) {
                val (first, second) = weapon.forms
                bindSwap(first, second)
                bindSwap(second, first)
            }
        }
    }

    private fun ScriptContext.bindCharges(weapon: EtherWeapon, form: Form) {
        onOpHeldU(form.uncharged, ETHER) { charge(weapon, it.firstSlot) }
        onOpHeldU(form.charged, ETHER) { charge(weapon, it.firstSlot) }
        onOpHeld3(form.uncharged) { dismantle(weapon, form, it.inventory, it.slot) }
        onOpHeld3(form.charged) { checkCharges(weapon, it.inventory[it.slot]) }
        onOpHeld5(form.charged) { uncharge(form, it.inventory, it.slot) }
        onOpWorn2(form.charged) { checkCharges(weapon, player.righthand) }
    }

    private fun ScriptContext.bindSwap(from: Form, to: Form) {
        onOpHeld4(from.uncharged) { swap(it.inventory, it.slot, from.uncharged, to.uncharged) }
        onOpHeld4(from.charged) { swap(it.inventory, it.slot, from.charged, to.charged) }
        onOpWorn3(from.charged) {
            swap(worn, Wearpos.RightHand.slot, from.charged, to.charged)
        }
    }

    private fun ProtectedAccess.checkCharges(weapon: EtherWeapon, obj: InvObj?) {
        mes("Your ${weapon.noun} has ${chargeCount(ether.usable(obj))} left powering it.")
    }

    private suspend fun ProtectedAccess.charge(weapon: EtherWeapon, slot: Int) {
        val activating = ether.stored(inv[slot]) == 0
        if (activating && !activate(slot)) {
            return
        }

        val room = ether.room(inv[slot])
        if (room == 0) {
            // UNVERIFIED: the wording.
            mes("Your ${weapon.noun} cannot hold any more revenant ether.")
            return
        }

        val most = min(room, invTotal(inv, ETHER))
        if (most == 0) {
            return
        }
        val question = "How many ether would you like to add? (0 - ${most.formatAmount})"
        val count = if (carriesSeveral()) min(countDialog(question), most) else most
        addEther(slot, count, further = activating)
    }

    /** Without another ether weapon in the inventory, the game adds all it can without asking. */
    private fun ProtectedAccess.carriesSeveral(): Boolean =
        inv.count { EtherWeapon.formOf(it) != null } > 1

    fun ProtectedAccess.activate(slot: Int): Boolean {
        if (EtherWeapon.formOf(inv[slot]) == null || ether.stored(inv[slot]) > 0) {
            return false
        }
        if (invDel(inv, ETHER, DEPOSIT).failure) {
            // UNVERIFIED: quoted by players, not seen in a recording.
            mes("You require at least $DEPOSIT revenant ether to activate this weapon.")
            return false
        }
        ether.store(inv, slot, DEPOSIT)
        mes("You use $DEPOSIT ether to activate the weapon.")
        return true
    }

    fun ProtectedAccess.addEther(slot: Int, count: Int, further: Boolean = false) {
        val stored = ether.stored(inv[slot])
        if (EtherWeapon.formOf(inv[slot]) == null || stored == 0) {
            return
        }
        if (count !in 1..ether.room(inv[slot]) || invDel(inv, ETHER, count).failure) {
            return
        }
        ether.store(inv, slot, stored + count)
        val added = if (further) "a further ${count.formatAmount}" else count.formatAmount
        val total = chargeCount(ether.usable(inv[slot]))
        mes("You add $added revenant ether to your weapon, giving it a total of $total.")
    }

    private fun chargeCount(count: Int): String =
        if (count == 1) "1 charge" else "${count.formatAmount} charges"

    private suspend fun ProtectedAccess.uncharge(form: Form, inventory: Inventory, slot: Int) {
        if (confirmDestroy(form.charged, 1, UNCHARGE_TITLE, UNCHARGE_TEXT)) {
            removeEther(inventory, slot)
        }
    }

    fun ProtectedAccess.removeEther(inventory: Inventory, slot: Int) {
        val removed = ether.drain(inventory, slot)
        if (removed == 0) {
            return
        }
        invAddOrDrop(objRepo, ETHER, removed)
        soundSynth("synth.destroy_object")
    }

    private fun ProtectedAccess.swap(inventory: Inventory, slot: Int, from: String, to: String) {
        val staff = inventory[slot] ?: return
        if (!staff.isType(from)) {
            return
        }
        inventory.set(slot, InvObj(to, vars = staff.vars))
        if (inventory === worn) {
            // UNVERIFIED: Appearance packet on a worn sceptre style change (cache variants).
            rebuildAppearance()
        }
    }

    private suspend fun ProtectedAccess.dismantle(
        weapon: EtherWeapon,
        form: Form,
        inventory: Inventory,
        slot: Int,
    ) {
        // UNVERIFIED: the text for a weapon that turns into ether.
        val text =
            if (weapon.components != null) "You will receive its components back."
            else "You will receive ${DISMANTLED_ETHER.formatAmount} revenant ether."
        if (confirmDestroy(form.uncharged, 1, DISMANTLE_TITLE, text)) {
            breakApart(weapon, form, inventory, slot)
        }
    }

    fun ProtectedAccess.breakApart(
        weapon: EtherWeapon,
        form: Form,
        inventory: Inventory,
        slot: Int,
    ) {
        if (!inventory[slot].isType(form.uncharged)) {
            return
        }
        val components = weapon.components
        if (components == null) {
            inventory.set(slot, null)
            invAddOrDrop(objRepo, ETHER, DISMANTLED_ETHER)
        } else {
            inventory.set(slot, InvObj(components.weapon))
            invAddOrDrop(objRepo, components.upgrade)
        }
    }

    private companion object {
        const val UNCHARGE_TITLE = "Are you sure you want to uncharge it?"
        const val UNCHARGE_TEXT =
            "If you uncharge this weapon, all the revenant ether will be returned to your " +
                "inventory."
        const val DISMANTLE_TITLE = "Are you sure you want to dismantle this weapon?"
        const val DISMANTLED_ETHER = 7_500
    }
}
