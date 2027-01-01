package org.rsmod.content.skills.construction.rooms

import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.PohDefinitions
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TrophyActions @Inject constructor(private val menu: TrophyMenu) : PluginScript() {

    override fun ScriptContext.startup() {
        for (display in Trophies.all()) {
            val loc = checkNotNull(PohDefinitions.resolveBuiltLoc(display)) { display.name }
            onProtectedEvent<LocEvents.Op2>(loc.id) { with(menu) { openTrophies(it.loc.coords) } }
        }
        for (component in TrophyMenu.TIER_COMPONENTS) {
            onIfModalButton(component) {
                with(menu) {
                    if (it.op == IfButtonOp.Op10) {
                        examineTrophy(it.comsub)
                    } else {
                        displayTrophy(it.comsub)
                    }
                }
            }
        }
        onIfModalButton("component.poh_trophy_side:items") {
            if (it.op == IfButtonOp.Op10) {
                objExamine(inv, it.comsub)
            } else {
                with(menu) { mountTrophy(it.comsub) }
            }
        }
    }
}
