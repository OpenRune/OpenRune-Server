package org.rsmod.content.quest.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object WitchsHouseBoxesTable {
    const val OBJ = 0
    const val WEIGHT = 1
    const val MESSAGE = 2

    fun witchsHouseBoxes() =
        dbTable("dbtable.witchs_house_boxes", serverOnly = true) {
            column("obj", OBJ, VarType.OBJ)
            column("weight", WEIGHT, VarType.INT)
            column("message", MESSAGE, VarType.STRING)

            fun find(row: String, obj: String, weight: Int, what: String) {
                row(row) {
                    columnRSCM(OBJ, obj)
                    column(WEIGHT, weight)
                    column(MESSAGE, "You find $what in the bottom of one of the boxes!")
                }
            }

            find("dbrow.witchs_house_boxes_cabbage", "obj.cabbage", 150, "an old cabbage")
            find("dbrow.witchs_house_boxes_needle", "obj.needle", 143, "a sewing needle")
            find("dbrow.witchs_house_boxes_boots", "obj.leather_boots", 100, "a pair of leather boots")
            find("dbrow.witchs_house_boxes_thread", "obj.thread", 83, "some sewing thread")
            find("dbrow.witchs_house_boxes_gloves", "obj.leather_gloves", 38, "a pair of leather gloves")
        }
}
