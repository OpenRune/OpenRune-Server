package org.rsmod.content.areas.misc.fossilisland.pack

import dev.openrune.definition.dbtables.DBTableBuilder
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** The notes from the stone chests and the entries of the Fossil Island notebook. */
object NotebookTables {
    private const val NOTE_OBJ = 0
    private const val NOTE_VARBIT = 1
    private const val NOTE_TEXT = 2

    private const val ENTRY_PAGE = 0
    private const val ENTRY_LINE = 1
    private const val ENTRY_VARBITS = 2
    private const val ENTRY_TEXT = 3

    private const val LINE_BREAK = "<br>"

    private val CAMP =
        listOf(
            "varbit.fossil_bank",
            "varbit.fossil_bench",
            "varbit.fossil_well",
            "varbit.fossil_range",
            "varbit.fossil_spinning_wheel",
            "varbit.fossil_loom",
        )
    private val MUSHTREES =
        listOf(
            "varbit.fossil_mushtree_house",
            "varbit.fossil_mushtree_valley",
            "varbit.fossil_mushtree_swamp",
            "varbit.fossil_mushtree_meadow",
        )
    private val NOTES =
        listOf(
            "varbit.fossil_note_1",
            "varbit.fossil_note_2",
            "varbit.fossil_note_3",
            "varbit.fossil_note_4",
            "varbit.fossil_note_5",
            "varbit.fossil_note_6",
            "varbit.fossil_note_7",
            "varbit.fossil_note_8",
            "varbit.fossil_note_9",
            "varbit.fossil_note_10",
        )

    fun notes() =
        dbTable("dbtable.fossil_island_note", serverOnly = true) {
            column("note", NOTE_OBJ, VarType.OBJ)
            column("varbit", NOTE_VARBIT, VarType.STRING)
            column("text", NOTE_TEXT, VarType.STRING)

            note(
                "dbrow.fossil_island_note_1",
                "obj.fossil_note1",
                "varbit.fossil_note_1",
                "The whole is greater than the sum of its parts.",
                "Similar to that observed in the birthing pool, the",
                "spore on this island have the potential to inhabit",
                "the host, creating a symbiotic relationship between",
                "fungus and creature.",
            )
            note(
                "dbrow.fossil_island_note_2",
                "obj.fossil_note2",
                "varbit.fossil_note_2",
                "I have witnessed this first hand. The young are",
                "deliberately left beneath colonies of the spore until",
                "they pass out, choking. A violent affair, but one I",
                "have grown to understand is necessary. Perhaps",
                "my own concerns of the treatment of subject 1",
                "were invalid. Pain has its place in the needs for",
                "advancement.",
            )
            note(
                "dbrow.fossil_island_note_3",
                "obj.fossil_note3",
                "varbit.fossil_note_3",
                "I have been impressed how quickly my creatures",
                "have evolved, the others will have to listen now!",
                "Again, the similarities to the garic are so frequent,",
                "there must be an academic explanation. Several",
                "have formed territories based on the spore colonies",
                "that inhabit them, and the mutations are consistent",
                "based on geography. Much like ourselves, it was",
                "only a matter of time before a divide formed.",
            )
            note(
                "dbrow.fossil_island_note_4",
                "obj.fossil_note4",
                "varbit.fossil_note_4",
                "The Zygomite experiment and its effect on",
                "location could be explored here, if the spore",
                "colonies could be removed in part. Part of me is",
                "jealous of the union, I feel alone. My work keeps",
                "me sane.",
            )
            note(
                "dbrow.fossil_island_note_5",
                "obj.fossil_note5",
                "varbit.fossil_note_5",
                "I have noted that my language, or beauty of",
                "writing, has improved tremendously since being",
                "alone. The opposite of what would be expected. I",
                "enjoy the flourish of description, opposed to the",
                "blunt, practical methods of my education. It eases",
                "my mind.",
                "",
                "There is nothing a mother wouldn't do to ensure",
                "the safety of her children.",
            )
            note(
                "dbrow.fossil_island_note_6",
                "obj.fossil_note6",
                "varbit.fossil_note_6",
                "Despite several attempts, I have failed to find a",
                "way to encourage the spore to inhabit my own",
                "body. Ingestion, airborne saturation, each leads to",
                "involuntary, forceful expulsion and hallucinogenic",
                "stupor. Permanent damage will likely follow if I",
                "continue to experiment.",
            )
            note(
                "dbrow.fossil_island_note_7",
                "obj.fossil_note7",
                "varbit.fossil_note_7",
                "A miraculous discovery today - a pool, capable of",
                "rapid calcification. One of the young stumbled into",
                "it, looking for refreshment. The look of terror in",
                "its eyes chilled me to the bone as its soft tissue",
                "grew rigid - it reached down to free its feet and...",
                "it drowned in its own, solidified saliva. Its body",
                "serves as a powerful marker of the dangers of",
                "this island. We have witnessed such things before,",
                "but never at this rate.",
            )
            note(
                "dbrow.fossil_island_note_8",
                "obj.fossil_note8",
                "varbit.fossil_note_8",
                "I discovered more eggs today, deep beneath the",
                "surface. Smaller than the first, but white hot, the",
                "colour not diminishing when cooled. What am I to",
                "do? Release more for research, or hide them so",
                "they may avoid the fate of the first? I am torn.",
                "He must not know. His arrogance cannot save",
                "us.",
            )
            note(
                "dbrow.fossil_island_note_9",
                "obj.fossil_note9",
                "varbit.fossil_note_9",
                "I believe my presence here is causing unrest in",
                "the creatures. Whilst at first they kept distance,",
                "they are beginning to display violently towards",
                "me, no doubt linked to the growing conflicts",
                "between their tribes. Perhaps I am a trophy to",
                "prove dominance? Nevertheless, they are not yet",
                "evolved to penetrate my skin.",
            )
            note(
                "dbrow.fossil_island_note_10",
                "obj.fossil_note10",
                "varbit.fossil_note_10",
                "Is this chemical warfare? Observations recorded",
                "today included a bizarre sight - a spore clump",
                "used as a weapon of sorts which blinded and",
                "paralysed. I must be careful.",
            )
        }

    /**
     * An entry shows once one of its varbits is set. Its text runs on to the next page when it is
     * too long.
     *
     * UNVERIFIED: note 7 is one line longer than a page. Where the rest of it goes is not recorded.
     */
    fun entries() =
        dbTable("dbtable.fossil_island_notebook", serverOnly = true) {
            column("page", ENTRY_PAGE, VarType.INT)
            column("line", ENTRY_LINE, VarType.INT)
            column("varbits", ENTRY_VARBITS, VarType.STRING)
            column("text", ENTRY_TEXT, VarType.STRING)

            entry(
                "dbrow.fossil_notebook_camp",
                page = 2,
                line = 1,
                varbits = CAMP,
                "I helped put together some of",
                "the researcher's camp today.",
                "They aren't very competent",
                "at construction it seems.",
                "Plus I had to make it possible",
                "to use the barge to bring all",
                "the supplies over. What would",
                "they do without me?",
            )
            entry(
                "dbrow.fossil_notebook_fossils",
                page = 2,
                line = 10,
                varbits = listOf("varbit.fossil_found_fossils"),
                "I seem to have found some",
                "really old fossilised stuff. I'm",
                "not sure what it is yet, but it",
                "sure got the museum staff",
                "excited. They said I should",
                "clean it like I did the ones in",
                "the museum.",
                "",
                "It wasn't too difficult, though",
                "I did scuff a few bits. I'm",
                "sure the museum folk won't",
                "notice though.",
            )
            entry(
                "dbrow.fossil_notebook_birdhouse",
                page = 4,
                line = 1,
                varbits = listOf("varbit.fossil_found_birdhouse"),
                "Couldn't stand the stuffy old",
                "professors today so I went",
                "into the mushroom forest and",
                "trapped some birds. Good",
                "fun, especially when the trap",
                "springs. It is a bit messy to",
                "clean up though.",
            )
            entry(
                "dbrow.fossil_notebook_mushtree",
                page = 5,
                line = 1,
                varbits = MUSHTREES,
                "Wow! Today I found some",
                "really weird mushrooms. It",
                "must have been some kind of",
                "transportation system in the",
                "ancient past, but it's still",
                "working! This will make it",
                "much easier to get around",
                "the island now.",
            )
            entry(
                "dbrow.fossil_notebook_rowboat",
                page = 5,
                line = 10,
                varbits = listOf("varbit.fossil_found_rowboat"),
                "Today I discovered a way to",
                "row around the island. It was",
                "hard work, but rewarding as",
                "I now have some way to get",
                "around quicker.",
            )
            entry(
                "dbrow.fossil_notebook_diving",
                page = 6,
                line = 1,
                varbits = listOf("varbit.fossil_found_diving"),
                "Went diving today. There's",
                "so much under there it's",
                "going to take me a while to",
                "discover everything. I did see",
                "somewhere that looks like a",
                "good place to grow seaweed",
                "though.",
            )
            entry(
                "dbrow.fossil_notebook_ultracompost",
                page = 7,
                line = 1,
                varbits = listOf("varbit.fossil_task_ultracompost"),
                "Found that the volcanic ash",
                "on this island makes",
                "REALLY great compost. This",
                "should boost my crops no",
                "end!",
            )
            entry(
                "dbrow.fossil_notebook_notes",
                page = 8,
                line = 1,
                varbits = NOTES,
                "The following are some notes",
                "I found from one of the",
                "ancient structures on the",
                "island. It looks to have been",
                "inhabited by a creature far",
                "larger than a human, but I",
                "have no idea what it was.",
            )
            entry(
                "dbrow.fossil_notebook_note_1",
                page = 9,
                line = 1,
                varbits = listOf("varbit.fossil_note_1"),
                "The whole is greater than the",
                "sum of its parts. Similar to",
                "that observed in the birthing",
                "pool, the spore on this island",
                "have the potential to inhabit",
                "the host, creating a symbiotic",
                "relationship between fungus",
                "and creature.",
            )
            entry(
                "dbrow.fossil_notebook_note_2",
                page = 10,
                line = 1,
                varbits = listOf("varbit.fossil_note_2"),
                "I have witnessed this first",
                "hand. The young are",
                "deliberately left beneath",
                "colonies of the spore until",
                "they pass out, choking. A",
                "violent affair, but one I have",
                "grown to understand is",
                "necessary. Perhaps my own",
                "concerns of the treatment of",
                "subject 1 were invalid. Pain",
                "has its place in the needs for",
                "advancement.",
            )
            entry(
                "dbrow.fossil_notebook_note_3",
                page = 11,
                line = 1,
                varbits = listOf("varbit.fossil_note_3"),
                "I have been impressed how",
                "quickly my creatures have",
                "evolved, the others will have",
                "to listen now! Again, the",
                "similarities to the garic are so",
                "frequent, there must be an",
                "academic explanation. Several",
                "have formed territories based",
                "on the spore colonies that",
                "inhabit them, and the",
                "mutations are consistent",
                "based on geography. Much",
                "like ourselves, it was only a",
                "matter of time before a divide",
                "formed.",
            )
            entry(
                "dbrow.fossil_notebook_note_4",
                page = 12,
                line = 1,
                varbits = listOf("varbit.fossil_note_4"),
                "The Zygomite experiment",
                "and its effect on location",
                "could be explored here, if the",
                "spore colonies could be",
                "removed in part. Part of me",
                "is jealous of the union, I feel",
                "alone. My work keeps me",
                "sane.",
            )
            entry(
                "dbrow.fossil_notebook_note_5",
                page = 13,
                line = 1,
                varbits = listOf("varbit.fossil_note_5"),
                "I have noted that my",
                "language, or beauty of",
                "writing, has improved",
                "tremendously since being",
                "alone. The opposite of what",
                "would be expected. I enjoy",
                "the flourish of description,",
                "opposed to the blunt, practical",
                "methods of my education. It",
                "eases my mind.",
                "",
                "There is nothing a mother",
                "wouldn't do to ensure the",
                "safety of her children.",
            )
            entry(
                "dbrow.fossil_notebook_note_6",
                page = 14,
                line = 1,
                varbits = listOf("varbit.fossil_note_6"),
                "Despite several attempts, I",
                "have failed to find a way to",
                "encourage the spore to",
                "inhabit my own body.",
                "Ingestion, airborne saturation,",
                "each leads to involuntary,",
                "forceful expulsion and",
                "hallucinogenic stupor.",
                "Permanent damage will likely",
                "follow if I continue to",
                "experiment.",
            )
            entry(
                "dbrow.fossil_notebook_note_7",
                page = 15,
                line = 1,
                varbits = listOf("varbit.fossil_note_7"),
                "A miraculous discovery today",
                "- a pool, capable of rapid",
                "calcification. One of the",
                "young stumbled into it,",
                "looking for refreshment. The",
                "look of terror in its eyes",
                "chilled me to the bone as its",
                "soft tissue grew rigid - it",
                "reached down to free its feet",
                "and... it drowned in its own,",
                "solidified saliva. Its body",
                "serves as a powerful marker",
                "of the dangers of this island.",
                "We have witnessed such",
                "things before, but never at",
                "this rate.",
            )
            entry(
                "dbrow.fossil_notebook_note_8",
                page = 16,
                line = 3,
                varbits = listOf("varbit.fossil_note_8"),
                "I discovered more eggs",
                "today, deep beneath the",
                "surface. Smaller than the",
                "first, but white hot, the colour",
                "not diminishing when cooled.",
                "What am I to do? Release",
                "more for research, or hide",
                "them so they may avoid the",
                "fate of the first? I am torn.",
                "He must not know. His",
                "arrogance cannot save us.",
            )
            entry(
                "dbrow.fossil_notebook_note_9",
                page = 17,
                line = 1,
                varbits = listOf("varbit.fossil_note_9"),
                "I believe my presence here is",
                "causing unrest in the",
                "creatures. Whilst at first they",
                "kept distance, they are",
                "beginning to display violently",
                "towards me, no doubt linked",
                "to the growing conflicts",
                "between their tribes. Perhaps",
                "I am a trophy to prove",
                "dominance? Nevertheless,",
                "they are not yet evolved to",
                "penetrate my skin.",
            )
            entry(
                "dbrow.fossil_notebook_note_10",
                page = 18,
                line = 1,
                varbits = listOf("varbit.fossil_note_10"),
                "Is this chemical warfare?",
                "Observations recorded today",
                "included a bizarre sight - a",
                "spore clump used as a",
                "weapon of sorts which blinded",
                "and paralysed. I must be",
                "careful.",
            )
        }

    private fun DBTableBuilder.note(row: String, obj: String, varbit: String, vararg text: String) {
        row(row) {
            columnRSCM(NOTE_OBJ, obj)
            column(NOTE_VARBIT, varbit)
            column(NOTE_TEXT, text.joinToString(LINE_BREAK))
        }
    }

    private fun DBTableBuilder.entry(
        row: String,
        page: Int,
        line: Int,
        varbits: List<String>,
        vararg text: String,
    ) {
        row(row) {
            column(ENTRY_PAGE, page)
            column(ENTRY_LINE, line)
            column(ENTRY_VARBITS, *varbits.toTypedArray())
            column(ENTRY_TEXT, text.joinToString(LINE_BREAK))
        }
    }
}
