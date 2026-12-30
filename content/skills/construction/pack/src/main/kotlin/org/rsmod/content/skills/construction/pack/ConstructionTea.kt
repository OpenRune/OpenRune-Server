package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionTea {
    const val TEAPOT_EMPTY = 0
    const val TEAPOT_LEAVES = 1
    const val TEAPOT_DOSES = 2
    const val CUP_EMPTY = 3
    const val CUP_TEA = 4
    const val CUP_MILKY = 5
    const val BOOST = 6

    fun table() = dbTable("dbtable.construction_tea", serverOnly = true) {
        column("teapot_empty", TEAPOT_EMPTY, VarType.OBJ)
        column("teapot_leaves", TEAPOT_LEAVES, VarType.OBJ)
        column("teapot_doses", TEAPOT_DOSES, VarType.OBJ)
        column("cup_empty", CUP_EMPTY, VarType.OBJ)
        column("cup_tea", CUP_TEA, VarType.OBJ)
        column("cup_milky", CUP_MILKY, VarType.OBJ)
        column("boost", BOOST, VarType.INT)

        row("dbrow.construction_tea_clay") {
            columnRSCM(TEAPOT_EMPTY, "obj.poh_teapot_clay_empty")
            columnRSCM(TEAPOT_LEAVES, "obj.poh_teapot_clay_leaves")
            columnRSCM(
                TEAPOT_DOSES,
                "obj.poh_teapot_clay_1",
                "obj.poh_teapot_clay_2",
                "obj.poh_teapot_clay_3",
                "obj.poh_teapot_clay_4",
            )
            columnRSCM(CUP_EMPTY, "obj.poh_claycup_empty")
            columnRSCM(CUP_TEA, "obj.poh_claycup_tea")
            columnRSCM(CUP_MILKY, "obj.poh_claycup_tea_milky")
            column(BOOST, 1)
        }

        row("dbrow.construction_tea_porcelain") {
            columnRSCM(TEAPOT_EMPTY, "obj.poh_teapot_porcelain_empty")
            columnRSCM(TEAPOT_LEAVES, "obj.poh_teapot_porcelain_leaves")
            columnRSCM(
                TEAPOT_DOSES,
                "obj.poh_teapot_porcelain_1",
                "obj.poh_teapot_porcelain_2",
                "obj.poh_teapot_porcelain_3",
                "obj.poh_teapot_porcelain_4",
            )
            columnRSCM(CUP_EMPTY, "obj.poh_chinacup_empty")
            columnRSCM(CUP_TEA, "obj.poh_chinacup_tea")
            columnRSCM(CUP_MILKY, "obj.poh_chinacup_tea_milky")
            column(BOOST, 2)
        }

        row("dbrow.construction_tea_gilded") {
            columnRSCM(TEAPOT_EMPTY, "obj.poh_teapot_giltporcelain_empty")
            columnRSCM(TEAPOT_LEAVES, "obj.poh_teapot_giltporcelain_leaves")
            columnRSCM(
                TEAPOT_DOSES,
                "obj.poh_teapot_giltporcelain_1",
                "obj.poh_teapot_giltporcelain_2",
                "obj.poh_teapot_giltporcelain_3",
                "obj.poh_teapot_giltporcelain_4",
            )
            columnRSCM(CUP_EMPTY, "obj.poh_giltchinacup_empty")
            columnRSCM(CUP_TEA, "obj.poh_giltchinacup_tea")
            columnRSCM(CUP_MILKY, "obj.poh_giltchinacup_tea_milky")
            column(BOOST, 3)
        }
    }
}
