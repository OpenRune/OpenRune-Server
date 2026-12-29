package org.rsmod.content.skills.construction.rooms

import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ChapelActions : PluginScript() {

    override fun ScriptContext.startup() {
        for (altar in ALTARS) {
            val id = PohLocResolver.requireLocId(altar, op = 1, action = "Pray")
            onProtectedEvent<LocEvents.Op1>(id) { prayAtAltar() }
        }
    }

    private fun ProtectedAccess.prayAtAltar() {
        statRestore("stat.prayer")
        mes("You recharge your Prayer points.")
    }

    private companion object {
        val ALTARS =
            listOf(
                "loc.poh_altar_saradomin_1",
                "loc.poh_altar_saradomin_2",
                "loc.poh_altar_saradomin_3",
                "loc.poh_altar_saradomin_4",
                "loc.poh_altar_saradomin_5",
                "loc.poh_altar_saradomin_6",
                "loc.poh_altar_saradomin_7",
                "loc.poh_altar_zamorak_1",
                "loc.poh_altar_zamorak_2",
                "loc.poh_altar_zamorak_3",
                "loc.poh_altar_zamorak_4",
                "loc.poh_altar_zamorak_5",
                "loc.poh_altar_zamorak_6",
                "loc.poh_altar_zamorak_7",
                "loc.poh_altar_guthix_1",
                "loc.poh_altar_guthix_2",
                "loc.poh_altar_guthix_3",
                "loc.poh_altar_guthix_4",
                "loc.poh_altar_guthix_5",
                "loc.poh_altar_guthix_6",
                "loc.poh_altar_guthix_7",
                "loc.poh_altar_gnomechild_1",
                "loc.poh_altar_gnomechild_2",
                "loc.poh_altar_gnomechild_3",
                "loc.poh_altar_gnomechild_4",
                "loc.poh_altar_gnomechild_5",
                "loc.poh_altar_gnomechild_6",
                "loc.poh_altar_gnomechild_7",
            )
    }
}
