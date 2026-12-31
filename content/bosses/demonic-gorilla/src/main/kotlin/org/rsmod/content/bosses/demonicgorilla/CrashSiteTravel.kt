package org.rsmod.content.bosses.demonicgorilla

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.questProgress by intVarBit("varbit.mm2_progress")
private var Player.skipFencePrompt by boolVarBit("varbit.crash_site_skip_fence_prompt")

/** The way from the Gnome Stronghold to the crash site and down into its cavern. */
class CrashSiteTravel : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogin { openFence(player) }
        onOpLoc1("loc.mm2_stronghold_fence_broken") {
            if (it.loc.coords == STRONGHOLD_FENCE) leaveStronghold() else returnToStronghold()
        }
        onOpLoc1("loc.mm2_cavern_entrance") { enterCavern() }
        onOpLoc1("loc.mm2_cave_boss_exit") { leaveCavern() }
    }

    /**
     * The client only shows the gap in the fence from a late stage of Monkey Madness II on. When
     * the quest counts as complete by configuration, its varbit has to read finished as well. Its
     * varp is temporary, so this never ends up in a save.
     */
    private fun openFence(player: Player) {
        val completed = QuestRequirements.hasCompleted(player, MONKEY_MADNESS_II)
        if (completed && player.questProgress < MONKEY_MADNESS_II_COMPLETE) {
            player.questProgress = MONKEY_MADNESS_II_COMPLETE
        }
    }

    private suspend fun ProtectedAccess.leaveStronghold() {
        if (!player.skipFencePrompt) {
            val choice =
                choice3(
                    "Yes.",
                    FenceChoice.Leave,
                    "Yes, and don't ask again.",
                    FenceChoice.LeaveAlways,
                    "No.",
                    FenceChoice.Stay,
                    title = "Leave the Gnome Stronghold?",
                )
            if (choice == FenceChoice.Stay) return
            if (choice == FenceChoice.LeaveAlways) player.skipFencePrompt = true
        }
        passFence(CRASH_SITE)
    }

    // UNVERIFIED: no recording takes the way back, so it mirrors the way in and asks nothing.
    private suspend fun ProtectedAccess.returnToStronghold() = passFence(STRONGHOLD)

    private suspend fun ProtectedAccess.passFence(dest: CoordGrid) {
        fadeOut()
        delay(2)
        telejump(dest)
        delay(1)
        fadeIn()
        closeFadeOverlay(cycles = 2)
    }

    private suspend fun ProtectedAccess.enterCavern() {
        fadeOut()
        delay(2)
        mes("You enter the cavern beneath the crash site.")
        mes("Why would you want to go in there?")
        telejump(CAVERN)
        fadeIn()
        closeFadeOverlay(cycles = 2)
    }

    // UNVERIFIED: no recording climbs the rope. It leads to where players enter the cavern.
    private suspend fun ProtectedAccess.leaveCavern() {
        fadeOut()
        delay(2)
        telejump(CAVERN_ENTRANCE)
        fadeIn()
        closeFadeOverlay(cycles = 2)
    }

    private fun ProtectedAccess.fadeOut() =
        fadeOverlay(0, FADE_CLEAR, 0, FADE_BLACK, FADE_CLIENT_CYCLES)

    private fun ProtectedAccess.fadeIn() =
        fadeOverlay(0, FADE_BLACK, 0, FADE_CLEAR, FADE_CLIENT_CYCLES)

    private enum class FenceChoice {
        Leave,
        LeaveAlways,
        Stay,
    }

    private companion object {
        private const val MONKEY_MADNESS_II = "quest_monkeymadness2"
        private const val MONKEY_MADNESS_II_COMPLETE = 195

        private const val FADE_CLEAR = 255
        private const val FADE_BLACK = 0
        private const val FADE_CLIENT_CYCLES = 50

        private val STRONGHOLD_FENCE = CoordGrid(2435, 3520, 0)
        private val STRONGHOLD = CoordGrid(2435, 3519, 0)
        private val CRASH_SITE = CoordGrid(1987, 5568, 0)
        private val CAVERN_ENTRANCE = CoordGrid(2026, 5611, 0)
        private val CAVERN = CoordGrid(2128, 5647, 0)
    }
}
