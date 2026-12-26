package org.rsmod.content.skills.construction.rooms

import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TopiaryCombatActions : PluginScript() {

    override fun ScriptContext.startup() {
        for (bush in TOPIARY_BUSHES) {
            val id = PohLocResolver.requireLocId(bush, op = 4, action = "Clip topiary")
            onProtectedEvent<LocEvents.Op4>(id) {
                mes("You need secateurs and a kill count to shape this bush.")
            }
        }
    }

    private companion object {
        val TOPIARY_BUSHES =
            listOf(
                "loc.poh_topiary_null",
                "loc.poh_topiary_kraken",
                "loc.poh_topiary_zulrah",
                "loc.poh_topiary_kq",
                "loc.poh_topiary_cerb",
                "loc.poh_topiary_sire",
                "loc.poh_topiary_skotizo",
                "loc.poh_topiary_vorkath",
                "loc.poh_topiary_hydra",
                "loc.poh_topiary_nightmare",
            )
    }
}
