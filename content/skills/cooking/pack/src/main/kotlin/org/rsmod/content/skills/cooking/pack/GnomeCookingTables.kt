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

            batta(7, "fruit", "aluft_baked_fruit_batta", "gnome spices", 80, "gnome_spice", SPICE)
            batta(8, "toad", "toad_batta", null, 82)
            batta(9, "worm", "aluft_baked_worm_batta", "equa leaves", 84, "equa_leaves", EQUA_ON_TOP)
            batta(10, "veg", "aluft_baked_veg_batta", "equa leaves", 86, "equa_leaves", EQUA_ON_TOP)
            batta(
                cuisine = 11,
                name = "cheese_tom",
                baked = "aluft_baked_cheese_tom_batta",
                finishWith = "equa leaves",
                xp = 88,
                garnish = "equa_leaves",
                garnishText = EQUA_ON_TOP,
            )

            bowl(12, "worm_hole", "aluft_baked_worm_hole", "equa leaves", 90, listOf("equa_leaves"), EQUA)
            bowl(13, "veg_ball", "aluft_baked_veg_ball", "equa leaves", 95, listOf("equa_leaves"), EQUA)
            bowl(14, "tangled_toads_legs", "tangled_toads_legs", null, 105)
            bowl(
                cuisine = 15,
                name = "choc_bomb",
                baked = "aluft_baked_choc_bomb",
                finishWith = "two pots of cream and chocolate dust",
                xp = 110,
                garnish = listOf("chocolate_dust", "pot_of_cream"),
                garnishText =
                    "You pour over an obscene amount of cream and dust with chocolate dust. Mmmm.",
                garnishCount = listOf(1, 2),
            )

            crunchies(16, "toad", "equa leaves", 40, "equa_leaves", EQUA)
            crunchies(17, "spicy", "gnome spices", 42, "gnome_spice", SPICE)
            crunchies(18, "worm", "gnome spices", 44, "gnome_spice", SPICE)
            crunchies(
                cuisine = 19,
                name = "choc_chip",
                finishWith = "chocolate dust",
                xp = 46,
                garnish = "chocolate_dust",
                garnishText = "You add some dusted chocolate for that final touch.",
            )
        }

    private fun DBTableBuilder.batta(
        cuisine: Int,
        name: String,
        baked: String,
        finishWith: String?,
        xp: Int,
        garnish: String? = null,
        garnishText: String? = null,
    ) {
        val text =
            if (finishWith == null) {
                BAKE_ONLY
            } else {
                "You just need to bake this then garnish this batta with $finishWith to complete."
            }
        val prepared = "aluft_half_made_${name}_batta"
        dish(cuisine, "batta_tin", prepared, baked, text, xp, listOfNotNull(garnish), garnishText)
    }

    private fun DBTableBuilder.bowl(
        cuisine: Int,
        name: String,
        baked: String,
        finishWith: String?,
        xp: Int,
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
        val prepared = "aluft_half_baked_$name"
        dish(
            cuisine,
            "gnomebowl_mould",
            prepared,
            baked,
            text,
            xp,
            garnish,
            garnishText,
            garnishCount,
        )
    }

    private fun DBTableBuilder.crunchies(
        cuisine: Int,
        name: String,
        finishWith: String,
        xp: Int,
        garnish: String,
        garnishText: String,
    ) {
        dish(
            cuisine,
            "crunchy_tray",
            "aluft_half_baked_${name}_crunchy",
            "aluft_baked_${name}_crunchy",
            "You just need to bake these crunchies and garnish with $finishWith to complete.",
            xp,
            listOf(garnish),
            garnishText,
        )
    }

    private fun DBTableBuilder.dish(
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
        row("dbrow.gnome_cooking_dish_$cuisine") {
            column(DISH_CUISINE, cuisine)
            columnRSCM(DISH_MOULD, "obj.$mould")
            columnRSCM(DISH_PREPARED, "obj.$prepared")
            columnRSCM(DISH_BAKED, "obj.$baked")
            column(DISH_PREPARED_TEXT, preparedText)
            column(DISH_FINISH_XP, xp)
            if (garnishText != null) {
                columnRSCM(DISH_GARNISH, *garnish.map { "obj.$it" }.toTypedArray())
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
