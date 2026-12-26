package org.rsmod.content.other.diaries

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.other.diaries.perks.NotedDropToggles
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DiaryTaskmastersScript
@Inject
constructor(private val diaries: Diaries, private val rewards: DiaryRewards) : PluginScript() {
    override fun ScriptContext.startup() {
        for (diary in diaries.all) {
            if (diary.taskmaster != HAS_OWN_DIALOGUE) {
                val lines = LINES[diary.taskmaster] ?: Lines("reward", whatIs = "In ${diary.name}")
                onOpNpc1(diary.taskmaster) { startDialogue(it.npc) { taskmaster(diary, lines) } }
            }
        }
    }

    private suspend fun Dialogue.taskmaster(diary: Diary, lines: Lines) {
        lines.greeting?.let { chatNpc(happy, it) }
        val lost = rewards.lost(player, diary)?.takeIf { dueTier(diary) == null }
        val toggle = NotedDropToggles.of(diary.taskmaster)?.takeIf { it.offeredTo(player) }
        val options =
            listOfNotNull(
                lost?.let { lines.another to Topic.Another },
                lines.who?.let { "Who are you?" to Topic.Who },
                "I have a question about my Achievement Diary." to Topic.Question,
                toggle?.let { it.option(player) to Topic.Toggle },
                lines.bye.first to Topic.Bye,
            )
        when (menu(options)) {
            Topic.Another -> {
                chatPlayer(quiz, lines.another)
                when (rewards.claim(player, diary)) {
                    DiaryRewards.Claim.Replacement -> objbox(checkNotNull(lost), lines.given)
                    DiaryRewards.Claim.NoSpace -> chatNpc(neutral, NO_SPACE_FOR_ANOTHER)
                    else -> Unit
                }
            }
            Topic.Who -> {
                chatPlayer(quiz, "Who are you?")
                chatNpc(happy, checkNotNull(lines.who))
                whatIs(lines)
            }
            Topic.Question -> {
                chatPlayer(quiz, "I have a question about my Achievement diary.")
                question(diary, lines)
            }
            Topic.Toggle -> toggle?.run { talk() }
            Topic.Bye -> bye(lines)
        }
    }

    private suspend fun Dialogue.question(diary: Diary, lines: Lines) {
        val next = diary.tiers.firstOrNull { !it.isClaimed(player) }
        val done =
            dueTier(diary)
                ?: diary.tiers.lastOrNull { !it.isClaimed(player) && it.isComplete(player) }
        if (next != null && done != null) {
            chatPlayer(happy, lines.doneLine.format(done.name, diary.name))
            if (done !== next) {
                chatNpc(neutral, missingTiers(diary.tiers.indexOf(done)))
                return
            }
            chatNpc(happy, lines.praise)
            chatPlayer(happy, lines.yes)
            return reward(diary, lines)
        }
        val options =
            listOfNotNull(
                "What is the Achievement Diary?" to 1,
                lines.claimHow?.let { "How do I claim the rewards?" to 2 },
                lines.bye.first to 3,
            )
        when (menu(options)) {
            1 -> whatIs(lines)
            2 -> {
                chatPlayer(quiz, "How do I claim the rewards?")
                chatNpc(happy, checkNotNull(lines.claimHow))
            }
            else -> bye(lines)
        }
    }

    private suspend fun Dialogue.reward(diary: Diary, lines: Lines) {
        when (val claim = rewards.claim(player, diary)) {
            is DiaryRewards.Claim.Tier -> {
                if (claim.isUpgrade) {
                    chatNpc(happy, "I've upgraded your ${rewards.itemName(claim.reward)} for you.")
                } else {
                    chatNpc(happy, "Here's your reward, and a lamp to go with it.")
                }
                chatPlayer(happy, "Wow, thanks!")
                if (!claim.isUpgrade) {
                    lines.lose?.let { chatNpc(happy, it) }
                }
            }
            DiaryRewards.Claim.NoSpace -> chatNpc(neutral, lines.noSpace)
            else -> Unit
        }
    }

    private suspend fun Dialogue.whatIs(lines: Lines) {
        chatPlayer(quiz, "What is the Achievement Diary?")
        val answer =
            lines.whatIsOwn
                ?: listOf(
                    "It's a diary that helps you keep track of particular achievements. " +
                        "${lines.whatIs} it can help you discover some quite useful things. " +
                        "Eventually, with enough exploration, the inhabitants will reward you.",
                    SIDE_PANEL,
                )
        for (line in answer) {
            chatNpc(happy, line)
        }
    }

    private suspend fun Dialogue.bye(lines: Lines) {
        chatPlayer(happy, lines.bye.first)
        lines.bye.second?.let { chatNpc(happy, it) }
    }

    private fun Dialogue.dueTier(diary: Diary): DiaryTier? =
        diary.tiers.firstOrNull { !it.isClaimed(player) }?.takeIf { it.isComplete(player) }

    private fun missingTiers(done: Int): String =
        when (done) {
            1 ->
                "You need to complete all of the easy tasks too before I can reward you for the " +
                    "more difficult sets."
            2 ->
                "You need to complete all of the easy and medium tasks too before I can reward " +
                    "you for the more difficult sets."
            else ->
                "You need to complete all of the easy, medium and hard tasks too before I can " +
                    "reward you for the elite task set."
        }

    /** One taskmaster's lines, from the wiki transcripts. */
    private data class Lines(
        val noun: String,
        val greeting: String? = "Hello!",
        val who: String? = null,
        val whatIs: String,
        val whatIsOwn: List<String>? = null,
        val claimHow: String? = null,
        val another: String = "Can I have another $noun?",
        val given: String = "You are given another $noun.",
        val lose: String? = "If you ever lose your $noun, come back to me to reclaim it.",
        val bye: Pair<String, String?> = "Bye!" to "See you later.",
        val doneLine: String = "I've completed all of the %s tasks in my %s Achievement Diary!",
        val praise: String = "I can see that, well done! You'll be wanting your reward then!",
        val yes: String = "Yes please!",
        val noSpace: String =
            "You need at least two inventory spaces, make some space and come back.",
    )

    private enum class Topic {
        Another,
        Who,
        Question,
        Toggle,
        Bye,
    }

    private companion object {
        const val HAS_OWN_DIALOGUE = "npc.white_knight_diary"
        const val SIDE_PANEL = "You can see the list of tasks on the side-panel."
        const val NO_SPACE_FOR_ANOTHER = "Not unless you free up some space."

        val LINES =
            mapOf(
                "npc.ardy_twopints_diary" to
                    Lines(
                        noun = "cloak",
                        greeting = "'elo... *hic*",
                        who =
                            "They call me Two pints... I'm the taskmaster for the Ardougne " +
                                "Achievement Diary.",
                        whatIs = "In and around Ardougne",
                        claimHow =
                            "Just complete the tasks in Ardougne so they're ticked off, then " +
                                "come and speak to me for your rewards.",
                        given = "Two pints gives you another cloak.",
                        bye = "Bye!" to "See you later!",
                    ),
                "npc.jarr_desert_diary" to
                    Lines(
                        noun = "amulet",
                        who =
                            "I'm Jarr, the taskmaster for the Kharidian Desert Achievement " +
                                "Diary.",
                        whatIs = "In the Kharidian Desert",
                        claimHow =
                            "Just complete the tasks in the Desert so they're ticked off, then " +
                                "come and speak to me for your rewards.",
                        given = "Jarr gives you another amulet.",
                    ),
                "npc.viking_frem_diary" to
                    Lines(
                        noun = "boots",
                        who = "Thorodin, taskmaster for the Fremennik Achievement Diary.",
                        whatIs = "In the Fremennik lands",
                        claimHow =
                            "Just complete the tasks in the Fremennik Province so they're ticked " +
                                "off, then come and speak to me for your rewards.",
                        another = "Can I have some more boots?",
                        given = "Thorodin gives you another pair of boots.",
                        lose = "If you ever lose your boots, come back to me to reclaim them.",
                    ),
                "npc.seers_diary_wedge" to
                    Lines(
                        noun = "headgear",
                        greeting = "Hi there!",
                        who =
                            "Call me The 'Wedge', I'm the taskmaster for the Achievement Diary " +
                                "here in Kandarin.",
                        whatIs = "In and around Kandarin",
                        claimHow =
                            "Just complete the tasks in Kandarin so they're ticked off, then " +
                                "come and speak to me for your rewards.",
                        another = "Can I have some more headgear?",
                        given = "The 'Wedge' gives you some more headgear.",
                        bye = "Bye!" to "See you around.",
                    ),
                "npc.agilityarena_tickettrader" to
                    Lines(
                        noun = "set of Karamja gloves",
                        greeting = "Ahoy!",
                        whatIs = "On Karamja",
                        whatIsOwn =
                            listOf(
                                "Arrr, it be a diary that tracks yer achievements on Karamja. " +
                                    "Once ye've explored enough, I give ye some enchanted " +
                                    "gloves, an' the people of Karamja reward ye for yer hard " +
                                    "work."
                            ),
                        given = "Pirate Jackie gives you another pair of gloves.",
                        lose = null,
                        bye = "See you later." to null,
                        doneLine = "I've done all the %s tasks in my %s Achievement Diary.",
                        praise =
                            "Arr, ye have that, I see yer list. I s'pose ye'll be wantin' yer " +
                                "reward then!",
                        yes = "Yes please.",
                        noSpace =
                            "Arrr, ye'll 'ave ta come back when ye has more space in yer pack.",
                    ),
                "npc.elise_kourend_kebos_diary" to
                    Lines(
                        noun = "blessing",
                        who =
                            "I'm Elise, the taskmaster for the Kourend & Kebos Achievement " +
                                "Diary.",
                        whatIs = "In Great Kourend and the Kebos Lowlands",
                        whatIsOwn =
                            listOf(
                                "It's a diary that helps you keep track of particular " +
                                    "achievements. In Great Kourend and the Kebos Lowlands, it " +
                                    "can help you discover some quite useful things.",
                                "Eventually, with enough exploration, you'll be rewarded.",
                                SIDE_PANEL,
                            ),
                        claimHow =
                            "Just complete the tasks in Kourend & Kebos area so they're ticked " +
                                "off, then come and speak to me for your rewards.",
                        another = "Can I have another Rada's blessing?",
                        given = "Elise gives you another Rada's blessing.",
                    ),
                "npc.mikasi_lumbridge_diary" to
                    Lines(
                        noun = "ring",
                        greeting = null,
                        who =
                            "I'm Mikasi, the taskmaster for the Lumbridge & Draynor Achievement " +
                                "Diary.",
                        whatIs = "In the Lumbridge and Draynor area",
                        claimHow =
                            "You should complete the tasks in Lumbridge and Draynor so they're " +
                                "ticked off, then speak to me to be rewarded.",
                        given = "Mikasi gives you another ring.",
                    ),
                "npc.lesabre_mort_diary" to
                    Lines(
                        noun = "set of Morytania legs",
                        greeting = "Hello, welcome to Morytania!",
                        who =
                            "My name is Le Sabre and I'm the task master for the Morytania " +
                                "Achievement Diary.",
                        whatIs = "Here in Morytania",
                        claimHow =
                            "Just complete the tasks in Morytania so they're ticked off, then " +
                                "come and speak to me for your rewards.",
                        given = "Le Sabre gives you another set of Morytania legs.",
                        lose = "If you ever lose them, come back to me to reclaim them.",
                        bye = "Bye!" to "See you later!",
                    ),
                "npc.toby_varrock_diary" to
                    Lines(
                        noun = "Varrock platebody",
                        who = "I'm Toby, the taskmaster for the Varrock Achievement Diary.",
                        whatIs = "In Varrock and the surrounding area",
                        claimHow =
                            "Just complete the tasks in the Varrock area so they're ticked off, " +
                                "then come and speak to me for your rewards.",
                        given = "Toby gives you another Varrock platebody.",
                        lose = null,
                    ),
                "npc.western_gnome_child_diary" to
                    Lines(
                        noun = "banner",
                        who =
                            "I'm the eldest of the Gnome children and master of tasks for the " +
                                "Western Provinces Achievement Diary.",
                        whatIs = "In the Western Provinces",
                        claimHow =
                            "Just complete the tasks in the Western provinces so they're ticked " +
                                "off, then come and speak to me for your rewards.",
                        given = "The child-shaped entity gives you another banner.",
                        bye = "Bye!" to "Goodbye adventurer.",
                    ),
                "npc.lesser_fanatic_diary" to
                    Lines(
                        noun = "sword",
                        who = "I'm Jeffery, the taskmaster for the Wilderness Achievement Diary.",
                        whatIs = "In the Wilderness",
                        claimHow =
                            "Just complete the tasks in the Wilderness so they're ticked off, " +
                                "then come and speak to me for your rewards.",
                        given = "Jeffery gives you another sword.",
                    ),
            )
    }
}
