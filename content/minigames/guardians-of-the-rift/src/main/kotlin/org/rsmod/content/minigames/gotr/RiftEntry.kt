package org.rsmod.content.minigames.gotr

import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onGameStartup
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class RiftEntry @Inject constructor(private val game: RiftGame) : PluginScript() {
    override fun ScriptContext.startup() {
        onGameStartup { game.startup() }
        onEvent<GameLifecycle.LateCycle> { game.tick() }
        onPlayerLogin { game.resume(player) }

        for (barrier in BARRIERS) {
            onOpLoc1(barrier) { pass(asksFirst = true) }
            onOpLoc3(barrier) { pass(asksFirst = false) }
            onOpLoc4(barrier) { player.portalEffectsOff = !player.portalEffectsOff }
        }
    }

    private suspend fun ProtectedAccess.pass(asksFirst: Boolean) {
        if (RiftMap.isInTemple(coords)) {
            leave(asksFirst)
        } else {
            enter()
        }
    }

    private suspend fun ProtectedAccess.leave(asksFirst: Boolean) {
        if (asksFirst) {
            val leaves =
                choice2("Yes.", true, "No.", false, title = "Are you sure you want to leave?")
            if (!leaves) return
        }
        game.leave(player)
        telejump(CoordGrid(coords.x, OUTSIDE_ROW))
    }

    private suspend fun ProtectedAccess.enter() {
        if (!game.isEntryOpen) {
            refuse()
            return
        }
        if (!player.portalEffectsAsked) {
            askAboutEffects()
            if (!game.isEntryOpen) {
                refuse()
                return
            }
        }
        game.enter(player)
        telejump(CoordGrid(coords.x, INSIDE_ROW))
    }

    /** UNVERIFIED: only recorded after a game; the text for a running one is not. */
    private suspend fun ProtectedAccess.refuse() {
        mesbox(
            "It looks like the adventurers within are just finishing up. " +
                "You must wait until they are done to join."
        )
    }

    private suspend fun ProtectedAccess.askAboutEffects() {
        mesbox(
            "You are about to enter the Guardians of the Rift. The minigame uses full screen " +
                "effects which may be distressing to some players."
        )
        val answer =
            choice4(
                "Yes.",
                EffectsAnswer(disables = true, isFinal = false),
                "Yes, and don't ask again.",
                EffectsAnswer(disables = true, isFinal = true),
                "No.",
                EffectsAnswer(disables = false, isFinal = false),
                "No, and don't ask again.",
                EffectsAnswer(disables = false, isFinal = true),
                title = "Would you like to disable these effects?",
            )
        player.portalEffectsOff = answer.disables
        if (answer.isFinal) {
            player.portalEffectsAsked = true
            mesbox(
                "You have disabled the prompt for visual effects. It will not show up again. If " +
                    "you'd like to change your settings you can do so by right- clicking on this " +
                    "barrier and selecting visual-effects."
            )
        }
    }

    private data class EffectsAnswer(val disables: Boolean, val isFinal: Boolean)

    private companion object {
        const val OUTSIDE_ROW = 9482
        const val INSIDE_ROW = 9484

        val BARRIERS =
            listOf("loc.gotr_barrier", "loc.gotr_barrier_closed", "loc.gotr_barrier_noentry")
    }
}
