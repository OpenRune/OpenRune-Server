package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ImplingTypesTable {
    const val NPC = 0
    const val NPC_PURO_PURO = 1
    const val JAR = 2
    const val LEVEL = 3
    const val XP_PURO_PURO = 4
    const val XP_GIELINOR = 5
    const val RESPAWN_TICKS = 6
    const val NET_LOW = 7
    const val NET_HIGH = 8
    const val BONUS_LOW = 9
    const val BONUS_HIGH = 10
    const val KICK_SPOTANIM = 11
    const val TRAVEL_SPOTANIM = 12
    const val ESCAPE_SPOTANIM = 13

    fun implingTypes() =
        dbTable("dbtable.impling_types", serverOnly = true) {
            column("npc", NPC, VarType.NPC)
            column("npc_puro_puro", NPC_PURO_PURO, VarType.NPC)
            column("jar", JAR, VarType.OBJ)
            column("level", LEVEL, VarType.INT)
            column("xp_puro_puro", XP_PURO_PURO, VarType.INT)
            column("xp_gielinor", XP_GIELINOR, VarType.INT)
            column("respawn_ticks", RESPAWN_TICKS, VarType.INT)
            column("net_low", NET_LOW, VarType.INT)
            column("net_high", NET_HIGH, VarType.INT)
            column("bonus_low", BONUS_LOW, VarType.INT)
            column("bonus_high", BONUS_HIGH, VarType.INT)
            column("kick_spotanim", KICK_SPOTANIM, VarType.STRING)
            column("travel_spotanim", TRAVEL_SPOTANIM, VarType.STRING)
            column("escape_spotanim", ESCAPE_SPOTANIM, VarType.STRING)

            row("dbrow.impling_type_baby") {
                columnRSCM(NPC, "npc.ii_impling_type_1")
                columnRSCM(NPC_PURO_PURO, "npc.ii_impling_type_1_maze")
                columnRSCM(JAR, "obj.ii_captured_impling_1")
                column(LEVEL, 17)
                column(XP_PURO_PURO, 18)
                column(XP_GIELINOR, 20)
                column(RESPAWN_TICKS, 7)
                column(NET_LOW, 79)
                column(NET_HIGH, 402)
                column(BONUS_LOW, 99)
                column(BONUS_HIGH, 422)
                column(KICK_SPOTANIM, "spotanim.ii_impling1_kick")
                column(TRAVEL_SPOTANIM, "spotanim.ii_impling1_travel")
                column(ESCAPE_SPOTANIM, "spotanim.ii_impling1_escape")
            }

            row("dbrow.impling_type_young") {
                columnRSCM(NPC, "npc.ii_impling_type_2")
                columnRSCM(NPC_PURO_PURO, "npc.ii_impling_type_2_maze")
                columnRSCM(JAR, "obj.ii_captured_impling_2")
                column(LEVEL, 22)
                column(XP_PURO_PURO, 20)
                column(XP_GIELINOR, 22)
                column(RESPAWN_TICKS, 7)
                column(NET_LOW, 69)
                column(NET_HIGH, 351)
                column(BONUS_LOW, 89)
                column(BONUS_HIGH, 371)
                column(KICK_SPOTANIM, "spotanim.ii_impling2_kick")
                column(TRAVEL_SPOTANIM, "spotanim.ii_impling2_travel")
                column(ESCAPE_SPOTANIM, "spotanim.ii_impling2_escape")
            }

            row("dbrow.impling_type_gourmet") {
                columnRSCM(NPC, "npc.ii_impling_type_3")
                columnRSCM(NPC_PURO_PURO, "npc.ii_impling_type_3_maze")
                columnRSCM(JAR, "obj.ii_captured_impling_3")
                column(LEVEL, 28)
                column(XP_PURO_PURO, 22)
                column(XP_GIELINOR, 24)
                column(RESPAWN_TICKS, 7)
                column(NET_LOW, 61)
                column(NET_HIGH, 325)
                column(BONUS_LOW, 81)
                column(BONUS_HIGH, 345)
                column(KICK_SPOTANIM, "spotanim.ii_impling3_kick")
                column(TRAVEL_SPOTANIM, "spotanim.ii_impling3_travel")
                column(ESCAPE_SPOTANIM, "spotanim.ii_impling3_escape")
            }

            row("dbrow.impling_type_earth") {
                columnRSCM(NPC, "npc.ii_impling_type_4")
                columnRSCM(NPC_PURO_PURO, "npc.ii_impling_type_4_maze")
                columnRSCM(JAR, "obj.ii_captured_impling_4")
                column(LEVEL, 36)
                column(XP_PURO_PURO, 25)
                column(XP_GIELINOR, 27)
                column(RESPAWN_TICKS, 50)
                column(NET_LOW, 51)
                column(NET_HIGH, 302)
                column(BONUS_LOW, 71)
                column(BONUS_HIGH, 322)
                column(KICK_SPOTANIM, "spotanim.ii_impling4_kick")
                column(TRAVEL_SPOTANIM, "spotanim.ii_impling4_travel")
                column(ESCAPE_SPOTANIM, "spotanim.ii_impling4_escape")
            }

            row("dbrow.impling_type_essence") {
                columnRSCM(NPC, "npc.ii_impling_type_5")
                columnRSCM(NPC_PURO_PURO, "npc.ii_impling_type_5_maze")
                columnRSCM(JAR, "obj.ii_captured_impling_5")
                column(LEVEL, 42)
                column(XP_PURO_PURO, 27)
                column(XP_GIELINOR, 29)
                column(RESPAWN_TICKS, 50)
                column(NET_LOW, 40)
                column(NET_HIGH, 275)
                column(BONUS_LOW, 60)
                column(BONUS_HIGH, 295)
                column(KICK_SPOTANIM, "spotanim.ii_impling5_kick")
                column(TRAVEL_SPOTANIM, "spotanim.ii_impling5_travel")
                column(ESCAPE_SPOTANIM, "spotanim.ii_impling5_escape")
            }

            row("dbrow.impling_type_eclectic") {
                columnRSCM(NPC, "npc.ii_impling_type_6")
                columnRSCM(NPC_PURO_PURO, "npc.ii_impling_type_6_maze")
                columnRSCM(JAR, "obj.ii_captured_impling_6")
                column(LEVEL, 50)
                column(XP_PURO_PURO, 30)
                column(XP_GIELINOR, 32)
                column(RESPAWN_TICKS, 7)
                column(NET_LOW, 30)
                column(NET_HIGH, 250)
                column(BONUS_LOW, 50)
                column(BONUS_HIGH, 270)
                column(KICK_SPOTANIM, "spotanim.ii_impling6_kick")
                column(TRAVEL_SPOTANIM, "spotanim.ii_impling6_travel")
                column(ESCAPE_SPOTANIM, "spotanim.ii_impling6_escape")
            }

            row("dbrow.impling_type_nature") {
                columnRSCM(NPC, "npc.ii_impling_type_7")
                columnRSCM(NPC_PURO_PURO, "npc.ii_impling_type_7_maze")
                columnRSCM(JAR, "obj.ii_captured_impling_7")
                column(LEVEL, 58)
                column(XP_PURO_PURO, 34)
                column(XP_GIELINOR, 36)
                column(RESPAWN_TICKS, 7)
                column(NET_LOW, 20)
                column(NET_HIGH, 200)
                column(BONUS_LOW, 40)
                column(BONUS_HIGH, 220)
                column(KICK_SPOTANIM, "spotanim.ii_impling7_kick")
                column(TRAVEL_SPOTANIM, "spotanim.ii_impling7_travel")
                column(ESCAPE_SPOTANIM, "spotanim.ii_impling7_escape")
            }

            row("dbrow.impling_type_magpie") {
                columnRSCM(NPC, "npc.ii_impling_type_8")
                columnRSCM(NPC_PURO_PURO, "npc.ii_impling_type_8_maze")
                columnRSCM(JAR, "obj.ii_captured_impling_8")
                column(LEVEL, 65)
                column(XP_PURO_PURO, 44)
                column(XP_GIELINOR, 216)
                column(RESPAWN_TICKS, 7)
                column(NET_LOW, 15)
                column(NET_HIGH, 177)
                column(BONUS_LOW, 35)
                column(BONUS_HIGH, 197)
                column(KICK_SPOTANIM, "spotanim.ii_impling8_kick")
                column(TRAVEL_SPOTANIM, "spotanim.ii_impling8_travel")
                column(ESCAPE_SPOTANIM, "spotanim.ii_impling8_escape")
            }

            row("dbrow.impling_type_ninja") {
                columnRSCM(NPC, "npc.ii_impling_type_9")
                columnRSCM(NPC_PURO_PURO, "npc.ii_impling_type_9_maze")
                columnRSCM(JAR, "obj.ii_captured_impling_9")
                column(LEVEL, 74)
                column(XP_PURO_PURO, 50)
                column(XP_GIELINOR, 240)
                column(RESPAWN_TICKS, 7)
                column(NET_LOW, 10)
                column(NET_HIGH, 151)
                column(BONUS_LOW, 30)
                column(BONUS_HIGH, 171)
                column(KICK_SPOTANIM, "spotanim.ii_impling9_kick")
                column(TRAVEL_SPOTANIM, "spotanim.ii_impling9_travel")
                column(ESCAPE_SPOTANIM, "spotanim.ii_impling9_escape")
            }

            row("dbrow.impling_type_dragon") {
                columnRSCM(NPC, "npc.ii_impling_type_10")
                columnRSCM(NPC_PURO_PURO, "npc.ii_impling_type_10_maze")
                columnRSCM(JAR, "obj.ii_captured_impling_10")
                column(LEVEL, 83)
                column(XP_PURO_PURO, 65)
                column(XP_GIELINOR, 300)
                column(RESPAWN_TICKS, 7)
                column(NET_LOW, 5)
                column(NET_HIGH, 125)
                column(BONUS_LOW, 25)
                column(BONUS_HIGH, 145)
                column(KICK_SPOTANIM, "spotanim.ii_impling10_kick")
                column(TRAVEL_SPOTANIM, "spotanim.ii_impling10_travel")
                column(ESCAPE_SPOTANIM, "spotanim.ii_impling10_escape")
            }

            row("dbrow.impling_type_lucky") {
                columnRSCM(NPC, "npc.ii_impling_type_11")
                columnRSCM(NPC_PURO_PURO, "npc.ii_impling_type_11_maze")
                columnRSCM(JAR, "obj.ii_captured_impling_11")
                column(LEVEL, 89)
                column(XP_PURO_PURO, 80)
                column(XP_GIELINOR, 380)
                column(RESPAWN_TICKS, 7)
                column(NET_LOW, 3)
                column(NET_HIGH, 100)
                column(BONUS_LOW, 23)
                column(BONUS_HIGH, 120)
                column(KICK_SPOTANIM, "spotanim.ii_impling11_kick")
                column(TRAVEL_SPOTANIM, "spotanim.ii_impling11_travel")
                column(ESCAPE_SPOTANIM, "spotanim.ii_impling11_escape")
            }
        }
}
