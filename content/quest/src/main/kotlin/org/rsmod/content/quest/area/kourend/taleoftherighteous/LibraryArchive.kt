package org.rsmod.content.quest.area.kourend.taleoftherighteous

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_MESSAGE_FOUND
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_PRISON_OPEN
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_SENT_TO_PAGIDA
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.manager.menu
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LibraryArchive
@Inject
constructor(
    private val quest: TaleOfTheRighteousQuest,
    private val prison: TowerPrison,
    private val worldRepo: WorldRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.raidquest_library_archive_guardian") {
            var leaves = false
            startDialogue(it.npc) { leaves = archeio() }
            if (leaves) teleport { telejump(ARCHIVE) }
        }
        onOpNpc3("npc.raidquest_library_archive_guardian") { teleport { telejump(ARCHIVE) } }
        onOpNpc1("npc.raidquest_library_historian_2op") {
            var leaves = false
            startDialogue(it.npc) { leaves = istoria() }
            if (leaves) teleport { telejump(LIBRARY) }
        }
        onOpNpc3("npc.raidquest_library_historian_2op") { teleport { telejump(LIBRARY) } }
        onOpNpc1("npc.raidquest_library_traphunter") {
            var leaves = false
            startDialogue(it.npc) { leaves = pagida() }
            if (leaves) teleport { with(prison) { enter() } }
        }
    }

    private suspend fun ProtectedAccess.teleport(arrive: ProtectedAccess.() -> Unit) {
        anim("seq.arceuus_necromancy_anim")
        spotanim("spotanim.arceuus_teleport_spotanim")
        soundSynth("synth.tele_other_cast")
        worldRepo.soundArea(player.coords, "synth.teleport_all", radius = TELEPORT_SOUND_RADIUS)
        delay(TELEPORT_TICKS)
        arrive()
        resetAnim()
    }

    private suspend fun Dialogue.archeio(): Boolean {
        chatNpc(
            quiz,
            "Hello. Would you like to visit the Library Historical Archive? We've recently " +
                "opened the archive to visitors.",
        )
        when (menu(ARCHEIO_TOPICS.map { it to it })) {
            YES_PLEASE -> {
                chatPlayer(happy, YES_PLEASE)
                return true
            }
            WHO_ARE_YOU -> {
                chatPlayer(quiz, WHO_ARE_YOU)
                chatNpc(
                    neutral,
                    "I am Archeio, guardian of the Library Historical Archive. I grant both " +
                        "visitors and staff access to the archive.",
                )
            }
            ABOUT_ARCHIVE -> {
                chatPlayer(neutral, ABOUT_ARCHIVE)
                chatNpc(
                    neutral,
                    "The Library Historical Archive stores our most ancient and precious texts. " +
                        "You can find out much more about Great Kourend and our key historical " +
                        "events there.",
                )
            }
            else -> {
                chatPlayer(neutral, NO_THANKS)
                return false
            }
        }
        chatNpc(quiz, "Would you like me to teleport you there now?")
        val agrees = choice2(YES_PLEASE, true, NO_THANKS, false)
        if (agrees) chatPlayer(happy, YES_PLEASE) else chatPlayer(neutral, NO_THANKS)
        return agrees
    }

    private suspend fun Dialogue.istoria(): Boolean {
        chatNpc(happy, "Welcome to the Library Historical Archive.")
        while (true) {
            val topics = buildList {
                add(WHAT_PLACE)
                add(WHAT_WORK)
                if (quest.stage(player) in STAGE_STARTED until STAGE_PRISON_OPEN) add(KING_QUESTION)
                add(HOW_OUT)
                add(GOODBYE)
            }
            when (menu(topics.map { it to it })) {
                WHAT_PLACE -> {
                    describeArchive()
                    return false
                }
                WHAT_WORK -> {
                    chatPlayer(quiz, WHAT_WORK)
                    chatNpc(
                        neutral,
                        "My name is Istoria. I'm the chief historian and curator of the Library " +
                            "Historical Archive.",
                    )
                }
                KING_QUESTION -> {
                    askAboutExpedition()
                    return false
                }
                HOW_OUT -> return offerWayOut()
                else -> {
                    chatPlayer(neutral, GOODBYE)
                    return false
                }
            }
        }
    }

    private suspend fun Dialogue.describeArchive() {
        chatPlayer(quiz, WHAT_PLACE)
        chatNpc(
            neutral,
            "This is the Library Historical Archive. Here you'll find historical documents and " +
                "texts from all eras of Great Kourend's history, dating all the way back to the " +
                "first decade.",
        )
        chatNpc(quiz, "Are you looking for something in particular?")
        while (true) {
            val topic =
                menu(
                    HISTORY_TOPICS.map { it to it },
                    title = "Which subject would you like to hear about?",
                )
            if (topic == NONE) {
                chatPlayer(neutral, NO_THANKS)
                return
            }
            chatPlayer(quiz, topic)
            when (topic) {
                XERIC -> {
                    chatNpc(
                        neutral,
                        "Ah, Xeric. Our most infamous ruler... We do have extensive records " +
                            "regarding Xeric. You can examine some of the texts here or speak to " +
                            "Ektheme, our Xerician expert.",
                    )
                }
                WINTERTODT -> {
                    chatNpc(
                        neutral,
                        "The Wintertodt, or the Winter beast as it was often known at the time, " +
                            "terrorised northern Kourend for five decades.",
                    )
                    chatNpc(
                        neutral,
                        "Logios is currently studying the Wintertodt Invasion, and we have " +
                            "various texts from that era.",
                    )
                }
                QUIDAMORTEM -> describeQuidamortem()
            }
            chatNpc(quiz, "Is there something else I can help you with?")
        }
    }

    private suspend fun Dialogue.describeQuidamortem() {
        chatNpc(
            neutral,
            "Our first records of the mountain date back to the 36th decade where a Shayzien " +
                "patrol discovered the mountain during a survey of the Kebos Lowlands.",
        )
        chatNpc(
            neutral,
            "King Shayzien VII was keen on conquering more land for Kourend and demanded his " +
                "people explore suitable territories.",
        )
        chatNpc(
            neutral,
            "The mountain became known as Mount Quidamortem after it was realised venturing " +
                "towards the summit resulted in certain death.",
        )
        chatNpc(
            neutral,
            "Gnosi is our expert on Mount Quidamortem, but I'm afraid she's currently on an " +
                "expedition to the temple near the summit of the mountain. However, we do have " +
                "some texts available detailing the great expedition.",
        )
    }

    private suspend fun Dialogue.askAboutExpedition() {
        chatPlayer(quiz, KING_QUESTION)
        chatNpc(happy, "Well you've come to the right place. What would you like to know?")
        chatPlayer(
            neutral,
            "I'm searching for information on an expedition to Mount Quidamortem during his reign.",
        )
        chatNpc(
            neutral,
            "Ah yes, I know of that expedition. King Shayzien VII was one of Kourend's most " +
                "notable rulers. According to the history books, his reign was defined by " +
                "violence.",
        )
        chatNpc(
            neutral,
            "The expedition to Quidamortem was part of his aggressive plans to expand Kourend's " +
                "territory. Unfortunately, it was a failure. The entire party was killed.",
        )
        chatNpc(
            neutral,
            "The King himself died a few years later and was succeeded by Xeric, a tyrannical " +
                "mage who made the King seem meek in comparison. Though of course, many believe " +
                "them to actually be the same person.",
        )
        chatNpc(
            quiz,
            "But I digress. The key thing to note is that no more expeditions were ordered under " +
                "King Shayzien VII's rule. Does that help you?",
        )
        chatPlayer(
            neutral,
            "No, not really. I have reason to believe that not everyone was killed on that " +
                "expedition.",
        )
        chatNpc(
            neutral,
            "I'm afraid I can't help you there. All the evidence we have tells us that the " +
                "expedition had no survivors.",
        )
        chatPlayer(quiz, "So I'm at a dead end?")
        // UNVERIFIED: that this conversation is what the otherwise skipped second stage is for.
        quest.advance(player, STAGE_SENT_TO_PAGIDA)
        chatNpc(
            neutral,
            "It would seem that way. However, if you do want to learn more about King Shayzien " +
                "VII, it might be worth talking to Pagida. He's recently been investigating the " +
                "King's additions to the Tower of Magic.",
        )
        chatPlayer(neutral, "Okay, thanks.")
    }

    private suspend fun Dialogue.offerWayOut(): Boolean {
        chatPlayer(quiz, HOW_OUT)
        chatNpc(
            quiz,
            "I can teleport you back to the Grand Library. Would you like to leave now?",
        )
        val leaves =
            choice2(
                "Yes please.",
                true,
                NO_THANKS,
                false,
                title = "Leave the Library Historical Archive?",
            )
        if (!leaves) chatPlayer(neutral, NO_THANKS)
        return leaves
    }

    private suspend fun Dialogue.pagida(): Boolean {
        chatNpc(neutral, "Hello there, what can I do for you?")
        if (quest.stage(player) in STAGE_STARTED until STAGE_MESSAGE_FOUND) {
            val asksForKing = choice2(WHAT_CAN_YOU_DO, false, KING_QUESTION, true)
            if (asksForKing) {
                chatPlayer(quiz, KING_QUESTION)
                return askForPrison()
            }
        }
        describeTraps()
        return false
    }

    private suspend fun Dialogue.askForPrison(): Boolean {
        if (quest.stage(player) < STAGE_PRISON_OPEN) {
            learnAboutPrison()
        } else {
            // UNVERIFIED: what she says to a player who has been there before.
            chatNpc(
                quiz,
                "I guess you're wanting me to teleport you to the prison again? Be aware that " +
                    "any items left in the prison will be lost.",
            )
        }
        val agrees = choice2("Yes please.", true, NO_THANKS, false)
        if (agrees) {
            chatPlayer(neutral, "Yes please.")
            chatNpc(neutral, "Very well, prepare yourself.")
        } else {
            chatPlayer(neutral, NO_THANKS)
            chatNpc(neutral, "I'll be here if you change your mind.")
        }
        return agrees
    }

    private suspend fun Dialogue.learnAboutPrison() {
        chatNpc(quiz, "What do you wish to know?")
        chatPlayer(
            neutral,
            "I'm trying to find out more about the expedition he ordered to Mount Quidamortem.",
        )
        chatNpc(
            neutral,
            "I'm afraid I don't have any information on that expedition. You're probably better " +
                "off talking to one of the others.",
        )
        chatNpc(quiz, "I could tell you about the King's work on the Tower of Magic though.")
        chatPlayer(neutral, "Well it's not like I have anything better to do. Fire away.")
        chatNpc(
            neutral,
            "During the time of King Shayzien VII, the Tower of Magic was the seat of power in " +
                "Kourend. The King spent a lot of his time at the Tower, more than any other " +
                "ruler.",
        )
        chatNpc(
            neutral,
            "In fact, he oversaw the construction of various new sections, most notably the prison.",
        )
        chatPlayer(quiz, "When was this?")
        chatNpc(
            confused,
            "Well now that I think about it, it was around the same time as the expedition you " +
                "were asking about. That said, I doubt the two are connected.",
        )
        chatPlayer(quiz, "I see. Would it be possible to visit the prison?")
        quest.advance(player, STAGE_PRISON_OPEN)
        chatNpc(
            neutral,
            "Well the prison is abandoned and has been for many years, so I suppose there's no " +
                "harm in letting you see it.",
        )
        chatNpc(
            quiz,
            "Be aware that the magic in that part of the tower is a bit unstable, so any items " +
                "left in the prison will be lost. Would you like me to teleport you there now?",
        )
    }

    private suspend fun Dialogue.describeTraps() {
        chatPlayer(quiz, WHAT_CAN_YOU_DO)
        chatNpc(neutral, "Well, I am somewhat of an expert in the field of magical traps.")
        chatPlayer(
            quiz,
            "Magical traps? What does that have to do with the Historical Archive?",
        )
        chatNpc(
            neutral,
            "A good question. The Archive is actually part of the Tower of Magic, and was " +
                "repurposed many decades ago.",
        )
        chatNpc(
            neutral,
            "Unfortunately, we don't possess full understanding of the Tower of Magic and its " +
                "many enchantments, so we often discover remnants of traps.",
        )
        chatNpc(
            neutral,
            "The task has fallen to me to investigate and study what we can of these " +
                "enchantments in the hopes of understanding their magical power.",
        )
        while (true) {
            when (menu(TOWER_TOPICS.map { it to it })) {
                WHAT_TOWER -> describeTower()
                TOWER_HISTORY -> describeTowerHistory()
                PART_OF_TOWER -> describeLostScholar()
                else -> {
                    chatPlayer(neutral, GOODBYE)
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.describeTower() {
        chatPlayer(quiz, WHAT_TOWER)
        chatNpc(
            neutral,
            "The Tower of Magic is a uniquely enchanted building located just west of the " +
                "library, though many levels and rooms are hidden from sight.",
        )
        chatNpc(
            neutral,
            "I have dedicated my life to studying the powerful enchantments that conceal the " +
                "many levels of the Tower, though it proves difficult at times.",
        )
        chatNpc(quiz, ANYTHING_ELSE)
    }

    private suspend fun Dialogue.describeTowerHistory() {
        chatPlayer(neutral, "Tell me about the history of the Tower.")
        chatNpc(
            neutral,
            "The Tower was constructed by King Rada III. We don't know exactly when, since dates " +
                "were not recorded before the Twill Accord.",
        )
        chatNpc(
            neutral,
            "Following the rebellion of the five houses against King Rada III, the Council of " +
                "Elders was formed. They used the Tower as a meeting place for the Council.",
        )
        chatNpc(
            neutral,
            "Since then, it has mostly been used as a residence by the various rulers of the " +
                "kingdom, with each ruler using the Tower however they saw fit.",
        )
        chatNpc(
            neutral,
            "Eventually, after Kourend Castle was built, ownership of the Tower was passed over " +
                "to Lord Arceuus.",
        )
        chatNpc(quiz, ANYTHING_ELSE)
    }

    private suspend fun Dialogue.describeLostScholar() {
        chatPlayer(quiz, PART_OF_TOWER)
        chatNpc(
            neutral,
            "Indeed. During the invasion of the Wintertodt, it was feared that all of Kourend " +
                "might be lost to the cold. In order to preserve the history of the kingdom, " +
                "this archive was created during the fifth decade.",
        )
        chatNpc(
            neutral,
            "Unfortunately, as it is a former chamber of the Tower, and we do not fully " +
                "understand the magic that conceals it, we often discover strange enchantments " +
                "that we believe to be old traps.",
        )
        chatNpc(
            neutral,
            "Just recently we lost a scholar when she accidentally activated a portal and fell " +
                "through it.",
        )
        chatPlayer(quiz, "Was she okay?")
        chatNpc(
            neutral,
            "Yes, she turned up a few days later, a little confused but physically fine. It " +
                "happens every now and then, but most people turn up eventually.",
        )
        chatPlayer(neutral, "I guess I'd better be careful then.")
        chatNpc(quiz, "Just be cautious of walking into walls. $ANYTHING_ELSE")
    }

    private companion object {
        const val TELEPORT_TICKS = 3
        const val TELEPORT_SOUND_RADIUS = 10

        const val YES_PLEASE = "Yes please!"
        const val NO_THANKS = "No thanks."
        const val GOODBYE = "Goodbye."
        const val WHO_ARE_YOU = "Who are you?"
        const val ABOUT_ARCHIVE = "Tell me more about this archive."
        const val WHAT_PLACE = "What is this place?"
        const val WHAT_WORK = "What do you do here?"
        const val HOW_OUT = "How do I get out of here?"
        const val KING_QUESTION = "I have a question about King Shayzien VII."
        const val XERIC = "What information do you have on Xeric?"
        const val WINTERTODT = "What can you tell me about the Wintertodt?"
        const val QUIDAMORTEM = "What can you tell me about Mount Quidamortem?"
        const val NONE = "None"
        const val WHAT_CAN_YOU_DO = "I don't know, what can you do for me?"
        const val WHAT_TOWER = "What exactly is the Tower of Magic?"
        const val TOWER_HISTORY = "Tell me about the history of the Tower"
        const val PART_OF_TOWER = "This room is part of the Tower?"
        const val ANYTHING_ELSE = "Is there anything else I can help you with?"

        val ARCHEIO_TOPICS = listOf(YES_PLEASE, WHO_ARE_YOU, ABOUT_ARCHIVE, NO_THANKS)
        val HISTORY_TOPICS = listOf(XERIC, WINTERTODT, QUIDAMORTEM, NONE)
        val TOWER_TOPICS = listOf(WHAT_TOWER, TOWER_HISTORY, PART_OF_TOWER, GOODBYE)

        val ARCHIVE = CoordGrid(1552, 10225)

        // UNVERIFIED: where the way back ends.
        val LIBRARY = CoordGrid(1625, 3809)
    }
}
