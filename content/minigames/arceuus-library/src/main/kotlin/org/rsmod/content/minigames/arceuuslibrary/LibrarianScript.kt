package org.rsmod.content.minigames.arceuuslibrary

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.depthsofdespair.DepthsOfDespairQuest
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LibrarianScript
@Inject
constructor(
    private val bookcases: Bookcases,
    private val books: LibraryBooks,
    private val quest: DepthsOfDespairQuest,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.arceuus_library_assistant") { startDialogue(it.npc) { biblia() } }
        onOpNpc1("npc.arceuus_library_librarian") { startDialogue(it.npc) { logosia() } }
        onOpNpc1("npc.arceuus_library_customer_1") { startDialogue(it.npc) { horphis() } }
        onOpNpc1("npc.hosidiusquest_librarian") { startDialogue(it.npc) { galana() } }
    }

    private suspend fun Dialogue.biblia() {
        chatNpc(neutral, "I have much tidying to do, so please be brief.")
        val request = player.openRequest
        val topic =
            if (request == null) {
                choice2(WHAT_DO_YOU_DO, Topic.Work, LEAVE, Topic.Leave)
            } else {
                choice3(
                    "I'm looking for a book...",
                    Topic.Book,
                    WHAT_DO_YOU_DO,
                    Topic.Work,
                    LEAVE,
                    Topic.Leave,
                )
            }
        when (topic) {
            Topic.Book -> {
                val book = books.byId(checkNotNull(request))
                chatPlayer(quiz, "I'm looking for a book: <col=0000ff>${book.fullName}</col>")
                chatNpc(neutral, "Try the ${describe(bookcases.find(book))}.")
                chatPlayer(happy, "Thank you.")
            }
            Topic.Work -> {
                chatPlayer(quiz, WHAT_DO_YOU_DO)
                chatNpc(
                    neutral,
                    "I assist the Chief Librarian, Logosia, in the running of the Library. There " +
                        "is always much tidying to be done.",
                )
                chatNpc(
                    neutral,
                    "Logosia is a truly great scholar, but her temperament may not be entirely " +
                        "suited to the duties of a librarian.",
                )
                chatPlayer(neutral, "Okay, thanks.")
            }
            Topic.Leave -> chatPlayer(neutral, LEAVE)
        }
    }

    private suspend fun Dialogue.galana() {
        val stage = quest.stage(player)
        when {
            stage == DepthsOfDespairQuest.STAGE_ASK_GALANA -> tellOfAccord()
            stage >= DepthsOfDespairQuest.STAGE_FIND_ENVOY || quest.hasCompleted(player) -> {
                chatPlayer(quiz, "Could you remind me where I can find that book on the Accord?")
                pointToEnvoy()
            }
            else -> chatNpc(neutral, "No time to talk I'm afraid.")
        }
    }

    private suspend fun Dialogue.tellOfAccord() {
        chatNpc(quiz, "Do you need something?")
        chatPlayer(quiz, "I'm looking for information on the Royal Accord of Twill.")
        chatNpc(
            neutral,
            "The Royal Accord of Twill was signed by the heads of Kourend's five houses, known " +
                "then as the Royal Lords. This was over a thousand years ago.",
        )
        chatNpc(
            neutral,
            "The Accord declared that they would take over rulership of Great Kourend from the " +
                "Council of Elders.",
        )
        chatNpc(
            neutral,
            "For many years after the Accord was signed, the Royal Lords took it in turns to rule " +
                "the kingdom. Each of them ruled for ten years in turn.",
        )
        chatNpc(
            neutral,
            "Those practices have long since been abolished though and Kourend is now ruled by " +
                "the Kourend Council. The original Accord has since been lost, but copies still " +
                "exist in this library.",
        )
        chatPlayer(quiz, "What if I wanted to find the original?")
        quest.advance(
            player,
            DepthsOfDespairQuest.STAGE_ASK_GALANA,
            DepthsOfDespairQuest.STAGE_FIND_ENVOY,
        )
        chatNpc(
            neutral,
            "Many have tried and failed. You would likely have no better luck. However, if it " +
                "interests you, you might wish to read The Envoy to Varlamore, by Deryk Paulson.",
        )
        chatNpc(neutral, "It details how the original Accord was lost.")
        chatPlayer(quiz, "Do you know where I can find the book?")
        pointToEnvoy()
    }

    private suspend fun Dialogue.pointToEnvoy() {
        chatNpc(bored, "Try the ${describe(bookcases.find(books.envoy))}.")
        chatPlayer(happy, "Thank you.")
    }

    private fun describe(bookcase: CoordGrid): String {
        val floor = listOf("bottom", "middle", "top")[bookcase.level]
        val north = bookcase.z > if (bookcase.level == 0) 3813 else 3815
        val west = bookcase.x < if (bookcase.level == 0) 1627 else 1625
        val part =
            when {
                north && west -> "north western bay"
                north -> "north eastern bay"
                west -> "south western bay"
                else -> "central area"
            }
        return "$floor floor, $part"
    }

    private suspend fun Dialogue.logosia() {
        shush()
        for ((first, second) in QUESTIONS) {
            val question = choice3(first, first, second, second, SORRY, null) ?: break
            chatPlayer(quiz, question)
            shush()
        }
        chatPlayer(sad, SORRY)
        chatNpc(neutral, "That's better.")
    }

    private suspend fun Dialogue.shush() {
        chatNpc(angry, "Shhhh!")
    }

    private suspend fun Dialogue.horphis() {
        chatNpc(neutral, "Good day, traveller.")
        chatPlayer(quiz, "Hey there. What brings you here?")
        chatNpc(
            neutral,
            "I am researching the Dark Altar. Many of our forefathers spent their lives studying " +
                "it, though much knowledge was lost over the generations.",
        )
        chatNpc(
            sad,
            "I believe some of their writings would have been stored in this Library, though the " +
                "Librarian seems unable to help me locate any.",
        )
        chatPlayer(neutral, "Well good luck in your search.")
    }

    private enum class Topic {
        Book,
        Work,
        Leave,
    }

    private companion object {
        const val WHAT_DO_YOU_DO = "What do you do here?"
        const val LEAVE = "I'll be off."
        const val SORRY = "Sorry."
        val QUESTIONS =
            listOf(
                "Tell me about the Library." to WHAT_DO_YOU_DO,
                "Do you help people find books?" to "Can you stop shushing me?",
                "Do you do anything useful at all?" to "What is wrong with you?",
                "What is the point in you being here?" to "How can I get a job like yours?",
                "You're an utterly useless person." to "HOW ABOUT I SHOUT REALLY LOUD THEN?",
            )
    }
}
