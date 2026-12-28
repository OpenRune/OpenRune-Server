package org.rsmod.content.areas.city.karamja.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onApNpc3
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.shops.Shops
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PandemoniumShopkeepersScript @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc3("npc.pandemonium_fishmonger") {
            shops.open(player, it.npc, "Henderson's Catch of the Day", "inv.pandemonium_fishmonger")
        }
        onOpNpc3("npc.steve_beanie") { openPub(it.npc) }
        onApNpc3("npc.steve_beanie") {
            if (isWithinDistance(it.npc, 2)) {
                openPub(it.npc)
            } else {
                apRange(2)
            }
        }
    }

    private fun ProtectedAccess.openPub(npc: Npc) {
        val inventory =
            if (player.vars[WHIRLPOOL_UNLOCK] != 0) {
                "inv.pub_pandemonium_2"
            } else {
                "inv.pub_pandemonium"
            }
        shops.open(player, npc, "The Pandemonium", inventory)
    }

    private companion object {
        const val WHIRLPOOL_UNLOCK =
            "varbit.sailing_bt_tempor_tantrum_collected_whirlpool_surprise"
    }
}
