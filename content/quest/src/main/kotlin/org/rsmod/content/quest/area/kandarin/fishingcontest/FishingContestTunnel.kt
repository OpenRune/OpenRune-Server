package org.rsmod.content.quest.area.kandarin.fishingcontest

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.AUSTRI
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.VESTRI
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.travel.maptransports.MapTransportTable
import org.rsmod.game.entity.NpcList
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The tunnel under White Wolf Mountain. The way down needs the quest; the way up never does, so
 * nobody can be stuck inside.
 */
class FishingContestTunnel
@Inject
constructor(private val transports: MapTransportTable, private val npcList: NpcList) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.tunnelstairstop") { climbDown(it.loc, VESTRI) }
        onOpLoc1("loc.tunnelstairstop2") { climbDown(it.loc, AUSTRI) }
        onOpLoc1("loc.tunnelstairs") { climb(it.loc) }
        onOpLoc1("loc.tunnelstairs2") { climb(it.loc) }
    }

    private suspend fun ProtectedAccess.climbDown(stairs: BoundLocInfo, guard: String) {
        if (QuestRequirements.hasCompleted(player, "quest_fishingcontest")) {
            climb(stairs)
            return
        }
        // UNVERIFIED: the dwarf on this side turns the player away (guess).
        val dwarf = npcList.firstOrNull { it.isType(guard) }
        if (dwarf == null) {
            mes("The dwarves won't let you use their tunnel.")
            return
        }
        startDialogue(dwarf, faceFar = true) { chatNpc(angry, "You can't go down there!") }
    }

    private suspend fun ProtectedAccess.climb(stairs: BoundLocInfo) {
        with(transports) { travel(stairs.id, op = 1) }
    }
}
