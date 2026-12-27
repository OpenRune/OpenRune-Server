package org.rsmod.content.other.treasuretrails

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Arthur stops and restarts the geodes, bottles and nests that hold clues.
 *
 * UNVERIFIED: his dialogue comes from the wiki, which also has him explain every kind of clue. He
 * does not offer those explanations here.
 */
class ArthurScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.clue_hunter_arthur") { talk(it.npc) }
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) =
        startDialogue(npc) {
            chatNpc(neutral, "What can I do for you?")
            while (choice2("Toggle gaining vesseled clue scrolls.", true, "Goodbye.", false)) {
                toggleVessels()
            }
            chatPlayer(neutral, "Goodbye.")
            chatNpc(happy, "So long and happy clue hunting!")
        }

    private suspend fun Dialogue.toggleVessels() {
        val stopping = !player.vesselsDisabled
        if (stopping) {
            chatPlayer(
                quiz,
                "Hey Arthur, can I stop receiving clues from vessels? They're clogging up my " +
                    "backpack!",
            )
            chatNpc(
                quiz,
                "Vessel containers include mining geodes, fishing bottles and clue nests. Are you " +
                    "sure you want to stop receiving them?",
            )
        } else {
            chatPlayer(quiz, "Hey Arthur, can I start receiving clues from vessels?")
            chatNpc(
                quiz,
                "Vessel containers include mining geodes, fishing bottles and clue nests. Are you " +
                    "sure you want to start receiving them, again?",
            )
        }
        val yes = "Yes please, I want to ${if (stopping) "stop" else "start"} receiving vesseled containers."
        if (!choice2(yes, true, "Nevermind.", false)) {
            return
        }
        chatPlayer(neutral, yes)
        player.vesselsDisabled = stopping
        chatNpc(
            happy,
            "Very well, you'll ${if (stopping) "no longer" else "now"} find clues from mining, " +
                "fishing and woodcutting.",
        )
        chatNpc(quiz, "Is there anything else I can help you with?")
    }
}

internal var Player.vesselsDisabled by boolVarBit("varbit.vesseled_clues_disabled")
