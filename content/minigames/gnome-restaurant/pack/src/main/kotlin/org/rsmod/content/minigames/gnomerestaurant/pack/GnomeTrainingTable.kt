package org.rsmod.content.minigames.gnomerestaurant.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.DBTableBuilder
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** The dishes and cocktails a trainee makes, and what the teacher hands over for each. */
object GnomeTrainingTable {
    private const val DISH = 0
    private const val PREMADE = 1
    private const val UTENSIL = 2
    private const val SUPPLIES = 3

    private const val TRAY = "obj.crunchy_tray"
    private const val TIN = "obj.batta_tin"
    private const val SHAKER = "obj.cocktail_shaker"
    private const val GLASS = "obj.cocktail_glass_empty"
    private const val DOUGH = "obj.gianne_dough"
    private const val EQUA = "obj.equa_leaves"
    private const val SPICE = "obj.gnome_spice"

    fun tasks(): DBTable =
        dbTable("dbtable.gnome_restaurant_training", serverOnly = true) {
            column("dish", DISH, VarType.OBJ)
            column("premade", PREMADE, VarType.OBJ)
            column("utensil", UTENSIL, VarType.OBJ)
            column("supplies", SUPPLIES, VarType.OBJ)

            task(
                "dbrow.gnome_training_toad_crunchies",
                dish = "obj.toad_crunchies",
                premade = "obj.premade_toad_crunchies",
                utensil = TRAY,
                supplies = listOf("obj.toads_legs", "obj.toads_legs", SPICE, EQUA, DOUGH, TRAY),
            )
            task(
                "dbrow.gnome_training_chocchip_crunchies",
                dish = "obj.chocchip_crunchies",
                premade = "obj.premade_chocchip_crunchies",
                utensil = TRAY,
                supplies =
                    listOf("obj.chocolate_bar", "obj.chocolate_bar", "obj.chocolate_dust", DOUGH),
            )
            task(
                "dbrow.gnome_training_toad_batta",
                dish = "obj.toad_batta",
                premade = "obj.premade_toad_batta",
                utensil = TIN,
                supplies = listOf("obj.cheese", DOUGH, EQUA, SPICE, "obj.toads_legs", TIN),
            )
            task(
                "dbrow.gnome_training_cheese_tomato_batta",
                dish = "obj.cheese+tom_batta",
                premade = "obj.premade_cheese+tom_batta",
                utensil = TIN,
                supplies = listOf(DOUGH, "obj.cheese", "obj.tomato", EQUA),
            )

            task(
                "dbrow.gnome_training_fruit_blast",
                dish = "obj.fruit_blast",
                premade = "obj.premade_fruit_blast",
                utensil = SHAKER,
                supplies =
                    listOf(
                        "obj.lemon",
                        "obj.lemon",
                        "obj.orange",
                        "obj.pineapple",
                        GLASS,
                        "obj.knife",
                        SHAKER,
                    ),
            )
            task(
                "dbrow.gnome_training_pineapple_punch",
                dish = "obj.pineapple_punch",
                premade = "obj.premade_pineapple_punch",
                utensil = SHAKER,
                supplies =
                    listOf(
                        GLASS,
                        "obj.pineapple",
                        "obj.pineapple",
                        "obj.pineapple",
                        "obj.lemon",
                        "obj.lime",
                        "obj.orange",
                        "obj.orange",
                    ),
            )
            task(
                "dbrow.gnome_training_wizard_blizzard",
                dish = "obj.wizard_blizzard",
                premade = "obj.premade_wizard_blizzard",
                utensil = SHAKER,
                supplies =
                    listOf(
                        GLASS,
                        "obj.vodka",
                        "obj.vodka",
                        "obj.gin",
                        "obj.orange",
                        "obj.pineapple",
                        "obj.lemon",
                        "obj.lime",
                        "obj.lime",
                    ),
            )
            task(
                "dbrow.gnome_training_short_green_guy",
                dish = "obj.sgg",
                premade = "obj.premade_sgg",
                utensil = SHAKER,
                supplies =
                    listOf(
                        GLASS,
                        "obj.vodka",
                        "obj.lime",
                        "obj.lime",
                        "obj.lime",
                        "obj.lime",
                        EQUA,
                    ),
            )
        }

    private fun DBTableBuilder.task(
        row: String,
        dish: String,
        premade: String,
        utensil: String,
        supplies: List<String>,
    ) {
        row(row) {
            columnRSCM(DISH, dish)
            columnRSCM(PREMADE, premade)
            columnRSCM(UTENSIL, utensil)
            columnRSCM(SUPPLIES, *supplies.toTypedArray())
        }
    }
}
