package org.rsmod.content.skills.cooking.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.DBTableBuilder
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object GnomeCocktailTables {
    private const val CUISINE = 0
    private const val MIXED = 1
    private const val POURED = 2
    private const val MIXED_TEXT = 3
    private const val POUR_XP = 4
    private const val GARNISH = 5
    private const val UNHEATED = 6
    private const val HEATED = 7
    private const val HEAT_XP = 8
    private const val PLAIN = 9
    private const val TOPPED = 10
    private const val TOPPING = 11
    private const val TOP_XP = 12

    private const val FRUIT_WHOLE = 0
    private const val FRUIT_SLICES = 1
    private const val FRUIT_CHUNKS = 2
    private const val FRUIT_SLICE_COUNT = 3
    private const val FRUIT_SLICE_LABEL = 4
    private const val FRUIT_SLICE_NAME = 5

    /**
     * Garnishes go in while pouring. The two drinks that need a range are poured as something else
     * and take their toppings before (drunk dragon) or after (choc saturday) the heating.
     */
    // UNVERIFIED: the mixing texts of the choc saturday, the drunk dragon and the blurberry special
    // follow the recorded ones.
    fun cocktails(): DBTable =
        dbTable("dbtable.gnome_cooking_cocktails", serverOnly = true) {
            column("cuisine", CUISINE, VarType.INT)
            column("mixed", MIXED, VarType.OBJ)
            column("poured", POURED, VarType.OBJ)
            column("mixed_text", MIXED_TEXT, VarType.STRING)
            column("pour_xp", POUR_XP, VarType.INT)
            column("garnish", GARNISH, VarType.OBJ)
            column("unheated", UNHEATED, VarType.OBJ)
            column("heated", HEATED, VarType.OBJ)
            column("heat_xp", HEAT_XP, VarType.INT)
            column("plain", PLAIN, VarType.OBJ)
            column("topped", TOPPED, VarType.OBJ)
            column("topping", TOPPING, VarType.OBJ)
            column("top_xp", TOP_XP, VarType.INT)

            cocktail(
                "dbrow.gnome_cooking_cocktail_0",
                cuisine = 0,
                mixed = "obj.aluft_shaker_fruit_blast",
                poured = "obj.fruit_blast",
                finishWith = "sliced lemon",
                xp = 20,
                "obj.lemon_slices",
            )
            cocktail(
                "dbrow.gnome_cooking_cocktail_1",
                cuisine = 1,
                mixed = "obj.aluft_shaker_pineapple_punch",
                poured = "obj.pineapple_punch",
                finishWith = "lime chunks, pineapple chunks and a slice of orange",
                xp = 40,
                "obj.lime_chunks",
                "obj.pineapple_chunks",
                "obj.orange_slices",
            )
            cocktail(
                "dbrow.gnome_cooking_cocktail_2",
                cuisine = 2,
                mixed = "obj.aluft_shaker_wizzard_blizzard",
                poured = "obj.wizard_blizzard",
                finishWith = "diced pineapple and a sliced lime",
                xp = 80,
                "obj.pineapple_chunks",
                "obj.lime_slices",
            )
            cocktail(
                "dbrow.gnome_cooking_cocktail_3",
                cuisine = 3,
                mixed = "obj.aluft_shaker_sgg",
                poured = "obj.sgg",
                finishWith = "a sliced lime and Equa leaves",
                xp = 90,
                "obj.lime_slices",
                "obj.equa_leaves",
            )
            cocktail(
                "dbrow.gnome_cooking_cocktail_6",
                cuisine = 6,
                mixed = "obj.aluft_shaker_blurberry_special",
                poured = "obj.blurberry_special",
                finishWith = "lemon chunks, orange chunks, a sliced lime and Equa leaves",
                xp = 150,
                "obj.lemon_chunks",
                "obj.orange_chunks",
                "obj.lime_slices",
                "obj.equa_leaves",
            )
            row("dbrow.gnome_cooking_cocktail_4") {
                column(CUISINE, 4)
                columnRSCM(MIXED, "obj.aluft_shaker_drunk_dragon")
                columnRSCM(POURED, "obj.aluft_shaker_drunk_dragon_prefinish")
                column(
                    MIXED_TEXT,
                    "You just need to pour this into an empty cocktail glass, garnish with diced " +
                        "pineapple and cream and heat it before serving.",
                )
                column(POUR_XP, 0)
                columnRSCM(PLAIN, "obj.aluft_shaker_drunk_dragon_prefinish")
                columnRSCM(TOPPED, "obj.aluft_shaker_drunk_dragon_preheat")
                columnRSCM(TOPPING, "obj.pineapple_chunks", "obj.pot_of_cream")
                column(TOP_XP, 0)
                columnRSCM(UNHEATED, "obj.aluft_shaker_drunk_dragon_preheat")
                columnRSCM(HEATED, "obj.drunk_dragon")
                column(HEAT_XP, 130)
            }
            row("dbrow.gnome_cooking_cocktail_5") {
                column(CUISINE, 5)
                columnRSCM(MIXED, "obj.aluft_shaker_choc_saturday")
                columnRSCM(POURED, "obj.aluft_shaker_choc_saturday_preheat")
                column(
                    MIXED_TEXT,
                    "You just need to pour this into an empty cocktail glass, heat it and garnish " +
                        "with cream and chocolate dust before serving.",
                )
                column(POUR_XP, 0)
                columnRSCM(UNHEATED, "obj.aluft_shaker_choc_saturday_preheat")
                columnRSCM(HEATED, "obj.aluft_shaker_choc_saturday_heated")
                column(HEAT_XP, 0)
                columnRSCM(PLAIN, "obj.aluft_shaker_choc_saturday_heated")
                columnRSCM(TOPPED, "obj.chocolate_saturday")
                columnRSCM(TOPPING, "obj.chocolate_dust", "obj.pot_of_cream")
                column(TOP_XP, 140)
            }
        }

    private fun DBTableBuilder.cocktail(
        row: String,
        cuisine: Int,
        mixed: String,
        poured: String,
        finishWith: String,
        xp: Int,
        vararg garnish: String,
    ) {
        row(row) {
            column(CUISINE, cuisine)
            columnRSCM(MIXED, mixed)
            columnRSCM(POURED, poured)
            column(
                MIXED_TEXT,
                "You just need to pour this into an empty cocktail glass and garnish with " +
                    "$finishWith before serving.",
            )
            column(POUR_XP, xp)
            columnRSCM(GARNISH, *garnish)
        }
    }

    // UNVERIFIED: the text for slicing a pineapple into rings follows the other cuts.
    fun fruit(): DBTable =
        dbTable("dbtable.cooking_cut_fruit", serverOnly = true) {
            column("whole", FRUIT_WHOLE, VarType.OBJ)
            column("slices", FRUIT_SLICES, VarType.OBJ)
            column("chunks", FRUIT_CHUNKS, VarType.OBJ)
            column("slice_count", FRUIT_SLICE_COUNT, VarType.INT)
            column("slice_label", FRUIT_SLICE_LABEL, VarType.STRING)
            column("slice_name", FRUIT_SLICE_NAME, VarType.STRING)

            citrus(
                "dbrow.cooking_cut_fruit_lemon",
                whole = "obj.lemon",
                slices = "obj.lemon_slices",
                chunks = "obj.lemon_chunks",
            )
            citrus(
                "dbrow.cooking_cut_fruit_lime",
                whole = "obj.lime",
                slices = "obj.lime_slices",
                chunks = "obj.lime_chunks",
            )
            citrus(
                "dbrow.cooking_cut_fruit_orange",
                whole = "obj.orange",
                slices = "obj.orange_slices",
                chunks = "obj.orange_chunks",
            )
            row("dbrow.cooking_cut_fruit_pineapple") {
                columnRSCM(FRUIT_WHOLE, "obj.pineapple")
                columnRSCM(FRUIT_SLICES, "obj.pineapple_ring")
                columnRSCM(FRUIT_CHUNKS, "obj.pineapple_chunks")
                column(FRUIT_SLICE_COUNT, 4)
                column(FRUIT_SLICE_LABEL, "Slice it into 4 rings")
                column(FRUIT_SLICE_NAME, "rings")
            }
        }

    private fun DBTableBuilder.citrus(row: String, whole: String, slices: String, chunks: String) {
        row(row) {
            columnRSCM(FRUIT_WHOLE, whole)
            columnRSCM(FRUIT_SLICES, slices)
            columnRSCM(FRUIT_CHUNKS, chunks)
            column(FRUIT_SLICE_COUNT, 1)
            column(FRUIT_SLICE_LABEL, "Slice it")
            column(FRUIT_SLICE_NAME, "slices")
        }
    }
}
