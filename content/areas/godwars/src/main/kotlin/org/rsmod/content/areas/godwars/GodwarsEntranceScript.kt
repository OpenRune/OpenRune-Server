package org.rsmod.content.areas.godwars

import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GodwarsEntranceScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.godwars_entrance_groundhole02") { climbDown() }
    }

    private suspend fun ProtectedAccess.climbDown() {
        arriveDelay()
        anim("seq.human_reachforladder")
        mes("You climb down the rope.", ChatType.Spam)
        delay()
        telejump(ENTRANCE_LANDING, TeleportType.Exempt)
    }

    private companion object {
        val ENTRANCE_LANDING = CoordGrid(2882, 5311, 2)
    }
}
