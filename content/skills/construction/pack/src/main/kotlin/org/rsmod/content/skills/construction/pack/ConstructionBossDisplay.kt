package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionBossDisplay {
    const val NAME = 0
    const val ORDINAL = 1
    const val JAR = 2
    const val DISPLAY = 3

    fun table() =
        dbTable("dbtable.construction_boss_display", serverOnly = true) {
            column("name", NAME, VarType.STRING)
            column("ordinal", ORDINAL, VarType.INT)
            column("jar", JAR, VarType.OBJ)
            column("display", DISPLAY, VarType.LOC)

            row("dbrow.construction_boss_display_kraken") {
                column(NAME, "Kraken")
                column(ORDINAL, 0)
                columnRSCM(JAR, "obj.jar_of_dirt")
                columnRSCM(DISPLAY, "loc.poh_display_kraken")
            }
            row("dbrow.construction_boss_display_zulrah") {
                column(NAME, "Zulrah")
                column(ORDINAL, 1)
                columnRSCM(JAR, "obj.jar_of_swamp")
                columnRSCM(DISPLAY, "loc.poh_display_zulrah")
            }
            row("dbrow.construction_boss_display_kq") {
                column(NAME, "Kalphite Queen")
                column(ORDINAL, 2)
                columnRSCM(JAR, "obj.jar_of_sand")
                columnRSCM(DISPLAY, "loc.poh_display_kq")
            }
            row("dbrow.construction_boss_display_cerberus") {
                column(NAME, "Cerberus")
                column(ORDINAL, 3)
                columnRSCM(JAR, "obj.jar_of_souls")
                columnRSCM(DISPLAY, "loc.poh_display_cerberus")
            }
            row("dbrow.construction_boss_display_sire") {
                column(NAME, "Abyssal Sire")
                column(ORDINAL, 4)
                columnRSCM(JAR, "obj.jar_of_miasma")
                columnRSCM(DISPLAY, "loc.poh_display_sire")
            }
            row("dbrow.construction_boss_display_skotizo") {
                column(NAME, "Skotizo")
                column(ORDINAL, 5)
                columnRSCM(JAR, "obj.jar_of_darkness")
                columnRSCM(DISPLAY, "loc.poh_display_skotizo")
            }
            row("dbrow.construction_boss_display_gargoyle") {
                column(NAME, "Grotesque Guardians")
                column(ORDINAL, 6)
                columnRSCM(JAR, "obj.jar_of_stone")
                columnRSCM(DISPLAY, "loc.poh_display_gargoyle")
            }
            row("dbrow.construction_boss_display_vorkath") {
                column(NAME, "Vorkath")
                column(ORDINAL, 7)
                columnRSCM(JAR, "obj.jar_of_decay")
                columnRSCM(DISPLAY, "loc.poh_display_vorkath")
            }
            row("dbrow.construction_boss_display_hydra") {
                column(NAME, "Alchemical Hydra")
                column(ORDINAL, 8)
                columnRSCM(JAR, "obj.jar_of_chemicals")
                columnRSCM(DISPLAY, "loc.poh_display_hydra")
            }
            row("dbrow.construction_boss_display_sarachnis") {
                column(NAME, "Sarachnis")
                column(ORDINAL, 9)
                columnRSCM(JAR, "obj.jar_of_eyes")
                columnRSCM(DISPLAY, "loc.poh_display_sarachnis")
            }
            row("dbrow.construction_boss_display_nightmare") {
                column(NAME, "The Nightmare")
                column(ORDINAL, 10)
                columnRSCM(JAR, "obj.jar_of_dreams")
                columnRSCM(DISPLAY, "loc.poh_display_nightmare")
            }
            row("dbrow.construction_boss_display_corp") {
                column(NAME, "Corporeal Beast")
                column(ORDINAL, 11)
                columnRSCM(JAR, "obj.jar_of_spirits")
                columnRSCM(DISPLAY, "loc.poh_display_corp")
            }
            row("dbrow.construction_boss_display_thermy") {
                column(NAME, "Thermonuclear Smoke Devil")
                column(ORDINAL, 12)
                columnRSCM(JAR, "obj.jar_of_smoke")
                columnRSCM(DISPLAY, "loc.poh_display_thermy")
            }
            row("dbrow.construction_boss_display_araxyte") {
                column(NAME, "Araxxor")
                column(ORDINAL, 13)
                columnRSCM(JAR, "obj.jar_of_venom")
                columnRSCM(DISPLAY, "loc.poh_display_araxyte")
            }
            row("dbrow.construction_boss_display_gryphon") {
                column(NAME, "Shellbane Gryphon")
                column(ORDINAL, 14)
                columnRSCM(JAR, "obj.jar_of_feathers")
                columnRSCM(DISPLAY, "loc.poh_display_gryphon")
            }
            row("dbrow.construction_boss_display_angel") {
                column(NAME, "Mad Angel")
                column(ORDINAL, 15)
                columnRSCM(JAR, "obj.jar_of_light")
                columnRSCM(DISPLAY, "loc.poh_display_angel")
            }
        }
}
