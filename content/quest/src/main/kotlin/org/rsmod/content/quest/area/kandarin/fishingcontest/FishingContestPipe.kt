package org.rsmod.content.quest.area.kandarin.fishingcontest

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onApLoc1
import org.rsmod.api.script.onApLocU
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.GARLIC
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.ITEM_ZOOM
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.STAGE_PIPES
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.STAGE_WILLOW
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The sewage pipes beside the best fishing spot. */
class FishingContestPipe
@Inject
constructor(private val contest: FishingContestQuest, private val bonzo: FishingContestBonzo) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onApLoc1(PIPE) { if (isWithinApRange(it.loc, PIPE_AP_RANGE)) search() }
        onApLocU(PIPE, GARLIC) { if (isWithinApRange(it.loc, PIPE_AP_RANGE)) stashGarlic() }
        onApLocU(PIPE) { if (isWithinApRange(it.loc, PIPE_AP_RANGE)) refuseItem() }
    }

    private suspend fun ProtectedAccess.refuseItem() {
        startDialogue {
            chatPlayer(neutral, "I really don't see the point in stuffing this up a dirty pipe!")
        }
    }

    private suspend fun ProtectedAccess.search() {
        startDialogue {
            if (player.garlicInPipe) {
                chatPlayer(neutral, "I shoved some garlic up here.")
            } else {
                chatPlayer(neutral, "Ewww - it's a smelly sewage pipe.")
            }
        }
    }

    private suspend fun ProtectedAccess.stashGarlic() {
        if (player.garlicInPipe) {
            search()
            return
        }
        objbox(GARLIC, ITEM_ZOOM, "You stash the garlic in the pipe.")
        if (player.garlicInPipe || !FishingContestItems.stashGarlic(player)) return
        player.garlicInPipe = true
        player.strangerSmelledGarlic = true
        if (contest.stage(player) == STAGE_WILLOW) {
            player.contestCatches = 0
            contest.setStage(this, STAGE_PIPES)
            with(bonzo) { driveOffStranger() }
        }
    }

    private companion object {
        const val PIPE = "loc.garlicpipe"

        /** The bank tile the pipes are used from is two tiles from the farthest one. */
        const val PIPE_AP_RANGE = 2
    }
}
