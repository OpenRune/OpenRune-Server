package org.rsmod.content.skills.sailing.charting

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType

/**
 * The sealed drink crates of sea charting: which spot holds which bottle, the Sailing level each
 * needs and which can be sampled again. The levels and repeatable drinks are the Wiki's (Sealed
 * crate, "Crate locations"); the bottles are the objs named after their tasks
 */
public object DrinkCrates {
    public const val LOC: String = "loc.sailing_charting_drink_crate"
    public const val CROWBAR: String = "obj.sailing_charting_crowbar"
    public const val PRYING_TIMES: String = "drink_crate_prying_times"
    public const val BASE_LEVEL: Int = 12

    /** The Wiki's levels above [BASE_LEVEL]. */
    private val LEVELS: Map<String, Int> =
        mapOf(
            "drink_crate_crystal_water" to 66,
            "drink_crate_elven_wine" to 66,
            "drink_crate_underground_milk" to 66,
            "drink_crate_destructors_cocktail" to 40,
            "drink_crate_goldless_ale" to 40,
            "drink_crate_zogres_kiss" to 40,
            "drink_crate_zul_rye" to 40,
            "drink_crate_platinum_rum" to 72,
            "drink_crate_puzzlers_poteen" to 72,
            "drink_crate_dwarvern_wizard" to 78,
            "drink_crate_corpse_reviver" to 78,
            "drink_crate_kgp_martini" to 78,
            "drink_crate_soul_juice" to 78,
            "drink_crate_suqah_cola" to 78,
            "drink_crate_weiss_meltwater" to 78,
            "drink_crate_winter_sun" to 78,
        )

    /** The Wiki's drinks that can be sampled again, with no XP after the first. */
    private val REPEATABLE: Set<String> =
        setOf(
            "drink_crate_wild_whisky",
            "drink_crate_black_lobster",
            "drink_crate_sailing_cat",
            "drink_crate_puzzlers_poteen",
            "drink_crate_fishier_stout",
        )

    public val spots: List<ChartingSpot> by lazy { Charting.spotsOf(ChartingType.DrinkCrate) }

    private val byObj: Map<Int, ChartingSpot> by lazy {
        spots.mapNotNull { spot -> objId(spot)?.let { it to spot } }.toMap()
    }

    public fun obj(spot: ChartingSpot): String = DRINK_OBJS.getValue(spot.key)

    public fun objId(spot: ChartingSpot): Int? = RSCM.getRSCMOrNull(obj(spot), RSCMType.OBJ)

    public fun spotOf(objId: Int): ChartingSpot? = byObj[objId]

    public fun at(x: Int, z: Int): ChartingSpot? =
        spots.firstOrNull { it.data.location?.let { at -> at.x == x && at.z == z } == true }

    public fun level(spot: ChartingSpot): Int = LEVELS[spot.key] ?: BASE_LEVEL

    public fun isRepeatable(spot: ChartingSpot): Boolean =
        spot.key in REPEATABLE || spot.data.drink?.repeatable == true

    /** The drink's name as its lines give it: lower case, without "Bottle of". */
    public fun name(spot: ChartingSpot, objName: () -> String?): String =
        spot.data.drink?.name ?: (objName() ?: "drink").removePrefix("Bottle of ").lowercase()
}

private val DRINK_OBJS: Map<String, String> =
    mapOf(
        "drink_crate_alco_sol" to "obj.sailing_charting_drink_crate_alco_sol",
        "drink_crate_alone_at_sea" to "obj.sailing_charting_drink_crate_alone_at_sea",
        "drink_crate_banana_daiquiri" to "obj.sailing_charting_drink_crate_banana_daiquiri",
        "drink_crate_bankers_draught" to "obj.sailing_charting_drink_crate_bankers_draught",
        "drink_crate_barracuda_brew" to "obj.sailing_charting_drink_crate_barracuda_brew",
        "drink_crate_black_lobster" to "obj.sailing_charting_drink_crate_black_lobster",
        "drink_crate_blue_lagoon" to "obj.sailing_charting_drink_crate_blue_lagoon",
        "drink_crate_comp_kvass" to "obj.sailing_charting_drink_crate_comp_kvass",
        "drink_crate_congratulation_wine" to "obj.sailing_charting_drink_crate_congratulation_wine",
        "drink_crate_corpse_reviver" to "obj.sailing_charting_drink_crate_corpse_reviver",
        "drink_crate_creators_cocktail" to "obj.sailing_charting_drink_crate_creators_cocktail",
        "drink_crate_crocodile_tears" to "obj.sailing_charting_drink_crate_crocodile_tears",
        "drink_crate_crystal_vodka" to "obj.sailing_charting_drink_crate_crystal_vodka",
        "drink_crate_crystal_water" to "obj.sailing_charting_drink_crate_crystal_water",
        "drink_crate_destructors_cocktail" to "obj.sailing_charting_drink_crate_destructors_cocktail",
        "drink_crate_dognose_draught" to "obj.sailing_charting_drink_crate_dognose_draught",
        "drink_crate_drunk_impling" to "obj.sailing_charting_drink_crate_drunk_impling",
        "drink_crate_dwarvern_wizard" to "obj.sailing_charting_drink_crate_dwarvern_wizard",
        "drink_crate_elven_wine" to "obj.sailing_charting_drink_crate_elven_wine",
        "drink_crate_endless_night" to "obj.sailing_charting_drink_crate_endless_night",
        "drink_crate_exiles_welcome" to "obj.sailing_charting_drink_crate_exiles_welcome",
        "drink_crate_fish_stoutier" to "obj.sailing_charting_drink_crate_fish_stoutier",
        "drink_crate_fishier_stout" to "obj.sailing_charting_drink_crate_fishier_stout",
        "drink_crate_fishtongue_tonic" to "obj.sailing_charting_drink_crate_fishtongue_tonic",
        "drink_crate_goldless_ale" to "obj.sailing_charting_drink_crate_goldless_ale",
        "drink_crate_headless_unicornman" to "obj.sailing_charting_drink_crate_headless_unicornman",
        "drink_crate_kgp_martini" to "obj.sailing_charting_drink_crate_kgp_martini",
        "drink_crate_kharazi_cooler" to "obj.sailing_charting_drink_crate_kharazi_cooler",
        "drink_crate_life_water" to "obj.sailing_charting_drink_crate_life_water",
        "drink_crate_light_dark" to "obj.sailing_charting_drink_crate_light_dark",
        "drink_crate_lunarshine" to "obj.sailing_charting_drink_crate_lunarshine",
        "drink_crate_mango_gin" to "obj.sailing_charting_drink_crate_mango_gin",
        "drink_crate_marrow_wine" to "obj.sailing_charting_drink_crate_marrow_wine",
        "drink_crate_monkfish_stout" to "obj.sailing_charting_drink_crate_monkfish_stout",
        "drink_crate_mystery_cider" to "obj.sailing_charting_drink_crate_mystery_cider",
        "drink_crate_myths_mixer" to "obj.sailing_charting_drink_crate_myths_mixer",
        "drink_crate_ogre_prayer" to "obj.sailing_charting_drink_crate_ogre_prayer",
        "drink_crate_ooglug" to "obj.sailing_charting_drink_crate_ooglug",
        "drink_crate_platinum_rum" to "obj.sailing_charting_drink_crate_platinum_rum",
        "drink_crate_point_punch" to "obj.sailing_charting_drink_crate_point_punch",
        "drink_crate_portal_perry" to "obj.sailing_charting_drink_crate_portal_perry",
        "drink_crate_possible_albumen" to "obj.sailing_charting_drink_crate_possible_albumen",
        "drink_crate_prying_times" to "obj.sailing_charting_drink_crate_prying_times",
        "drink_crate_puzzlers_poteen" to "obj.sailing_charting_drink_crate_puzzlers_poteen",
        "drink_crate_reddest_rum" to "obj.sailing_charting_drink_crate_reddest_rum",
        "drink_crate_roberts_port" to "obj.sailing_charting_drink_crate_roberts_port",
        "drink_crate_sailing_cat" to "obj.sailing_charting_drink_crate_sailing_cat",
        "drink_crate_sea_shandy" to "obj.sailing_charting_drink_crate_sea_shandy",
        "drink_crate_sea_spray" to "obj.sailing_charting_drink_crate_sea_spray",
        "drink_crate_slug_balm" to "obj.sailing_charting_drink_crate_slug_balm",
        "drink_crate_smuggled_rum" to "obj.sailing_charting_drink_crate_smuggled_rum",
        "drink_crate_snake_gravy" to "obj.sailing_charting_drink_crate_snake_gravy",
        "drink_crate_sorodamin_bru" to "obj.sailing_charting_drink_crate_sorodamin_bru",
        "drink_crate_soul_bottle" to "obj.sailing_charting_drink_crate_soul_bottle",
        "drink_crate_soul_juice" to "obj.sailing_charting_drink_crate_soul_juice",
        "drink_crate_spinners_gasp" to "obj.sailing_charting_drink_crate_spinners_gasp",
        "drink_crate_suqah_cola" to "obj.sailing_charting_drink_crate_suqah_cola",
        "drink_crate_toad_cider" to "obj.sailing_charting_drink_crate_toad_cider",
        "drink_crate_underground_milk" to "obj.sailing_charting_drink_crate_underground_milk",
        "drink_crate_way_home" to "obj.sailing_charting_drink_crate_way_home",
        "drink_crate_weiss_meltwater" to "obj.sailing_charting_drink_crate_weiss_meltwater",
        "drink_crate_wild_whisky" to "obj.sailing_charting_drink_crate_wild_whisky",
        "drink_crate_winter_sun" to "obj.sailing_charting_drink_crate_winter_sun",
        "drink_crate_zogres_kiss" to "obj.sailing_charting_drink_crate_zogres_kiss",
        "drink_crate_zul_rye" to "obj.sailing_charting_drink_crate_zul_rye",
    )
