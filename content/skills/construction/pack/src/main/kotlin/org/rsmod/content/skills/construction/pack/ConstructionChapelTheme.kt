package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** What the chapel is dedicated to by the icon above its altar: one altar and statue per tier. */
object ConstructionChapelTheme {
    const val ORDINAL = 0
    const val ICON = 1
    const val ALTAR = 2
    const val STATUE = 3

    fun table() = dbTable("dbtable.construction_chapel_theme", serverOnly = true) {
        column("ordinal", ORDINAL, VarType.INT)
        column("icon", ICON, VarType.OBJ)
        column("altar", ALTAR, VarType.LOC)
        column("statue", STATUE, VarType.LOC)

        row("dbrow.construction_chapel_theme_saradomin") {
            column(ORDINAL, 0)
            columnRSCM(ICON, "obj.poh_symbol_saradomin", "obj.poh_icon_saradomin")
            columnRSCM(
                ALTAR,
                "loc.poh_altar_saradomin_1",
                "loc.poh_altar_saradomin_2",
                "loc.poh_altar_saradomin_3",
                "loc.poh_altar_saradomin_4",
                "loc.poh_altar_saradomin_5",
                "loc.poh_altar_saradomin_6",
                "loc.poh_altar_saradomin_7",
            )
            columnRSCM(
                STATUE,
                "loc.poh_statue_monk",
                "loc.poh_statue_angel",
                "loc.poh_statue_saradomin",
            )
        }
        row("dbrow.construction_chapel_theme_zamorak") {
            column(ORDINAL, 1)
            columnRSCM(ICON, "obj.poh_symbol_zamorak", "obj.poh_icon_zamorak")
            columnRSCM(
                ALTAR,
                "loc.poh_altar_zamorak_1",
                "loc.poh_altar_zamorak_2",
                "loc.poh_altar_zamorak_3",
                "loc.poh_altar_zamorak_4",
                "loc.poh_altar_zamorak_5",
                "loc.poh_altar_zamorak_6",
                "loc.poh_altar_zamorak_7",
            )
            columnRSCM(
                STATUE,
                "loc.poh_statue_lucien",
                "loc.poh_statue_delrith",
                "loc.poh_statue_zamorak",
            )
        }
        row("dbrow.construction_chapel_theme_guthix") {
            column(ORDINAL, 2)
            columnRSCM(ICON, "obj.poh_symbol_guthix", "obj.poh_icon_guthix")
            columnRSCM(
                ALTAR,
                "loc.poh_altar_guthix_1",
                "loc.poh_altar_guthix_2",
                "loc.poh_altar_guthix_3",
                "loc.poh_altar_guthix_4",
                "loc.poh_altar_guthix_5",
                "loc.poh_altar_guthix_6",
                "loc.poh_altar_guthix_7",
            )
            columnRSCM(
                STATUE,
                "loc.poh_statue_druid",
                "loc.poh_statue_juna",
                "loc.poh_statue_guthix",
            )
        }
        row("dbrow.construction_chapel_theme_bob") {
            column(ORDINAL, 3)
            columnRSCM(ICON, "obj.poh_icon_bob")
            columnRSCM(
                ALTAR,
                "loc.poh_altar_saradomin_1",
                "loc.poh_altar_saradomin_2",
                "loc.poh_altar_saradomin_3",
                "loc.poh_altar_saradomin_4",
                "loc.poh_altar_saradomin_5",
                "loc.poh_altar_saradomin_6",
                "loc.poh_altar_saradomin_7",
            )
            columnRSCM(
                STATUE,
                "loc.poh_statue_bob1",
                "loc.poh_statue_bob2",
                "loc.poh_statue_bob3",
            )
        }
        row("dbrow.construction_chapel_theme_gnomechild") {
            column(ORDINAL, 4)
            columnRSCM(ICON, "obj.poh_icon_gnomechild")
            columnRSCM(
                ALTAR,
                "loc.poh_altar_gnomechild_1",
                "loc.poh_altar_gnomechild_2",
                "loc.poh_altar_gnomechild_3",
                "loc.poh_altar_gnomechild_4",
                "loc.poh_altar_gnomechild_5",
                "loc.poh_altar_gnomechild_6",
                "loc.poh_altar_gnomechild_7",
            )
            columnRSCM(
                STATUE,
                "loc.poh_statue_gnome1",
                "loc.poh_statue_gnome2",
                "loc.poh_statue_gnome3",
            )
        }
        row("dbrow.construction_chapel_theme_grid_master") {
            column(ORDINAL, 5)
            columnRSCM(ICON, "obj.bingo_altar_icon_scroll")
            columnRSCM(
                ALTAR,
                "loc.poh_altar_saradomin_1",
                "loc.poh_altar_saradomin_2",
                "loc.poh_altar_saradomin_3",
                "loc.poh_altar_saradomin_4",
                "loc.poh_altar_saradomin_5",
                "loc.poh_altar_saradomin_6",
                "loc.poh_altar_saradomin_7",
            )
            columnRSCM(
                STATUE,
                "loc.poh_statue_bob1",
                "loc.poh_statue_bob2",
                "loc.poh_statue_bob3",
            )
        }
    }
}
