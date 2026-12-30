package org.rsmod.content.minigames.arceuuslibrary.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.DBTableBuilder
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** The orders in which the library deals its books out to the bookcases. */
object LibraryOrderTable {
    private const val BOOKS = 0

    fun orders(): DBTable =
        dbTable("dbtable.arceuus_library_orders", serverOnly = true) {
            column("books", BOOKS, VarType.OBJ)

            order(
                "dbrow.arceuus_library_order_first",
                "obj.arceuus_library_killingking",
                "obj.arceuus_library_ideologydarkness",
                "obj.arceuus_library_radajourney",
                "obj.arceuus_library_transvergencetheory",
                "obj.arceuus_library_tristessatragedy",
                "obj.arceuus_library_censusrada",
                "obj.arceuus_library_treacheryroyalty",
                "obj.arceuus_library_hosidiusletter",
                "obj.arceuus_library_diaryricktor7",
                "obj.arceuus_library_eathramrada",
                "obj.hosidiusquest_book",
                "obj.arceuus_library_wintertodtparable",
                "obj.arceuus_library_twillaccord",
                "obj.arceuus_library_byrnespeech",
                "obj.arceuus_library_soulbearerbook",
                "obj.arceuus_library_teleportunlock",
            )
            order(
                "dbrow.arceuus_library_order_second",
                "obj.arceuus_library_killingking",
                "obj.arceuus_library_ideologydarkness",
                "obj.arceuus_library_radajourney",
                "obj.arceuus_library_transvergencetheory",
                "obj.arceuus_library_tristessatragedy",
                "obj.arceuus_library_censusrada",
                "obj.arceuus_library_treacheryroyalty",
                "obj.arceuus_library_hosidiusletter",
                "obj.hosidiusquest_book",
                "obj.arceuus_library_diaryricktor7",
                "obj.arceuus_library_eathramrada",
                "obj.arceuus_library_soulbearerbook",
                "obj.arceuus_library_wintertodtparable",
                "obj.arceuus_library_twillaccord",
                "obj.arceuus_library_byrnespeech",
                "obj.arceuus_library_teleportunlock",
            )
            order(
                "dbrow.arceuus_library_order_third",
                "obj.arceuus_library_diaryricktor7",
                "obj.hosidiusquest_book",
                "obj.arceuus_library_eathramrada",
                "obj.arceuus_library_ideologydarkness",
                "obj.arceuus_library_censusrada",
                "obj.arceuus_library_killingking",
                "obj.arceuus_library_treacheryroyalty",
                "obj.arceuus_library_hosidiusletter",
                "obj.arceuus_library_byrnespeech",
                "obj.arceuus_library_soulbearerbook",
                "obj.arceuus_library_wintertodtparable",
                "obj.arceuus_library_twillaccord",
                "obj.arceuus_library_radajourney",
                "obj.arceuus_library_transvergencetheory",
                "obj.arceuus_library_tristessatragedy",
                "obj.arceuus_library_teleportunlock",
            )
            order(
                "dbrow.arceuus_library_order_fourth",
                "obj.arceuus_library_censusrada",
                "obj.arceuus_library_diaryricktor7",
                "obj.arceuus_library_eathramrada",
                "obj.arceuus_library_killingking",
                "obj.arceuus_library_hosidiusletter",
                "obj.arceuus_library_wintertodtparable",
                "obj.arceuus_library_twillaccord",
                "obj.arceuus_library_byrnespeech",
                "obj.arceuus_library_ideologydarkness",
                "obj.arceuus_library_radajourney",
                "obj.arceuus_library_transvergencetheory",
                "obj.arceuus_library_tristessatragedy",
                "obj.arceuus_library_treacheryroyalty",
                "obj.arceuus_library_teleportunlock",
                "obj.arceuus_library_soulbearerbook",
                "obj.hosidiusquest_book",
            )
            order(
                "dbrow.arceuus_library_order_fifth",
                "obj.arceuus_library_censusrada",
                "obj.arceuus_library_transvergencetheory",
                "obj.arceuus_library_treacheryroyalty",
                "obj.arceuus_library_radajourney",
                "obj.arceuus_library_killingking",
                "obj.hosidiusquest_book",
                "obj.arceuus_library_byrnespeech",
                "obj.arceuus_library_hosidiusletter",
                "obj.arceuus_library_tristessatragedy",
                "obj.arceuus_library_diaryricktor7",
                "obj.arceuus_library_ideologydarkness",
                "obj.arceuus_library_wintertodtparable",
                "obj.arceuus_library_twillaccord",
                "obj.arceuus_library_soulbearerbook",
                "obj.arceuus_library_eathramrada",
                "obj.arceuus_library_teleportunlock",
            )
        }

    private fun DBTableBuilder.order(row: String, vararg books: String) {
        row(row) { columnRSCM(BOOKS, *books) }
    }
}
