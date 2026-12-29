package org.rsmod.content.skills.cooking.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.DBTableBuilder
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * What the cache does not say about gnome cuisine. Names, levels, ingredients and finished dishes
 * are in the structs behind the cooking interface, found by the `cuisine` id.
 */
object GnomeCookingTables {
    private const val BASE_NAME = 0
    private const val BASE_MOULD = 1
    private const val BASE_RAW = 2
    private const val BASE_HALF_BAKED = 3
    private const val BASE_BURNT = 4
    private const val BASE_MENU = 5
    private const val BASE_PREPARE_XP = 6

    private const val DISH_CUISINE = 0
    private const val DISH_MOULD = 1
    private const val DISH_PREPARED = 2
    private const val DISH_BAKED = 3
    private const val DISH_PREPARED_TEXT = 4
    private const val DISH_FINISH_XP = 5
    private const val DISH_GARNISH = 6
    private const val DISH_GARNISH_COUNT = 7
    private const val DISH_GARNISH_TEXT = 8

    private const val RANGE_LOW = 0
    private const val RANGE_HIGH = 1

    fun bases(): DBTable =
        dbTable("dbtable.gnome_cooking_bases", serverOnly = true) {
            column("name", BASE_NAME, VarType.STRING)
            column("mould", BASE_MOULD, VarType.OBJ)
            column("raw", BASE_RAW, VarType.OBJ)
            column("half_baked", BASE_HALF_BAKED, VarType.OBJ)
            column("burnt", BASE_BURNT, VarType.OBJ)
            column("menu", BASE_MENU, VarType.INT)
            column("prepare_xp", BASE_PREPARE_XP, VarType.INT)

            row("dbrow.gnome_cooking_base_batta") {
                column(BASE_NAME, "batta")
                columnRSCM(BASE_MOULD, "obj.batta_tin")
                columnRSCM(BASE_RAW, "obj.raw_batta")
                columnRSCM(BASE_HALF_BAKED, "obj.half_baked_batta")
                columnRSCM(BASE_BURNT, "obj.burnt_batta")
                column(BASE_MENU, 1)
                column(BASE_PREPARE_XP, 40)
            }
            row("dbrow.gnome_cooking_base_crunchies") {
                column(BASE_NAME, "crunchies")
                columnRSCM(BASE_MOULD, "obj.crunchy_tray")
                columnRSCM(BASE_RAW, "obj.raw_crunchies")
                columnRSCM(BASE_HALF_BAKED, "obj.half_baked_crunchy")
                columnRSCM(BASE_BURNT, "obj.burnt_crunchies")
                column(BASE_MENU, 2)
                column(BASE_PREPARE_XP, 30)
            }
            row("dbrow.gnome_cooking_base_bowl") {
                column(BASE_NAME, "gnome bowl")
                columnRSCM(BASE_MOULD, "obj.gnomebowl_mould")
                columnRSCM(BASE_RAW, "obj.raw_gnomebowl")
                columnRSCM(BASE_HALF_BAKED, "obj.half_baked_bowl")
                columnRSCM(BASE_BURNT, "obj.burnt_gnomebowl")
                column(BASE_MENU, 3)
                column(BASE_PREPARE_XP, 50)
            }
        }

    // UNVERIFIED: the texts of the spicy and worm crunchies, the worm and vegetable battas, the worm
    // hole, the veg ball and the tangled toad's legs follow the recorded ones of their kind.
    fun dishes(): DBTable =
        dbTable("dbtable.gnome_cooking_dishes", serverOnly = true) {
            column("cuisine", DISH_CUISINE, VarType.INT)
            column("mould", DISH_MOULD, VarType.OBJ)
            column("prepared", DISH_PREPARED, VarType.OBJ)
            column("baked", DISH_BAKED, VarType.OBJ)
            column("prepared_text", DISH_PREPARED_TEXT, VarType.STRING)
            column("finish_xp", DISH_FINISH_XP, VarType.INT)
            column("garnish", DISH_GARNISH, VarType.OBJ)
            column("garnish_count", DISH_GARNISH_COUNT, VarType.INT)
            column("garnish_text", DISH_GARNISH_TEXT, VarType.STRING)

            batta(
                "dbrow.gnome_cooking_dish_7",
                cuisine = 7,
                prepared = "obj.aluft_half_made_fruit_batta",
                baked = "obj.aluft_baked_fruit_batta",
                finishWith = "gnome spices",
                xp = 80,
                garnish = "obj.gnome_spice",
                garnishText = SPICE,
            )
            batta(
                "dbrow.gnome_cooking_dish_8",
                cuisine = 8,
                prepared = "obj.aluft_half_made_toad_batta",
                baked = "obj.toad_batta",
                xp = 82,
            )
            batta(
                "dbrow.gnome_cooking_dish_9",
                cuisine = 9,
                prepared = "obj.aluft_half_made_worm_batta",
                baked = "obj.aluft_baked_worm_batta",
                finishWith = "equa leaves",
                xp = 84,
                garnish = "obj.equa_leaves",
                garnishText = EQUA_ON_TOP,
            )
            batta(
                "dbrow.gnome_cooking_dish_10",
                cuisine = 10,
                prepared = "obj.aluft_half_made_veg_batta",
                baked = "obj.aluft_baked_veg_batta",
                finishWith = "equa leaves",
                xp = 86,
                garnish = "obj.equa_leaves",
                garnishText = EQUA_ON_TOP,
            )
            batta(
                "dbrow.gnome_cooking_dish_11",
                cuisine = 11,
                prepared = "obj.aluft_half_made_cheese_tom_batta",
                baked = "obj.aluft_baked_cheese_tom_batta",
                finishWith = "equa leaves",
                xp = 88,
                garnish = "obj.equa_leaves",
                garnishText = EQUA_ON_TOP,
            )

            bowl(
                "dbrow.gnome_cooking_dish_12",
                cuisine = 12,
                prepared = "obj.aluft_half_baked_worm_hole",
                baked = "obj.aluft_baked_worm_hole",
                finishWith = "equa leaves",
                xp = 90,
                garnish = listOf("obj.equa_leaves"),
                garnishText = EQUA,
            )
            bowl(
                "dbrow.gnome_cooking_dish_13",
                cuisine = 13,
                prepared = "obj.aluft_half_baked_veg_ball",
                baked = "obj.aluft_baked_veg_ball",
                finishWith = "equa leaves",
                xp = 95,
                garnish = listOf("obj.equa_leaves"),
                garnishText = EQUA,
            )
            bowl(
                "dbrow.gnome_cooking_dish_14",
                cuisine = 14,
                prepared = "obj.aluft_half_baked_tangled_toads_legs",
                baked = "obj.tangled_toads_legs",
                xp = 105,
            )
            bowl(
                "dbrow.gnome_cooking_dish_15",
                cuisine = 15,
                prepared = "obj.aluft_half_baked_choc_bomb",
                baked = "obj.aluft_baked_choc_bomb",
                finishWith = "two pots of cream and chocolate dust",
                xp = 110,
                garnish = listOf("obj.chocolate_dust", "obj.pot_of_cream"),
                garnishText =
                    "You pour over an obscene amount of cream and dust with chocolate dust. Mmmm.",
                garnishCount = listOf(1, 2),
            )

            crunchies(
                "dbrow.gnome_cooking_dish_16",
                cuisine = 16,
                prepared = "obj.aluft_half_baked_toad_crunchy",
                baked = "obj.aluft_baked_toad_crunchy",
                finishWith = "equa leaves",
                xp = 40,
                garnish = "obj.equa_leaves",
                garnishText = EQUA,
            )
            crunchies(
                "dbrow.gnome_cooking_dish_17",
                cuisine = 17,
                prepared = "obj.aluft_half_baked_spicy_crunchy",
                baked = "obj.aluft_baked_spicy_crunchy",
                finishWith = "gnome spices",
                xp = 42,
                garnish = "obj.gnome_spice",
                garnishText = SPICE,
            )
            crunchies(
                "dbrow.gnome_cooking_dish_18",
                cuisine = 18,
                prepared = "obj.aluft_half_baked_worm_crunchy",
                baked = "obj.aluft_baked_worm_crunchy",
                finishWith = "gnome spices",
                xp = 44,
                garnish = "obj.gnome_spice",
                garnishText = SPICE,
            )
            crunchies(
                "dbrow.gnome_cooking_dish_19",
                cuisine = 19,
                prepared = "obj.aluft_half_baked_choc_chip_crunchy",
                baked = "obj.aluft_baked_choc_chip_crunchy",
                finishWith = "chocolate dust",
                xp = 46,
                garnish = "obj.chocolate_dust",
                garnishText = "You add some dusted chocolate for that final touch.",
            )
        }

    /** The odds of baking a base without burning it, at Cooking level 1 and 99. */
    fun ranges(): DBTable =
        dbTable("dbtable.gnome_cooking_ranges", serverOnly = true) {
            column("low", RANGE_LOW, VarType.INT)
            column("high", RANGE_HIGH, VarType.INT)

            row("dbrow.gnome_cooking_range_standard") {
                column(RANGE_LOW, 118)
                column(RANGE_HIGH, 492)
            }
            row("dbrow.gnome_cooking_range_hosidius") {
                column(RANGE_LOW, 130)
                column(RANGE_HIGH, 504)
            }
        }

    private fun DBTableBuilder.batta(
        row: String,
        cuisine: Int,
        prepared: String,
        baked: String,
        xp: Int,
        finishWith: String? = null,
        garnish: String? = null,
        garnishText: String? = null,
    ) {
        val text =
            if (finishWith == null) {
                BAKE_ONLY
            } else {
                "You just need to bake this then garnish this batta with $finishWith to complete."
            }
        val mould = "obj.batta_tin"
        dish(row, cuisine, mould, prepared, baked, text, xp, listOfNotNull(garnish), garnishText)
    }

    private fun DBTableBuilder.bowl(
        row: String,
        cuisine: Int,
        prepared: String,
        baked: String,
        xp: Int,
        finishWith: String? = null,
        garnish: List<String> = emptyList(),
        garnishText: String? = null,
        garnishCount: List<Int> = garnish.map { 1 },
    ) {
        val text =
            if (finishWith == null) {
                BAKE_ONLY
            } else {
                "You just need to bake this and garnish with $finishWith to complete."
            }
        val mould = "obj.gnomebowl_mould"
        dish(row, cuisine, mould, prepared, baked, text, xp, garnish, garnishText, garnishCount)
    }

    private fun DBTableBuilder.crunchies(
        row: String,
        cuisine: Int,
        prepared: String,
        baked: String,
        finishWith: String,
        xp: Int,
        garnish: String,
        garnishText: String,
    ) {
        val text = "You just need to bake these crunchies and garnish with $finishWith to complete."
        val mould = "obj.crunchy_tray"
        dish(row, cuisine, mould, prepared, baked, text, xp, listOf(garnish), garnishText)
    }

    private fun DBTableBuilder.dish(
        row: String,
        cuisine: Int,
        mould: String,
        prepared: String,
        baked: String,
        preparedText: String,
        xp: Int,
        garnish: List<String>,
        garnishText: String?,
        garnishCount: List<Int> = garnish.map { 1 },
    ) {
        row(row) {
            column(DISH_CUISINE, cuisine)
            columnRSCM(DISH_MOULD, mould)
            columnRSCM(DISH_PREPARED, prepared)
            columnRSCM(DISH_BAKED, baked)
            column(DISH_PREPARED_TEXT, preparedText)
            column(DISH_FINISH_XP, xp)
            if (garnishText != null) {
                columnRSCM(DISH_GARNISH, *garnish.toTypedArray())
                column(DISH_GARNISH_COUNT, *garnishCount.toTypedArray())
                column(DISH_GARNISH_TEXT, garnishText)
            }
        }
    }

    private const val BAKE_ONLY = "You just need to bake this to complete."
    private const val EQUA = "You add some equa leaves for that final touch."
    private const val EQUA_ON_TOP = "You add some equa leaves on the top for that final touch.."
    private const val SPICE = "You add some gnome spice for that final touch."
}
