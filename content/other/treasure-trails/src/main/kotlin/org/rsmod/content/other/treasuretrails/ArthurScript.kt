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
 * UNVERIFIED: how the ten clue types are split over pages, the page buttons, and his expressions
 * outside the greeting, the beginner clues and the farewell.
 */
class ArthurScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.clue_hunter_arthur") { talk(it.npc) }
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) =
        startDialogue(npc) {
            chatNpc(neutral, "What can I do for you?")
            while (true) {
                when (chooseTopic()) {
                    Topic.Beginner -> beginnerClues()
                    Topic.Advanced -> advancedClues()
                    Topic.Types -> clueTypes()
                    Topic.Vessels -> toggleVessels()
                    Topic.Goodbye -> break
                }
            }
            chatPlayer(neutral, "Goodbye.")
            chatNpc(neutral, "So long and happy clue hunting!")
        }

    private suspend fun Dialogue.chooseTopic(): Topic =
        choice5(
            "Ask about beginner clues.", Topic.Beginner,
            "Ask about more advanced clues.", Topic.Advanced,
            "Ask about the types of clues.", Topic.Types,
            "Toggle gaining vesseled clue scrolls.", Topic.Vessels,
            "Goodbye.", Topic.Goodbye,
        )

    private suspend fun Dialogue.beginnerClues() {
        chatPlayer(quiz, "What are beginner clues?")
        mesbox("Arthur's eyes light up.")
        chatNpc(
            happy,
            "Beginner clues are the lowest tier of clue scroll and as such only require a couple " +
                "of steps to solve.",
        )
        chatNpc(
            happy,
            "Beginner clues are gained through various activities. Those activities are as follows.",
        )
        chatNpc(
            happy,
            "Slaying monsters for a chance at a clue being dropped. I hear goblins are sneaky, " +
                "maybe they have some clue scrolls on them ripe for the taking.",
        )
        chatNpc(
            happy,
            "Maybe someone left one in the cow field, who knows where you could obtain them.",
        )
        chatNpc(
            happy,
            "Beginner clues have also been known to be left in geodes while mining, as well as " +
                "sometimes in bottles that you may fish up from time to time and from nests " +
                "which fall out of trees.",
        )
        chatNpc(sad, "Although this is a much rarer occurrence.")
        chatNpc(
            sad,
            "Unlike more advanced clues, you should not expect to get very valuable items from " +
                "completing a beginner clue.",
        )
    }

    private suspend fun Dialogue.advancedClues() {
        chatPlayer(quiz, "What are more advanced clues?")
        chatNpc(happy, "Advanced clues have tiers between easy and master.")
        chatNpc(
            neutral,
            "You can gain advanced clues the same way you would get a beginner clue. But to get " +
                "higher tier scrolls you will need to defeat more powerful foes.",
        )
        chatNpc(
            neutral,
            "The chance to get a higher tier clue from geodes, bottles and nests is lower the " +
                "higher the tier. But if you chop down higher-level trees you will have a higher " +
                "chance of receiving a nest which contains a clue. Same with fishing and mining.",
        )
        chatNpc(neutral, "The only exception to this is master clue scrolls.")
        chatNpc(
            neutral,
            "Master clues can only be obtained as a rare chance when opening your casket or by " +
                "handing in one of every type of clue, apart from beginner, to Watson who resides " +
                "in Hosidius.",
        )
        chatNpc(happy, "But with more advanced tiers of clue, come better loot.")
    }

    private suspend fun Dialogue.clueTypes() {
        var page = 0
        while (true) {
            when (val choice = chooseClueType(page)) {
                is TypeChoice.Page -> page = choice.index
                is TypeChoice.Explain -> choice.lines.forEach { chatNpc(neutral, it) }
                TypeChoice.Back -> return
            }
        }
    }

    private suspend fun Dialogue.chooseClueType(page: Int): TypeChoice =
        when (page) {
            0 ->
                choice5(
                    "Anagrams.", TypeChoice.Explain(ANAGRAMS),
                    "Challenge scrolls.", TypeChoice.Explain(CHALLENGE_SCROLLS),
                    "Cipher clues.", TypeChoice.Explain(CIPHER_CLUES),
                    "Coordinate clues.", TypeChoice.Explain(COORDINATE_CLUES),
                    "More options...", TypeChoice.Page(1),
                )
            1 ->
                choice5(
                    "Cryptic clues.", TypeChoice.Explain(CRYPTIC_CLUES),
                    "Emote clues.", TypeChoice.Explain(EMOTE_CLUES),
                    "Hot Cold clues.", TypeChoice.Explain(HOT_COLD_CLUES),
                    "Previous options...", TypeChoice.Page(0),
                    "More options...", TypeChoice.Page(2),
                )
            else ->
                choice5(
                    "Puzzle clues.", TypeChoice.Explain(PUZZLE_CLUES),
                    "Map clues.", TypeChoice.Explain(MAP_CLUES),
                    "Fairy ring clues.", TypeChoice.Explain(FAIRY_RING_CLUES),
                    "Previous options...", TypeChoice.Page(1),
                    "Back.", TypeChoice.Back,
                )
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

    private enum class Topic {
        Beginner,
        Advanced,
        Types,
        Vessels,
        Goodbye,
    }

    private sealed interface TypeChoice {
        class Page(val index: Int) : TypeChoice

        class Explain(val lines: List<String>) : TypeChoice

        data object Back : TypeChoice
    }

    private companion object {
        val ANAGRAMS =
            listOf(
                "This type of clue has you talk to someone around Gielinor. Although the " +
                    "clue does not tell you exactly who to talk to.",
                "You will see a couple of words that may or may not make sense together. " +
                    "You will have to rearrange the letter to make the name of the person you " +
                    "need to talk to.",
            )

        val CHALLENGE_SCROLLS =
            listOf(
                "This type of clue has you work out a logical problem for the person you " +
                    "need to talk to. This type of challenge only appears in clue tiers medium, " +
                    "hard and elite.",
                "There are also challenges that will involve you gathering an item or " +
                    "crafting an item for a certain person.",
            )

        val CIPHER_CLUES =
            listOf(
                "This type of clue has you talk to someone around Gielinor. Although the " +
                    "clue does not tell you exactly who to talk to. This type of challenge only " +
                    "appears in clue tiers medium, hard and elite.",
                "A cipher is a string of letters that have been scrambled using the shift " +
                    "cipher method.",
                "An example of this would be ZCZL which, shifted forward by one, would be " +
                    "Adam.",
            )

        val COORDINATE_CLUES =
            listOf(
                "This type of clue will have you use a sextant, chart and a watch to find " +
                    "out the place you will need to dig. This type of challenge only appears in " +
                    "clue tiers medium and above.",
                "After you find the place you need to dig, you may find a casket or another " +
                    "scroll.",
            )

        val CRYPTIC_CLUES =
            listOf(
                "This type of clue can be as simple as talk to the specified person or " +
                    "searching a crate in a specified location.",
                "But the higher the tier of clue, the more steps you will have to do " +
                    "beforehand. An example of this would be needing to find a key before " +
                    "opening a chest.",
            )

        val EMOTE_CLUES =
            listOf(
                "This type of clue will give you a location that you will need to visit, " +
                    "along with some items you will need.",
                "At this location you will need to perform an emote, as well as wear the " +
                    "items that you had to bring along.",
                "Some clues may have you wear nothing at all.",
                "But please don't do that in public!",
                "This type of challenge only appears in clue tiers medium and above.",
            )

        val HOT_COLD_CLUES =
            listOf(
                "Depending on the tier of clue, you will need to obtain a strange device " +
                    "from either Reldo, located in Varrock, or Jorral, located south of Tree " +
                    "Gnome Stronghold.",
                "You will then need to use this device to find the location you will need " +
                    "to dig.",
            )

        val PUZZLE_CLUES =
            listOf(
                "There are many different puzzles that you can come across while doing " +
                    "clues. These range from light boxes to puzzle boxes.",
                "Puzzle boxes are puzzles that will have you complete a slider puzzle that, " +
                    "when complete, will look like an image in game.",
                "Light boxes are a puzzle which contains a 5 by 5 grid of lights with some " +
                    "lights on and some lights off.",
                "The puzzle will have you click the buttons below to turn on or off some of " +
                    "the lights with the end goal being, having all the lights turned on.",
            )

        val MAP_CLUES =
            listOf(
                "This type of clue will show you a map of an area.",
                "This map will show you where you will need to dig, or what you will need " +
                    "to search to get the next clue.",
            )

        val FAIRY_RING_CLUES =
            listOf(
                "This type of clue will show you which fairy ring code you will need to use " +
                    "to get to the right place to dig.",
                "You will then need to use the numbers to figure our where you will need to " +
                    "dig after arriving to your destination.",
            )
    }
}

internal var Player.vesselsDisabled by boolVarBit("varbit.vesseled_clues_disabled")
