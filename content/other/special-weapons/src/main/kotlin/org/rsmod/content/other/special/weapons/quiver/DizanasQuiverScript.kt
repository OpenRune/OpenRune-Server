package org.rsmod.content.other.special.weapons.quiver

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import kotlin.math.min
import org.rsmod.api.combat.commons.ranged.RangedAmmunition
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.quiver
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfOpen
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.game.inv.InvObj
import org.rsmod.game.type.getOrNull
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DizanasQuiverScript : PluginScript() {
    override fun ScriptContext.startup() {
        for (quiver in EMPTY_ON_OP4) {
            onOpHeld3(quiver) { open() }
            onOpHeld4(quiver) { empty() }
            onOpHeldU(quiver) { store(it.secondSlot) }
        }
        for (quiver in EMPTY_ON_OP5) {
            onOpHeld3(quiver) { open() }
            onOpHeld5(quiver) { empty() }
            onOpHeldU(quiver) { store(it.secondSlot) }
        }
        onIfModalButton("component.dizanas_quiver:ammo_obj") { empty() }
        onIfOpen("interface.dizanas_quiver") {
            player.ifSetEvents("component.dizanas_quiver:ammo_obj", 0..0, IfEvent.Op1)
        }
        onIfOpen("interface.wornitems") {
            player.ifSetEvents(WORN_SLOT, 0..0, IfEvent.Op1, IfEvent.Op2, IfEvent.Op10)
        }
        onIfOverlayButton(WORN_SLOT) { wornSlot(it.op) }
        onPlayerLogin {
            RangedAmmunition.setDizanasQuiverAmmo(player, RangedAmmunition.dizanasQuiverAmmo(player))
        }
    }

    private fun ProtectedAccess.open() {
        ifOpenMainModal("interface.dizanas_quiver")
    }

    private fun ProtectedAccess.wornSlot(op: IfButtonOp) {
        val stored = RangedAmmunition.dizanasQuiverAmmo(player)
        when (op) {
            IfButtonOp.Op1 -> empty()
            IfButtonOp.Op2 -> if (stored == null) fill() else swap(stored)
            else -> stored?.let { mes("${it.count} x ${name(it)}.") }
        }
    }

    private fun ProtectedAccess.store(slot: Int) {
        val stack = inv[slot] ?: return
        val type = getOrNull(stack) ?: return
        if (!RangedAmmunition.isQuiverStorable(type)) {
            mes("You can't store that in the quiver.")
            return
        }
        val stored = RangedAmmunition.dizanasQuiverAmmo(player)
        if (stored != null && stored.id != stack.id) {
            mes("Your quiver already holds a different type of ammunition.")
            return
        }
        val held = stored?.count ?: 0
        val moved = min(stack.count, Int.MAX_VALUE - held)
        if (moved <= 0 || invDel(inv, symbol(type), moved, slot).failure) {
            return
        }
        RangedAmmunition.setDizanasQuiverAmmo(player, InvObj(type, held + moved))
    }

    private fun ProtectedAccess.fill() {
        val worn = player.quiver
        val type = getOrNull(worn)
        if (worn == null || type == null) {
            mes("You have nothing in your worn quiver to fill your Dizana's Quiver with.")
            return
        }
        if (!RangedAmmunition.isQuiverStorable(type)) {
            mes("You can't store that in the quiver.")
            return
        }
        player.quiver = null
        RangedAmmunition.setDizanasQuiverAmmo(player, worn)
    }

    private fun ProtectedAccess.empty() {
        val stored = RangedAmmunition.dizanasQuiverAmmo(player)
        if (stored == null) {
            mes("Your quiver is empty.")
            return
        }
        val type = getOrNull(stored) ?: return
        if (invAdd(inv, symbol(type), stored.count).failure) {
            mes("You don't have enough inventory space.")
            return
        }
        RangedAmmunition.setDizanasQuiverAmmo(player, null)
    }

    private fun ProtectedAccess.swap(stored: InvObj) {
        val worn = player.quiver
        val type = getOrNull(worn)
        if (type != null && !RangedAmmunition.isQuiverStorable(type)) {
            mes("You can't store that in the quiver.")
            return
        }
        player.quiver = stored
        RangedAmmunition.setDizanasQuiverAmmo(player, worn)
    }

    private fun name(obj: InvObj): String = getOrNull(obj)?.name ?: "ammunition"

    private fun symbol(type: ItemServerType): String =
        RSCM.getReverseMapping(RSCMType.OBJ, type.id)

    private companion object {
        const val WORN_SLOT = "component.wornitems:extra_quiver_ammo"

        val EMPTY_ON_OP4 =
            listOf(
                "obj.dizanas_quiver_uncharged",
                "obj.dizanas_quiver_uncharged_trouver",
                "obj.dizanas_quiver_infinite",
                "obj.dizanas_quiver_infinite_trouver",
                "obj.skillcape_max_dizanas",
                "obj.skillcape_max_dizanas_trouver",
            )

        val EMPTY_ON_OP5 = listOf("obj.dizanas_quiver_charged", "obj.dizanas_quiver_charged_trouver")
    }
}
