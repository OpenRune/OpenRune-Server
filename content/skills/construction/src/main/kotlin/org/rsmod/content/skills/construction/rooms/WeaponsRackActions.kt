package org.rsmod.content.skills.construction.rooms

import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class WeaponsRackActions : PluginScript() {

    override fun ScriptContext.startup() {
        PohLocResolver.requireLocId("loc.poh_weapons_rack_gloves", op = 1, action = "Search weapons rack").let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { takeWeapon(1) }
        }
        PohLocResolver.requireLocId("loc.poh_weapons_rack_gloves+woodenstuff", op = 1, action = "Search weapons rack").let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { takeWeapon(2) }
        }
        PohLocResolver.requireLocId("loc.poh_weapons_rack_gloves+woodenstuff+pugels", op = 1, action = "Search weapons rack").let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { takeWeapon(3) }
        }
    }

    private suspend fun ProtectedAccess.takeWeapon(tier: Int) {
        val chosen = when (tier) {
            1 -> choice2(
                "Boxing gloves (red)", RED_GLOVES,
                "Boxing gloves (blue)", BLUE_GLOVES,
                title = "Take which item?",
            )
            2 -> choice4(
                "Boxing gloves (red)", RED_GLOVES,
                "Boxing gloves (blue)", BLUE_GLOVES,
                "Wooden sword", WOODEN_SWORD,
                "Wooden shield", WOODEN_SHIELD,
                title = "Take which item?",
            )
            else -> choice5(
                "Boxing gloves (red)", RED_GLOVES,
                "Boxing gloves (blue)", BLUE_GLOVES,
                "Wooden sword", WOODEN_SWORD,
                "Wooden shield", WOODEN_SHIELD,
                "Pugel", PUGEL,
                title = "Take which item?",
            )
        }
        if (inv.freeSpace() < 1) {
            mes("You don't have enough inventory space.")
            return
        }
        player.invAdd(inv, chosen, 1)
        mes("You take an item from the weapons rack.")
    }

    private companion object {
        const val RED_GLOVES = "obj.poh_boxing_gloves_red"
        const val BLUE_GLOVES = "obj.poh_boxing_gloves_blue"
        const val WOODEN_SWORD = "obj.poh_wooden_sword"
        const val WOODEN_SHIELD = "obj.poh_wooden_shield"
        const val PUGEL = "obj.poh_pugel"
    }
}
