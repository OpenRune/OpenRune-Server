package org.rsmod.content.skills.thieving.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** What the street urchins of Civitas illa Fortis put on to keep a wealthy citizen busy. */
internal object UrchinDistractionTable {
    private const val OPENING = 0
    private const val REMARKS = 1
    private const val CLOSING = 2
    private const val URCHIN_SEQS = 3
    private const val CITIZEN_SEQ = 4
    private const val REPLIES = 5

    private const val CRY = "seq.emote_cry"
    private const val THINK = "seq.emote_think"

    private val SYMPATHY =
        listOf(
            "I hope you're okay.",
            "That's awful!",
            "Oh gosh!",
            "I'll keep you company for a moment.",
            "What can I do?",
        )

    fun distractions(): DBTable =
        dbTable("dbtable.thieving_urchin_distraction", serverOnly = true) {
            column("opening", OPENING, VarType.STRING)
            column("remarks", REMARKS, VarType.STRING)
            column("closing", CLOSING, VarType.STRING)
            column("urchin_seqs", URCHIN_SEQS, VarType.SEQ)
            column("citizen_seq", CITIZEN_SEQ, VarType.SEQ)
            column("replies", REPLIES, VarType.STRING)

            fun distraction(
                row: String,
                opening: String,
                remarks: List<String>,
                closing: String,
                urchinSeqs: List<String> = listOf(CRY),
                citizenSeq: String = THINK,
                replies: List<String> = SYMPATHY,
            ) {
                row(row) {
                    column(OPENING, opening)
                    column(REMARKS, *remarks.toTypedArray())
                    column(CLOSING, closing)
                    columnRSCM(URCHIN_SEQS, *urchinSeqs.toTypedArray())
                    columnRSCM(CITIZEN_SEQ, citizenSeq)
                    column(REPLIES, *replies.toTypedArray())
                }
            }

            distraction(
                "dbrow.thieving_urchin_robbed",
                opening = "I've been robbed!",
                remarks = listOf("My parents are gonna be so mad!", "*Sobbing*"),
                closing = "Silly me! I had it in my pocket all along!",
            )
            distraction(
                "dbrow.thieving_urchin_sobbing",
                opening = "*Sobbing*",
                remarks = listOf("Wahhhh!", "*Sobbing*", "I can't stop crying!"),
                closing = "Oh you really brightened up my day!",
            )
            distraction(
                "dbrow.thieving_urchin_lost",
                opening = "Im so lost! Someone help!",
                remarks =
                    listOf("I'm all alone!", "I can't find my friends.", "I've lost my parents."),
                closing = "I think I see my friends!",
            )
            distraction(
                "dbrow.thieving_urchin_leg",
                opening = "My leg! Someone please!",
                remarks =
                    listOf(
                        "It burns like an inferno!",
                        "I think I've broken something!",
                        "Gah! It hurts!",
                    ),
                closing = "Woah! My leg has healed!",
            )
            distraction(
                "dbrow.thieving_urchin_dancing",
                opening = "Check out these moves!",
                remarks =
                    listOf("No one can dance like me!", "I could do this all day!", "Any tips?"),
                closing = "I'm all danced out!",
                urchinSeqs = listOf("seq.emote_dance", "seq.emote_dance_spin"),
                citizenSeq = "seq.emote_clap",
                replies =
                    listOf("Who taught you to move like that?", "I wish I had moves like that!"),
            )
        }
}
