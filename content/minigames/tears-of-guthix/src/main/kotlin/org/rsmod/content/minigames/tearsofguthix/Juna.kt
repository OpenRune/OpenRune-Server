package org.rsmod.content.minigames.tearsofguthix

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * The snake that guards the cave.
 *
 * UNVERIFIED: the refusals and the answers about reminders come from the wiki. Her own stories were
 * not recorded, so she does not offer them.
 */
internal class Juna
@Inject
constructor(
    private val run: TearsRun,
    private val random: GameRandom,
    private val collision: CollisionFlagMap,
) : PluginScript() {
    private var Player.bowl by intVarBit("varbit.tog_juna_bowl")
    private var Player.remindersOff by boolVarBit("varbit.tog_reminders_off")

    override fun ScriptContext.startup() {
        onPlayerLogin { login(player) }
        onOpLoc1("loc.tog_juna_2ops") { visit { greet() } }
        onOpLoc2("loc.tog_juna_2ops") { visit { handsAreEmpty() && mayEnter(OLD_STORIES) } }
    }

    private fun login(player: Player) {
        if (run.holdsBowl(player)) {
            run.reset(player)
            PathingEntityCommon.telejump(player, collision, TearsRun.BEFORE_JUNA)
        }
        if (!QuestRequirements.hasCompleted(player, "quest_tearsofguthix")) {
            return
        }
        if (player.bowl < BOWL_KEPT) {
            player.bowl = BOWL_KEPT
        }
        if (!player.remindersOff && TearsVisits.mayEnter(player)) {
            player.mes("<col=ef1020>You are eligible to drink from the Tears of Guthix.</col>")
        }
    }

    private suspend fun ProtectedAccess.visit(opening: suspend Dialogue.() -> Boolean) {
        if (run.holdsBowl(player)) {
            return
        }
        var admitted = false
        startDialogue {
            if (opening()) {
                tellStory()
                juna(happy, "Your stories have entertained me. I will let you into the cave for a short time.")
                juna(
                    neutral,
                    "Collect as much as you can from the blue streams. If you let in water from the " +
                        "green streams, it will take away from the blue. For Guthix is god of balance, " +
                        "and balance lies in the juxtaposition of opposites.",
                )
                admitted = true
            }
        }
        if (admitted) {
            ifClose()
            run.enter(this)
        }
    }

    private suspend fun Dialogue.greet(): Boolean {
        juna(neutral, "Tell me... a story...")
        val reminders = if (player.remindersOff) REMIND_ME else DO_NOT_REMIND_ME
        when (menu("Okay..." to 1, reminders to 2, "Not now." to 3)) {
            1 -> {
                chatPlayer(neutral, "Okay...")
                if (!handsAreEmpty()) {
                    return false
                }
                mesbox("You tell Juna some stories of your adventures.")
                return mayEnter(POOR_ADVENTURER)
            }
            2 -> toggleReminders(reminders)
            else -> chatPlayer(neutral, "Not now.")
        }
        return false
    }

    private suspend fun Dialogue.toggleReminders(request: String) {
        chatPlayer(neutral, request)
        player.remindersOff = !player.remindersOff
        if (player.remindersOff) {
            juna(neutral, "Very well, it will be up to you to remember when you can return.")
        } else {
            juna(
                neutral,
                "Very well, when you are eligible to drink from the Tears, you shall be reminded daily.",
            )
        }
    }

    private suspend fun Dialogue.handsAreEmpty(): Boolean {
        val empty = run.handsAreFree(player)
        if (!empty) {
            juna(neutral, "Perhaps you should empty your hands before you begin.")
        }
        return empty
    }

    private suspend fun Dialogue.mayEnter(refusal: (days: Int, time: String) -> String): Boolean {
        if (TearsVisits.mayEnter(player)) {
            return true
        }
        val days = TearsVisits.daysLeft(player)
        val time = if (days == 1) "tomorrow" else "in $days days"
        if (TearsVisits.hasNewStories(player)) {
            juna(neutral, "It has not been long since your last visit. Come back $time.")
            return false
        }
        juna(neutral, refusal(days, time))
        mesbox(
            "You cannot enter the cave again until you have gained either one quest point or " +
                "${TearsVisits.xpDue(player).formatAmount} total XP.",
        )
        return false
    }

    private suspend fun Dialogue.tellStory() {
        val known = STORIES.filter { QuestRequirements.hasCompleted(player, it.quest) }
        val story = random.pickOrNull(known) ?: return
        chatPlayer(happy, story.ending)
        if (story.answer != null) {
            juna(neutral, story.answer)
        }
    }

    private suspend fun Dialogue.juna(mesanim: MesAnimType, text: String) {
        chatNpcSpecific("Juna", "npc.tog_juna_dummy", mesanim, text)
    }

    private class Story(val quest: String, val ending: String, val answer: String? = null)

    private companion object {
        const val BOWL_KEPT = 2
        const val REMIND_ME = "I'd like to receive messages prompting me to return here."
        const val DO_NOT_REMIND_ME = "I don't want any messages reminding me to return here."

        val POOR_ADVENTURER = { _: Int, _: String ->
            "Your story has entertained me. But it is a poor sort of adventurer who only tells " +
                "stories of the past and does not find new stories to tell. I will not let you into " +
                "the cave again until you have had more adventures!"
        }

        val OLD_STORIES = { days: Int, time: String ->
            "I fear you will have no new stories to tell me. " +
                if (days == 0) {
                    "Come again when you have had more adventures."
                } else {
                    "Come again $time if you have had more adventures by then."
                }
        }

        val STORIES =
            listOf(
                Story(
                    "quest_eaglespeak",
                    "... so Nickolaus taught me how to catch a new ferret for the zoo.",
                ),
                Story(
                    "quest_restlessghost",
                    "... and once I returned the skull, the ghost was able to rest.",
                    "A strange attachment to an item that has no use after one's death.",
                ),
                Story(
                    "quest_deserttreasure",
                    "... In the pyramid I discovered a whole new set of magic spells!",
                    "I suggest you think about the origin of those spells. Ancient magics are not to " +
                        "be toyed with.",
                ),
                Story(
                    "quest_trollstronghold",
                    "... and after I had rescued Godric, Dunstan gave me the Law Talisman as a reward!",
                ),
                Story(
                    "quest_witchspotion",
                    "... and once I got her all the ingredients, Hetty's potion increased my magical " +
                        "power!",
                    "I see you are on your way to becoming strong in the magical arts.",
                ),
                Story(
                    "quest_lostcity",
                    "... and when I entered the door carrying the Dramen Staff, I was transported to " +
                        "a whole new world -- a world populated by magical fairies!",
                ),
                Story(
                    "quest_rumdeal",
                    "... So that was how I helped keep the zombie pirates drunk!",
                    "Drunken zombie pirates? What is the world coming to?",
                ),
                Story(
                    "quest_xmarksthespot",
                    "... and in the end I managed to solve the clues and find the treasure for Veos.",
                ),
                Story(
                    "quest_biohazard",
                    "... So it turned out there was no plague after all!",
                    "Deception of the people by their rulers is a terrible thing.",
                ),
                Story(
                    "quest_tribaltotem",
                    "... So I returned the totem, and the Rantuki tribe rewarded me for my help.",
                ),
            )
    }
}
