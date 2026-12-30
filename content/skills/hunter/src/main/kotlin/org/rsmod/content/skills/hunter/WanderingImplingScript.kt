package org.rsmod.content.skills.hunter

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ClientScripts.highlightingOff
import org.rsmod.api.player.output.ClientScripts.highlightingOn
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.player.PlayerRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class WanderingImplingScript
@Inject
constructor(private val circles: CropCircles, private val playerRepo: PlayerRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(IMPLING) { startDialogue(it.npc) { tellOfSister() } }
        onOpNpc3(IMPLING) {
            val circle = circles.current
            if (circle == null) startDialogue(it.npc) { tellOfSleep() } else show(circle)
        }
    }

    // UNVERIFIED: the expressions of his dialogue (guess)
    private suspend fun Dialogue.tellOfSister() {
        chatNpc(quiz, "Is it here? Is it there? Is it elsewhere?")
        chatPlayer(quiz, "Is what where?")
        chatNpc(neutral, "This gate's sister...")
        chatPlayer(neutral, "I didn't know gates had relations.")
        chatNpc(
            neutral,
            "Oh yes. This one here - she is calm and boring. She stays here all the time. She doesn't like to move, " +
                "but her sister is fidgety and refuses to stay in the same place for more than half an hour.",
        )
        chatPlayer(quiz, "So where is the, errr, fidgety sister at the moment?")
        val circle = circles.current
        if (circle == null) {
            tellOfSleep()
            return
        }
        chatNpc(neutral, "Oh well. I don't know what you humans call these places. Let me show you.")
        access.show(circle)
    }

    private suspend fun Dialogue.tellOfSleep() =
        chatNpc(neutral, "Oh she's asleep at the moment. I'm sure she'll go somewhere in the next half an hour though.")

    // UNVERIFIED: the scene on a normal world, and the same view of each field (Leagues capture, south of Varrock alone)
    internal suspend fun ProtectedAccess.show(circle: CoordGrid) {
        val back = coords
        ifClose()
        clearHealthHud()
        fadeOverlay(0, SHOWN, 0, HIDDEN, FADE_CYCLES)
        delay(FADE_TICKS)
        var shown = false
        try {
            begin(circle)
            delay(1)
            camMoveTo(circle.translate(-4, -4), height = 80, rate = SNAP_RATE, rate2 = SNAP_RATE)
            camLookAt(circle.translate(-1, -1), height = 10, rate = SNAP_RATE, rate2 = SNAP_RATE)
            fadeOverlay(0, HIDDEN, 0, SHOWN, FADE_CYCLES)
            flyTo(circle.translate(-11, -11))
            delay(7)
            flyTo(circle.translate(-1, -13))
            delay(5)
            flyTo(circle.translate(9, -11))
            delay(5)
            fadeOverlay(0, SHOWN, 0, HIDDEN, FADE_CYCLES)
            delay(2)
            telejump(back, TeleportType.Exempt)
            delay(2)
            shown = true
        } finally {
            if (!shown) {
                telejump(back, TeleportType.Exempt)
                player.delay = player.processedMapClock
            }
            end()
        }
        fadeOverlay(0, HIDDEN, 0, SHOWN, FADE_CYCLES)
        closeFadeOverlay()
    }

    private fun ProtectedAccess.flyTo(eye: CoordGrid) = camMoveTo(eye, height = 2000, rate = FLY_RATE, rate2 = FLY_RATE)

    private fun ProtectedAccess.begin(circle: CoordGrid) {
        camModeClose()
        hideTopLevel()
        hideEntityOps()
        hideHealthHud()
        tempDisableAcceptAid()
        transmog(UNSEEN)
        rebuildAppearance()
        telejump(circle.translate(-9, -4), TeleportType.Exempt)
        playerRepo.hide(player)
        closeTopLevelTabsLenient()
        highlightingOff(player)
        minimapHideMap()
    }

    private fun ProtectedAccess.end() {
        playerRepo.reveal(player)
        showEntityOps()
        camModeReset()
        showTopLevel()
        showHealthHud()
        restoreLastAcceptAid()
        resetTransmog()
        rebuildAppearance()
        camReset()
        openTopLevelTabs()
        highlightingOn(player)
        minimapReset()
        closeFadeOverlayNow()
    }

    private companion object {
        const val IMPLING = "npc.ii_lost_impling"
        const val UNSEEN = "npc.desert_treasure_invisible_npc"
        const val SHOWN = 255
        const val HIDDEN = 0
        const val FADE_CYCLES = 50
        const val FADE_TICKS = 3
        const val SNAP_RATE = 232
        const val FLY_RATE = 5
    }
}
