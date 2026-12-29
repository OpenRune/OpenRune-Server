package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object HunterFalconryTable {
    const val NPC = 0
    const val FALCON = 1
    const val LEVEL = 2
    const val XP = 3
    const val LOOT = 4
    const val LOW = 5
    const val HIGH = 6
    const val LOOT_SOURCE = 7
    const val FUR = 8

    fun falconry() =
        dbTable("dbtable.hunter_falconry", serverOnly = true) {
            column("npc", NPC, VarType.NPC)
            column("falcon", FALCON, VarType.NPC)
            column("level", LEVEL, VarType.INT)
            column("xp", XP, VarType.INT)
            column("loot", LOOT, VarType.OBJ)
            column("low", LOW, VarType.INT)
            column("high", HIGH, VarType.INT)
            column("loot_source", LOOT_SOURCE, VarType.INT)
            column("fur", FUR, VarType.OBJ)

            row("dbrow.hunter_falconry_spotted") {
                columnRSCM(NPC, "npc.huntingbeast_speedy")
                columnRSCM(FALCON, "npc.hunting_falcon_onspeedy")
                column(LEVEL, 43)
                column(XP, 104)
                column(LOOT, objs("obj.bones"))
                columnRSCM(FUR, "obj.huntingbeast_speedy_fur")
                column(LOOT_SOURCE, 50)
                column(LOW, 26)
                column(HIGH, 310)
            }

            row("dbrow.hunter_falconry_dark") {
                columnRSCM(NPC, "npc.huntingbeast_silent")
                columnRSCM(FALCON, "npc.hunting_falcon_onsilent")
                column(LEVEL, 57)
                column(XP, 132)
                column(LOOT, objs("obj.bones"))
                columnRSCM(FUR, "obj.huntingbeast_silent_fur")
                column(LOOT_SOURCE, 50)
                column(LOW, 0)
                column(HIGH, 253)
            }

            row("dbrow.hunter_falconry_dashing") {
                columnRSCM(NPC, "npc.huntingbeast_speedy2")
                columnRSCM(FALCON, "npc.hunting_falcon_onspeedy2")
                column(LEVEL, 69)
                column(XP, 156)
                // UNVERIFIED: the meat comes between the fur and the bones (guess from tracking)
                column(LOOT, objs("obj.huntingbeast_speedy2_meat", "obj.bones"))
                columnRSCM(FUR, "obj.huntingbeast_speedy2_fur")
                column(LOOT_SOURCE, 50)
                column(LOW, 0)
                column(HIGH, 205)
            }
        }

    private fun objs(vararg names: String): List<Int> = names.map { ConstantProvider.getMapping(it) }
}
