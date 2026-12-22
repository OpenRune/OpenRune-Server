package org.rsmod.content.areas.city.kandarin

import dev.openrune.ServerCacheManager
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LegendsGuildTotem : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.lg_totem_pole_legends_desktop") {
            mes("A totem pole. It could recharge a skills necklace or a combat bracelet.")
        }
        onOpLoc1("loc.lg_totem_pole_legends_osm") {
            val worn = (NECKLACES + BRACELETS).firstOrNull { it in inv }
            if (worn == null) {
                mes("You have no jewellery that the totem can recharge.")
            } else {
                recharge(worn)
            }
        }
        for (jewellery in NECKLACES + BRACELETS) {
            onOpLocU("loc.lg_totem_pole_legends", jewellery) { recharge(jewellery, it.invSlot) }
        }
    }

    private suspend fun ProtectedAccess.recharge(obj: String, slot: Int = -1) {
        arriveDelay()
        val charged = if (obj in NECKLACES) CHARGED_NECKLACE else CHARGED_BRACELET
        val held = if (slot != -1) slot else inv.indices.first { inv[it].isType(obj) }
        val item = checkNotNull(ServerCacheManager.getItem(charged))
        if (!inv[held].isType(obj) || invReplaceSlot(inv, held, 1, item).failure) {
            return
        }
        anim("seq.human_pickuptable")
        mes("You touch the jewellery against the totem pole and feel a power emanating from it.")
        publish(PlayerActivityEvent(player, "totem_recharge"))
    }

    private companion object {
        const val CHARGED_NECKLACE = "obj.jewl_necklace_of_skills_4"
        const val CHARGED_BRACELET = "obj.jewl_bracelet_of_combat_4"
        val NECKLACES =
            listOf(
                "obj.jewl_necklace_of_skills",
                "obj.jewl_necklace_of_skills_1",
                "obj.jewl_necklace_of_skills_2",
                "obj.jewl_necklace_of_skills_3",
            )
        val BRACELETS =
            listOf(
                "obj.jewl_bracelet_of_combat",
                "obj.jewl_bracelet_of_combat_1",
                "obj.jewl_bracelet_of_combat_2",
                "obj.jewl_bracelet_of_combat_3",
            )
    }
}
