package org.rsmod.content.quest.area.kandarin.fishingcontest

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.SPADE
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.WORM
import org.rsmod.content.quest.util.doorCrossing
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The loose railing into McGrubor's Wood and the red vines that grow there. */
class FishingContestWoods : PluginScript() {
    override fun ScriptContext.startup() {
        for (vine in VINES) {
            onOpLoc1(vine) { digVine() }
        }
        onOpLoc1("loc.mcgruborlooserailing") { squeezeThrough(it.loc) }
    }

    private suspend fun ProtectedAccess.digVine() {
        if (SPADE !in player.inv) {
            mes("You need a spade to dig up this vine.")
            return
        }
        anim("seq.human_dig")
        soundSynth("synth.digspade")
        delay(1)
        mes("You dig in amongst the vines.")
        if (FishingContestItems.give(player, WORM)) {
            mes("You find a red vine worm.")
        } else {
            // UNVERIFIED: the message when a worm doesn't fit (guess).
            mes("You don't have enough inventory space to hold any worms.")
        }
        delay(DIG_REST_TICKS)
    }

    private suspend fun ProtectedAccess.squeezeThrough(railing: BoundLocInfo) {
        val (near, far) = doorCrossing(coords, railing.coords, railing.shape, railing.angle)
        if (coords != near) forcedWalk(near, 1)
        val facing = if (far.x < near.x) FACE_WEST else FACE_EAST
        spam("You squeeze through the loose railing.")
        anim("seq.railing_squeeze")
        exactMove(near, far, delay1 = SQUEEZE_START, delay2 = SQUEEZE_END, dir = facing)
        delay(SQUEEZE_TICKS)
    }

    private companion object {
        const val DIG_REST_TICKS = 2
        const val SQUEEZE_START = 15
        const val SQUEEZE_END = 90
        const val SQUEEZE_TICKS = 3
        const val FACE_WEST = 512
        const val FACE_EAST = 1536

        val VINES =
            listOf(
                "loc.red_worm_vine",
                "loc.red_worm_corner",
                "loc.red_worm_end",
                "loc.red_worm_junction",
                "loc.red_worm_diag1",
                "loc.red_worm_diag3",
                "loc.red_worm_diagfiller",
                "loc.red_worm_end_diag",
            )
    }
}
