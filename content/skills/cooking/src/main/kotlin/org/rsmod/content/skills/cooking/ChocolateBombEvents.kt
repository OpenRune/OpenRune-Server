package org.rsmod.content.skills.cooking

import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeldU
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The mould comes back with the finished bomb rather than when the half made bowl is baked. */
class ChocolateBombEvents : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeldU("obj.gianne_dough", MOULD) {
            val parts = mapOf("obj.gianne_dough" to 1, MOULD to 1)
            if (player.invExchange(parts, "obj.raw_gnomebowl")) {
                mes("You shape the dough in the gnomebowl mould.")
            }
        }
        onOpHeldU("obj.half_baked_bowl", "obj.chocolate_bar") { fill() }
        onOpHeldU("obj.half_baked_bowl", "obj.equa_leaves") { fill() }
        onOpHeldU(BAKED, "obj.pot_of_cream") { finish() }
        onOpHeldU(BAKED, "obj.chocolate_dust") { finish() }
        onOpHeld1("obj.burnt_gnomebowl") {
            player.invExchange(mapOf("obj.burnt_gnomebowl" to 1), MOULD)
        }
    }

    private fun ProtectedAccess.fill() {
        if (stat(COOKING) < LEVEL) {
            mes("You need a Cooking level of $LEVEL to make a chocolate bomb.")
            return
        }
        if (!player.invExchange(FILLING, "obj.aluft_half_baked_choc_bomb")) {
            mes("You need four chocolate bars and some equa leaves to fill the bowl.")
            return
        }
        statAdvance(COOKING, FILL_XP)
    }

    private fun ProtectedAccess.finish() {
        if (!player.invExchange(TOPPING, "obj.chocolate_bomb")) {
            mes("You need two pots of cream and some chocolate dust to finish the bomb.")
            return
        }
        invAdd(inv, MOULD)
        statAdvance(COOKING, FINISH_XP)
        mes("You make a chocolate bomb.")
        publish(PlayerActivityEvent(player, "chocolate_bomb"))
    }

    private companion object {
        const val COOKING = "stat.cooking"
        const val MOULD = "obj.gnomebowl_mould"
        const val BAKED = "obj.aluft_baked_choc_bomb"
        const val LEVEL = 42
        const val FILL_XP = 50.0
        const val FINISH_XP = 110.0
        val FILLING =
            mapOf("obj.half_baked_bowl" to 1, "obj.chocolate_bar" to 4, "obj.equa_leaves" to 1)
        val TOPPING = mapOf(BAKED to 1, "obj.pot_of_cream" to 2, "obj.chocolate_dust" to 1)
    }
}
