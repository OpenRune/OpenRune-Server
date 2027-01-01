package org.rsmod.content.generic.npcs.shops

import jakarta.inject.Inject
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.shops.Shops
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SkillMasterShops @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc3("npc.hickton") {
            shops.open(player, it.npc, "Hickton's Archery Emporium.", "inv.archeryshop2")
        }
        onOpNpc3("npc.magic_store_owner2") {
            shops.open(player, it.npc, "Magic Guild Store", "inv.magicguildshop2")
        }
        onOpNpc3("npc.ranging_guild_armour_salesman") {
            shops.open(
                player,
                it.npc,
                "Aaron's Archery Appendages.",
                "inv.ranging_guild_armourshop",
            )
        }
    }
}
