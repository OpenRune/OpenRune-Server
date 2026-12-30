package org.rsmod.content.areas.misc.tutorialisland.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object TutorialCompletionKitTable {
    const val ITEM = 0
    const val COUNT = 1
    const val SLOT = 2

    fun table() =
        dbTable("dbtable.tutorial_completion_kit", serverOnly = true) {
            column("item", ITEM, VarType.OBJ)
            column("count", COUNT, VarType.INT)
            column("slot", SLOT, VarType.INT)

            fun item(slot: Int, row: String, obj: String, count: Int) {
                row(row) {
                    column(SLOT, slot)
                    columnRSCM(ITEM, obj)
                    column(COUNT, count)
                }
            }

            item(0, "dbrow.tutorial_completion_kit_bronze_axe", "obj.bronze_axe", 1)
            item(1, "dbrow.tutorial_completion_kit_bronze_pickaxe", "obj.bronze_pickaxe", 1)
            item(2, "dbrow.tutorial_completion_kit_tinderbox", "obj.tinderbox", 1)
            item(3, "dbrow.tutorial_completion_kit_net", "obj.net", 1)
            item(4, "dbrow.tutorial_completion_kit_shrimp", "obj.shrimp", 1)
            item(5, "dbrow.tutorial_completion_kit_bronze_dagger", "obj.bronze_dagger", 1)
            item(6, "dbrow.tutorial_completion_kit_bronze_sword", "obj.bronze_sword", 1)
            item(7, "dbrow.tutorial_completion_kit_wooden_shield", "obj.wooden_shield", 1)
            item(8, "dbrow.tutorial_completion_kit_shortbow", "obj.shortbow", 1)
            item(9, "dbrow.tutorial_completion_kit_bronze_arrow", "obj.bronze_arrow", 25)
            item(10, "dbrow.tutorial_completion_kit_air_rune", "obj.airrune", 25)
            item(11, "dbrow.tutorial_completion_kit_mind_rune", "obj.mindrune", 15)
            item(12, "dbrow.tutorial_completion_kit_bucket_empty", "obj.bucket_empty", 1)
            item(13, "dbrow.tutorial_completion_kit_pot_empty", "obj.pot_empty", 1)
            item(14, "dbrow.tutorial_completion_kit_bread", "obj.bread", 1)
            item(15, "dbrow.tutorial_completion_kit_water_rune", "obj.waterrune", 6)
            item(16, "dbrow.tutorial_completion_kit_earth_rune", "obj.earthrune", 4)
            item(17, "dbrow.tutorial_completion_kit_body_rune", "obj.bodyrune", 2)
        }
}
