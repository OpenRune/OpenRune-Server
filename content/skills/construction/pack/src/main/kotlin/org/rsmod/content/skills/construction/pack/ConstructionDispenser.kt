package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** Furniture that hands out items for free, by the item or as many as the player asks for. */
object ConstructionDispenser {
    const val UNITS = 0
    const val ITEMS = 1
    const val ASKS_AMOUNT = 2

    fun table() = dbTable("dbtable.construction_dispenser", serverOnly = true) {
        column("units", UNITS, VarType.LOC)
        column("items", ITEMS, VarType.OBJ)
        column("asks_amount", ASKS_AMOUNT, VarType.BOOLEAN)

        row("dbrow.construction_dispenser_shelves_1") {
            columnRSCM(UNITS, "loc.poh_kitchen_shelves_1", "loc.poh_kitchen_crockery_1")
            columnRSCM(
                ITEMS,
                "obj.poh_kettle_empty",
                "obj.poh_teapot_clay_empty",
                "obj.poh_claycup_empty",
            )
            column(ASKS_AMOUNT, true)
        }

        row("dbrow.construction_dispenser_shelves_2") {
            columnRSCM(UNITS, "loc.poh_kitchen_shelves_2", "loc.poh_kitchen_crockery_2")
            columnRSCM(
                ITEMS,
                "obj.poh_kettle_empty",
                "obj.poh_teapot_clay_empty",
                "obj.poh_claycup_empty",
                "obj.beer_glass",
            )
            column(ASKS_AMOUNT, true)
        }

        row("dbrow.construction_dispenser_shelves_3") {
            columnRSCM(UNITS, "loc.poh_kitchen_shelves_3", "loc.poh_kitchen_crockery_3")
            columnRSCM(
                ITEMS,
                "obj.poh_kettle_empty",
                "obj.poh_teapot_porcelain_empty",
                "obj.poh_chinacup_empty",
                "obj.beer_glass",
                "obj.cake_tin",
            )
            column(ASKS_AMOUNT, true)
        }

        row("dbrow.construction_dispenser_shelves_4") {
            columnRSCM(UNITS, "loc.poh_kitchen_shelves_4", "loc.poh_kitchen_crockery_4")
            columnRSCM(
                ITEMS,
                "obj.poh_kettle_empty",
                "obj.poh_teapot_clay_empty",
                "obj.poh_claycup_empty",
                "obj.beer_glass",
                "obj.bowl_empty",
            )
            column(ASKS_AMOUNT, true)
        }

        row("dbrow.construction_dispenser_shelves_5") {
            columnRSCM(UNITS, "loc.poh_kitchen_shelves_5", "loc.poh_kitchen_crockery_5")
            columnRSCM(
                ITEMS,
                "obj.poh_kettle_empty",
                "obj.poh_teapot_porcelain_empty",
                "obj.poh_chinacup_empty",
                "obj.beer_glass",
                "obj.bowl_empty",
                "obj.cake_tin",
            )
            column(ASKS_AMOUNT, true)
        }

        row("dbrow.construction_dispenser_shelves_6") {
            columnRSCM(UNITS, "loc.poh_kitchen_shelves_6", "loc.poh_kitchen_crockery_6")
            columnRSCM(
                ITEMS,
                "obj.poh_kettle_empty",
                "obj.poh_teapot_porcelain_empty",
                "obj.poh_chinacup_empty",
                "obj.beer_glass",
                "obj.bowl_empty",
                "obj.piedish",
                "obj.pot_empty",
            )
            column(ASKS_AMOUNT, true)
        }

        row("dbrow.construction_dispenser_shelves_7") {
            columnRSCM(UNITS, "loc.poh_kitchen_shelves_7", "loc.poh_kitchen_crockery_7")
            columnRSCM(
                ITEMS,
                "obj.poh_kettle_empty",
                "obj.poh_teapot_giltporcelain_empty",
                "obj.poh_giltchinacup_empty",
                "obj.beer_glass",
                "obj.bowl_empty",
                "obj.piedish",
                "obj.pot_empty",
                "obj.chefs_hat",
            )
            column(ASKS_AMOUNT, true)
        }

        row("dbrow.construction_dispenser_larder_1") {
            columnRSCM(UNITS, "loc.poh_larder_1")
            columnRSCM(ITEMS, "obj.poh_tea_leaves", "obj.bucket_milk")
            column(ASKS_AMOUNT, true)
        }

        row("dbrow.construction_dispenser_larder_2") {
            columnRSCM(UNITS, "loc.poh_larder_2")
            columnRSCM(ITEMS, "obj.poh_tea_leaves", "obj.bucket_milk", "obj.egg", "obj.pot_flour")
            column(ASKS_AMOUNT, true)
        }

        row("dbrow.construction_dispenser_larder_3") {
            columnRSCM(UNITS, "loc.poh_larder_3")
            columnRSCM(
                ITEMS,
                "obj.poh_tea_leaves",
                "obj.bucket_milk",
                "obj.egg",
                "obj.pot_flour",
                "obj.potato",
                "obj.garlic",
                "obj.onion",
                "obj.cheese",
            )
            column(ASKS_AMOUNT, true)
        }

        row("dbrow.construction_dispenser_tools_1") {
            columnRSCM(UNITS, "loc.poh_tools1")
            columnRSCM(ITEMS, "obj.poh_saw", "obj.hammer", "obj.chisel", "obj.shears")
            column(ASKS_AMOUNT, false)
        }

        row("dbrow.construction_dispenser_tools_2") {
            columnRSCM(UNITS, "loc.poh_tools2")
            columnRSCM(ITEMS, "obj.bucket_empty", "obj.knife", "obj.spade", "obj.tinderbox")
            column(ASKS_AMOUNT, false)
        }

        row("dbrow.construction_dispenser_tools_3") {
            columnRSCM(UNITS, "loc.poh_tools3")
            columnRSCM(ITEMS, "obj.brown_apron", "obj.glassblowingpipe", "obj.needle")
            column(ASKS_AMOUNT, false)
        }

        row("dbrow.construction_dispenser_tools_4") {
            columnRSCM(UNITS, "loc.poh_tools4")
            columnRSCM(
                ITEMS,
                "obj.amulet_mould",
                "obj.necklace_mould",
                "obj.ring_mould",
                "obj.holy_symbol_mould",
                "obj.jewl_bracelet_mould",
                "obj.tiara_mould",
            )
            column(ASKS_AMOUNT, false)
        }

        row("dbrow.construction_dispenser_tools_5") {
            columnRSCM(UNITS, "loc.poh_tools5")
            columnRSCM(
                ITEMS,
                "obj.rake",
                "obj.spade",
                "obj.gardening_trowel",
                "obj.dibber",
                "obj.watering_can_8",
                "obj.secateurs",
            )
            column(ASKS_AMOUNT, false)
        }
    }
}
