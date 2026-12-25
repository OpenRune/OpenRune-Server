package org.rsmod.content.skills.construction.rooms

import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ChapelActions : PluginScript() {

    override fun ScriptContext.startup() {
        for (prefix in PRAYER_ALTAR_PREFIXES) {
            for (id in PohLocResolver.requireLocIds(prefix, op = 1, action = "Pray")) {
                onProtectedEvent<LocEvents.Op1>(id) { prayAtAltar() }
            }
        }
    }

    private fun ProtectedAccess.prayAtAltar() {
        statRestore("stat.prayer")
        mes("You recharge your Prayer points.")
    }

    private companion object {
        val PRAYER_ALTAR_PREFIXES = listOf(
            "poh_altar_saradomin",
            "poh_altar_zamorak",
            "poh_altar_guthix",
            "poh_altar_gnomechild",
        )
    }
}
