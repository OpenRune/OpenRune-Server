package org.rsmod.content.skills.farming

import jakarta.inject.Inject
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onEvent
import org.rsmod.events.EventBus
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FarmingCelastrusStaffScript @Inject constructor(private val events: EventBus) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onEvent<FarmingHarvestEvent> {
            if (crop.kind == PatchKind.CELASTRUS) {
                VarPlayerIntMapSetter.set(player, HARVESTED_BARK, 1)
            }
        }
        onEvent<SkillingActionCompleteEvent> {
            val made = context as? SkillingActionContext.Product ?: return@onEvent
            val fletched =
                made.item == "obj.battlestaff" && made.source is SkillingProductSource.Crafting
            if (!fletched || player.vars[HARVESTED_BARK] == 0) return@onEvent
            if (FarmingGuild.inside(player.coords)) {
                events.publish(PlayerActivityEvent(player, "celastrus_battlestaff"))
            }
        }
    }

    private companion object {
        const val HARVESTED_BARK = "varbit.kourend_diary_celastrus"
    }
}
