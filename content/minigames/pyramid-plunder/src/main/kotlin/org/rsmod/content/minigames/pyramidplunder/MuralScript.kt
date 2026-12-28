package org.rsmod.content.minigames.pyramidplunder

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The murals in the antechambers keep count of the golden chests a player has opened. */
class MuralScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.ntk_tomb_wall_scoreboard") { read() }
    }

    private fun ProtectedAccess.read() {
        val lines = listOf(title(), "") + records()
        ifOpenMainModal("interface.ntk_scores")
        LINES.forEachIndexed { index, line -> ifSetText(line, lines.getOrElse(index) { "" }) }
    }

    private fun ProtectedAccess.title(): String =
        "Historical records of ${player.displayName}'s golden chest pillaging:"

    private fun ProtectedAccess.records(): List<String> {
        val opened = (1..PlunderRooms.count).associateWith(player::chestsOpened)
        if (opened.values.all { it == 0 }) return listOf(NOTHING_OPENED)
        return opened.map { (room, count) ->
            // UNVERIFIED: the wiki only shows the plural.
            "Room $room : $count ${if (count == 1) "chest" else "chests"} opened."
        }
    }

    private companion object {
        const val NOTHING_OPENED = "At the time of writing, no pillaging has taken place here."

        val LINES =
            listOf(
                "component.ntk_scores:messagescroll1_hw",
                "component.ntk_scores:messagescroll2_hw",
                "component.ntk_scores:messagescroll3_hw",
                "component.ntk_scores:messagescroll4_hw",
                "component.ntk_scores:messagescroll5_hw",
                "component.ntk_scores:messagescroll6_hw",
                "component.ntk_scores:messagescroll7_hw",
                "component.ntk_scores:messagescroll8_hw",
                "component.ntk_scores:messagescroll9_hw",
                "component.ntk_scores:messagescroll10_hw",
            )
    }
}
