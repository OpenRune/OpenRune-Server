package org.rsmod.content.minigames.gnomerestaurant.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.DBTableBuilder
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** The dishes and cocktails customers order, in the order of the Cooking level they need. */
object GnomeOrderTable {
    private const val ID = 0
    private const val DISH = 1
    private const val PREMADE = 2
    private const val DELIVERED = 3
    private const val TEXT = 4
    private const val EASY = 5
    private const val XP = 6

    /** Everything a player with the Cooking level Gianne jnr. asks for can make. */
    private const val LAST_EASY = 13

    // UNVERIFIED: the numbers, the split into easy and hard and the xp. Recorded are the short green
    // guy (8), the fruit batta (9) and the toad batta (10), all of them easy, and 80 xp for handing
    // over the fruit batta, which is what finishing one gives.
    fun orders(): DBTable =
        dbTable("dbtable.gnome_restaurant_orders", serverOnly = true) {
            column("id", ID, VarType.INT)
            column("dish", DISH, VarType.OBJ)
            column("premade", PREMADE, VarType.OBJ)
            column("delivered", DELIVERED, VarType.OBJ)
            column("text", TEXT, VarType.STRING)
            column("easy", EASY, VarType.BOOLEAN)
            column("xp", XP, VarType.INT)

            order(
                id = 1,
                row = "dbrow.gnome_order_fruit_blast",
                dish = "obj.fruit_blast",
                premade = "obj.premade_fruit_blast",
                delivered = "obj.aluft_fruit_blast",
                text = "a fruit blast",
                xp = 20,
            )
            order(
                id = 2,
                row = "dbrow.gnome_order_pineapple_punch",
                dish = "obj.pineapple_punch",
                premade = "obj.premade_pineapple_punch",
                delivered = "obj.aluft_pineapple_punch",
                text = "a pineapple punch",
                xp = 40,
            )
            order(
                id = 3,
                row = "dbrow.gnome_order_toad_crunchies",
                dish = "obj.toad_crunchies",
                premade = "obj.premade_toad_crunchies",
                delivered = "obj.aluft_toad_crunchies",
                text = "some toad crunchies",
                xp = 40,
            )
            order(
                id = 4,
                row = "dbrow.gnome_order_spicy_crunchies",
                dish = "obj.spicy_crunchies",
                premade = "obj.premade_spicy_crunchies",
                delivered = "obj.aluft_spicy_crunchies",
                text = "some spicy crunchies",
                xp = 42,
            )
            order(
                id = 5,
                row = "dbrow.gnome_order_worm_crunchies",
                dish = "obj.worm_crunchies",
                premade = "obj.premade_worm_crunchies",
                delivered = "obj.aluft_worm_crunchies",
                text = "some worm crunchies",
                xp = 44,
            )
            order(
                id = 6,
                row = "dbrow.gnome_order_chocchip_crunchies",
                dish = "obj.chocchip_crunchies",
                premade = "obj.premade_chocchip_crunchies",
                delivered = "obj.aluft_chocchip_crunchies",
                text = "some chocchip crunchies",
                xp = 46,
            )
            order(
                id = 7,
                row = "dbrow.gnome_order_wizard_blizzard",
                dish = "obj.wizard_blizzard",
                premade = "obj.premade_wizard_blizzard",
                delivered = "obj.aluft_wizard_blizzard",
                text = "a wizard blizzard",
                xp = 80,
            )
            order(
                id = 8,
                row = "dbrow.gnome_order_sgg",
                dish = "obj.sgg",
                premade = "obj.premade_sgg",
                delivered = "obj.aluft_sgg",
                text = "a short green guy",
                xp = 90,
            )
            order(
                id = 9,
                row = "dbrow.gnome_order_fruit_batta",
                dish = "obj.fruit_batta",
                premade = "obj.premade_fruit_batta",
                delivered = "obj.aluft_fruit_batta",
                text = "a fruit batta",
                xp = 80,
            )
            order(
                id = 10,
                row = "dbrow.gnome_order_toad_batta",
                dish = "obj.toad_batta",
                premade = "obj.premade_toad_batta",
                delivered = "obj.aluft_toad_batta",
                text = "a toad batta",
                xp = 82,
            )
            order(
                id = 11,
                row = "dbrow.gnome_order_worm_batta",
                dish = "obj.worm_batta",
                premade = "obj.premade_worm_batta",
                delivered = "obj.aluft_worm_batta",
                text = "a worm batta",
                xp = 84,
            )
            order(
                id = 12,
                row = "dbrow.gnome_order_vegetable_batta",
                dish = "obj.vegetable_batta",
                premade = "obj.premade_vegetable_batta",
                delivered = "obj.aluft_vegetable_batta",
                text = "a vegetable batta",
                xp = 86,
            )
            order(
                id = 13,
                row = "dbrow.gnome_order_cheese_tom_batta",
                dish = "obj.cheese+tom_batta",
                premade = "obj.premade_cheese+tom_batta",
                delivered = "obj.aluft_cheese+tom_batta",
                text = "a cheese and tomato batta",
                xp = 88,
            )
            order(
                id = 14,
                row = "dbrow.gnome_order_worm_hole",
                dish = "obj.worm_hole",
                premade = "obj.premade_worm_hole",
                delivered = "obj.aluft_worm_hole",
                text = "a worm hole",
                xp = 90,
            )
            order(
                id = 15,
                row = "dbrow.gnome_order_drunk_dragon",
                dish = "obj.drunk_dragon",
                premade = "obj.premade_drunk_dragon",
                delivered = "obj.aluft_drunk_dragon",
                text = "a drunk dragon",
                xp = 130,
            )
            order(
                id = 16,
                row = "dbrow.gnome_order_choc_saturday",
                dish = "obj.chocolate_saturday",
                premade = "obj.premade_choc_saturday",
                delivered = "obj.aluft_choc_saturday",
                text = "a choc saturday",
                xp = 140,
            )
            order(
                id = 17,
                row = "dbrow.gnome_order_veg_ball",
                dish = "obj.veg_ball",
                premade = "obj.premade_veg_ball",
                delivered = "obj.aluft_veg_ball",
                text = "a veg ball",
                xp = 95,
            )
            order(
                id = 18,
                row = "dbrow.gnome_order_blurberry_special",
                dish = "obj.blurberry_special",
                premade = "obj.premade_blurberry_special",
                delivered = "obj.aluft_blurberry_special",
                text = "a blurberry special",
                xp = 150,
            )
            order(
                id = 19,
                row = "dbrow.gnome_order_tangled_toads_legs",
                dish = "obj.tangled_toads_legs",
                premade = "obj.premade_tangled_toads_legs",
                delivered = "obj.aluft_tangled_toads_legs",
                text = "some tangled toad's legs",
                xp = 105,
            )
            order(
                id = 20,
                row = "dbrow.gnome_order_chocolate_bomb",
                dish = "obj.chocolate_bomb",
                premade = "obj.premade_chocolate_bomb",
                delivered = "obj.aluft_chocolate_bomb",
                text = "a chocolate bomb",
                xp = 110,
            )
        }

    private fun DBTableBuilder.order(
        id: Int,
        row: String,
        dish: String,
        premade: String,
        delivered: String,
        text: String,
        xp: Int,
    ) {
        row(row) {
            column(ID, id)
            columnRSCM(DISH, dish)
            columnRSCM(PREMADE, premade)
            columnRSCM(DELIVERED, delivered)
            column(TEXT, text)
            column(EASY, id <= LAST_EASY)
            column(XP, xp)
        }
    }
}
