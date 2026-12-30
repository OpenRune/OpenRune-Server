package org.rsmod.content.minigames.arceuuslibrary.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** The visitors who want a book, and what they say about it. */
object LibraryCustomerTable {
    private const val ID = 0
    private const val NPC = 1
    private const val GREETING = 2
    private const val INTRODUCTION = 3
    private const val REQUEST = 4
    private const val REMINDER = 5
    private const val COMPLAINT = 6
    private const val BUSY = 7
    private const val WRONG_BOOK = 8
    private const val THANKS = 9
    private const val SATISFIED = 10

    fun customers(): DBTable =
        dbTable("dbtable.arceuus_library_customers", serverOnly = true) {
            column("id", ID, VarType.INT)
            column("npc", NPC, VarType.NPC)
            column("greeting", GREETING, VarType.STRING)
            column("introduction", INTRODUCTION, VarType.STRING)
            column("request", REQUEST, VarType.STRING)
            column("reminder", REMINDER, VarType.STRING)
            column("complaint", COMPLAINT, VarType.STRING)
            column("busy", BUSY, VarType.STRING)
            column("wrong_book", WRONG_BOOK, VarType.STRING)
            column("thanks", THANKS, VarType.STRING)
            column("satisfied", SATISFIED, VarType.STRING)

            // UNVERIFIED: the ids of the first two. Sam is recorded as the third.
            row("dbrow.arceuus_library_villia") {
                column(ID, 1)
                columnRSCM(NPC, "npc.arceuus_library_customer_2")
                column(
                    GREETING,
                    "Traveller, will you assist me? I seek a certain book, but the Librarian " +
                        "seems unwilling to find it for me. The Arceuus people will be grateful " +
                        "for any help you provide to the customers here.",
                )
                column(INTRODUCTION, "Just a historian. Will you find the book that I seek?")
                column(REQUEST, "You are very kind. Please find:")
                column(REMINDER, "Do you have the book I require, traveller?")
                column(
                    COMPLAINT,
                    "I am sure the people of Arceuus will be very grateful for any help you " +
                        "provide to the customers here. They will most certainly be aware of the " +
                        "Librarian's deficiencies.",
                )
                column(
                    BUSY,
                    "I believe you are currently assisting another customer of this Library. I " +
                        "shall not trouble you with my needs at this time.",
                )
                column(WRONG_BOOK, "Thank you, traveller, but I did not ask for that.")
                column(
                    THANKS,
                    "Thank you very much. In return, please accept a token of my thanks.",
                )
                column(SATISFIED, "Thank you for finding my book. It is most interesting.")
            }
            row("dbrow.arceuus_library_gracklebone") {
                column(ID, 2)
                columnRSCM(NPC, "npc.arceuus_library_customer_3")
                column(
                    GREETING,
                    "Hey, human, can you do me a favour? That Librarian won't help me find a book.",
                )
                column(
                    INTRODUCTION,
                    "I'm from the Stronghold. Mostly I teach magic, and stuff like that. Anyway, " +
                        "I heard they'd got magic here unlike anything I'd ever seen, so I came " +
                        "to learn what I could.",
                    "It'd really help with my learning if you'd find my book for me. Will you?",
                )
                column(REQUEST, "I'm looking for:")
                column(REMINDER, "Have you found my book, human?")
                column(
                    COMPLAINT,
                    "If you do, I bet the Arceuus citizens will be grateful for you helping " +
                        "their customers. They must know their Librarian's useless.",
                )
                column(
                    BUSY,
                    "Aren't you helping someone else at the moment? Don't let me interrupt.",
                )
                column(WRONG_BOOK, "Hey, human, I didn't ask for that.")
                column(THANKS, "Thanks, human. You can have this other book that I don't want.")
                column(SATISFIED, "Thanks for finding my book. I'm learning such a lot here.")
            }
            row("dbrow.arceuus_library_sam") {
                column(ID, 3)
                columnRSCM(NPC, "npc.arceuus_library_customer_4")
                column(
                    GREETING,
                    "Can you help me find a book I want? That snotty Arceuus Librarian won't " +
                        "even say hello, never mind actually helping me.",
                )
                column(
                    INTRODUCTION,
                    "I'm about to join the crew of a cargo ship, trading goods with the eastern " +
                        "lands. I hear our voyages can last for weeks, especially if the winds " +
                        "are slack.",
                    "I don't want to run out of stuff to talk about with the other sailors, so " +
                        "I'm doing plenty of background reading before we sail. Will you find my " +
                        "book, please?",
                )
                column(REQUEST, "I think I'd like to read:")
                column(REMINDER, "Have you found my book yet?")
                column(
                    COMPLAINT,
                    "It's just typical of the Arceuus snobs that their Librarian's too good to " +
                        "help customers like me. They ought to be grateful to you for doing her " +
                        "job for her.",
                )
                column(BUSY, "I'll grab you later when you're not busy helping someone else.")
                column(WRONG_BOOK, "Hey, human, I didn't ask for that.")
                column(
                    THANKS,
                    "Thanks, I'll get on with reading it. Meanwhile, you can have this other " +
                        "book of mine - I won't be wanting to read it again.",
                )
                column(
                    SATISFIED,
                    "Thanks for finding the book. I'll have to think up what I need next.",
                )
            }
        }
}
