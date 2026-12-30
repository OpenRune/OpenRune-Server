package org.rsmod.content.quest.area.kandarin.fishingcontest

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.hook.SpadeDigHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.SPADE
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.WORM
import org.rsmod.content.quest.util.doorCrossing
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FishingContestWoods @Inject constructor(private val locRepo: LocRepository) :
    PluginScript(), SpadeDigHook {
    private val vineIds = VINES.map { it.asRSCM(RSCMType.LOC) }.toSet()

    override fun ScriptContext.startup() {
        for (vine in VINES) {
            onOpLoc1(vine) { checkVine() }
        }
        onOpLoc1("loc.mcgruborlooserailing") { squeezeThrough(it.loc) }
    }

    // UNVERIFIED: a spade works up to one tile from a vine (guess).
    override fun claims(player: Player): Boolean =
        (-1..1).any { x ->
            (-1..1).any { z ->
                locRepo.findAll(player.coords.translate(x, z)).any { it.id in vineIds }
            }
        }

    override suspend fun ProtectedAccess.beforeDig(): Boolean {
        digWorm()
        return false
    }

    override suspend fun ProtectedAccess.dig() = Unit

    private suspend fun ProtectedAccess.checkVine() {
        if (SPADE !in player.inv) {
            mes("You need a spade to dig up this vine.")
            return
        }
        digWorm()
        delay(DIG_REST_TICKS)
    }

    private suspend fun ProtectedAccess.digWorm() {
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
    }

    private suspend fun ProtectedAccess.squeezeThrough(railing: BoundLocInfo) {
        val (near, far) = doorCrossing(coords, railing.coords, railing.shape, railing.angle)
        if (coords != near) forcedWalk(near, 1)
        // UNVERIFIED: the angle going west, as only the way east was recorded (guess).
        val angle = if (far.x > near.x) EASTWARD_ANGLE else WESTWARD_ANGLE
        spam("You squeeze through the loose railing.")
        anim("seq.railing_squeeze")
        exactMove(near, far, delay1 = SQUEEZE_START, delay2 = SQUEEZE_END, dir = angle)
        delay(SQUEEZE_TICKS)
    }

    private companion object {
        const val DIG_REST_TICKS = 2
        const val SQUEEZE_START = 15
        const val SQUEEZE_END = 90
        const val SQUEEZE_TICKS = 3
        const val EASTWARD_ANGLE = 512
        const val WESTWARD_ANGLE = 1536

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
