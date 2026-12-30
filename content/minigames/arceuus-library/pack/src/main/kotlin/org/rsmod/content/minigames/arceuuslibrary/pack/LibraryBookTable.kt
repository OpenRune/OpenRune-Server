package org.rsmod.content.minigames.arceuuslibrary.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.DBTableBuilder
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object LibraryBookTable {
    private const val ID = 0
    private const val BOOK = 1
    private const val TEXT = 2

    fun books(): DBTable =
        dbTable("dbtable.arceuus_library_books", serverOnly = true) {
            column("id", ID, VarType.INT)
            column("book", BOOK, VarType.OBJ)
            column("text", TEXT, VarType.DBROW)

            book(
                0,
                "dbrow.arceuus_library_rada_census",
                "obj.arceuus_library_censusrada",
                "dbrow.census_of_king_rada",
            )
            book(
                1,
                "dbrow.arceuus_library_ricktor_diary",
                "obj.arceuus_library_diaryricktor7",
                "dbrow.diary_of_steklan_ricktor",
            )
            book(
                2,
                "dbrow.arceuus_library_eathram_extract",
                "obj.arceuus_library_eathramrada",
                "dbrow.extract_from_eathram_and_rada",
            )
            book(
                3,
                "dbrow.arceuus_library_killing_of_a_king",
                "obj.arceuus_library_killingking",
                "dbrow.killing_of_a_king",
            )
            book(
                4,
                "dbrow.arceuus_library_hosidius_letter",
                "obj.arceuus_library_hosidiusletter",
                "dbrow.letter_of_lord_hosidius",
            )
            book(
                5,
                "dbrow.arceuus_library_wintertodt_parable",
                "obj.arceuus_library_wintertodtparable",
                "dbrow.parable_of_the_wintertodt",
            )
            book(
                6,
                "dbrow.arceuus_library_twill_accord",
                "obj.arceuus_library_twillaccord",
                "dbrow.royal_accord_of_twill",
            )
            book(
                7,
                "dbrow.arceuus_library_byrne_speech",
                "obj.arceuus_library_byrnespeech",
                "dbrow.coronation_speech_of_king_byrne",
            )
            book(
                8,
                "dbrow.arceuus_library_ideology_of_darkness",
                "obj.arceuus_library_ideologydarkness",
                "dbrow.ideology_of_darkness",
            )
            book(
                9,
                "dbrow.arceuus_library_rada_journey",
                "obj.arceuus_library_radajourney",
                "dbrow.journey_of_rada",
            )
            book(
                10,
                "dbrow.arceuus_library_transvergence_theory",
                "obj.arceuus_library_transvergencetheory",
                "dbrow.theory_of_transvergence",
            )
            book(
                11,
                "dbrow.arceuus_library_tristessa_tragedy",
                "obj.arceuus_library_tristessatragedy",
                "dbrow.tragedy_of_tristessa",
            )
            book(
                12,
                "dbrow.arceuus_library_treachery_of_royalty",
                "obj.arceuus_library_treacheryroyalty",
                "dbrow.treachery_of_royalty",
            )
            book(
                13,
                "dbrow.arceuus_library_transportation_incantations",
                "obj.arceuus_library_teleportunlock",
                "dbrow.transportation_incantations",
            )
            // UNVERIFIED: the ids of the last two, the others follow the order of the items.
            book(
                14,
                "dbrow.arceuus_library_soul_journey",
                "obj.arceuus_library_soulbearerbook",
                "dbrow.journey_of_souls",
            )
            book(
                15,
                "dbrow.arceuus_library_varlamore_envoy",
                "obj.hosidiusquest_book",
                "dbrow.envoy_to_varlamore",
            )
        }

    private fun DBTableBuilder.book(id: Int, row: String, book: String, text: String) {
        row(row) {
            column(ID, id)
            columnRSCM(BOOK, book)
            columnRSCM(TEXT, text)
        }
    }
}
