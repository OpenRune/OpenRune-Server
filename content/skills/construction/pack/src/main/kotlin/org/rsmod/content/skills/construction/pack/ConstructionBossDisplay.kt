package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * The bosses a house can show off once `kills` is above zero: in the lair display with their `jar`,
 * and those with a `topiary` as a shape for the garden bush too.
 */
object ConstructionBossDisplay {
    const val NAME = 0
    const val ORDINAL = 1
    const val JAR = 2
    const val DISPLAY = 3
    const val KILLS = 4
    const val TOPIARY = 5

    fun table() =
        dbTable("dbtable.construction_boss_display", serverOnly = true) {
            column("name", NAME, VarType.STRING)
            column("ordinal", ORDINAL, VarType.INT)
            column("jar", JAR, VarType.OBJ)
            column("display", DISPLAY, VarType.LOC)
            column("kills", KILLS, VarType.VARP)
            column("topiary", TOPIARY, VarType.LOC)

            row("dbrow.construction_boss_display_kraken") {
                column(NAME, "Kraken")
                column(ORDINAL, 0)
                columnRSCM(JAR, "obj.jar_of_dirt")
                columnRSCM(DISPLAY, "loc.poh_display_kraken")
                columnRSCM(KILLS, "varp.total_kraken_boss_kills")
                columnRSCM(TOPIARY, "loc.poh_topiary_kraken")
            }
            row("dbrow.construction_boss_display_zulrah") {
                column(NAME, "Zulrah")
                column(ORDINAL, 1)
                columnRSCM(JAR, "obj.jar_of_swamp")
                columnRSCM(DISPLAY, "loc.poh_display_zulrah")
                columnRSCM(KILLS, "varp.total_snakeboss_kills")
                columnRSCM(TOPIARY, "loc.poh_topiary_zulrah")
            }
            row("dbrow.construction_boss_display_kq") {
                column(NAME, "Kalphite Queen")
                column(ORDINAL, 2)
                columnRSCM(JAR, "obj.jar_of_sand")
                columnRSCM(DISPLAY, "loc.poh_display_kq")
                columnRSCM(KILLS, "varp.total_kalphite_kills")
                columnRSCM(TOPIARY, "loc.poh_topiary_kq")
            }
            row("dbrow.construction_boss_display_cerberus") {
                column(NAME, "Cerberus")
                column(ORDINAL, 3)
                columnRSCM(JAR, "obj.jar_of_souls")
                columnRSCM(DISPLAY, "loc.poh_display_cerberus")
                columnRSCM(KILLS, "varp.total_cerberus_kills")
                columnRSCM(TOPIARY, "loc.poh_topiary_cerb")
            }
            row("dbrow.construction_boss_display_sire") {
                column(NAME, "Abyssal Sire")
                column(ORDINAL, 4)
                columnRSCM(JAR, "obj.jar_of_miasma")
                columnRSCM(DISPLAY, "loc.poh_display_sire")
                columnRSCM(KILLS, "varp.total_abyssalsire_kills")
                columnRSCM(TOPIARY, "loc.poh_topiary_sire")
            }
            row("dbrow.construction_boss_display_skotizo") {
                column(NAME, "Skotizo")
                column(ORDINAL, 5)
                columnRSCM(JAR, "obj.jar_of_darkness")
                columnRSCM(DISPLAY, "loc.poh_display_skotizo")
                columnRSCM(KILLS, "varp.total_cata_boss_kills")
                columnRSCM(TOPIARY, "loc.poh_topiary_skotizo")
            }
            row("dbrow.construction_boss_display_gargoyle") {
                column(NAME, "Grotesque Guardians")
                column(ORDINAL, 6)
                columnRSCM(JAR, "obj.jar_of_stone")
                columnRSCM(DISPLAY, "loc.poh_display_gargoyle")
                columnRSCM(KILLS, "varp.total_gargboss_kills")
            }
            row("dbrow.construction_boss_display_vorkath") {
                column(NAME, "Vorkath")
                column(ORDINAL, 7)
                columnRSCM(JAR, "obj.jar_of_decay")
                columnRSCM(DISPLAY, "loc.poh_display_vorkath")
                columnRSCM(KILLS, "varp.total_vorkath_kills")
                columnRSCM(TOPIARY, "loc.poh_topiary_vorkath")
            }
            row("dbrow.construction_boss_display_hydra") {
                column(NAME, "Alchemical Hydra")
                column(ORDINAL, 8)
                columnRSCM(JAR, "obj.jar_of_chemicals")
                columnRSCM(DISPLAY, "loc.poh_display_hydra")
                columnRSCM(KILLS, "varp.total_hydraboss_kills")
                columnRSCM(TOPIARY, "loc.poh_topiary_hydra")
            }
            row("dbrow.construction_boss_display_sarachnis") {
                column(NAME, "Sarachnis")
                column(ORDINAL, 9)
                columnRSCM(JAR, "obj.jar_of_eyes")
                columnRSCM(DISPLAY, "loc.poh_display_sarachnis")
                columnRSCM(KILLS, "varp.total_sarachnis_kills")
            }
            row("dbrow.construction_boss_display_nightmare") {
                column(NAME, "The Nightmare")
                column(ORDINAL, 10)
                columnRSCM(JAR, "obj.jar_of_dreams")
                columnRSCM(DISPLAY, "loc.poh_display_nightmare")
                columnRSCM(KILLS, "varp.total_nightmare_kills")
                columnRSCM(TOPIARY, "loc.poh_topiary_nightmare")
            }
            row("dbrow.construction_boss_display_corp") {
                column(NAME, "Corporeal Beast")
                column(ORDINAL, 11)
                columnRSCM(JAR, "obj.jar_of_spirits")
                columnRSCM(DISPLAY, "loc.poh_display_corp")
                columnRSCM(KILLS, "varp.total_corp_kills")
            }
            row("dbrow.construction_boss_display_thermy") {
                column(NAME, "Thermonuclear Smoke Devil")
                column(ORDINAL, 12)
                columnRSCM(JAR, "obj.jar_of_smoke")
                columnRSCM(DISPLAY, "loc.poh_display_thermy")
                columnRSCM(KILLS, "varp.kc_thermonuclear_smoke_devil")
            }
            row("dbrow.construction_boss_display_araxyte") {
                column(NAME, "Araxxor")
                column(ORDINAL, 13)
                columnRSCM(JAR, "obj.jar_of_venom")
                columnRSCM(DISPLAY, "loc.poh_display_araxyte")
                columnRSCM(KILLS, "varp.total_araxxor_kills")
            }
            row("dbrow.construction_boss_display_gryphon") {
                column(NAME, "Shellbane Gryphon")
                column(ORDINAL, 14)
                columnRSCM(JAR, "obj.jar_of_feathers")
                columnRSCM(DISPLAY, "loc.poh_display_gryphon")
                columnRSCM(KILLS, "varp.total_gryphon_boss_kills")
            }
            row("dbrow.construction_boss_display_angel") {
                column(NAME, "Mad Angel")
                column(ORDINAL, 15)
                columnRSCM(JAR, "obj.jar_of_light")
                columnRSCM(DISPLAY, "loc.poh_display_angel")
                columnRSCM(KILLS, "varp.total_mad_angel_kills")
            }
        }
}
