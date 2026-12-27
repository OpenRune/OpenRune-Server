package org.rsmod.content.travel.teleports

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The way to Ape Atoll after Monkey Madness I: Daero leads the player blindfolded from the Grand
 * Tree to the glider hangar, Waydar flies them to Crash Island and Lumdo takes them across. Their
 * `Travel` options hang on quest varbits, lifted at login for players whose quest counts as
 * completed. Every trip waits for the client to load the new map before its fade lifts.
 */
class ApeAtollPassageScript : PluginScript() {
    private var Player.daeroStage by intVarBit("varbit.mm_daero")
    private var Player.waydarStage by intVarBit("varbit.mm_waydar")
    private var Player.lumdoStage by intVarBit("varbit.mm_lumdo")

    override fun ScriptContext.startup() {
        onPlayerLogin { player.openPassage() }
        onOpNpc1("npc.mm_daero_2ops") { startDialogue(it.npc) { daero() } }
        onOpNpc3("npc.mm_daero_2ops") {
            if (inHangar()) {
                startDialogue(it.npc) { daero() }
            } else {
                objboxNp(BLINDFOLD, BLINDFOLDED)
                delay(1)
                leadToHangar()
            }
        }
        onOpNpc1("npc.mm_waydar_2ops") {
            startDialogue(it.npc) { if (inHangar()) waydarInHangar() else waydarOnBeach() }
        }
        onOpNpc3("npc.mm_waydar_2ops") { if (inHangar()) flyToCrashIsland() else flyHome() }
        onOpNpc1("npc.mm_lumdo_2ops") { startDialogue(it.npc) { lumdo() } }
        onOpNpc3("npc.mm_lumdo_2ops") { crossWithLumdo(crossingTicks = 3) }
    }

    private fun Player.openPassage() {
        if (QuestRequirements.hasCompleted(this, MONKEY_MADNESS_I)) {
            daeroStage = maxOf(daeroStage, 7)
            waydarStage = maxOf(waydarStage, 1)
            lumdoStage = maxOf(lumdoStage, 3)
        }
    }

    private fun ProtectedAccess.inHangar(): Boolean = coords.chebyshevDistance(HANGAR) <= HANGAR_RANGE

    private fun ProtectedAccess.onApeAtoll(): Boolean =
        coords.chebyshevDistance(APE_ATOLL) < coords.chebyshevDistance(BEACH)

    private suspend fun Dialogue.daero() {
        if (access.inHangar()) {
            // UNVERIFIED: wiki transcript; no recording talks to Daero here after the quest.
            chatNpc(neutral, "Speak to Waydar when you are ready to leave.")
            return
        }
        // UNVERIFIED: recorded during the quest. Afterwards the wiki lists a menu that also offers
        // the Royal Guard training, which belongs to the quest's rewards.
        chatNpc(neutral, "Hello again, adventurer. Would you like to return to the hangar?")
        if (menu("Yes" to true, "No" to false)) {
            chatPlayer(neutral, "Yes please.")
            objbox(BLINDFOLD, BLINDFOLDED)
            access.leadToHangar()
        }
    }

    private suspend fun Dialogue.waydarInHangar() {
        chatNpc(quiz, "Shall we return to Crash Island?")
        if (menu("Yes" to true, "No" to false)) {
            chatPlayer(neutral, "Yes, let's go.")
            chatNpc(neutral, "As you wish.")
            access.flyToCrashIsland()
        } else {
            // UNVERIFIED: wiki transcript.
            chatPlayer(neutral, "Not yet. I'll be back later.")
        }
    }

    /** UNVERIFIED: wiki transcript; no recording talks to Waydar here after the quest. */
    private suspend fun Dialogue.waydarOnBeach() {
        val goHome =
            menu(
                "Are you sure you cannot come to the island?" to false,
                "I need to return to your kingdom." to true,
            )
        if (goHome) {
            chatPlayer(neutral, "I need to return to your kingdom.")
            chatNpc(shifty, "Hmmm... as you wish... Why are you looking at me like that?")
            chatPlayer(shifty, "Oh, no reason...")
            access.flyHome()
        } else {
            chatPlayer(quiz, "Are you sure you cannot come to the island?")
            chatNpc(neutral, "I am sure.")
        }
    }

    private suspend fun Dialogue.lumdo() {
        if (access.onApeAtoll()) {
            chatPlayer(quiz, "Can you take me back to Crash Island?")
        } else {
            chatPlayer(quiz, "Can you take me back to Ape Atoll?")
        }
        chatNpc(neutral, "As you wish.")
        access.crossWithLumdo(crossingTicks = 4)
    }

    private suspend fun ProtectedAccess.leadToHangar() {
        fadeOverlay(0, 255, 0, 0, WALK_FADE_CYCLES)
        delay(4)
        telejump(HANGAR)
        loadDelay()
        fadeOverlay(0, 0, 0, 255, WALK_FADE_CYCLES)
        delay(4)
        ifClose()
        closeFadeOverlay(cycles = 1)
    }

    private suspend fun ProtectedAccess.flyToCrashIsland() =
        fly(HANGAR_STOP, CRASH_ISLAND_STOP, CRASH_ISLAND)

    private suspend fun ProtectedAccess.flyHome() {
        fly(CRASH_ISLAND_STOP, HANGAR_STOP, GNOMEBALL_PITCH)
        spam("You are dropped off from the glider near the Gnomeball pitch.")
    }

    private suspend fun ProtectedAccess.fly(origin: Int, stop: Int, destination: CoordGrid) {
        vars[JOURNEY] = CoordGrid(origin, stop, 0).packed
        ifOpenMainModal("interface.glidermap")
        fadeOverlay(GLIDER_FADE_COLOUR, 255, GLIDER_FADE_COLOUR, 0, GLIDER_FADE_CYCLES)
        delay(1)
        telejump(destination)
        loadDelay()
        fadeOverlay(GLIDER_FADE_COLOUR, 0, GLIDER_FADE_COLOUR, 255, GLIDER_FADE_CYCLES)
        delay(1)
        vars[JOURNEY] = NO_JOURNEY
        ifClose()
        closeFadeOverlay(cycles = 1)
    }

    /** UNVERIFIED: the way back from Ape Atoll, which is timed like the recorded way there. */
    private suspend fun ProtectedAccess.crossWithLumdo(crossingTicks: Int) {
        val destination = if (onApeAtoll()) BEACH else APE_ATOLL
        fadeOverlay(0, 255, 0, 0, WALK_FADE_CYCLES)
        ifClose()
        delay(crossingTicks)
        telejump(destination)
        loadDelay()
        fadeOverlay(0, 0, 0, 255, WALK_FADE_CYCLES)
        closeFadeOverlay()
    }

    private companion object {
        private const val MONKEY_MADNESS_I = "quest_monkeymadness1"
        private const val BLINDFOLD = "obj.eye_patch"
        private const val BLINDFOLDED = "You wear the blindfold Daero hands you."

        private const val JOURNEY = "varp.pilot_journey"
        private const val NO_JOURNEY = -1
        private const val CRASH_ISLAND_STOP = 8
        private const val HANGAR_STOP = 9

        private const val WALK_FADE_CYCLES = 50
        private const val GLIDER_FADE_CYCLES = 20
        private const val GLIDER_FADE_COLOUR = 1512708

        private val HANGAR = CoordGrid(2649, 4516, 0)
        private const val HANGAR_RANGE = 32
        private val CRASH_ISLAND = CoordGrid(2895, 2726, 0)
        private val GNOMEBALL_PITCH = CoordGrid(2393, 3465, 0)
        private val APE_ATOLL = CoordGrid(2802, 2707, 0)
        private val BEACH = CoordGrid(2892, 2724, 0)
    }
}
