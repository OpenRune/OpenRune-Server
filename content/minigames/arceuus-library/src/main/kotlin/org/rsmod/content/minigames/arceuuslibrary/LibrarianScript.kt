package org.rsmod.content.minigames.arceuuslibrary

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The two librarians, and Horphis, who does not want a book from anyone. */
class LibrarianScript
@Inject
constructor(private val bookcases: Bookcases, private val books: LibraryBooks) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.arceuus_library_assistant") { startDialogue(it.npc) { biblia() } }
        onOpNpc1("npc.arceuus_library_librarian") { startDialogue(it.npc) { logosia() } }
        onOpNpc1("npc.arceuus_library_customer_1") { startDialogue(it.npc) { horphis() } }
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
