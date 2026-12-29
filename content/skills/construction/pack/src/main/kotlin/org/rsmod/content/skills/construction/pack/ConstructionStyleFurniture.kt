package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * Furniture that looks different in every house style. `decorative` and `stained` hold one window
 * per chapel theme, in the order of [ConstructionChapelTheme.ORDINAL].
 */
object ConstructionStyleFurniture {
    const val STYLE_ID = 0
    const val SHUTTERS = 1
    const val DECORATIVE = 2
    const val STAINED = 3
    const val FLOOR_DECOR = 4

    fun table() = dbTable("dbtable.construction_style_furniture", serverOnly = true) {
        column("style_id", STYLE_ID, VarType.INT)
        column("shutters", SHUTTERS, VarType.LOC)
        column("decorative", DECORATIVE, VarType.LOC)
        column("stained", STAINED, VarType.LOC)
        column("floor_decor", FLOOR_DECOR, VarType.LOC)

        row("dbrow.construction_style_furniture_rimmington") {
            column(STYLE_ID, 1)
            columnRSCM(SHUTTERS, "loc.poh_rimmington_window_shutters")
            columnRSCM(
                DECORATIVE,
                "loc.poh_rimmington_window_saradomin",
                "loc.poh_rimmington_window_zamorak",
                "loc.poh_rimmington_window_guthix",
                "loc.poh_rimmington_window_bob",
                "loc.poh_rimmington_window_gnomechild",
                "loc.poh_rimmington_window_bingo_01",
            )
            columnRSCM(
                STAINED,
                "loc.poh_rimmington_window_saradomin2",
                "loc.poh_rimmington_window_zamorak2",
                "loc.poh_rimmington_window_guthix2",
                "loc.poh_rimmington_window_bob2",
                "loc.poh_rimmington_window_gnomechild2",
                "loc.poh_rimmington_window_bingo_02",
            )
            columnRSCM(FLOOR_DECOR, "loc.poh_floordecor_rimmington")
        }
        row("dbrow.construction_style_furniture_lumbridge") {
            column(STYLE_ID, 2)
            columnRSCM(SHUTTERS, "loc.poh_lumbridge_window_shutters")
            columnRSCM(
                DECORATIVE,
                "loc.poh_lumbridge_window_saradomin",
                "loc.poh_lumbridge_window_zamorak",
                "loc.poh_lumbridge_window_guthix",
                "loc.poh_lumbridge_window_bob",
                "loc.poh_lumbridge_window_gnomechild",
                "loc.poh_lumbridge_window_bingo_01",
            )
            columnRSCM(
                STAINED,
                "loc.poh_lumbridge_window_saradomin2",
                "loc.poh_lumbridge_window_zamorak2",
                "loc.poh_lumbridge_window_guthix2",
                "loc.poh_lumbridge_window_bob2",
                "loc.poh_lumbridge_window_gnomechild2",
                "loc.poh_lumbridge_window_bingo_02",
            )
            columnRSCM(FLOOR_DECOR, "loc.poh_floordecor_lumbridge")
        }
        row("dbrow.construction_style_furniture_pollnivneach") {
            column(STYLE_ID, 3)
            columnRSCM(SHUTTERS, "loc.poh_pollnivneach_window_shutters")
            columnRSCM(
                DECORATIVE,
                "loc.poh_pollnivneach_window_saradomin",
                "loc.poh_pollnivneach_window_zamorak",
                "loc.poh_pollnivneach_window_guthix",
                "loc.poh_pollnivneach_window_bob",
                "loc.poh_pollnivneach_window_gnomechild",
                "loc.poh_pollnivneach_window_bingo_01",
            )
            columnRSCM(
                STAINED,
                "loc.poh_pollnivneach_window_saradomin2",
                "loc.poh_pollnivneach_window_zamorak2",
                "loc.poh_pollnivneach_window_guthix2",
                "loc.poh_pollnivneach_window_bob2",
                "loc.poh_pollnivneach_window_gnomechild2",
                "loc.poh_pollnivneach_window_bingo_02",
            )
            columnRSCM(FLOOR_DECOR, "loc.poh_floordecor_pollnivneach")
        }
        row("dbrow.construction_style_furniture_rellekka") {
            column(STYLE_ID, 4)
            columnRSCM(SHUTTERS, "loc.poh_rellekka_window_shutters")
            columnRSCM(
                DECORATIVE,
                "loc.poh_rellekka_window_saradomin",
                "loc.poh_rellekka_window_zamorak",
                "loc.poh_rellekka_window_guthix",
                "loc.poh_rellekka_window_bob",
                "loc.poh_rellekka_window_gnomechild",
                "loc.poh_rellekka_window_bingo_01",
            )
            columnRSCM(
                STAINED,
                "loc.poh_rellekka_window_saradomin2",
                "loc.poh_rellekka_window_zamorak2",
                "loc.poh_rellekka_window_guthix2",
                "loc.poh_rellekka_window_bob2",
                "loc.poh_rellekka_window_gnomechild2",
                "loc.poh_rellekka_window_bingo_02",
            )
            columnRSCM(FLOOR_DECOR, "loc.poh_floordecor_rellekka")
        }
        row("dbrow.construction_style_furniture_brimhaven") {
            column(STYLE_ID, 5)
            columnRSCM(SHUTTERS, "loc.poh_brimhaven_window_shutters")
            columnRSCM(
                DECORATIVE,
                "loc.poh_brimhaven_window_saradomin",
                "loc.poh_brimhaven_window_zamorak",
                "loc.poh_brimhaven_window_guthix",
                "loc.poh_brimhaven_window_bob",
                "loc.poh_brimhaven_window_gnomechild",
                "loc.poh_brimhaven_window_bingo_01",
            )
            columnRSCM(
                STAINED,
                "loc.poh_brimhaven_window_saradomin2",
                "loc.poh_brimhaven_window_zamorak2",
                "loc.poh_brimhaven_window_guthix2",
                "loc.poh_brimhaven_window_bob2",
                "loc.poh_brimhaven_window_gnomechild2",
                "loc.poh_brimhaven_window_bingo_02",
            )
            columnRSCM(FLOOR_DECOR, "loc.poh_floordecor_brimhaven")
        }
        row("dbrow.construction_style_furniture_yanille") {
            column(STYLE_ID, 6)
            columnRSCM(SHUTTERS, "loc.poh_yanille_window_shutters")
            columnRSCM(
                DECORATIVE,
                "loc.poh_yanille_window_saradomin",
                "loc.poh_yanille_window_zamorak",
                "loc.poh_yanille_window_guthix",
                "loc.poh_yanille_window_bob",
                "loc.poh_yanille_window_gnomechild",
                "loc.poh_yanille_window_bingo_01",
            )
            columnRSCM(
                STAINED,
                "loc.poh_yanille_window_saradomin2",
                "loc.poh_yanille_window_zamorak2",
                "loc.poh_yanille_window_guthix2",
                "loc.poh_yanille_window_bob2",
                "loc.poh_yanille_window_gnomechild2",
                "loc.poh_yanille_window_bingo_02",
            )
            columnRSCM(FLOOR_DECOR, "loc.poh_floordecor_yanille")
        }
        row("dbrow.construction_style_furniture_deathly") {
            column(STYLE_ID, 7)
            columnRSCM(SHUTTERS, "loc.poh_deathly_window_shutters")
            columnRSCM(
                DECORATIVE,
                "loc.poh_deathly_window_saradomin",
                "loc.poh_deathly_window_zamorak",
                "loc.poh_deathly_window_guthix",
                "loc.poh_deathly_window_bob",
                "loc.poh_deathly_window_gnomechild",
                "loc.poh_deathly_window_bingo_01",
            )
            columnRSCM(
                STAINED,
                "loc.poh_deathly_window_saradomin2",
                "loc.poh_deathly_window_zamorak2",
                "loc.poh_deathly_window_guthix2",
                "loc.poh_deathly_window_bob2",
                "loc.poh_deathly_window_gnomechild2",
                "loc.poh_deathly_window_bingo_02",
            )
            columnRSCM(FLOOR_DECOR, "loc.poh_floordecor_deathly")
        }
        row("dbrow.construction_style_furniture_twisted") {
            column(STYLE_ID, 8)
            columnRSCM(SHUTTERS, "loc.poh_twisted_window_shutters")
            columnRSCM(
                DECORATIVE,
                "loc.poh_twisted_window_saradomin",
                "loc.poh_twisted_window_zamorak",
                "loc.poh_twisted_window_guthix",
                "loc.poh_twisted_window_bob",
                "loc.poh_twisted_window_gnomechild",
                "loc.poh_twisted_window_bingo_01",
            )
            columnRSCM(
                STAINED,
                "loc.poh_twisted_window_saradomin2",
                "loc.poh_twisted_window_zamorak2",
                "loc.poh_twisted_window_guthix2",
                "loc.poh_twisted_window_bob2",
                "loc.poh_twisted_window_gnomechild2",
                "loc.poh_twisted_window_bingo_02",
            )
            columnRSCM(FLOOR_DECOR, "loc.poh_floordecor_deathly")
        }
        row("dbrow.construction_style_furniture_hosidius") {
            column(STYLE_ID, 9)
            columnRSCM(SHUTTERS, "loc.poh_hosidius_window_shutters")
            columnRSCM(
                DECORATIVE,
                "loc.poh_hosidius_window_saradomin",
                "loc.poh_hosidius_window_zamorak",
                "loc.poh_hosidius_window_guthix",
                "loc.poh_hosidius_window_bob",
                "loc.poh_hosidius_window_gnomechild",
                "loc.poh_hosidius_window_bingo_01",
            )
            columnRSCM(
                STAINED,
                "loc.poh_hosidius_window_saradomin2",
                "loc.poh_hosidius_window_zamorak2",
                "loc.poh_hosidius_window_guthix2",
                "loc.poh_hosidius_window_bob2",
                "loc.poh_hosidius_window_gnomechild2",
                "loc.poh_hosidius_window_bingo_02",
            )
            columnRSCM(FLOOR_DECOR, "loc.poh_floordecor_rimmington")
        }
        row("dbrow.construction_style_furniture_xmas2020") {
            column(STYLE_ID, 10)
            columnRSCM(SHUTTERS, "loc.poh_xmas2020_window_shutters")
            columnRSCM(
                DECORATIVE,
                "loc.poh_xmas2020_window_saradomin",
                "loc.poh_xmas2020_window_zamorak",
                "loc.poh_xmas2020_window_guthix",
                "loc.poh_xmas2020_window_bob",
                "loc.poh_xmas2020_window_gnomechild",
                "loc.poh_xmas2020_window_bingo_01",
            )
            columnRSCM(
                STAINED,
                "loc.poh_xmas2020_window_saradomin2",
                "loc.poh_xmas2020_window_zamorak2",
                "loc.poh_xmas2020_window_guthix2",
                "loc.poh_xmas2020_window_bob2",
                "loc.poh_xmas2020_window_gnomechild2",
                "loc.poh_xmas2020_window_bingo_02",
            )
            columnRSCM(FLOOR_DECOR, "loc.poh_floordecor_rimmington")
        }
        row("dbrow.construction_style_furniture_canifis") {
            column(STYLE_ID, 11)
            columnRSCM(SHUTTERS, "loc.poh_canifis_window_shutters")
            columnRSCM(
                DECORATIVE,
                "loc.poh_canifis_window_saradomin",
                "loc.poh_canifis_window_zamorak",
                "loc.poh_canifis_window_guthix",
                "loc.poh_canifis_window_bob",
                "loc.poh_canifis_window_gnomechild",
                "loc.poh_canifis_window_bingo_01",
            )
            columnRSCM(
                STAINED,
                "loc.poh_canifis_window_saradomin2",
                "loc.poh_canifis_window_zamorak2",
                "loc.poh_canifis_window_guthix2",
                "loc.poh_canifis_window_bob2",
                "loc.poh_canifis_window_gnomechild2",
                "loc.poh_canifis_window_bingo_02",
            )
            columnRSCM(FLOOR_DECOR, "loc.poh_floordecor_rellekka")
        }
        row("dbrow.construction_style_furniture_civitas") {
            column(STYLE_ID, 12)
            columnRSCM(SHUTTERS, "loc.poh_civitas_window_shutters")
            columnRSCM(
                DECORATIVE,
                "loc.poh_civitas_window_saradomin",
                "loc.poh_civitas_window_zamorak",
                "loc.poh_civitas_window_guthix",
                "loc.poh_civitas_window_bob",
                "loc.poh_civitas_window_gnomechild",
                "loc.poh_civitas_window_bingo_01",
            )
            columnRSCM(
                STAINED,
                "loc.poh_civitas_window_saradomin2",
                "loc.poh_civitas_window_zamorak2",
                "loc.poh_civitas_window_guthix2",
                "loc.poh_civitas_window_bob2",
                "loc.poh_civitas_window_gnomechild2",
                "loc.poh_civitas_window_bingo_02",
            )
            columnRSCM(FLOOR_DECOR, "loc.poh_floordecor_rimmington")
        }
    }
}
