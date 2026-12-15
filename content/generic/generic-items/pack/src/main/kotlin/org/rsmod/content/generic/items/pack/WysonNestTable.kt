package org.rsmod.content.generic.items.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object WysonNestTable {
    const val OBJECT = 0
    const val WEIGHT = 1
    const val COUNT = 2

    fun rewards(): DBTable =
        dbTable("dbtable.wyson_nest_rewards", serverOnly = true) {
            column("obj", OBJECT, VarType.OBJ)
            column("weight", WEIGHT, VarType.INT)
            column("count", COUNT, VarType.INT)

            fun reward(rowId: String, obj: String, weight: Int, count: Int) {
                row(rowId) {
                    columnRSCM(OBJECT, obj)
                    column(WEIGHT, weight)
                    column(COUNT, count)
                }
            }

            reward("dbrow.wyson_nest_acorn", "obj.acorn", 80, 1)
            reward("dbrow.wyson_nest_sweetcorn_seed", "obj.sweetcorn_seed", 102, 6)
            reward("dbrow.wyson_nest_strawberry_seed", "obj.strawberry_seed", 100, 6)
            reward("dbrow.wyson_nest_limpwurt_seed", "obj.limpwurt_seed", 80, 2)
            reward("dbrow.wyson_nest_watermelon_seed", "obj.watermelon_seed", 70, 2)
            reward("dbrow.wyson_nest_snape_grass_seed", "obj.snape_grass_seed", 40, 2)
            reward("dbrow.wyson_nest_willow_seed", "obj.willow_seed", 16, 1)
            reward("dbrow.wyson_nest_maple_seed", "obj.maple_seed", 6, 1)
            reward("dbrow.wyson_nest_pineapple_seed", "obj.pineapple_tree_seed", 16, 1)
            reward("dbrow.wyson_nest_cadantine_seed", "obj.cadantine_seed", 24, 1)
            reward("dbrow.wyson_nest_lantadyme_seed", "obj.lantadyme_seed", 30, 1)
            reward("dbrow.wyson_nest_dwarf_weed_seed", "obj.dwarf_weed_seed", 30, 1)
            reward("dbrow.wyson_nest_teak_seed", "obj.teak_seed", 20, 1)
            reward("dbrow.wyson_nest_mahogany_seed", "obj.mahogany_seed", 20, 1)
            reward("dbrow.wyson_nest_torstol_seed", "obj.torstol_seed", 4, 1)
            reward("dbrow.wyson_nest_calquat_seed", "obj.calquat_tree_seed", 12, 1)
            reward("dbrow.wyson_nest_papaya_seed", "obj.papaya_tree_seed", 10, 1)
            reward("dbrow.wyson_nest_palm_seed", "obj.palm_tree_seed", 2, 1)
            reward("dbrow.wyson_nest_dragonfruit_seed", "obj.dragonfruit_tree_seed", 2, 1)
            reward("dbrow.wyson_nest_ranarr_seed", "obj.ranarr_seed", 4, 1)
            reward("dbrow.wyson_nest_snapdragon_seed", "obj.snapdragon_seed", 4, 1)
            reward("dbrow.wyson_nest_yew_seed", "obj.yew_seed", 4, 1)
            reward("dbrow.wyson_nest_magic_seed", "obj.magic_tree_seed", 2, 1)
            reward("dbrow.wyson_nest_spirit_seed", "obj.spirit_tree_seed", 4, 1)
            reward("dbrow.wyson_nest_celastrus_seed", "obj.celastrus_tree_seed", 1, 1)
            reward("dbrow.wyson_nest_redwood_seed", "obj.redwood_tree_seed", 1, 1)
        }
}
