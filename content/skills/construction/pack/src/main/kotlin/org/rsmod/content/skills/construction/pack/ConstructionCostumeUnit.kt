package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionCostumeUnit {
    const val LOC_PREFIX = 0
    const val BACKING_INV = 1
    const val ITEM_SET_ENUM = 2

    fun table() = dbTable("dbtable.construction_costume_unit", serverOnly = true) {
        column("loc_prefix", LOC_PREFIX, VarType.STRING)
        column("backing_inv", BACKING_INV, VarType.STRING)
        column("item_set_enum", ITEM_SET_ENUM, VarType.INT)

        row("dbrow.construction_costume_unit_armour_case") {
            column(LOC_PREFIX, "poh_cos_room_armour_case")
            column(BACKING_INV, "inv.poh_costume_room_armour_inv")
            columnRSCM(ITEM_SET_ENUM, "enum.costume_armour_case")
        }
        row("dbrow.construction_costume_unit_magic_wardrobe") {
            column(LOC_PREFIX, "poh_cos_room_magic_wardrobe")
            column(BACKING_INV, "inv.poh_costume_room_magic_wardrobe_inv")
            columnRSCM(ITEM_SET_ENUM, "enum.costume_magic_wardrobe")
        }
        row("dbrow.construction_costume_unit_cape_rack") {
            column(LOC_PREFIX, "poh_cos_room_cape_rack")
            column(BACKING_INV, "inv.poh_costume_room_capes_inv")
            columnRSCM(ITEM_SET_ENUM, "enum.costume_cape_rack")
        }
        row("dbrow.construction_costume_unit_toy_box") {
            column(LOC_PREFIX, "poh_cos_room_toy_box")
            column(BACKING_INV, "inv.poh_costume_room_holiday_items_inv")
            columnRSCM(ITEM_SET_ENUM, "enum.costume_toy_box")
        }
        row("dbrow.construction_costume_unit_fancy_dress_box") {
            column(LOC_PREFIX, "poh_cos_room_fancy_dress_box")
            column(BACKING_INV, "inv.poh_costume_room_ame_inv")
            columnRSCM(ITEM_SET_ENUM, "enum.costume_fancy_dress_box")
        }
        row("dbrow.construction_costume_unit_treasure_chest") {
            column(LOC_PREFIX, "poh_cos_room_treasure_chest")
            column(BACKING_INV, "inv.poh_costume_room_treasure_trail_1_inv")
            columnRSCM(ITEM_SET_ENUM, "enum.costume_treasure_chest")
        }
    }
}
