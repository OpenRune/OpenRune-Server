package org.rsmod.content.skills.fishing.scripts

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpWorn1
import org.rsmod.api.script.onOpWorn2
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class InfernalHarpoonScript @Inject constructor() : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeldU(SMOULDERING_STONE, DRAGON_HARPOON) { createHarpoon() }
        onOpHeld2(INFERNAL_HARPOON) { checkCharges() }
        onOpHeld2(INFERNAL_HARPOON_EMPTY) { checkCharges() }
        onOpHeld3(INFERNAL_HARPOON) { toggle() }
        onOpHeld3(INFERNAL_HARPOON_EMPTY) { toggle() }
        onOpWorn1(INFERNAL_HARPOON) { checkCharges() }
        onOpWorn1(INFERNAL_HARPOON_EMPTY) { checkCharges() }
        onOpWorn2(INFERNAL_HARPOON) { toggle() }
        onOpWorn2(INFERNAL_HARPOON_EMPTY) { toggle() }
    }

    private fun ProtectedAccess.checkCharges() {
        val charges = HarpoonCharges.infernalCharges(player)
        val percent = charges * 100 / HarpoonCharges.INFERNAL_MAX
        mes(
            if (charges <= 0) {
                "Your infernal harpoon has no charges remaining."
            } else {
                "Your infernal harpoon has $percent% of its charges remaining."
            },
        )
    }

    private fun ProtectedAccess.toggle() {
        val enabled = HarpoonCharges.toggleInfernal(player)
        mes(
            if (enabled) {
                "Your infernal harpoon will now cook fish."
            } else {
                "Your infernal harpoon will no longer cook fish."
            },
        )
    }

    private fun ProtectedAccess.createHarpoon() {
        if (player.statBase("stat.fishing") < FISHING_REQ) {
            mes("You need a Fishing level of $FISHING_REQ to make an infernal harpoon.")
            return
        }
        if (player.statBase("stat.cooking") < COOKING_REQ) {
            mes("You need a Cooking level of $COOKING_REQ to make an infernal harpoon.")
            return
        }
        invDel(inv, SMOULDERING_STONE, 1)
        invDel(inv, DRAGON_HARPOON, 1)
        invAdd(inv, INFERNAL_HARPOON, 1)
        statAdvance("stat.cooking", COOKING_XP)
        statAdvance("stat.fishing", FISHING_XP)
        mes("You combine the smouldering stone with your dragon harpoon.")
    }

    private companion object {
        private const val SMOULDERING_STONE = "obj.smouldering_stone"
        private const val DRAGON_HARPOON = "obj.dragon_harpoon"
        private const val INFERNAL_HARPOON = "obj.infernal_harpoon"
        private const val INFERNAL_HARPOON_EMPTY = "obj.infernal_harpoon_empty"
        private const val FISHING_REQ = 75
        private const val COOKING_REQ = 85
        private const val COOKING_XP = 350.0
        private const val FISHING_XP = 200.0
    }
}
