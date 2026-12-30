package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** The npcs an orb turns into, each colour from very slight to glowing bright. */
object ConstructionElementalOrb {
    const val ORB = 0
    const val WHITE = 1
    const val RED = 2
    const val BLUE = 3
    const val GREEN = 4
    const val CYAN = 5

    fun table() = dbTable("dbtable.construction_elemental_orb", serverOnly = true) {
        column("orb", ORB, VarType.LOC)
        column("white", WHITE, VarType.NPC)
        column("red", RED, VarType.NPC)
        column("blue", BLUE, VarType.NPC)
        column("green", GREEN, VarType.NPC)
        column("cyan", CYAN, VarType.NPC)

        row("dbrow.construction_elemental_orb_1") {
            columnRSCM(ORB, "loc.poh_elemental_orb_1")
            columnRSCM(WHITE, "npc.poh_elemental_balance_1")
            columnRSCM(
                RED,
                "npc.poh_elemental_balance_1_red1",
                "npc.poh_elemental_balance_1_red2",
                "npc.poh_elemental_balance_1_red3",
                "npc.poh_elemental_balance_1_red4",
                "npc.poh_elemental_balance_1_red5",
                "npc.poh_elemental_balance_1_red6",
            )
            columnRSCM(
                BLUE,
                "npc.poh_elemental_balance_1_blue1",
                "npc.poh_elemental_balance_1_blue2",
                "npc.poh_elemental_balance_1_blue3",
                "npc.poh_elemental_balance_1_blue4",
                "npc.poh_elemental_balance_1_blue5",
                "npc.poh_elemental_balance_1_blue6",
            )
            columnRSCM(
                GREEN,
                "npc.poh_elemental_balance_1_green1",
                "npc.poh_elemental_balance_1_green2",
                "npc.poh_elemental_balance_1_green3",
                "npc.poh_elemental_balance_1_green4",
                "npc.poh_elemental_balance_1_green5",
                "npc.poh_elemental_balance_1_green6",
            )
            columnRSCM(
                CYAN,
                "npc.poh_elemental_balance_1_cyan1",
                "npc.poh_elemental_balance_1_cyan2",
                "npc.poh_elemental_balance_1_cyan3",
                "npc.poh_elemental_balance_1_cyan4",
                "npc.poh_elemental_balance_1_cyan5",
                "npc.poh_elemental_balance_1_cyan6",
            )
        }

        row("dbrow.construction_elemental_orb_2") {
            columnRSCM(ORB, "loc.poh_elemental_orb_2")
            columnRSCM(WHITE, "npc.poh_elemental_balance_2")
            columnRSCM(
                RED,
                "npc.poh_elemental_balance_2_red1",
                "npc.poh_elemental_balance_2_red2",
                "npc.poh_elemental_balance_2_red3",
                "npc.poh_elemental_balance_2_red4",
                "npc.poh_elemental_balance_2_red5",
                "npc.poh_elemental_balance_2_red6",
            )
            columnRSCM(
                BLUE,
                "npc.poh_elemental_balance_2_blue1",
                "npc.poh_elemental_balance_2_blue2",
                "npc.poh_elemental_balance_2_blue3",
                "npc.poh_elemental_balance_2_blue4",
                "npc.poh_elemental_balance_2_blue5",
                "npc.poh_elemental_balance_2_blue6",
            )
            columnRSCM(
                GREEN,
                "npc.poh_elemental_balance_2_green1",
                "npc.poh_elemental_balance_2_green2",
                "npc.poh_elemental_balance_2_green3",
                "npc.poh_elemental_balance_2_green4",
                "npc.poh_elemental_balance_2_green5",
                "npc.poh_elemental_balance_2_green6",
            )
            columnRSCM(
                CYAN,
                "npc.poh_elemental_balance_2_cyan1",
                "npc.poh_elemental_balance_2_cyan2",
                "npc.poh_elemental_balance_2_cyan3",
                "npc.poh_elemental_balance_2_cyan4",
                "npc.poh_elemental_balance_2_cyan5",
                "npc.poh_elemental_balance_2_cyan6",
            )
        }

        row("dbrow.construction_elemental_orb_3") {
            columnRSCM(ORB, "loc.poh_elemental_orb_3")
            columnRSCM(WHITE, "npc.poh_elemental_balance_3")
            columnRSCM(
                RED,
                "npc.poh_elemental_balance_3_red1",
                "npc.poh_elemental_balance_3_red2",
                "npc.poh_elemental_balance_3_red3",
                "npc.poh_elemental_balance_3_red4",
                "npc.poh_elemental_balance_3_red5",
                "npc.poh_elemental_balance_3_red6",
            )
            columnRSCM(
                BLUE,
                "npc.poh_elemental_balance_3_blue1",
                "npc.poh_elemental_balance_3_blue2",
                "npc.poh_elemental_balance_3_blue3",
                "npc.poh_elemental_balance_3_blue4",
                "npc.poh_elemental_balance_3_blue5",
                "npc.poh_elemental_balance_3_blue6",
            )
            columnRSCM(
                GREEN,
                "npc.poh_elemental_balance_3_green1",
                "npc.poh_elemental_balance_3_green2",
                "npc.poh_elemental_balance_3_green3",
                "npc.poh_elemental_balance_3_green4",
                "npc.poh_elemental_balance_3_green5",
                "npc.poh_elemental_balance_3_green6",
            )
            columnRSCM(
                CYAN,
                "npc.poh_elemental_balance_3_cyan1",
                "npc.poh_elemental_balance_3_cyan2",
                "npc.poh_elemental_balance_3_cyan3",
                "npc.poh_elemental_balance_3_cyan4",
                "npc.poh_elemental_balance_3_cyan5",
                "npc.poh_elemental_balance_3_cyan6",
            )
        }
    }
}
