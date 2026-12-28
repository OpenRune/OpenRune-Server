package org.rsmod.content.skills.runecrafting.items

import dev.openrune.util.Wearpos
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.advanced.onDestroyHeld
import org.rsmod.api.script.advanced.onWearposChange
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpWorn2
import org.rsmod.content.skills.runecrafting.bindingNecklaceCharges
import org.rsmod.content.skills.runecrafting.items.BindingNecklace.prepareChargesForUse
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BindingNecklaceEvents : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld3(BindingNecklace.ITEM) { checkCharges() }
        onOpWorn2(BindingNecklace.ITEM) { checkCharges() }

        onDestroyHeld {
            if (obj.isType(BindingNecklace.ITEM)) {
                player.bindingNecklaceCharges = BindingNecklace.MAX_CHARGES
            }
        }

        onWearposChange {
            if (wearpos != Wearpos.Front) {
                return@onWearposChange
            }

            val equipped = player.worn[wearpos.slot] ?: return@onWearposChange
            if (!equipped.isType(BindingNecklace.ITEM)) {
                return@onWearposChange
            }

            if (player.bindingNecklaceCharges <= 0) {
                player.bindingNecklaceCharges = BindingNecklace.MAX_CHARGES
            }
        }
    }

    private fun ProtectedAccess.checkCharges() {
        player.prepareChargesForUse()
        val charges = player.bindingNecklaceCharges
        val left = if (charges == 1) "one charge" else "$charges charges"
        // UNVERIFIED: the check message (plugin measurement)
        // UNVERIFIED: a count of 0 reads as 16, a full next necklace (wiki description)
        mes("You have $left left before your Binding necklace disintegrates.")
    }
}
