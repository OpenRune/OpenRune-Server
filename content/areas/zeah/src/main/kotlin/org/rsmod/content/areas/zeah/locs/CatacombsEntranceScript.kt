package org.rsmod.content.areas.zeah.locs

import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The statue outside Kourend Castle, whose plinth hides the way down to the Catacombs. */
class CatacombsEntranceScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.zeah_kourend_statue_plinth") { enterCatacombs() }
    }

    private suspend fun ProtectedAccess.enterCatacombs() {
        arriveDelay()
        mes("You investigate what looks like hinges on the plaque and find it opens.")
        anim("seq.human_pickupfloor")
        delay(1)
        mes("You climb down the hole.")
        fadeOverlay(0, 255, 0, 0, FADE_CYCLES)
        delay(2)
        telejump(CATACOMBS, TeleportType.Exempt)
        delay(2)
        fadeOverlay(0, 0, 0, 255, FADE_CYCLES)
        closeFadeOverlay(2)
    }

    private companion object {
        val CATACOMBS = CoordGrid(1666, 10050, 0)
        const val FADE_CYCLES = 50
    }
}
