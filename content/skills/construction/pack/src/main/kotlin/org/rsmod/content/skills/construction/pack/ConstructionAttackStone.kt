package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionAttackStone {
    const val FURNITURE_OBJ = 0
    const val HITPOINTS = 1
    const val STAGES = 2

    fun table() = dbTable("dbtable.construction_attack_stone", serverOnly = true) {
        column("furniture_obj", FURNITURE_OBJ, VarType.OBJ)
        column("hitpoints", HITPOINTS, VarType.INT)
        column("stages", STAGES, VarType.NPC)

        row("dbrow.construction_attack_stone_clay") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_attack_stone_1")
            column(HITPOINTS, 100)
            columnRSCM(
                STAGES,
                "npc.poh_tbt_clay_000",
                "npc.poh_tbt_clay_100",
                "npc.poh_tbt_clay_200",
                "npc.poh_tbt_clay_300",
                "npc.poh_tbt_clay_310",
                "npc.poh_tbt_clay_320",
                "npc.poh_tbt_clay_330",
                "npc.poh_tbt_clay_331",
                "npc.poh_tbt_clay_332",
                "npc.poh_tbt_clay_333",
            )
        }

        row("dbrow.construction_attack_stone_limestone") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_attack_stone_2")
            column(HITPOINTS, 200)
            columnRSCM(
                STAGES,
                "npc.poh_tbt_limestone_000",
                "npc.poh_tbt_limestone_100",
                "npc.poh_tbt_limestone_200",
                "npc.poh_tbt_limestone_300",
                "npc.poh_tbt_limestone_310",
                "npc.poh_tbt_limestone_320",
                "npc.poh_tbt_limestone_330",
                "npc.poh_tbt_limestone_331",
                "npc.poh_tbt_limestone_332",
                "npc.poh_tbt_limestone_333",
            )
        }

        row("dbrow.construction_attack_stone_marble") {
            columnRSCM(FURNITURE_OBJ, "obj.poh_attack_stone_3")
            column(HITPOINTS, 300)
            columnRSCM(
                STAGES,
                "npc.poh_tbt_marble_000",
                "npc.poh_tbt_marble_100",
                "npc.poh_tbt_marble_200",
                "npc.poh_tbt_marble_300",
                "npc.poh_tbt_marble_310",
                "npc.poh_tbt_marble_320",
                "npc.poh_tbt_marble_330",
                "npc.poh_tbt_marble_331",
                "npc.poh_tbt_marble_332",
                "npc.poh_tbt_marble_333",
            )
        }
    }
}
