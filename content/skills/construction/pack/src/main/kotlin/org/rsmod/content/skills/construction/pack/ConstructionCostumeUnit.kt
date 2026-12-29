package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionCostumeUnit {
    const val UNITS = 0
    const val STORAGE = 1

    /** The lists of costumes a unit takes. Treasure chests hold one for each tier of clue. */
    const val COSTUMES = 2

    fun table() = dbTable("dbtable.construction_costume_unit", serverOnly = true) {
        column("units", UNITS, VarType.LOC)
        column("storage", STORAGE, VarType.INV)
        column("costumes", COSTUMES, VarType.INT)

        row("dbrow.construction_costume_unit_armour_case") {
            columnRSCM(
                UNITS,
                "loc.poh_cos_room_armour_case_oak",
                "loc.poh_cos_room_armour_case_open_oak",
                "loc.poh_cos_room_armour_case_teak",
                "loc.poh_cos_room_armour_case_open_teak",
                "loc.poh_cos_room_armour_case_mahogany",
                "loc.poh_cos_room_armour_case_open_mahogany",
            )
            columnRSCM(STORAGE, "inv.poh_costume_room_armour_inv")
            columnRSCM(COSTUMES, "enum.costume_armour_case")
        }

        row("dbrow.construction_costume_unit_magic_wardrobe") {
            columnRSCM(
                UNITS,
                "loc.poh_cos_room_magic_wardrobe_oak",
                "loc.poh_cos_room_magic_wardrobe_open_oak",
                "loc.poh_cos_room_magic_wardrobe_carved_oak",
                "loc.poh_cos_room_magic_wardrobe_open_carved_oak",
                "loc.poh_cos_room_magic_wardrobe_teak",
                "loc.poh_cos_room_magic_wardrobe_open_teak",
                "loc.poh_cos_room_magic_wardrobe_carved_teak",
                "loc.poh_cos_room_magic_wardrobe_open_carved_teak",
                "loc.poh_cos_room_magic_wardrobe_mahogany",
                "loc.poh_cos_room_magic_wardrobe_open_mahogany",
                "loc.poh_cos_room_magic_wardrobe_mahogany_gilded",
                "loc.poh_cos_room_magic_wardrobe_open_mahogany_gilded",
                "loc.poh_cos_room_magic_wardrobe_marble",
                "loc.poh_cos_room_magic_wardrobe_open_marble",
            )
            columnRSCM(STORAGE, "inv.poh_costume_room_magic_wardrobe_inv")
            columnRSCM(COSTUMES, "enum.costume_magic_wardrobe")
        }

        row("dbrow.construction_costume_unit_cape_rack") {
            columnRSCM(
                UNITS,
                "loc.poh_cos_room_cape_rack_oak",
                "loc.poh_cos_room_cape_rack_teak",
                "loc.poh_cos_room_cape_rack_mahogany",
                "loc.poh_cos_room_cape_rack_mahogany_gilded",
                "loc.poh_cos_room_cape_rack_marble",
                "loc.poh_cos_room_cape_rack_magic_stone",
            )
            columnRSCM(STORAGE, "inv.poh_costume_room_capes_inv")
            columnRSCM(COSTUMES, "enum.costume_cape_rack")
        }

        row("dbrow.construction_costume_unit_toy_box") {
            columnRSCM(
                UNITS,
                "loc.poh_cos_room_toy_box_oak",
                "loc.poh_cos_room_toy_box_open_oak",
                "loc.poh_cos_room_toy_box_teak",
                "loc.poh_cos_room_toy_box_open_teak",
                "loc.poh_cos_room_toy_box_mahogany",
                "loc.poh_cos_room_toy_box_open_mahogany",
            )
            columnRSCM(STORAGE, "inv.poh_costume_room_holiday_items_inv")
            columnRSCM(COSTUMES, "enum.costume_toy_box")
        }

        row("dbrow.construction_costume_unit_fancy_dress_box") {
            columnRSCM(
                UNITS,
                "loc.poh_cos_room_fancy_dress_box_oak",
                "loc.poh_cos_room_fancy_dress_box_open_oak",
                "loc.poh_cos_room_fancy_dress_box_teak",
                "loc.poh_cos_room_fancy_dress_box_open_teak",
                "loc.poh_cos_room_fancy_dress_box_mahogany",
                "loc.poh_cos_room_fancy_dress_box_open_mahogany",
            )
            columnRSCM(STORAGE, "inv.poh_costume_room_ame_inv")
            columnRSCM(COSTUMES, "enum.costume_fancy_dress_box")
        }

        row("dbrow.construction_costume_unit_oak_treasure_chest") {
            columnRSCM(
                UNITS,
                "loc.poh_cos_room_tresure_chest_oak",
                "loc.poh_cos_room_tresure_chest_open_oak",
            )
            columnRSCM(STORAGE, "inv.poh_costume_room_treasure_trail_1_inv")
            columnRSCM(
                COSTUMES,
                "enum.costume_treasure_beginner",
                "enum.costume_treasure_easy",
            )
        }

        row("dbrow.construction_costume_unit_teak_treasure_chest") {
            columnRSCM(
                UNITS,
                "loc.poh_cos_room_tresure_chest_teak",
                "loc.poh_cos_room_tresure_chest_open_teak",
            )
            columnRSCM(STORAGE, "inv.poh_costume_room_treasure_trail_1_inv")
            columnRSCM(
                COSTUMES,
                "enum.costume_treasure_beginner",
                "enum.costume_treasure_easy",
                "enum.costume_treasure_medium",
            )
        }

        row("dbrow.construction_costume_unit_mahogany_treasure_chest") {
            columnRSCM(
                UNITS,
                "loc.poh_cos_room_tresure_chest_mahogany",
                "loc.poh_cos_room_tresure_chest_open_mahogany",
            )
            columnRSCM(STORAGE, "inv.poh_costume_room_treasure_trail_1_inv")
            columnRSCM(
                COSTUMES,
                "enum.costume_treasure_beginner",
                "enum.costume_treasure_easy",
                "enum.costume_treasure_medium",
                "enum.costume_treasure_hard",
                "enum.costume_treasure_elite",
                "enum.costume_treasure_master",
            )
        }
    }
}
