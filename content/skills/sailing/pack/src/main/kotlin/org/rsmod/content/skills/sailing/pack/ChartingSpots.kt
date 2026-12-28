package org.rsmod.content.skills.sailing.pack

import org.rsmod.map.CoordGrid

internal fun ChartingSpotRows.spots1() {
    spot(
        "dbrow.sailing_charting_generic_board_port_sarim_core",
        CoordGrid(3030, 3198),
        flavour = listOf("You note the position and contents of this port task board in your charts."),
    )
    spot(
        "dbrow.sailing_charting_generic_salvage_station_port_sarim_core",
        CoordGrid(3029, 3207),
        flavour = listOf("This station is perfect for sorting any salvage you can pull up from shipwrecks. You make a note of it."),
    )
    spot(
        "dbrow.sailing_charting_spyglass_wizards_tower_core",
        CoordGrid(3104, 3181),
        marker = true,
        view = listOf(
            shot(0, true, 3105, 3178, 2000, 232, 100), shot(0, false, 3102, 3161, 100, 232, 100), shot(4, true, 3105, 3178, 2000, 10, 20),
            shot(4, false, 3102, 3161, 100, 1, 20), shot(8, true, 3105, 3178, 2500, 10, 20), shot(8, false, 3107, 3161, 500, 1, 20),
            shot(14, true, 3105, 3178, 2000, 10, 20), shot(14, false, 3112, 3161, 100, 1, 20),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_current_duck_fairy_ring_core",
        CoordGrid(3082, 3201),
        location2 = CoordGrid(3033, 3152),
        marker = true,
        route = listOf(
            CoordGrid(3082, 3202), CoordGrid(3089, 3202), CoordGrid(3090, 3203), CoordGrid(3090, 3211), CoordGrid(3088, 3213),
            CoordGrid(3065, 3190), CoordGrid(3065, 3185), CoordGrid(3041, 3161), CoordGrid(3041, 3156), CoordGrid(3037, 3152),
            CoordGrid(3033, 3152),
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_rock_bay_of_sarim_core",
        CoordGrid(3079, 3231),
        flavour = listOf("You note the position of the dangerous rocks in your charts."),
    )
    spot(
        "dbrow.sailing_charting_generic_rowboat_bay_of_sarim_core",
        CoordGrid(3126, 3202),
        flavour = listOf(
            "You note the position of the wreck in your charts. Cause of sinking appears to be an oar driven through the hull of the " +
                "boat to kill a surprise crab.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_crunch_poster_core",
        CoordGrid(2944, 3138),
        flavour = listOf(
            "This stone tablet seems to be a crude recruitment poster: Crunch need strong thing for hit other thing! Tell Crunch if " +
                "want hit thing for Crunch.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_glider_kharidian_sea_core",
        CoordGrid(2987, 3010),
        flavour = listOf(
            "You note the position of the crashed glider in your charts. From what you can tell, the glider crashed because " +
                "strapping gnomes to paper aeroplanes is a flawed method of long distance travel.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_rowboat_mudskipper_sound_core",
        CoordGrid(3054, 3051),
        flavour = listOf(
            "You note the position of the wreck in your charts. Evidence suggests all members of the crew abandoned ship shortly " +
                "after leaving the Node.",
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_musa_point_core",
        CoordGrid(2890, 3121),
        location2 = CoordGrid(2967, 3065),
        marker = true,
        route = listOf(
            CoordGrid(2891, 3121), CoordGrid(2914, 3121), CoordGrid(2922, 3113), CoordGrid(2924, 3113), CoordGrid(2933, 3122),
            CoordGrid(2943, 3122), CoordGrid(2950, 3115), CoordGrid(2951, 3115), CoordGrid(2946, 3110), CoordGrid(2946, 3091),
            CoordGrid(2943, 3088), CoordGrid(2943, 3079), CoordGrid(2953, 3069), CoordGrid(2953, 3068), CoordGrid(2966, 3068),
            CoordGrid(2967, 3067), CoordGrid(2967, 3065),
        ),
    )
    spot(
        "dbrow.sailing_charting_spyglass_shipyard_core",
        CoordGrid(3008, 3049),
        marker = true,
        view = listOf(
            shot(0, true, 3004, 3049, 500, 232, 100), shot(0, false, 3001, 3032, 100, 232, 100), shot(4, true, 3004, 3049, 500, 50, 30),
            shot(4, false, 3001, 3032, 100, 1, 20), shot(8, true, 3004, 3049, 500, 50, 30), shot(8, false, 2988, 3049, 100, 1, 20),
            shot(14, true, 3004, 3049, 500, 50, 30), shot(14, false, 3001, 3063, 100, 1, 20),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_drink_crate_prying_times_core",
        CoordGrid(3013, 2998),
        drink = "fish bladder stout",
        drinkLines = listOf("The stout is delightful...", "... but as you drink it, something appears to defend it!"),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_kharidian_sea_core",
        CoordGrid(2988, 2949),
        guide = 2,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Whittled wood stirred up till cow woks.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.xbows_crossbow_stock_willow")),
    )
    spot(
        "dbrow.sailing_charting_current_duck_kharidian_sea_core",
        CoordGrid(3145, 2963),
        location2 = CoordGrid(3049, 2962),
        marker = true,
        route = listOf(
            CoordGrid(3144, 2960), CoordGrid(3146, 2958), CoordGrid(3146, 2955), CoordGrid(3149, 2952), CoordGrid(3155, 2952),
            CoordGrid(3150, 2952), CoordGrid(3147, 2955), CoordGrid(3136, 2955), CoordGrid(3132, 2951), CoordGrid(3123, 2951),
            CoordGrid(3120, 2954), CoordGrid(3106, 2954), CoordGrid(3098, 2962), CoordGrid(3098, 2966), CoordGrid(3089, 2975),
            CoordGrid(3082, 2975), CoordGrid(3059, 2952), CoordGrid(3057, 2952), CoordGrid(3049, 2960), CoordGrid(3049, 2962),
        ),
    )
    spot(
        "dbrow.sailing_charting_spyglass_the_pandemonium_core",
        CoordGrid(3045, 2995),
        marker = true,
        view = listOf(
            shot(0, true, 3046, 2995, 1000, 232, 100), shot(0, false, 3046, 2971, 100, 232, 100), shot(4, true, 3046, 2995, 1000, 50, 30),
            shot(4, false, 3046, 2971, 100, 1, 20), shot(8, true, 3046, 2995, 1000, 50, 30), shot(8, false, 3055, 2974, 100, 1, 20),
            shot(14, true, 3046, 2995, 1000, 50, 30), shot(14, false, 3065, 2987, 100, 1, 20),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_generic_pandemonium_2_core",
        CoordGrid(2973, 2994),
        flavour = listOf(
            "You note the position of the wreck in your charts. It seems someone tried to use the rudder on this boat as an oar.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_pandemonium_3_core",
        CoordGrid(3143, 2979),
        flavour = listOf(
            "You note the position of the wreck in your charts. It looks like someone dropped the anchor through the hull of this boat.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_corpse_lumbridge_basin_core",
        CoordGrid(3133, 3053),
        flavour = listOf(
            "You note the position of the corpse in your charts. You struggle to comprehend how anyone could have died quite so " +
                "gruesomely in this spot.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_rock_lumbridge_basin_core",
        CoordGrid(3182, 3136),
        flavour = listOf("You note the position of the dangerous rocks in your charts."),
    )
    spot(
        "dbrow.sailing_charting_spyglass_lumbridge_mine_core",
        CoordGrid(3145, 3134),
        marker = true,
        view = listOf(
            shot(0, true, 3145, 3138, 750, 232, 100), shot(0, false, 3145, 3145, 100, 232, 100), shot(4, true, 3145, 3138, 750, 50, 30),
            shot(4, false, 3145, 3145, 100, 1, 20), shot(8, true, 3145, 3138, 750, 50, 30), shot(8, false, 3145, 3149, 100, 1, 20),
            shot(14, true, 3145, 3138, 750, 50, 30), shot(14, false, 3145, 3153, 100, 1, 20),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_current_duck_lumbridge_basin_core",
        CoordGrid(3209, 3134),
        location2 = CoordGrid(3158, 3020),
        marker = true,
        route = listOf(
            CoordGrid(3205, 3131), CoordGrid(3200, 3126), CoordGrid(3200, 3115), CoordGrid(3199, 3114), CoordGrid(3192, 3114),
            CoordGrid(3182, 3104), CoordGrid(3181, 3104), CoordGrid(3175, 3098), CoordGrid(3175, 3097), CoordGrid(3172, 3094),
            CoordGrid(3168, 3094), CoordGrid(3165, 3097), CoordGrid(3162, 3097), CoordGrid(3162, 3106), CoordGrid(3163, 3107),
            CoordGrid(3172, 3107), CoordGrid(3172, 3092), CoordGrid(3167, 3087), CoordGrid(3167, 3082), CoordGrid(3165, 3080),
            CoordGrid(3165, 3070), CoordGrid(3147, 3052), CoordGrid(3147, 3050), CoordGrid(3144, 3047), CoordGrid(3144, 3042),
            CoordGrid(3145, 3041), CoordGrid(3145, 3034), CoordGrid(3153, 3026), CoordGrid(3153, 3023), CoordGrid(3156, 3020),
            CoordGrid(3158, 3020),
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_rock_rimmington_strait_core",
        CoordGrid(2905, 3281),
        flavour = listOf("You note the position of the dangerous rocks in your charts."),
    )
    spot(
        "dbrow.sailing_charting_generic_dragon_statue_rimmington_strait_core",
        CoordGrid(2873, 3260),
        flavour = listOf("You note down the dragon activity exclusion area around Crandor that the marker describes."),
    )
    spot(
        "dbrow.sailing_charting_spyglass_karamja_volcano_core",
        CoordGrid(2839, 3210),
        marker = true,
        view = listOf(
            shot(0, true, 2881, 3189, 3000, 232, 100), shot(0, false, 2843, 3174, 100, 232, 100), shot(4, true, 2881, 3189, 3000, 50, 30),
            shot(4, false, 2843, 3174, 100, 10, 30), shot(8, true, 2840, 3214, 3000, 50, 30), shot(8, false, 2843, 3174, 100, 10, 30),
            shot(14, true, 2820, 3199, 3000, 50, 30), shot(14, false, 2843, 3174, 100, 10, 30),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_current_duck_rimmington_strait_core",
        CoordGrid(2902, 3317),
        location2 = CoordGrid(2872, 3273),
        marker = true,
        flavour = listOf("The wind dies down and your sails with it."),
        route = listOf(
            CoordGrid(2903, 3314), CoordGrid(2903, 3306), CoordGrid(2905, 3304), CoordGrid(2905, 3300), CoordGrid(2908, 3300),
            CoordGrid(2905, 3300), CoordGrid(2903, 3302), CoordGrid(2903, 3314), CoordGrid(2900, 3317), CoordGrid(2894, 3317),
            CoordGrid(2889, 3322), CoordGrid(2889, 3324), CoordGrid(2884, 3324), CoordGrid(2884, 3319), CoordGrid(2876, 3319),
            CoordGrid(2868, 3311), CoordGrid(2868, 3309), CoordGrid(2873, 3304), CoordGrid(2873, 3300), CoordGrid(2876, 3297),
            CoordGrid(2876, 3288), CoordGrid(2872, 3284), CoordGrid(2872, 3273),
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_thorns_catherby_bay_core",
        CoordGrid(2897, 3335),
        flavour = listOf(
            "You make a note of the thorny growths on your charts. You struggle to imagine why they would grow here, and put it down " +
                "to spite.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_megashrimp_catherby_bay_core",
        CoordGrid(2760, 3364),
        flavour = listOf("You make a note that a megashrimp is definitely active in the area, and hope never to meet it."),
    )
    spot(
        "dbrow.sailing_charting_spyglass_keep_le_faye_core",
        CoordGrid(2784, 3401),
        marker = true,
        view = listOf(
            shot(0, true, 2785, 3400, 1500, 232, 100), shot(0, false, 2775, 3401, 250, 232, 100), shot(4, true, 2785, 3400, 1500, 10, 20),
            shot(4, false, 2775, 3401, 250, 1, 10), shot(8, true, 2785, 3400, 1750, 10, 20), shot(8, false, 2775, 3394, 500, 1, 10),
            shot(14, true, 2785, 3400, 2000, 10, 20), shot(14, false, 2775, 3408, 750, 1, 10),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_current_duck_catherby_bay_core",
        CoordGrid(2835, 3417),
        location2 = CoordGrid(2802, 3322),
        marker = true,
        route = listOf(
            CoordGrid(2837, 3414), CoordGrid(2837, 3402), CoordGrid(2831, 3396), CoordGrid(2823, 3396), CoordGrid(2818, 3391),
            CoordGrid(2809, 3391), CoordGrid(2809, 3389), CoordGrid(2801, 3389), CoordGrid(2801, 3378), CoordGrid(2798, 3375),
            CoordGrid(2798, 3343), CoordGrid(2802, 3339), CoordGrid(2802, 3322),
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_wreck_brimhaven_passage_core",
        CoordGrid(2741, 3270),
        flavour = listOf(
            "You make a note of the position of the wreck in your charts. You note an unusual number of sea slugs clinging to the " +
                "remaining parts of the ship.",
        ),
    )
}

internal fun ChartingSpotRows.spots2() {
    spot(
        "dbrow.sailing_charting_generic_bottle_brimhaven_passage_core",
        CoordGrid(2769, 3267),
        flavour = listOf(
            "You copy the charts you find in the bottle. You note the mark of the original author, N. I. Lobachevsky, and " +
                "consciously omit it from your work.",
        ),
    )
    spot(
        "dbrow.sailing_charting_spyglass_fishing_platform_core",
        CoordGrid(2779, 3265),
        marker = true,
        view = listOf(
            shot(0, true, 2778, 3270, 1000, 232, 100), shot(0, false, 2766, 3275, 500, 232, 100), shot(4, true, 2778, 3270, 1000, 10, 20),
            shot(4, false, 2766, 3275, 500, 10, 20), shot(8, true, 2778, 3270, 1000, 10, 20), shot(8, false, 2777, 3288, 500, 10, 20),
            shot(14, true, 2778, 3270, 1000, 10, 20), shot(14, false, 2793, 3281, 500, 10, 20),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_current_duck_brimhaven_passage_core",
        CoordGrid(2648, 3244),
        location2 = CoordGrid(2743, 3215),
        marker = true,
        route = listOf(
            CoordGrid(2651, 3249), CoordGrid(2659, 3257), CoordGrid(2659, 3258), CoordGrid(2678, 3258), CoordGrid(2683, 3253),
            CoordGrid(2683, 3252), CoordGrid(2686, 3249), CoordGrid(2686, 3246), CoordGrid(2694, 3246), CoordGrid(2694, 3245),
            CoordGrid(2697, 3245), CoordGrid(2697, 3244), CoordGrid(2698, 3244), CoordGrid(2698, 3241), CoordGrid(2729, 3241),
            CoordGrid(2739, 3251), CoordGrid(2739, 3252), CoordGrid(2741, 3250), CoordGrid(2754, 3250), CoordGrid(2753, 3249),
            CoordGrid(2753, 3232), CoordGrid(2748, 3227), CoordGrid(2748, 3217), CoordGrid(2746, 3215), CoordGrid(2743, 3215),
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_rowboat_port_khazard_core",
        CoordGrid(2702, 3151),
        flavour = listOf(
            "The boat has been abandoned, but otherwise seems to be completely functional. You note this down in your charts.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_rock_strait_of_khazard_core",
        CoordGrid(2720, 3103),
        flavour = listOf("You chart the rock formation whilst wondering how long it will last being eroded by these seas."),
    )
    spot(
        "dbrow.sailing_charting_generic_sign_strait_of_khazard_core",
        CoordGrid(2681, 3134),
        flavour = listOf(
            "You make a note of the contents and location of the sign. Most of the notice lists offenses for which you can be sent " +
                "to the Fight Arena. The sign also thanks you for sailing carefully.",
        ),
    )
    spot(
        "dbrow.sailing_charting_spyglass_two_towers_core",
        CoordGrid(2664, 3219),
        marker = true,
        view = listOf(
            shot(0, true, 2662, 3227, 1000, 232, 100), shot(0, false, 2651, 3218, 500, 232, 100), shot(4, true, 2662, 3227, 1000, 10, 20),
            shot(4, false, 2651, 3218, 500, 1, 2), shot(5, true, 2662, 3227, 2500, 10, 5), shot(5, false, 2651, 3218, 1500, 1, 2),
            shot(16, true, 2662, 3227, 1000, 10, 5), shot(16, false, 2669, 3238, 250, 2, 5),
        ),
        fadeOut = 27,
    )
    spot(
        "dbrow.sailing_charting_current_duck_strait_of_khazard_core",
        CoordGrid(2664, 3172),
        location2 = CoordGrid(2640, 3095),
        marker = true,
        route = listOf(
            CoordGrid(2658, 3175), CoordGrid(2658, 3181), CoordGrid(2652, 3181), CoordGrid(2652, 3177), CoordGrid(2644, 3177),
            CoordGrid(2642, 3179), CoordGrid(2642, 3190), CoordGrid(2658, 3190), CoordGrid(2659, 3191), CoordGrid(2659, 3200),
            CoordGrid(2667, 3192), CoordGrid(2674, 3192), CoordGrid(2683, 3183), CoordGrid(2687, 3183), CoordGrid(2687, 3169),
            CoordGrid(2697, 3159), CoordGrid(2698, 3159), CoordGrid(2692, 3153), CoordGrid(2692, 3146), CoordGrid(2688, 3142),
            CoordGrid(2688, 3137), CoordGrid(2682, 3131), CoordGrid(2682, 3130), CoordGrid(2675, 3123), CoordGrid(2675, 3122),
            CoordGrid(2673, 3120), CoordGrid(2653, 3120), CoordGrid(2642, 3109), CoordGrid(2641, 3109), CoordGrid(2640, 3108),
            CoordGrid(2640, 3095),
        ),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_smuggled_rum_core",
        CoordGrid(2994, 3134),
        drink = "almost smuggled rum",
        drinkLines = listOf("You feel slightly reinvigorated...", "... and slightly dizzy too."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_sorodamin_bru_core",
        CoordGrid(3277, 3135),
        drink = "sorodamin's bru",
        drinkLines = listOf("The bru tastes foul. It makes your stomach feel holey."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_marrow_wine_core",
        CoordGrid(2869, 3378),
        drink = "potterington's marrow wine",
        drinkLines = listOf("The wine makes your head spin with thoughts of fields full of giant crops."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_slug_balm_core",
        CoordGrid(2674, 3103),
        drink = "slug's mind balm",
        drinkLines = listOf("The balm makes you feel odd..."),
    )
    spot(
        "dbrow.sailing_charting_weather_troll_rimmington_strait_core",
        CoordGrid(2912, 3213),
        location2 = CoordGrid(2840, 3315),
        clockwise = true,
    )
    spot(
        "dbrow.sailing_charting_weather_troll_strait_of_khazard_core",
        CoordGrid(2656, 3195),
        location2 = CoordGrid(2742, 3100),
        clockwise = false,
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_mudskipper_sound_core",
        CoordGrid(2979, 3085),
        guide = 1,
        riddle = listOf(
            "I'd like to try making some of your land food. Can you tell me the raw ingredients and containers I need to make an " +
                "apple pie? Don't worry about water. I have plenty of that.",
            "This puzzle has three answers and you'll need to tell me all of them.",
        ),
        answers = listOf(listOf("obj.pot_flour"), listOf("obj.cooking_apple"), listOf("obj.piedish")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_catherby_bay_core",
        CoordGrid(2873, 3397),
        guide = 3,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. I've " +
                "removed all the vowels from what I'm looking for: RNMDH LMNDBR N ZCHNB DY.",
            "This puzzle has two answers and you'll need to tell me both of them.",
        ),
        answers = listOf(listOf("obj.bronze_chainbody"), listOf("obj.iron_med_helm", "obj.rune_med_helm")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_strait_of_khazard_core",
        CoordGrid(2757, 3138),
        guide = 4,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Give Bess a face bed by mistake and get some kernels.",
            "This puzzle just has the one answer, but you'll need to tell me the quantity as well as the item.",
        ),
        answers = listOf(listOf("obj.cabbage_seed")),
        counts = listOf(5),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_red_reef_core",
        CoordGrid(2788, 2548),
        guide = 5,
        riddle = listOf(
            "I'd like to try getting into farming like you do on land. Can you tell me what you need to pay farmers to look after a " +
                "pineapple plant for you?",
            "This puzzle just has the one answer, but you'll need to tell me the quantity as well as the item.",
        ),
        answers = listOf(listOf("obj.watermelon")),
        counts = listOf(10),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_barracuda_hq_core",
        CoordGrid(2276, 2598),
        guide = 1,
        riddle = listOf(
            "I'd like to try getting into herblore. Can you tell me what ingredients and containers I need to make a fishing mix? " +
                "Don't worry about water. I have plenty of that.",
            "This puzzle has four answers and you'll need to tell me all of them.",
        ),
        answers = listOf(
            listOf("obj.vial_empty"), listOf("obj.snape_grass"), listOf("obj.avantoe", "obj.unidentified_avantoe"),
            listOf("obj.brut_caviar"),
        ),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_arrow_passage_core",
        CoordGrid(2917, 2765),
        guide = 2,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. I've " +
                "removed all the vowels from what I'm looking for: NFNS HDHR RLND RPTN.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.harralandervial")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_turtle_belt_core",
        CoordGrid(3014, 2556),
        guide = 3,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Agree after daddy offers a fruit.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.papaya")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_great_conch_core",
        CoordGrid(3282, 2445),
        guide = 4,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Dust inside miasma she sees.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(
            listOf("obj.ashes", "obj.fiendish_ashes", "obj.vile_ashes", "obj.malicious_ashes", "obj.abyssal_ashes", "obj.infernal_ashes"),
        ),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_rainbow_reef_core",
        CoordGrid(2256, 2312),
        guide = 5,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. I've " +
                "removed all the vowels from what I'm looking for: BC KTFS PNDR WSL MYL.",
            "This puzzle has two answers and you'll need to tell me both of them.",
        ),
        answers = listOf(listOf("obj.mort_slimey_eel"), listOf("obj.ics_little_sap_bucket")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_anglerfishs_light_core",
        CoordGrid(2766, 2382),
        guide = 1,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Primarily, boats and rowers like excluding yachts almost narrowly.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.barley")),
    )
    spot("dbrow.sailing_charting_weather_troll_the_skullhorde_core", CoordGrid(2542, 2541), location2 = CoordGrid(2732, 2641))
    spot(
        "dbrow.sailing_charting_weather_troll_barracuda_belt_core",
        CoordGrid(2082, 2590),
        location2 = CoordGrid(2154, 2440),
        clockwise = false,
    )
    spot(
        "dbrow.sailing_charting_weather_troll_arrow_passage_core",
        CoordGrid(2903, 2698),
        location2 = CoordGrid(2869, 2805),
        clockwise = true,
    )
    spot(
        "dbrow.sailing_charting_weather_troll_storm_tempor_core",
        CoordGrid(2979, 2905),
        location2 = CoordGrid(3058, 2866),
        clockwise = false,
    )
    spot(
        "dbrow.sailing_charting_weather_troll_great_conch_core",
        CoordGrid(3321, 2327),
        location2 = CoordGrid(3177, 2456),
        clockwise = false,
    )
    spot("dbrow.sailing_charting_weather_troll_anglerfishs_light_core", CoordGrid(2864, 2311), location2 = CoordGrid(2789, 2193))
}

internal fun ChartingSpotRows.spots3() {
    spot(
        "dbrow.sailing_charting_drink_crate_spinners_gasp_core",
        CoordGrid(2677, 2654),
        drink = "spinner's last gasp",
        drinkLines = listOf(
            "It turns out drinking something with a picture of a pest on it was a bad idea.",
            "You feel awful.",
            "You have been poisoned!",
        ),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_barracuda_brew_core",
        CoordGrid(2282, 2506),
        drink = "barracuda brew",
        drinkLines = listOf("The drink is so refreshing, it hits you like a wave."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_banana_daiquiri_core",
        CoordGrid(2816, 2733),
        drink = "banana daiquiri",
        drinkLines = listOf("You feel a little green."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_kharazi_cooler_core",
        CoordGrid(2888, 2857),
        drink = "kharazi cooler",
        drinkLines = listOf("You feel so relaxed! It's like you're never going to move again."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_dognose_draught_core",
        CoordGrid(3046, 2665),
        drink = "dognose draught",
        drinkLines = listOf("You can suddenly smell colours and see sounds."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_way_home_core",
        CoordGrid(3098, 2458),
        drink = "the way home",
        drinkLines = listOf("You feel tired..."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_platinum_rum_core",
        CoordGrid(2205, 2303),
        drink = "platinum rum",
        drinkLines = listOf(
            "Consuming the drink sends out a call to the far corners of the world...",
            "As you go to move, a dwarf appears...",
        ),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_light_dark_core",
        CoordGrid(2840, 2280),
        drink = "light in the dark",
        drinkLines = listOf("Your heart burns, badly."),
    )
    spot(
        "dbrow.sailing_charting_current_duck_the_simian_sea_core",
        CoordGrid(2691, 2703),
        location2 = CoordGrid(2807, 2700),
        marker = true,
        route = listOf(
            CoordGrid(2693, 2700), CoordGrid(2697, 2696), CoordGrid(2702, 2696), CoordGrid(2707, 2691), CoordGrid(2709, 2691),
            CoordGrid(2710, 2690), CoordGrid(2719, 2690), CoordGrid(2720, 2689), CoordGrid(2722, 2689), CoordGrid(2720, 2689),
            CoordGrid(2721, 2688), CoordGrid(2738, 2688), CoordGrid(2741, 2685), CoordGrid(2749, 2685), CoordGrid(2751, 2687),
            CoordGrid(2763, 2687), CoordGrid(2767, 2683), CoordGrid(2780, 2683), CoordGrid(2782, 2685), CoordGrid(2787, 2685),
            CoordGrid(2789, 2687), CoordGrid(2803, 2687), CoordGrid(2804, 2686), CoordGrid(2813, 2686), CoordGrid(2817, 2690),
            CoordGrid(2814, 2693), CoordGrid(2814, 2696), CoordGrid(2810, 2700), CoordGrid(2807, 2700),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_pest_island_core",
        CoordGrid(2665, 2560),
        location2 = CoordGrid(2654, 2610),
        marker = true,
        route = listOf(
            CoordGrid(2665, 2556), CoordGrid(2660, 2551), CoordGrid(2656, 2551), CoordGrid(2651, 2556), CoordGrid(2645, 2556),
            CoordGrid(2642, 2559), CoordGrid(2635, 2559), CoordGrid(2631, 2555), CoordGrid(2631, 2551), CoordGrid(2624, 2558),
            CoordGrid(2624, 2560), CoordGrid(2620, 2564), CoordGrid(2620, 2572), CoordGrid(2622, 2574), CoordGrid(2622, 2587),
            CoordGrid(2619, 2590), CoordGrid(2619, 2600), CoordGrid(2622, 2603), CoordGrid(2622, 2610), CoordGrid(2623, 2611),
            CoordGrid(2623, 2619), CoordGrid(2626, 2622), CoordGrid(2626, 2624), CoordGrid(2630, 2620), CoordGrid(2635, 2620),
            CoordGrid(2637, 2622), CoordGrid(2637, 2627), CoordGrid(2642, 2622), CoordGrid(2647, 2622), CoordGrid(2648, 2621),
            CoordGrid(2654, 2621), CoordGrid(2654, 2610),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_kharazi_strait_core",
        CoordGrid(2767, 2895),
        location2 = CoordGrid(2764, 2994),
        marker = true,
        route = listOf(
            CoordGrid(2763, 2898), CoordGrid(2762, 2899), CoordGrid(2762, 2908), CoordGrid(2757, 2913), CoordGrid(2754, 2913),
            CoordGrid(2752, 2915), CoordGrid(2752, 2919), CoordGrid(2758, 2925), CoordGrid(2758, 2928), CoordGrid(2754, 2932),
            CoordGrid(2754, 2933), CoordGrid(2753, 2934), CoordGrid(2753, 2942), CoordGrid(2748, 2947), CoordGrid(2748, 2949),
            CoordGrid(2749, 2950), CoordGrid(2749, 2957), CoordGrid(2750, 2956), CoordGrid(2753, 2956), CoordGrid(2755, 2958),
            CoordGrid(2755, 2960), CoordGrid(2749, 2966), CoordGrid(2749, 2980), CoordGrid(2751, 2982), CoordGrid(2751, 2989),
            CoordGrid(2757, 2995), CoordGrid(2758, 2995), CoordGrid(2759, 2994), CoordGrid(2764, 2994),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_red_reef_core",
        CoordGrid(2902, 2548),
        location2 = CoordGrid(2906, 2494),
        marker = true,
        route = listOf(
            CoordGrid(2901, 2551), CoordGrid(2895, 2557), CoordGrid(2895, 2558), CoordGrid(2893, 2556), CoordGrid(2885, 2556),
            CoordGrid(2874, 2545), CoordGrid(2874, 2543), CoordGrid(2881, 2536), CoordGrid(2881, 2528), CoordGrid(2892, 2517),
            CoordGrid(2892, 2515), CoordGrid(2895, 2518), CoordGrid(2906, 2518), CoordGrid(2911, 2523), CoordGrid(2911, 2526),
            CoordGrid(2912, 2525), CoordGrid(2917, 2525), CoordGrid(2930, 2512), CoordGrid(2930, 2511), CoordGrid(2938, 2503),
            CoordGrid(2932, 2497), CoordGrid(2922, 2497), CoordGrid(2916, 2491), CoordGrid(2910, 2491), CoordGrid(2907, 2494),
            CoordGrid(2906, 2494),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_storm_tempor_core",
        CoordGrid(3001, 2847),
        location2 = CoordGrid(3058, 2833),
        marker = true,
        route = listOf(
            CoordGrid(2997, 2848), CoordGrid(2992, 2853), CoordGrid(2990, 2853), CoordGrid(2986, 2857), CoordGrid(3027, 2816),
            CoordGrid(3027, 2814), CoordGrid(3031, 2814), CoordGrid(3033, 2812), CoordGrid(3043, 2812), CoordGrid(3045, 2814),
            CoordGrid(3058, 2814), CoordGrid(3058, 2813), CoordGrid(3058, 2833),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_great_conch_core",
        CoordGrid(3204, 2367),
        location2 = CoordGrid(3279, 2398),
        marker = true,
        route = listOf(
            CoordGrid(3208, 2363), CoordGrid(3216, 2355), CoordGrid(3217, 2355), CoordGrid(3235, 2337), CoordGrid(3249, 2337),
            CoordGrid(3255, 2331), CoordGrid(3255, 2316), CoordGrid(3259, 2312), CoordGrid(3259, 2307), CoordGrid(3264, 2302),
            CoordGrid(3272, 2302), CoordGrid(3278, 2308), CoordGrid(3296, 2308), CoordGrid(3307, 2319), CoordGrid(3310, 2319),
            CoordGrid(3312, 2321), CoordGrid(3323, 2321), CoordGrid(3330, 2328), CoordGrid(3331, 2328), CoordGrid(3319, 2340),
            CoordGrid(3319, 2341), CoordGrid(3307, 2353), CoordGrid(3306, 2353), CoordGrid(3294, 2365), CoordGrid(3294, 2369),
            CoordGrid(3280, 2383), CoordGrid(3280, 2386), CoordGrid(3279, 2387), CoordGrid(3279, 2398),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_rainbow_reef_core",
        CoordGrid(2335, 2286),
        location2 = CoordGrid(2330, 2285),
        marker = true,
        route = listOf(
            CoordGrid(2330, 2285), CoordGrid(2325, 2280), CoordGrid(2324, 2280), CoordGrid(2318, 2274), CoordGrid(2318, 2273),
            CoordGrid(2320, 2271), CoordGrid(2320, 2267), CoordGrid(2327, 2260), CoordGrid(2327, 2257), CoordGrid(2329, 2255),
            CoordGrid(2334, 2255), CoordGrid(2337, 2258), CoordGrid(2343, 2258), CoordGrid(2348, 2263), CoordGrid(2348, 2277),
            CoordGrid(2340, 2285), CoordGrid(2330, 2285),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_the_lonely_sea_core",
        CoordGrid(2624, 2415),
        location2 = CoordGrid(2534, 2515),
        marker = true,
        route = listOf(
            CoordGrid(2623, 2409), CoordGrid(2624, 2408), CoordGrid(2624, 2399), CoordGrid(2617, 2392), CoordGrid(2617, 2387),
            CoordGrid(2614, 2384), CoordGrid(2611, 2384), CoordGrid(2605, 2390), CoordGrid(2601, 2390), CoordGrid(2591, 2400),
            CoordGrid(2591, 2401), CoordGrid(2584, 2408), CoordGrid(2580, 2408), CoordGrid(2572, 2416), CoordGrid(2572, 2418),
            CoordGrid(2563, 2427), CoordGrid(2562, 2427), CoordGrid(2556, 2433), CoordGrid(2556, 2444), CoordGrid(2549, 2451),
            CoordGrid(2549, 2458), CoordGrid(2547, 2460), CoordGrid(2547, 2477), CoordGrid(2544, 2480), CoordGrid(2544, 2493),
            CoordGrid(2542, 2495), CoordGrid(2542, 2504), CoordGrid(2538, 2508), CoordGrid(2534, 2508), CoordGrid(2534, 2515),
        ),
    )
    spot(
        "dbrow.sailing_charting_spyglass_void_knights_core",
        CoordGrid(2654, 2682),
        marker = true,
        view = listOf(
            shot(0, true, 2656, 2679, 1500, 232, 100), shot(0, false, 2638, 2657, 500, 232, 100), shot(4, true, 2656, 2679, 1500, 10, 20),
            shot(4, false, 2638, 2657, 500, 1, 2), shot(8, true, 2656, 2679, 1500, 10, 20), shot(8, false, 2644, 2646, 500, 1, 2),
            shot(14, true, 2656, 2679, 1500, 10, 20), shot(14, false, 2657, 2649, 500, 1, 2),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_spyglass_monkey_temple_core",
        CoordGrid(2828, 2785),
        marker = true,
        view = listOf(
            shot(0, true, 2819, 2784, 2000, 232, 100), shot(0, false, 2808, 2779, 750, 232, 100), shot(4, true, 2819, 2784, 2000, 10, 20),
            shot(4, false, 2808, 2779, 750, 1, 2), shot(8, true, 2819, 2784, 2000, 10, 20), shot(8, false, 2808, 2791, 750, 1, 2),
        ),
        fadeOut = 19,
    )
    spot(
        "dbrow.sailing_charting_spyglass_kharazi_cave_core",
        CoordGrid(2945, 2878),
        marker = true,
        view = listOf(
            shot(0, true, 2943, 2884, 1500, 232, 100), shot(0, false, 2944, 2892, 500, 232, 100), shot(4, true, 2943, 2884, 1500, 10, 20),
            shot(4, false, 2944, 2892, 500, 1, 2), shot(8, false, 2950, 2900, 1000, 1, 2),
        ),
        fadeOut = 14,
    )
    spot(
        "dbrow.sailing_charting_spyglass_dognose_island_core",
        CoordGrid(3050, 2656),
        marker = true,
        view = listOf(
            shot(0, true, 3050, 2656, 1500, 232, 100), shot(0, false, 3049, 2670, 250, 232, 100), shot(4, true, 3050, 2656, 1500, 10, 20),
            shot(4, false, 3049, 2670, 250, 1, 2), shot(8, true, 3050, 2656, 1500, 10, 20), shot(8, false, 3024, 2647, 250, 1, 2),
            shot(19, true, 3050, 2656, 1500, 10, 20), shot(19, false, 3049, 2629, 250, 1, 2), shot(30, true, 3050, 2656, 1500, 10, 20),
            shot(30, false, 3074, 2639, 250, 1, 2),
        ),
        fadeOut = 41,
    )
    spot(
        "dbrow.sailing_charting_spyglass_unkah_ship_core",
        CoordGrid(3144, 2854),
        marker = true,
        view = listOf(
            shot(0, true, 3146, 2851, 1000, 232, 100), shot(0, false, 3134, 2839, 500, 232, 100), shot(4, true, 3146, 2851, 1000, 10, 20),
            shot(4, false, 3134, 2839, 500, 1, 2), shot(8, true, 3146, 2851, 1000, 10, 20), shot(8, false, 3148, 2840, 250, 1, 2),
            shot(19, true, 3146, 2851, 1000, 10, 20), shot(19, false, 3165, 2843, 250, 1, 2),
        ),
        fadeOut = 30,
    )
    spot(
        "dbrow.sailing_charting_spyglass_tortugan_village_core",
        CoordGrid(3187, 2430),
        marker = true,
        view = listOf(
            shot(0, true, 3182, 2424, 1500, 232, 100), shot(0, false, 3182, 2405, 500, 232, 100), shot(4, true, 3182, 2424, 1500, 10, 20),
            shot(4, false, 3182, 2405, 500, 1, 2), shot(8, true, 3182, 2424, 1500, 10, 20), shot(8, false, 3165, 2410, 500, 1, 2),
            shot(19, true, 3182, 2424, 1500, 10, 20), shot(19, false, 3157, 2420, 500, 1, 2),
        ),
        fadeOut = 30,
    )
    spot(
        "dbrow.sailing_charting_spyglass_conch_mountain_core",
        CoordGrid(3154, 2548),
        marker = true,
        view = listOf(
            shot(0, true, 3151, 2545, 1000, 232, 100), shot(0, false, 3139, 2535, 250, 232, 100), shot(4, true, 3151, 2545, 1000, 10, 20),
            shot(4, false, 3139, 2535, 250, 1, 2), shot(8, true, 3151, 2545, 1500, 10, 20), shot(8, false, 3130, 2528, 500, 1, 2),
        ),
        fadeOut = 19,
    )
    spot(
        "dbrow.sailing_charting_spyglass_anglerfishs_lighthouse_core",
        CoordGrid(2895, 2326),
        marker = true,
        view = listOf(
            shot(0, true, 2890, 2325, 1500, 232, 100), shot(0, false, 2873, 2323, 500, 232, 100), shot(4, true, 2890, 2325, 1500, 10, 20),
            shot(4, false, 2873, 2323, 500, 1, 2), shot(8, true, 2890, 2325, 2500, 10, 20), shot(8, false, 2869, 2323, 1500, 1, 2),
            shot(14, true, 2890, 2325, 3500, 10, 20), shot(14, false, 2871, 2323, 2500, 1, 2),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_generic_atoll_cape_core",
        CoordGrid(2681, 2714),
        flavour = listOf(
            "Someone appears to have tied a cape to a stick to make a flag. You appreciate the effort and decide to mark it on your map.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_banana_boat_core",
        CoordGrid(2693, 2793),
        flavour = listOf(
            "Some unfortunate trader carrying a small shipment of bananas seems to have caught the attention of the locals. You mark " +
                "a banana trader exclusion zone on your map.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_dead_shifter_core",
        CoordGrid(2804, 2460),
        flavour = listOf(
            "You mark how far this shifter made it on your map. It is concerning that anything could get this far on the Void " +
                "Knights' watch.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_pest_shipwreck_core",
        CoordGrid(2587, 2593),
        flavour = listOf(
            "This ship seems to have been torn to shreds by ravagers and ignited by torchers. Various pest corpses litter the wreck.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_barracuda_rope_core",
        CoordGrid(2149, 2615),
        flavour = listOf("You make a note in your sailing log about the strength of the Barracuda rope."),
    )
    spot(
        "dbrow.sailing_charting_generic_barracuda_portion_core",
        CoordGrid(2281, 2447),
        flavour = listOf("You shudder to think what monstrosity could have removed such a large portion of this ship."),
    )
}

internal fun ChartingSpotRows.spots4() {
    spot(
        "dbrow.sailing_charting_generic_glider_kharazi_strait_core",
        CoordGrid(2781, 2815),
        flavour = listOf(
            "You note the position of the crashed glider in your charts. From what you can tell, the glider crashed because the " +
                "pilot attempted vertical takeoff.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_sea_monkeys_core",
        CoordGrid(2881, 2750),
        flavour = listOf("You make a note of the high number of tiny shrimp present here."),
    )
    spot(
        "dbrow.sailing_charting_generic_map_bottle_core",
        CoordGrid(2798, 2891),
        flavour = listOf(
            "You find a map in the bottle that looks like it has been drawn by a very artistically challenged child. You lower your " +
                "standards and copy it into your charts anyway.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_rapidless_rapid_core",
        CoordGrid(2843, 2837),
        flavour = listOf(
            "Whilst the rapids swirl ominously, they don't appear to affect the currents of the water. You note down this anomaly in " +
                "your charts.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_treasure_chest_core",
        CoordGrid(3075, 2601),
        flavour = listOf("There is nothing in the chest except for remarkably preserved sea charts for the local area. You copy them."),
    )
    spot(
        "dbrow.sailing_charting_generic_crab_statue_core",
        CoordGrid(2066, 2608),
        flavour = listOf("The statue inscription describes the figure as Carcinister, ruler of all crabs."),
    )
    spot(
        "dbrow.sailing_charting_generic_desert_trout_core",
        CoordGrid(3033, 2796),
        flavour = listOf("The evidence of the storm tearing this ship apart is clear from a glance. You note its location down."),
    )
    spot(
        "dbrow.sailing_charting_generic_lightning_rod_core",
        CoordGrid(3065, 2885),
        flavour = listOf("The rod hums with electric power. You wonder who put this here, and note it down in your charts."),
    )
    spot(
        "dbrow.sailing_charting_generic_minor_conch_core",
        CoordGrid(3284, 2514),
        flavour = listOf("You note down the location of the beautiful shell."),
    )
    spot(
        "dbrow.sailing_charting_generic_crab_apple_core",
        CoordGrid(3216, 2466),
        flavour = listOf(
            "The fruit on this tree seem to be infested with some sort of crustaceans, some of which scuttle away whilst you are " +
                "updating your charts.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_gnome_ball_core",
        CoordGrid(2336, 2267),
        flavour = listOf("You note that the inscription on the ball suggests its name is Gnome."),
    )
    spot(
        "dbrow.sailing_charting_generic_edge_boat_core",
        CoordGrid(2334, 2118),
        flavour = listOf("The boat has been abandoned, but shows only a few signs of damage. You note this down in your charts."),
    )
    spot(
        "dbrow.sailing_charting_generic_dragon_scales_core",
        CoordGrid(2634, 2392),
        flavour = listOf("You have absolutely no idea what these are doing here, but you note them down anyway."),
    )
    spot(
        "dbrow.sailing_charting_generic_large_light_core",
        CoordGrid(2719, 2296),
        flavour = listOf("The light sways ominously. You really don't want to find out what it is attached to. You note the location."),
    )
    spot(
        "dbrow.sailing_charting_weather_troll_gutanoth_bay_core",
        CoordGrid(2638, 3009),
        location2 = CoordGrid(2618, 2879),
        clockwise = true,
    )
    spot("dbrow.sailing_charting_weather_troll_breakbone_strait_core", CoordGrid(2335, 2921), location2 = CoordGrid(2473, 2725))
    spot("dbrow.sailing_charting_weather_troll_soul_bay_core", CoordGrid(2140, 2806), location2 = CoordGrid(2021, 2681), clockwise = true)
    spot("dbrow.sailing_charting_weather_troll_zul_egil_core", CoordGrid(2149, 3068), location2 = CoordGrid(2253, 2987))
    spot(
        "dbrow.sailing_charting_spyglass_ogre_island_core",
        CoordGrid(2597, 3027),
        marker = true,
        view = listOf(
            shot(0, true, 2587, 3028, 1500, 232, 100), shot(0, false, 2577, 3016, 250, 232, 100), shot(4, true, 2587, 3028, 1500, 10, 20),
            shot(4, false, 2577, 3016, 250, 1, 2), shot(8, true, 2587, 3028, 1500, 10, 20), shot(8, false, 2574, 3027, 500, 1, 2),
            shot(14, true, 2587, 3028, 1500, 10, 20), shot(14, false, 2574, 3035, 750, 1, 2),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_spyglass_cove_throne_core",
        CoordGrid(2605, 2867),
        marker = true,
        view = listOf(
            shot(0, true, 2597, 2866, 1500, 232, 100), shot(0, false, 2586, 2860, 250, 232, 100), shot(4, true, 2597, 2866, 1500, 10, 20),
            shot(4, false, 2586, 2860, 250, 1, 2), shot(8, true, 2597, 2866, 2000, 10, 20), shot(8, false, 2586, 2867, 250, 1, 2),
        ),
        fadeOut = 14,
    )
    spot(
        "dbrow.sailing_charting_spyglass_myths_guild_core",
        CoordGrid(2429, 2852),
        marker = true,
        view = listOf(
            shot(0, true, 2436, 2852, 4500, 232, 100), shot(0, false, 2447, 2859, 1500, 232, 100), shot(4, true, 2436, 2852, 4500, 10, 20),
            shot(4, false, 2447, 2859, 1500, 1, 2), shot(8, true, 2436, 2852, 4000, 10, 20), shot(8, false, 2448, 2849, 1000, 1, 2),
            shot(19, true, 2436, 2852, 3500, 10, 20), shot(19, false, 2446, 2828, 500, 1, 2),
        ),
        fadeOut = 30,
    )
    spot(
        "dbrow.sailing_charting_spyglass_cape_soul_island_core",
        CoordGrid(2342, 2768),
        marker = true,
        view = listOf(
            shot(0, true, 2342, 2768, 1500, 232, 100), shot(0, false, 2345, 2782, 250, 232, 100), shot(4, true, 2342, 2768, 1500, 10, 20),
            shot(4, false, 2345, 2782, 250, 1, 2), shot(8, true, 2342, 2768, 1500, 10, 20), shot(24, true, 2342, 2768, 1500, 10, 20),
            shot(24, false, 2340, 2759, 250, 1, 2), shot(40, true, 2342, 2768, 1500, 10, 20), shot(40, false, 2316, 2779, 250, 2, 5),
        ),
        fadeOut = 56,
    )
    spot(
        "dbrow.sailing_charting_spyglass_toad_ponds_core",
        CoordGrid(2399, 3027),
        marker = true,
        view = listOf(
            shot(0, true, 2399, 3032, 1500, 232, 100), shot(0, false, 2398, 3043, 250, 232, 100), shot(4, true, 2399, 3032, 1500, 10, 20),
            shot(4, false, 2398, 3043, 250, 1, 2), shot(8, true, 2399, 3032, 1500, 10, 20), shot(8, false, 2395, 3051, 250, 1, 2),
        ),
        fadeOut = 14,
    )
    spot(
        "dbrow.sailing_charting_spyglass_ruined_tower_core",
        CoordGrid(2128, 2983),
        marker = true,
        view = listOf(
            shot(0, true, 2128, 2982, 1500, 232, 100), shot(0, false, 2135, 2996, 100, 232, 100), shot(4, true, 2128, 2982, 1500, 10, 20),
            shot(4, false, 2135, 2996, 100, 1, 2), shot(8, true, 2128, 2982, 1500, 10, 20), shot(8, false, 2135, 2996, 300, 1, 2),
            shot(14, true, 2128, 2982, 1500, 10, 20), shot(14, false, 2135, 2996, 500, 1, 2),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_spyglass_zul_andra_core",
        CoordGrid(2199, 3036),
        marker = true,
        view = listOf(
            shot(0, true, 2202, 3042, 1500, 232, 100), shot(0, false, 2213, 3057, 250, 232, 100), shot(4, true, 2202, 3042, 1500, 10, 20),
            shot(4, false, 2213, 3057, 250, 1, 2), shot(8, true, 2202, 3042, 1500, 10, 20), shot(8, false, 2198, 3056, 250, 1, 2),
            shot(14, true, 2202, 3042, 1500, 10, 20), shot(14, false, 2192, 3055, 250, 1, 2),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_drink_crate_ogre_prayer_core",
        CoordGrid(2624, 3069),
        drink = "ogre prayer potion",
        drinkLines = listOf("You feel closer to the gods...", "... though you're not quite sure which ones."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_point_punch_core",
        CoordGrid(2691, 2940),
        drink = "get to the point punch",
        drinkLines = listOf("The punch tastes pleasant...", "... but a rumbling in your stomach suggests there may be after effects."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_ooglug_core",
        CoordGrid(2595, 2787),
        drink = "oo'glug",
        drinkLines = listOf("The drink refreshes you, although it doesn't taste like you were actually supposed to drink it."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_myths_mixer_core",
        CoordGrid(2556, 2664),
        drink = "myths mighty mixer",
        drinkLines = listOf("The drink is delicious, but fiery!", "A little too fiery... It burns your insides!"),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_goldless_ale_core",
        CoordGrid(2334, 2781),
        drink = "goldless asgoldian ale",
        drinkLines = listOf(
            "The drink tastes like it's missing something. Pure disappointment.",
            "Whilst you were enjoying a refreshing drink, someone stole some money from your pockets.",
        ),
    )
}

internal fun ChartingSpotRows.spots5() {
    spot(
        "dbrow.sailing_charting_drink_crate_destructors_cocktail_core",
        CoordGrid(2318, 2966),
        drink = "destructor's cocktail",
        drinkLines = listOf("The Avatar of Destruction smites you."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_zogres_kiss_core",
        CoordGrid(2476, 2969),
        drink = "zogre's sloppy kisses",
        drinkLines = listOf("The drink is extremely... wet.", "You have been poisoned!", "You have become diseased!"),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_creators_cocktail_core",
        CoordGrid(2086, 2882),
        drink = "creator's cocktail",
        drinkLines = listOf("The Avatar of Creation smites you."),
    )
    spot("dbrow.sailing_charting_drink_crate_soul_bottle_core", CoordGrid(2221, 2765))
    spot(
        "dbrow.sailing_charting_drink_crate_zul_rye_core",
        CoordGrid(2279, 3036),
        drink = "zul-rye beer",
        drinkLines = listOf(
            "Every synapse in your brain screams that you should not have put what you just did in your mouth.",
            "You have been poisoned by venom!",
        ),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_gutanoth_bay_core",
        CoordGrid(2676, 3035),
        guide = 2,
        riddle = listOf(
            "Tell me what item links these four things: A unicorn horn, a cut ruby, a steel bar and some gold ore.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.ii_captured_impling_4")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_ooglog_channel_core",
        CoordGrid(2529, 2829),
        guide = 3,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Fuel found by mining coral from the inside.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.coal")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_mythic_sea_core",
        CoordGrid(2446, 2784),
        guide = 4,
        riddle = listOf(
            "Tell me the items that continue this sequence: Redberries, cooked meat, compost & clay, cooking apple...",
            "This puzzle has three answers and you'll need to tell me all of them.",
        ),
        answers = listOf(listOf("obj.onion"), listOf("obj.cabbage"), listOf("obj.tomato")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_backwater_core",
        CoordGrid(2469, 3006),
        guide = 5,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Speak a misgiving to hear flora.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.kwuarm", "obj.unidentified_kwuarm")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_soul_bay_core",
        CoordGrid(2012, 2874),
        guide = 1,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Produce lives, then gets put in the ground.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.dwellberries")),
    )
    spot(
        "dbrow.sailing_charting_current_duck_feldip_gulf_core",
        CoordGrid(2645, 2974),
        location2 = CoordGrid(2749, 2971),
        marker = true,
        route = listOf(
            CoordGrid(2649, 2974), CoordGrid(2654, 2974), CoordGrid(2662, 2966), CoordGrid(2670, 2966), CoordGrid(2679, 2975),
            CoordGrid(2686, 2975), CoordGrid(2690, 2971), CoordGrid(2701, 2971), CoordGrid(2708, 2978), CoordGrid(2715, 2978),
            CoordGrid(2721, 2972), CoordGrid(2725, 2972), CoordGrid(2732, 2979), CoordGrid(2745, 2979), CoordGrid(2749, 2975),
            CoordGrid(2749, 2971),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_mythic_sea_core",
        CoordGrid(2495, 2708),
        location2 = CoordGrid(2533, 2736),
        marker = true,
        route = listOf(
            CoordGrid(2497, 2710), CoordGrid(2493, 2714), CoordGrid(2493, 2719), CoordGrid(2498, 2724), CoordGrid(2498, 2727),
            CoordGrid(2488, 2737), CoordGrid(2486, 2737), CoordGrid(2490, 2741), CoordGrid(2490, 2742), CoordGrid(2484, 2748),
            CoordGrid(2484, 2749), CoordGrid(2480, 2745), CoordGrid(2473, 2745), CoordGrid(2472, 2744), CoordGrid(2472, 2731),
            CoordGrid(2470, 2729), CoordGrid(2472, 2727), CoordGrid(2480, 2727), CoordGrid(2481, 2726), CoordGrid(2487, 2726),
            CoordGrid(2491, 2730), CoordGrid(2492, 2730), CoordGrid(2504, 2742), CoordGrid(2507, 2742), CoordGrid(2509, 2744),
            CoordGrid(2518, 2744), CoordGrid(2526, 2736), CoordGrid(2533, 2736),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_breakbone_strait_core",
        CoordGrid(2340, 2896),
        location2 = CoordGrid(2456, 2895),
        marker = true,
        route = listOf(
            CoordGrid(2337, 2894), CoordGrid(2338, 2895), CoordGrid(2354, 2895), CoordGrid(2359, 2900), CoordGrid(2365, 2900),
            CoordGrid(2371, 2894), CoordGrid(2373, 2896), CoordGrid(2373, 2901), CoordGrid(2377, 2905), CoordGrid(2381, 2905),
            CoordGrid(2379, 2903), CoordGrid(2379, 2892), CoordGrid(2384, 2897), CoordGrid(2401, 2897), CoordGrid(2408, 2904),
            CoordGrid(2408, 2906), CoordGrid(2414, 2900), CoordGrid(2418, 2900), CoordGrid(2426, 2892), CoordGrid(2427, 2892),
            CoordGrid(2435, 2900), CoordGrid(2440, 2895), CoordGrid(2456, 2895),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_soul_bay_core",
        CoordGrid(2080, 2859),
        location2 = CoordGrid(2102, 2816),
        marker = true,
        route = listOf(
            CoordGrid(2083, 2856), CoordGrid(2088, 2851), CoordGrid(2090, 2851), CoordGrid(2095, 2846), CoordGrid(2095, 2845),
            CoordGrid(2099, 2841), CoordGrid(2099, 2836), CoordGrid(2105, 2830), CoordGrid(2106, 2830), CoordGrid(2103, 2827),
            CoordGrid(2103, 2823), CoordGrid(2099, 2819), CoordGrid(2098, 2819), CoordGrid(2100, 2817), CoordGrid(2108, 2817),
            CoordGrid(2117, 2826), CoordGrid(2117, 2828), CoordGrid(2122, 2823), CoordGrid(2122, 2821), CoordGrid(2111, 2821),
            CoordGrid(2106, 2816), CoordGrid(2102, 2816),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_backwater_core",
        CoordGrid(2318, 3057),
        location2 = CoordGrid(2233, 3028),
        marker = true,
        route = listOf(
            CoordGrid(2310, 3056), CoordGrid(2308, 3054), CoordGrid(2308, 3047), CoordGrid(2311, 3044), CoordGrid(2311, 3034),
            CoordGrid(2318, 3027), CoordGrid(2318, 3023), CoordGrid(2312, 3017), CoordGrid(2307, 3017), CoordGrid(2298, 3026),
            CoordGrid(2298, 3027), CoordGrid(2305, 3034), CoordGrid(2311, 3034), CoordGrid(2318, 3027), CoordGrid(2318, 3023),
            CoordGrid(2312, 3017), CoordGrid(2307, 3017), CoordGrid(2298, 3026), CoordGrid(2298, 3027), CoordGrid(2289, 3018),
            CoordGrid(2286, 3018), CoordGrid(2282, 3014), CoordGrid(2272, 3014), CoordGrid(2264, 3022), CoordGrid(2254, 3022),
            CoordGrid(2253, 3023), CoordGrid(2237, 3023), CoordGrid(2233, 3027), CoordGrid(2233, 3028),
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_ogre_boat_core",
        CoordGrid(2633, 3039),
        flavour = listOf("This boat appears to have been constructed with a hull made from bloated toads that have since deflated."),
    )
    spot(
        "dbrow.sailing_charting_generic_feldip_ridge_core",
        CoordGrid(2695, 2981),
        flavour = listOf("You are not sure what has caused this odd shaped rock formation, but note it down on your charts all the same."),
    )
    spot(
        "dbrow.sailing_charting_generic_dead_monster_core",
        CoordGrid(2634, 2882),
        flavour = listOf("You note down the giant corpse. You shudder at the thought of meeting a live one of these."),
    )
    spot(
        "dbrow.sailing_charting_generic_abandoned_camp_core",
        CoordGrid(2476, 2707),
        flavour = listOf("Whoever left this camp left a lot of their possessions behind..."),
    )
    spot(
        "dbrow.sailing_charting_generic_soul_shipwreck_core",
        CoordGrid(2289, 2712),
        flavour = listOf(
            "There are bodies on this ship, but none of them have any clear cause of death. It's as if they died very suddenly.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_army_attire_core",
        CoordGrid(2460, 2881),
        flavour = listOf("You are not sure what a Lord Marshal is, but they sure had a snazzy uniform."),
    )
    spot(
        "dbrow.sailing_charting_generic_diseased_coral_core",
        CoordGrid(2300, 3043),
        flavour = listOf("This coral appears to have attracted some sort of disease. It looks very unwell."),
    )
    spot(
        "dbrow.sailing_charting_generic_snake_eggs_core",
        CoordGrid(1996, 2947),
        flavour = listOf("These are snake eggs. You note that there must be sea snakes active in the area."),
    )
    spot(
        "dbrow.sailing_charting_generic_large_jellyfish_core",
        CoordGrid(2089, 2797),
        flavour = listOf("This huge jellyfish is amost completely motionless... You don't think it's dead though."),
    )
    spot(
        "dbrow.sailing_charting_generic_poison_spill_core",
        CoordGrid(2165, 3030),
        flavour = listOf(
            "The poison seems to be bubbling up from below the water. A channel to the Poison Waste must have opened up down there!",
        ),
    )
    spot(
        "dbrow.sailing_charting_weather_troll_tirannwn_bight_core",
        CoordGrid(2130, 3395),
        location2 = CoordGrid(2041, 3328),
        clockwise = true,
    )
    spot(
        "dbrow.sailing_charting_weather_troll_porth_neigwl_core",
        CoordGrid(2118, 3159),
        location2 = CoordGrid(2028, 3220),
        clockwise = false,
    )
    spot(
        "dbrow.sailing_charting_current_duck_western_gate_core",
        CoordGrid(1978, 3106),
        location2 = CoordGrid(1951, 3046),
        marker = true,
        route = listOf(
            CoordGrid(1976, 3109), CoordGrid(1973, 3112), CoordGrid(1973, 3115), CoordGrid(1968, 3120), CoordGrid(1955, 3120),
            CoordGrid(1954, 3119), CoordGrid(1954, 3113), CoordGrid(1953, 3112), CoordGrid(1953, 3111), CoordGrid(1948, 3106),
            CoordGrid(1945, 3106), CoordGrid(1945, 3094), CoordGrid(1950, 3089), CoordGrid(1950, 3079), CoordGrid(1959, 3070),
            CoordGrid(1959, 3061), CoordGrid(1951, 3053), CoordGrid(1951, 3046),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_porth_neigwl_core",
        CoordGrid(2071, 3186),
        location2 = CoordGrid(2161, 3150),
        marker = true,
        route = listOf(
            CoordGrid(2074, 3189), CoordGrid(2070, 3193), CoordGrid(2070, 3195), CoordGrid(2064, 3201), CoordGrid(2064, 3204),
            CoordGrid(2060, 3208), CoordGrid(2060, 3216), CoordGrid(2061, 3217), CoordGrid(2079, 3217), CoordGrid(2086, 3210),
            CoordGrid(2089, 3210), CoordGrid(2097, 3202), CoordGrid(2097, 3201), CoordGrid(2105, 3193), CoordGrid(2105, 3191),
            CoordGrid(2118, 3178), CoordGrid(2132, 3178), CoordGrid(2139, 3171), CoordGrid(2139, 3163), CoordGrid(2144, 3158),
            CoordGrid(2147, 3158), CoordGrid(2155, 3150), CoordGrid(2161, 3150),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_tirannwn_bight_core",
        CoordGrid(2165, 3260),
        location2 = CoordGrid(2163, 3367),
        marker = true,
        route = listOf(
            CoordGrid(2164, 3262), CoordGrid(2161, 3265), CoordGrid(2161, 3268), CoordGrid(2154, 3275), CoordGrid(2151, 3275),
            CoordGrid(2149, 3277), CoordGrid(2149, 3285), CoordGrid(2152, 3288), CoordGrid(2153, 3288), CoordGrid(2152, 3289),
            CoordGrid(2152, 3299), CoordGrid(2155, 3302), CoordGrid(2166, 3302), CoordGrid(2161, 3307), CoordGrid(2161, 3315),
            CoordGrid(2153, 3323), CoordGrid(2147, 3323), CoordGrid(2140, 3330), CoordGrid(2140, 3336), CoordGrid(2146, 3342),
            CoordGrid(2146, 3346), CoordGrid(2152, 3352), CoordGrid(2152, 3359), CoordGrid(2156, 3363), CoordGrid(2156, 3366),
            CoordGrid(2157, 3367), CoordGrid(2163, 3367),
        ),
    )
}

internal fun ChartingSpotRows.spots6() {
    spot(
        "dbrow.sailing_charting_spyglass_tyras_camp_core",
        CoordGrid(2160, 3155),
        marker = true,
        view = listOf(
            shot(0, true, 2172, 3154, 1000, 232, 100), shot(0, false, 2192, 3150, 100, 232, 100), shot(4, true, 2172, 3154, 1000, 10, 20),
            shot(4, false, 2192, 3150, 100, 1, 2), shot(8, true, 2172, 3154, 1000, 10, 20), shot(8, false, 2189, 3144, 100, 1, 2),
            shot(14, true, 2172, 3154, 1000, 10, 20), shot(14, false, 2181, 3143, 100, 1, 2),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_spyglass_prifddinas_gate_core",
        CoordGrid(2163, 3318),
        marker = true,
        view = listOf(
            shot(0, true, 2162, 3328, 2000, 232, 100), shot(0, false, 2175, 3328, 100, 232, 100), shot(4, true, 2162, 3328, 2000, 10, 20),
            shot(4, false, 2175, 3328, 100, 1, 2), shot(8, true, 2162, 3328, 2000, 10, 20), shot(8, false, 2178, 3328, 100, 1, 2),
            shot(14, true, 2162, 3328, 2000, 10, 20), shot(14, false, 2181, 3328, 100, 1, 2),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_western_gate_core",
        CoordGrid(2041, 3023),
        guide = 2,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Wreck of balls scattered sunbathers in dark.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.flowers_waterfall_quest_black")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_crystal_sea_core",
        CoordGrid(1979, 3211),
        guide = 3,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Container follows spreading then comparing two rods and stores what you catch.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.butterfly_jar")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_porth_neigwl_core",
        CoordGrid(2113, 3123),
        guide = 4,
        riddle = listOf(
            "I'd like to try making some of your land drinks. Can you tell me the raw ingredients and containers I need to make two " +
                "kegs of axeman's folly? Don't worry about water. I have plenty of that.",
            "This puzzle has four answers and you'll need to tell me all of them. You'll also need to tell me the quantity of each item.",
        ),
        answers = listOf(
            listOf("obj.ale_yeast"), listOf("obj.calquat_fruit_keg_empty"), listOf("obj.barley_malt"), listOf("obj.oak_roots"),
        ),
        counts = listOf(1, 2, 2, 1),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_sapphire_sea_core",
        CoordGrid(1762, 2611),
        guide = 5,
        riddle = listOf(
            "I'd like to try getting into herblore. Can you tell me what ingredients and containers I need to make an antidote+? " +
                "Don't worry about water. I have plenty of that.",
            "This puzzle has four answers and you'll need to tell me all of them.",
        ),
        answers = listOf(
            listOf("obj.vial_empty"), listOf("obj.toadflax", "obj.unidentified_toadflax"), listOf("obj.vial_coconut_milk", "obj.coconut"),
            listOf("obj.yew_roots"),
        ),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_tirannwn_bight_core",
        CoordGrid(2120, 3345),
        guide = 1,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: The book's cooked seal god pie.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.soiled_page")),
    )
    spot(
        "dbrow.sailing_charting_generic_sharhais_purse_core",
        CoordGrid(1947, 2985),
        flavour = listOf("This is a hideously large egg case. You note it down in your charts..."),
    )
    spot(
        "dbrow.sailing_charting_generic_elven_ship_core",
        CoordGrid(1980, 3232),
        flavour = listOf(
            "It appears a crate of teleport crystals were spilled on this ship, teleporting a large section of hull away from where " +
                "it needed to be.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_halberd_poles_core",
        CoordGrid(2118, 3158),
        flavour = listOf("Port Tyras must ship in their halberd poles from elsewhere, but this barrel clearly never made it."),
    )
    spot(
        "dbrow.sailing_charting_generic_river_mine_core",
        CoordGrid(2157, 3274),
        flavour = listOf(
            "Fortunately, this mine appears to be deactivated... Probably best not to sail up the river though, as it looks to have " +
                "come from there.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_half_built_ship_core",
        CoordGrid(2026, 3669),
        flavour = listOf("Someone was trying to build a ship here, but it seems they've long since given up."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_mango_gin_core",
        CoordGrid(1993, 2972),
        drink = "captain clop's mango gin",
        drinkLines = listOf("You can't feel your legs."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_snake_gravy_core",
        CoordGrid(2008, 3261),
        drink = "slippery snake skins in possibly gravy",
        drinkLines = listOf("The drink, if you can call it that, seems to call something from the sea..."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_crystal_water_core",
        CoordGrid(2161, 3203),
        drink = "crystal clear water",
        drinkLines = listOf("The water is deeply refreshing!", "You're cured from disease."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_underground_milk_core",
        CoordGrid(2206, 3484),
        drink = "underground passteurised milk",
        drinkLines = listOf("After drinking the milk, you fail an unseen skill check."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_elven_wine_core",
        CoordGrid(2120, 3418),
        drink = "delicate elven wine",
        drinkLines = listOf("Drinking the entire bottle of wine may have been a mistake..."),
    )
    spot(
        "dbrow.sailing_charting_weather_troll_porth_gwenith_core",
        CoordGrid(2283, 3520),
        location2 = CoordGrid(2118, 3587),
        clockwise = false,
    )
    spot(
        "dbrow.sailing_charting_weather_troll_pilgrims_passage_core",
        CoordGrid(1867, 3458),
        location2 = CoordGrid(1852, 3532),
        clockwise = false,
    )
    spot(
        "dbrow.sailing_charting_weather_troll_winters_edge_core",
        CoordGrid(1817, 3965),
        location2 = CoordGrid(1866, 3826),
        flavour = listOf("You feel a gust of wind."),
        clockwise = true,
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_porth_gwenith_core",
        CoordGrid(2283, 3459),
        guide = 2,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Stick lost in a fight between straw and stupid.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.thatching_spar_dense")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_piscatoris_sea_core",
        CoordGrid(2236, 3593),
        guide = 3,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Transition is part of getting old or elderly.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.gold_ore")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_gulf_of_kourend_core",
        CoordGrid(1851, 3668),
        guide = 4,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. I've " +
                "removed all the vowels from what I'm looking for: TWML CSS HS.",
            "This puzzle just has the one answer, but you'll need to tell me the quantity as well as the item.",
        ),
        answers = listOf(listOf("obj.malicious_ashes")),
        counts = listOf(2),
    )
    spot(
        "dbrow.sailing_charting_current_duck_porth_gwenith_core",
        CoordGrid(2220, 3429),
        location2 = CoordGrid(2205, 3462),
        marker = true,
        route = listOf(
            CoordGrid(2220, 3431), CoordGrid(2227, 3438), CoordGrid(2227, 3443), CoordGrid(2235, 3451), CoordGrid(2238, 3451),
            CoordGrid(2235, 3454), CoordGrid(2235, 3468), CoordGrid(2242, 3475), CoordGrid(2242, 3480), CoordGrid(2240, 3482),
            CoordGrid(2240, 3491), CoordGrid(2238, 3489), CoordGrid(2225, 3489), CoordGrid(2222, 3492), CoordGrid(2222, 3501),
            CoordGrid(2220, 3499), CoordGrid(2201, 3499), CoordGrid(2194, 3492), CoordGrid(2194, 3485), CoordGrid(2198, 3481),
            CoordGrid(2204, 3481), CoordGrid(2197, 3488), CoordGrid(2193, 3488), CoordGrid(2178, 3473), CoordGrid(2178, 3464),
            CoordGrid(2180, 3462), CoordGrid(2205, 3462),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_pilgrims_passage_core",
        CoordGrid(1871, 3430),
        location2 = CoordGrid(1791, 3414),
        marker = true,
        route = listOf(
            CoordGrid(1870, 3434), CoordGrid(1861, 3443), CoordGrid(1860, 3443), CoordGrid(1859, 3444), CoordGrid(1837, 3444),
            CoordGrid(1824, 3431), CoordGrid(1815, 3431), CoordGrid(1813, 3433), CoordGrid(1797, 3433), CoordGrid(1792, 3438),
            CoordGrid(1792, 3442), CoordGrid(1793, 3443), CoordGrid(1793, 3451), CoordGrid(1786, 3444), CoordGrid(1786, 3442),
            CoordGrid(1785, 3441), CoordGrid(1785, 3431), CoordGrid(1784, 3430), CoordGrid(1784, 3421), CoordGrid(1791, 3414),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_gulf_of_kourend_core",
        CoordGrid(1813, 3664),
        location2 = CoordGrid(1831, 3697),
        marker = true,
        route = listOf(
            CoordGrid(1813, 3661), CoordGrid(1809, 3657), CoordGrid(1809, 3656), CoordGrid(1814, 3651), CoordGrid(1814, 3645),
            CoordGrid(1816, 3643), CoordGrid(1816, 3632), CoordGrid(1820, 3628), CoordGrid(1820, 3619), CoordGrid(1822, 3617),
            CoordGrid(1822, 3609), CoordGrid(1823, 3608), CoordGrid(1823, 3595), CoordGrid(1821, 3597), CoordGrid(1821, 3609),
            CoordGrid(1825, 3613), CoordGrid(1825, 3622), CoordGrid(1824, 3623), CoordGrid(1824, 3637), CoordGrid(1828, 3641),
            CoordGrid(1828, 3648), CoordGrid(1833, 3653), CoordGrid(1834, 3653), CoordGrid(1838, 3657), CoordGrid(1838, 3664),
            CoordGrid(1843, 3669), CoordGrid(1846, 3669), CoordGrid(1856, 3679), CoordGrid(1856, 3680), CoordGrid(1853, 3683),
            CoordGrid(1853, 3694), CoordGrid(1850, 3697), CoordGrid(1850, 3706), CoordGrid(1846, 3702), CoordGrid(1839, 3702),
            CoordGrid(1834, 3697), CoordGrid(1831, 3697),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_winters_edge_core",
        CoordGrid(1866, 3911),
        location2 = CoordGrid(2054, 3889),
        marker = true,
        route = listOf(
            CoordGrid(1866, 3914), CoordGrid(1875, 3923), CoordGrid(1876, 3923), CoordGrid(1885, 3932), CoordGrid(1892, 3925),
            CoordGrid(1905, 3925), CoordGrid(1912, 3932), CoordGrid(1925, 3932), CoordGrid(1935, 3922), CoordGrid(1946, 3922),
            CoordGrid(1960, 3908), CoordGrid(1985, 3908), CoordGrid(1992, 3901), CoordGrid(2005, 3901), CoordGrid(2010, 3906),
            CoordGrid(2026, 3906), CoordGrid(2035, 3897), CoordGrid(2044, 3897), CoordGrid(2052, 3889), CoordGrid(2054, 3889),
        ),
    )
    spot(
        "dbrow.sailing_charting_spyglass_fishing_colony_core",
        CoordGrid(2303, 3700),
        marker = true,
        view = listOf(
            shot(0, true, 2313, 3699, 1000, 232, 100), shot(0, false, 2335, 3699, 100, 232, 100), shot(4, true, 2313, 3699, 1000, 10, 20),
            shot(4, false, 2335, 3699, 100, 1, 2), shot(8, true, 2313, 3699, 1000, 10, 20), shot(8, false, 2328, 3679, 100, 1, 2),
            shot(14, true, 2313, 3699, 1000, 10, 20), shot(14, false, 2319, 3670, 100, 1, 2),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_spyglass_tithe_farm_core",
        CoordGrid(1861, 3528),
        marker = true,
        view = listOf(
            shot(0, true, 1849, 3520, 1000, 232, 100), shot(0, false, 1831, 3514, 250, 232, 100), shot(4, true, 1849, 3520, 1000, 10, 20),
            shot(4, false, 1831, 3514, 250, 1, 2), shot(8, true, 1849, 3520, 1000, 10, 20), shot(8, false, 1838, 3500, 250, 1, 2),
        ),
        fadeOut = 14,
    )
    spot(
        "dbrow.sailing_charting_spyglass_port_piscarilius_core",
        CoordGrid(1846, 3769),
        marker = true,
        view = listOf(
            shot(0, true, 1846, 3769, 1000, 232, 100), shot(0, false, 1841, 3786, 100, 232, 100), shot(4, true, 1846, 3769, 1000, 10, 20),
            shot(4, false, 1841, 3786, 100, 1, 2), shot(8, true, 1846, 3769, 1000, 10, 20), shot(19, true, 1846, 3769, 1000, 10, 20),
        ),
        fadeOut = 30,
    )
}

internal fun ChartingSpotRows.spots7() {
    spot(
        "dbrow.sailing_charting_spyglass_river_of_souls_core",
        CoordGrid(1793, 3978),
        marker = true,
        view = listOf(
            shot(0, true, 1781, 3978, 3000, 232, 100), shot(0, false, 1764, 3969, 100, 232, 100), shot(4, true, 1781, 3978, 3000, 10, 20),
            shot(4, false, 1764, 3969, 100, 1, 2), shot(10, true, 1781, 3978, 3000, 10, 20), shot(10, false, 1755, 3953, 100, 1, 2),
        ),
        fadeOut = 18,
    )
    spot(
        "dbrow.sailing_charting_drink_crate_sea_spray_core",
        CoordGrid(2079, 3655),
        drink = "sea spray",
        drinkLines = listOf("You feel everything sway."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_bankers_draught_core",
        CoordGrid(1887, 3556),
        drink = "banker's draught",
        drinkLines = listOf("The drink is unexpectedly strong..."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_headless_unicornman_core",
        CoordGrid(1934, 3742),
        drink = "headless unicornman's heady beer",
        drinkLines = listOf("You feel woozy..."),
    )
    spot("dbrow.sailing_charting_drink_crate_soul_juice_core", CoordGrid(1898, 4069), drink = "soul juice")
    spot(
        "dbrow.sailing_charting_generic_crystal_dinghy_core",
        CoordGrid(2210, 3445),
        flavour = listOf("You are suprised this boat floats at all, let alone as gracefully as it does."),
    )
    spot(
        "dbrow.sailing_charting_generic_hunter_outfits_core",
        CoordGrid(2133, 3589),
        flavour = listOf("This crate of hunter clothing and furs seems to have floated here from the east."),
    )
    spot(
        "dbrow.sailing_charting_generic_kraken_slime_core",
        CoordGrid(2300, 3662),
        flavour = listOf("A kraken or two has definitely shown a recent interest in the nearby fishing colony..."),
    )
    spot(
        "dbrow.sailing_charting_generic_discarded_plough_core",
        CoordGrid(1855, 3586),
        flavour = listOf("Hosidius has clearly had a large drop in plough use recently."),
    )
    spot(
        "dbrow.sailing_charting_generic_broken_crane_core",
        CoordGrid(1847, 3796),
        flavour = listOf("This crane has fallen into complete disrepair."),
    )
    spot(
        "dbrow.sailing_charting_generic_toad_spawn_core",
        CoordGrid(1762, 4005),
        flavour = listOf("These are eggs from the wintertoad. The species will continue!"),
    )
    spot(
        "dbrow.sailing_charting_spyglass_menaphos_pyramid_core",
        CoordGrid(3145, 2734),
        marker = true,
        view = listOf(
            shot(0, true, 3145, 2734, 1400, 232, 100), shot(0, false, 3177, 2744, 500, 232, 100), shot(4, true, 3145, 2734, 1400, 10, 20),
            shot(4, false, 3177, 2744, 500, 1, 2), shot(8, true, 3145, 2734, 1400, 10, 20), shot(8, false, 3177, 2727, 500, 1, 2),
        ),
        fadeOut = 14,
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_menaphite_sea_core",
        CoordGrid(3044, 2722),
        guide = 5,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: It's below the belt! Witch mobs toy lad and is upset.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.sandwich_lady_bottom")),
    )
    spot(
        "dbrow.sailing_charting_generic_sand_pit_core",
        CoordGrid(3143, 2770),
        flavour = listOf("You note down the location of the sand pit in case you end up starved of sand in the nearby area."),
    )
    spot(
        "dbrow.sailing_charting_current_duck_menaphite_sea_core",
        CoordGrid(3185, 2654),
        location2 = CoordGrid(3146, 2599),
        marker = true,
        route = listOf(
            CoordGrid(3188, 2653), CoordGrid(3194, 2647), CoordGrid(3200, 2647), CoordGrid(3199, 2646), CoordGrid(3199, 2633),
            CoordGrid(3196, 2630), CoordGrid(3195, 2630), CoordGrid(3195, 2622), CoordGrid(3185, 2622), CoordGrid(3181, 2618),
            CoordGrid(3176, 2618), CoordGrid(3171, 2623), CoordGrid(3168, 2623), CoordGrid(3161, 2616), CoordGrid(3161, 2603),
            CoordGrid(3153, 2595), CoordGrid(3151, 2595), CoordGrid(3147, 2599), CoordGrid(3146, 2599),
        ),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_crocodile_tears_core",
        CoordGrid(3190, 2706),
        drink = "crocodile tears",
        drinkLines = listOf("The drink has a deep taste of slightly burnt onions."),
    )
    spot(
        "dbrow.sailing_charting_generic_crab_eyes_core",
        CoordGrid(2587, 3657),
        flavour = listOf(
            "You note down the location of the eyes as they watch you. You don't wish to see the rock crab they are attached to.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_tree_roots_core",
        CoordGrid(2479, 3546),
        flavour = listOf("You note down the location of the roots. The name of the bay now makes sense."),
    )
    spot(
        "dbrow.sailing_charting_generic_ghrim_sign_core",
        CoordGrid(2528, 3818),
        flavour = listOf("This island appears to be the property of Advisor Ghrim. Perhaps he intends to spend his retirement here?"),
    )
    spot(
        "dbrow.sailing_charting_generic_neds_book_core",
        CoordGrid(2383, 3769),
        flavour = listOf(
            "The book is titled: 'Yak Hair Rope and Me: The Captain Ned Story'. It's surprisingly salacious, so you copy it for your " +
                "personal records.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_kebbit_burrow_core",
        CoordGrid(2726, 3855),
        flavour = listOf("This kebbit seems to have out witted the local hunters. You make a note so you can catch it later."),
    )
    spot(
        "dbrow.sailing_charting_generic_magic_wards_core",
        CoordGrid(2225, 3892),
        flavour = listOf(
            "These magic wards seem to be intended to confuse sailors into changing course. You note them down in your charts.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_dead_livid_core",
        CoordGrid(2083, 3953),
        flavour = listOf(
            "This ex-plant seems to have a magical essence lingering on it. Perhaps it would be worth trying to farm it if you could " +
                "find a living cutting?",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_lunar_brooms_core",
        CoordGrid(2144, 4067),
        flavour = listOf(
            "The magical spell that animates these brooms seems to have got confused and tried to sweep the salt out of the sea. You " +
                "mark an area on your map to beware of low flying brooms.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_fearless_fremennik_core",
        CoordGrid(2426, 3961),
        flavour = listOf(
            "It seems the boat sunk very rapidly when a stray boulder from a nearby ice troll demolished a portion of its hull. You " +
                "note its position.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_discarded_sled_core",
        CoordGrid(2783, 3882),
        flavour = listOf(
            "The sled seems to float remarkably well. If you were to drag it behind your boat, you might end up inventing a new sport.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_shark_corpse_core",
        CoordGrid(2587, 3919),
        flavour = listOf("The corpse has been pecked viciously. The nearby penguins eye you suspiciously, so you back away."),
    )
    spot(
        "dbrow.sailing_charting_generic_kgp_periscope_core",
        CoordGrid(2709, 4124),
        flavour = listOf("You note the location of the periscope in your charts, whilst pretending not to."),
    )
    spot(
        "dbrow.sailing_charting_generic_ice_ship_core",
        CoordGrid(2902, 3965),
        flavour = listOf(
            "Trolls seem to have crudely attemped to create a boat out of an ice chunk. It has already begun to melt. You note this " +
                "down as a bad idea.",
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_fremensund_core",
        CoordGrid(2561, 3626),
        location2 = CoordGrid(2484, 3628),
        marker = true,
        route = listOf(
            CoordGrid(2558, 3629), CoordGrid(2556, 3631), CoordGrid(2548, 3631), CoordGrid(2545, 3634), CoordGrid(2538, 3634),
            CoordGrid(2537, 3635), CoordGrid(2521, 3635), CoordGrid(2519, 3637), CoordGrid(2519, 3645), CoordGrid(2516, 3648),
            CoordGrid(2500, 3648), CoordGrid(2495, 3643), CoordGrid(2495, 3642), CoordGrid(2488, 3635), CoordGrid(2488, 3634),
            CoordGrid(2484, 3630), CoordGrid(2484, 3628),
        ),
    )
}

internal fun ChartingSpotRows.spots8() {
    spot(
        "dbrow.sailing_charting_current_duck_grandroot_bay_core",
        CoordGrid(2369, 3507),
        location2 = CoordGrid(2404, 3591),
        marker = true,
        route = listOf(
            CoordGrid(2367, 3509), CoordGrid(2371, 3513), CoordGrid(2371, 3520), CoordGrid(2373, 3522), CoordGrid(2373, 3529),
            CoordGrid(2378, 3534), CoordGrid(2378, 3536), CoordGrid(2387, 3545), CoordGrid(2387, 3555), CoordGrid(2380, 3562),
            CoordGrid(2379, 3562), CoordGrid(2383, 3566), CoordGrid(2383, 3567), CoordGrid(2390, 3560), CoordGrid(2392, 3560),
            CoordGrid(2402, 3570), CoordGrid(2404, 3570), CoordGrid(2409, 3575), CoordGrid(2409, 3590), CoordGrid(2408, 3591),
            CoordGrid(2404, 3591),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_vs_belt_core",
        CoordGrid(2428, 3831),
        location2 = CoordGrid(2520, 3771),
        marker = true,
        route = listOf(
            CoordGrid(2430, 3829), CoordGrid(2434, 3825), CoordGrid(2434, 3808), CoordGrid(2431, 3805), CoordGrid(2431, 3794),
            CoordGrid(2440, 3785), CoordGrid(2440, 3779), CoordGrid(2452, 3767), CoordGrid(2452, 3758), CoordGrid(2467, 3743),
            CoordGrid(2467, 3740), CoordGrid(2484, 3757), CoordGrid(2484, 3761), CoordGrid(2495, 3772), CoordGrid(2495, 3775),
            CoordGrid(2498, 3772), CoordGrid(2507, 3772), CoordGrid(2508, 3771), CoordGrid(2520, 3771),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_fremennik_strait_core",
        CoordGrid(2305, 3795),
        location2 = CoordGrid(2340, 3875),
        marker = true,
        route = listOf(
            CoordGrid(2303, 3797), CoordGrid(2296, 3804), CoordGrid(2296, 3806), CoordGrid(2309, 3819), CoordGrid(2309, 3821),
            CoordGrid(2304, 3826), CoordGrid(2304, 3840), CoordGrid(2307, 3843), CoordGrid(2307, 3854), CoordGrid(2304, 3857),
            CoordGrid(2304, 3868), CoordGrid(2310, 3874), CoordGrid(2316, 3874), CoordGrid(2319, 3871), CoordGrid(2331, 3871),
            CoordGrid(2335, 3875), CoordGrid(2340, 3875),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_idestia_strait_core",
        CoordGrid(2695, 3828),
        location2 = CoordGrid(2716, 3757),
        marker = true,
        route = listOf(
            CoordGrid(2693, 3825), CoordGrid(2694, 3824), CoordGrid(2694, 3819), CoordGrid(2696, 3817), CoordGrid(2696, 3815),
            CoordGrid(2695, 3814), CoordGrid(2695, 3808), CoordGrid(2693, 3806), CoordGrid(2689, 3806), CoordGrid(2686, 3803),
            CoordGrid(2686, 3801), CoordGrid(2688, 3799), CoordGrid(2688, 3789), CoordGrid(2689, 3788), CoordGrid(2689, 3782),
            CoordGrid(2694, 3777), CoordGrid(2694, 3769), CoordGrid(2704, 3759), CoordGrid(2705, 3759), CoordGrid(2707, 3757),
            CoordGrid(2716, 3757),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_lunar_bay_core",
        CoordGrid(2159, 3849),
        location2 = CoordGrid(2202, 3799),
        marker = true,
        route = listOf(
            CoordGrid(2161, 3847), CoordGrid(2165, 3843), CoordGrid(2165, 3840), CoordGrid(2172, 3833), CoordGrid(2173, 3833),
            CoordGrid(2180, 3826), CoordGrid(2183, 3826), CoordGrid(2185, 3824), CoordGrid(2185, 3817), CoordGrid(2180, 3812),
            CoordGrid(2180, 3809), CoordGrid(2175, 3804), CoordGrid(2175, 3799), CoordGrid(2182, 3792), CoordGrid(2182, 3788),
            CoordGrid(2187, 3783), CoordGrid(2190, 3783), CoordGrid(2200, 3793), CoordGrid(2202, 3793), CoordGrid(2202, 3799),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_everwinter_sea_core",
        CoordGrid(1792, 4137),
        location2 = CoordGrid(1783, 4086),
        marker = true,
        route = listOf(
            CoordGrid(1795, 4135), CoordGrid(1794, 4136), CoordGrid(1777, 4136), CoordGrid(1767, 4126), CoordGrid(1767, 4121),
            CoordGrid(1760, 4114), CoordGrid(1760, 4097), CoordGrid(1764, 4093), CoordGrid(1768, 4093), CoordGrid(1775, 4086),
            CoordGrid(1783, 4086),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_kannski_tides_core",
        CoordGrid(2316, 3903),
        location2 = CoordGrid(2277, 4028),
        marker = true,
        route = listOf(
            CoordGrid(2313, 3906), CoordGrid(2309, 3910), CoordGrid(2309, 3915), CoordGrid(2294, 3930), CoordGrid(2294, 3937),
            CoordGrid(2288, 3943), CoordGrid(2288, 3955), CoordGrid(2286, 3957), CoordGrid(2286, 3966), CoordGrid(2284, 3968),
            CoordGrid(2284, 3978), CoordGrid(2282, 3980), CoordGrid(2282, 3993), CoordGrid(2280, 3995), CoordGrid(2280, 4009),
            CoordGrid(2277, 4012), CoordGrid(2277, 4028),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_weissmere_core",
        CoordGrid(2833, 3960),
        location2 = CoordGrid(2801, 3887),
        marker = true,
        route = listOf(
            CoordGrid(2835, 3958), CoordGrid(2832, 3955), CoordGrid(2832, 3942), CoordGrid(2828, 3938), CoordGrid(2827, 3938),
            CoordGrid(2821, 3932), CoordGrid(2821, 3931), CoordGrid(2815, 3925), CoordGrid(2814, 3925), CoordGrid(2804, 3915),
            CoordGrid(2803, 3915), CoordGrid(2802, 3916), CoordGrid(2785, 3916), CoordGrid(2794, 3907), CoordGrid(2794, 3895),
            CoordGrid(2801, 3888), CoordGrid(2801, 3887),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_stoneheart_sea_core",
        CoordGrid(2433, 4006),
        location2 = CoordGrid(2459, 3996),
        marker = true,
        route = listOf(
            CoordGrid(2436, 4009), CoordGrid(2440, 4013), CoordGrid(2440, 4019), CoordGrid(2448, 4027), CoordGrid(2449, 4027),
            CoordGrid(2459, 4037), CoordGrid(2460, 4037), CoordGrid(2467, 4030), CoordGrid(2480, 4030), CoordGrid(2482, 4028),
            CoordGrid(2482, 4023), CoordGrid(2487, 4018), CoordGrid(2492, 4018), CoordGrid(2495, 4015), CoordGrid(2495, 4012),
            CoordGrid(2490, 4007), CoordGrid(2486, 4007), CoordGrid(2485, 4006), CoordGrid(2485, 3996), CoordGrid(2483, 3994),
            CoordGrid(2482, 3994), CoordGrid(2477, 3999), CoordGrid(2479, 3997), CoordGrid(2479, 3990), CoordGrid(2464, 3990),
            CoordGrid(2459, 3995), CoordGrid(2459, 3996),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_weiss_melt_core",
        CoordGrid(2880, 3985),
        location2 = CoordGrid(2919, 4058),
        marker = true,
        flavour = listOf("The wind dies down and your sails with it."),
        route = listOf(
            CoordGrid(2882, 3988), CoordGrid(2885, 3991), CoordGrid(2885, 4001), CoordGrid(2887, 4003), CoordGrid(2887, 4012),
            CoordGrid(2891, 4016), CoordGrid(2891, 4025), CoordGrid(2893, 4027), CoordGrid(2893, 4040), CoordGrid(2902, 4049),
            CoordGrid(2910, 4049), CoordGrid(2919, 4058),
        ),
    )
    spot("dbrow.sailing_charting_weather_troll_fremensund_core", CoordGrid(2594, 3644), location2 = CoordGrid(2513, 3738), clockwise = true)
    spot(
        "dbrow.sailing_charting_weather_troll_grandroot_bay_core",
        CoordGrid(2498, 3546),
        location2 = CoordGrid(2439, 3625),
        clockwise = true,
    )
    spot(
        "dbrow.sailing_charting_weather_troll_fremennik_strait_core",
        CoordGrid(2341, 3790),
        location2 = CoordGrid(2426, 3841),
        clockwise = true,
    )
    spot(
        "dbrow.sailing_charting_weather_troll_idestia_strait_core",
        CoordGrid(2600, 3910),
        location2 = CoordGrid(2625, 3795),
        clockwise = false,
    )
    spot("dbrow.sailing_charting_weather_troll_everwinter_sea_core", CoordGrid(1958, 4065), location2 = CoordGrid(2045, 4128))
    spot(
        "dbrow.sailing_charting_weather_troll_stoneheart_sea_core",
        CoordGrid(2447, 3995),
        location2 = CoordGrid(2371, 4058),
        clockwise = false,
    )
    spot(
        "dbrow.sailing_charting_weather_troll_shiverwake_expanse_core",
        CoordGrid(2793, 4020),
        location2 = CoordGrid(2784, 4108),
        clockwise = false,
    )
    spot("dbrow.sailing_charting_weather_troll_weiss_melt_core", CoordGrid(2951, 3962), location2 = CoordGrid(2866, 4020))
    spot(
        "dbrow.sailing_charting_spyglass_fremensund_core",
        CoordGrid(2636, 3707),
        marker = true,
        view = listOf(
            shot(0, true, 2636, 3709, 1500, 232, 100), shot(0, false, 2647, 3685, 500, 232, 100), shot(4, true, 2636, 3709, 1500, 10, 20),
            shot(4, false, 2647, 3685, 500, 1, 2), shot(8, true, 2636, 3709, 1500, 10, 20), shot(8, false, 2639, 3673, 500, 1, 2),
        ),
        fadeOut = 14,
    )
    spot(
        "dbrow.sailing_charting_spyglass_grandroot_bay_core",
        CoordGrid(2504, 3612),
        marker = true,
        view = listOf(
            shot(0, true, 2505, 3611, 3000, 232, 100), shot(0, false, 2502, 3639, 1000, 232, 100), shot(4, true, 2505, 3611, 3000, 10, 20),
            shot(4, false, 2502, 3639, 1000, 1, 2), shot(8, true, 2505, 3611, 3000, 10, 20), shot(8, false, 2513, 3637, 1000, 1, 2),
        ),
        fadeOut = 14,
    )
    spot(
        "dbrow.sailing_charting_spyglass_vs_belt_core",
        CoordGrid(2477, 3862),
        marker = true,
        view = listOf(
            shot(0, true, 2479, 3861, 3000, 232, 100), shot(0, false, 2523, 3876, 500, 232, 100), shot(4, true, 2479, 3861, 3000, 10, 20),
            shot(4, false, 2523, 3876, 500, 1, 2), shot(13, true, 2479, 3861, 3000, 10, 20), shot(13, false, 2522, 3845, 500, 1, 2),
        ),
        fadeOut = 24,
    )
    spot(
        "dbrow.sailing_charting_spyglass_fremennik_strait_core",
        CoordGrid(2366, 3890),
        view = listOf(
            shot(0, true, 2366, 3778, 2000, 232, 100), shot(0, false, 2363, 3798, 1000, 232, 100), shot(4, true, 2366, 3778, 2000, 10, 20),
            shot(4, false, 2363, 3798, 1000, 1, 2), shot(8, true, 2366, 3778, 2000, 10, 20), shot(8, false, 2373, 3799, 1000, 1, 2),
        ),
        fadeOut = 14,
    )
    spot(
        "dbrow.sailing_charting_spyglass_idestia_strait_core",
        CoordGrid(2636, 3874),
        marker = true,
        view = listOf(
            shot(0, true, 2637, 3874, 3000, 232, 100), shot(0, false, 2597, 3865, 1000, 232, 100), shot(4, true, 2637, 3874, 3000, 10, 20),
            shot(4, false, 2597, 3865, 1000, 1, 2), shot(13, true, 2637, 3874, 3000, 10, 20), shot(13, false, 2597, 3885, 1000, 1, 2),
        ),
        fadeOut = 24,
    )
    spot(
        "dbrow.sailing_charting_spyglass_lunar_bay_core",
        CoordGrid(2160, 3901),
        marker = true,
        view = listOf(
            shot(0, true, 2159, 3901, 2000, 232, 100), shot(0, false, 2140, 3889, 1000, 232, 100), shot(4, true, 2159, 3901, 2000, 10, 20),
            shot(4, false, 2140, 3889, 1000, 1, 2), shot(8, true, 2159, 3901, 2000, 10, 20), shot(8, false, 2140, 3912, 1000, 1, 2),
        ),
        fadeOut = 19,
    )
    spot(
        "dbrow.sailing_charting_spyglass_winters_edge_core",
        CoordGrid(2051, 3913),
        marker = true,
        view = listOf(
            shot(0, true, 2056, 3913, 2000, 232, 100), shot(0, false, 2087, 3930, 1000, 232, 100), shot(4, true, 2056, 3913, 2000, 10, 20),
            shot(4, false, 2087, 3930, 1000, 1, 2), shot(8, true, 2056, 3913, 2000, 10, 20), shot(8, false, 2089, 3913, 1000, 1, 2),
            shot(14, true, 2056, 3913, 2000, 10, 20), shot(14, false, 2084, 3894, 1000, 1, 2),
        ),
        fadeOut = 20,
    )
    spot(
        "dbrow.sailing_charting_spyglass_lunar_sea_core",
        CoordGrid(2237, 4064),
        marker = true,
        view = listOf(
            shot(0, true, 2240, 4063, 1500, 232, 100), shot(0, false, 2246, 4091, 500, 232, 100), shot(4, true, 2240, 4063, 1500, 10, 20),
            shot(4, false, 2246, 4091, 500, 1, 2), shot(8, true, 2240, 4063, 1500, 10, 20), shot(8, false, 2255, 4063, 500, 1, 2),
        ),
        fadeOut = 19,
    )
    spot(
        "dbrow.sailing_charting_spyglass_kannski_tides_core",
        CoordGrid(2351, 3904),
        marker = true,
        view = listOf(
            shot(0, true, 2351, 3905, 1000, 232, 100), shot(0, false, 2360, 3894, 100, 232, 100), shot(4, true, 2351, 3905, 1000, 10, 20),
            shot(4, false, 2360, 3894, 100, 1, 2), shot(8, true, 2351, 3905, 1000, 10, 20), shot(8, false, 2344, 3894, 100, 1, 2),
        ),
        fadeOut = 19,
    )
    spot(
        "dbrow.sailing_charting_spyglass_weissmere_core",
        CoordGrid(2781, 3987),
        marker = true,
        view = listOf(
            shot(0, true, 2782, 3986, 1000, 232, 100), shot(0, false, 2762, 3986, 100, 232, 100), shot(4, true, 2782, 3986, 1000, 10, 20),
            shot(4, false, 2762, 3986, 100, 1, 2), shot(13, true, 2782, 3986, 1000, 10, 20), shot(13, false, 2784, 4013, 100, 1, 2),
            shot(24, true, 2782, 3986, 1000, 10, 20), shot(24, false, 2804, 3989, 100, 1, 2),
        ),
        fadeOut = 35,
    )
    spot(
        "dbrow.sailing_charting_spyglass_stoneheart_sea_core",
        CoordGrid(2620, 4059),
        marker = true,
        view = listOf(
            shot(0, true, 2620, 4060, 1500, 232, 100), shot(0, false, 2634, 4042, 500, 232, 100), shot(4, true, 2620, 4060, 1500, 10, 20),
            shot(4, false, 2634, 4042, 500, 1, 2), shot(8, true, 2620, 4060, 1500, 10, 20), shot(8, false, 2634, 4068, 500, 1, 2),
        ),
        fadeOut = 19,
    )
    spot(
        "dbrow.sailing_charting_spyglass_shiverwake_expanse_core",
        CoordGrid(2879, 4078),
        marker = true,
        view = listOf(
            shot(0, true, 2878, 4079, 1000, 232, 100), shot(0, false, 2902, 4082, 100, 232, 100), shot(4, true, 2878, 4079, 1000, 10, 20),
            shot(4, false, 2902, 4082, 100, 1, 2), shot(8, true, 2878, 4079, 1000, 10, 20), shot(8, false, 2909, 4067, 100, 1, 2),
        ),
        fadeOut = 14,
    )
}

internal fun ChartingSpotRows.spots9() {
    spot(
        "dbrow.sailing_charting_spyglass_weiss_melt_core",
        CoordGrid(2990, 3971),
        marker = true,
        view = listOf(
            shot(0, true, 2987, 3974, 1000, 232, 100), shot(0, false, 3004, 3960, 100, 232, 100), shot(4, true, 2987, 3974, 1000, 10, 20),
            shot(4, false, 3004, 3960, 100, 1, 2), shot(8, true, 2987, 3974, 1000, 10, 20), shot(8, false, 2998, 3942, 100, 1, 2),
        ),
        fadeOut = 14,
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_fremensund_core",
        CoordGrid(2518, 3690),
        guide = 1,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: You hear a jolly tune that moves you within dried clay.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.tablet_kharyll")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_grandroot_bay_core",
        CoordGrid(2513, 3571),
        guide = 2,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: A half doctor, part warrior, retraces his steps to find a fish.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.raw_cod")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_vs_belt_core",
        CoordGrid(2506, 3893),
        guide = 3,
        guideAt = CoordGrid(2505, 3892),
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: The product of smithing in the sun?",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.xbows_crossbow_limbs_bronze")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_idestia_strait_core",
        CoordGrid(2664, 3954),
        guide = 4,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: For a bulb, power up twice and put yourself inside.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.onion")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_lunar_bay_core",
        CoordGrid(2221, 3833),
        guide = 5,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: The cultivators toll is an ingredient plucked from within.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.torstol", "obj.unidentified_torstol")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_winters_edge_core",
        CoordGrid(1970, 3966),
        guide = 1,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Run! Escape! Flee! Abscond! Bail! Evade! In the end, there's a point to it!",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.needle")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_lunar_sea_core",
        CoordGrid(2061, 4118),
        guide = 2,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: This timer gets a job it needs to function.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.poh_clockwork_mechanism")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_everwinter_sea_core",
        CoordGrid(1823, 4018),
        guide = 3,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Abe's final bash ends in the beginning of a bisected protector.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.dragonshield_a")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_kannski_tides_core",
        CoordGrid(2357, 3977),
        guide = 4,
        riddle = listOf(
            "I'd like to try getting into herblore. Can you tell me what I need to make a bastion potion?",
            "This puzzle has three answers and you'll need to tell me all of them. You'll also need to tell me the quantity of each item.",
        ),
        answers = listOf(listOf("obj.wine_of_zamorak"), listOf("obj.cadantine"), listOf("obj.vial_blood")),
        counts = listOf(1, 1, 1),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_weissmere_core",
        CoordGrid(2816, 3975),
        guide = 5,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Feel endless, disgruntled, then you get a drink.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.dragon_bitter", "obj.mature_dragon_bitter")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_stoneheart_sea_core",
        CoordGrid(2475, 4133),
        guide = 1,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Split some light twice to make a weapon.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.rain_bow")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_shiverwake_expanse_core",
        CoordGrid(2824, 4092),
        guide = 2,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: A loyal crow swoops from left to right, ending up north clad in gold and jewels.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.royal_crown")),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_fishier_stout_core",
        CoordGrid(2689, 3732),
        drink = "fishier bladderier stout",
        drinkLines = listOf("The stout is delightful..."),
        repeatable = true,
    )
    spot(
        "dbrow.sailing_charting_drink_crate_toad_cider_core",
        CoordGrid(2453, 3597),
        drink = "tangled toad's legs cider",
        drinkLines = listOf("The drink is somehow slimy.", "Your stomach begins... hopping."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_blue_lagoon_core",
        CoordGrid(2474, 3798),
        drink = "waterbirth blue lagoon",
        drinkLines = listOf("The drink tastes of blue raspberry."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_fishtongue_tonic_core",
        CoordGrid(2273, 3745),
        drink = "fishtongue tonic",
        drinkLines = listOf("Glub blub blub glub glub, gulp glub blub."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_endless_night_core",
        CoordGrid(2651, 3811),
        drink = "the endless night",
        drinkLines = listOf("You drink deeply from the dark liquid..."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_exiles_welcome_core",
        CoordGrid(2142, 3874),
        drink = "exile's welcome",
        drinkLines = listOf("The drink is delightfully moreish, so you glug it down..."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_suqah_cola_core",
        CoordGrid(2113, 4142),
        drink = "suqah-free cola",
        drinkLines = listOf("You are very greatful for the lack of suqah.", "The drink invigorates you!"),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_winter_sun_core",
        CoordGrid(1757, 4150),
        drink = "winter sun",
        drinkLines = listOf("The drink fills you with energy and fire..."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_black_lobster_core",
        CoordGrid(2359, 3878),
        drink = "black lobster ale",
        drinkLines = listOf(
            "The drink coats your tastebuds in what feels like tar...",
            "... and then you start to choke on something.",
            "You find a black lobster in your throat.",
        ),
        repeatable = true,
    )
    spot(
        "dbrow.sailing_charting_drink_crate_dwarvern_wizard_core",
        CoordGrid(2775, 3935),
        drink = "dwarvern wizard's stout bomb",
        drinkLines = listOf(
            "The mix of beverages gives a complex and interesting flavour...",
            "... that makes your brain forget that it controls your muscles.",
        ),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_kgp_martini_core",
        CoordGrid(2612, 4146),
        drink = "kgp standard issue martini",
        drinkLines = listOf("You sip the drink...", "... behind you you hear an irritated squawking..."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_corpse_reviver_core",
        CoordGrid(2785, 4046),
        drink = "graveyard corpse reviver",
        drinkLines = listOf("The drink reinvigorates you slightly...", "... but it also appears to reinvigorate something else!"),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_weiss_meltwater_core",
        CoordGrid(2912, 4154),
        drink = "weiss meltwater",
        drinkLines = listOf(
            "The water is delightfully thirst quenching, but warmth sappingly cold.",
            "Your lack of protection from the cold causes the drink to do your insides some serious damage.",
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_turtle_belt_core",
        CoordGrid(2947, 2584),
        location2 = CoordGrid(2969, 2610),
        marker = true,
        route = listOf(
            CoordGrid(2949, 2585), CoordGrid(2946, 2588), CoordGrid(2944, 2588), CoordGrid(2947, 2591), CoordGrid(2947, 2596),
            CoordGrid(2952, 2601), CoordGrid(2952, 2606), CoordGrid(2945, 2613), CoordGrid(2944, 2613), CoordGrid(2950, 2619),
            CoordGrid(2951, 2619), CoordGrid(2957, 2625), CoordGrid(2971, 2625), CoordGrid(2973, 2623), CoordGrid(2973, 2610),
            CoordGrid(2969, 2610),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_bay_of_elidinis_core",
        CoordGrid(3248, 2703),
        location2 = CoordGrid(3275, 2748),
        marker = true,
        route = listOf(
            CoordGrid(3250, 2704), CoordGrid(3253, 2701), CoordGrid(3256, 2701), CoordGrid(3263, 2694), CoordGrid(3269, 2694),
            CoordGrid(3277, 2702), CoordGrid(3280, 2702), CoordGrid(3275, 2697), CoordGrid(3271, 2701), CoordGrid(3271, 2704),
            CoordGrid(3272, 2705), CoordGrid(3272, 2711), CoordGrid(3276, 2715), CoordGrid(3274, 2717), CoordGrid(3274, 2720),
            CoordGrid(3278, 2724), CoordGrid(3278, 2725), CoordGrid(3271, 2732), CoordGrid(3271, 2736), CoordGrid(3275, 2740),
            CoordGrid(3275, 2748),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_tortugan_sea_core",
        CoordGrid(3279, 2463),
        location2 = CoordGrid(3403, 2509),
        marker = true,
        flavour = listOf("The wind dies down and your sails with it."),
        route = listOf(
            CoordGrid(3279, 2465), CoordGrid(3292, 2478), CoordGrid(3292, 2482), CoordGrid(3300, 2490), CoordGrid(3304, 2490),
            CoordGrid(3313, 2499), CoordGrid(3316, 2499), CoordGrid(3318, 2501), CoordGrid(3333, 2501), CoordGrid(3334, 2502),
            CoordGrid(3348, 2502), CoordGrid(3351, 2505), CoordGrid(3374, 2505), CoordGrid(3378, 2509), CoordGrid(3403, 2509),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_pearl_bank_core",
        CoordGrid(3337, 2179),
        location2 = CoordGrid(3414, 2134),
        marker = true,
        route = listOf(
            CoordGrid(3339, 2176), CoordGrid(3347, 2184), CoordGrid(3355, 2184), CoordGrid(3356, 2183), CoordGrid(3362, 2183),
            CoordGrid(3369, 2190), CoordGrid(3369, 2192), CoordGrid(3388, 2173), CoordGrid(3388, 2165), CoordGrid(3385, 2162),
            CoordGrid(3385, 2158), CoordGrid(3393, 2150), CoordGrid(3393, 2144), CoordGrid(3403, 2134), CoordGrid(3414, 2134),
        ),
    )
}

internal fun ChartingSpotRows.spots10() {
    spot(
        "dbrow.sailing_charting_spyglass_tortugan_sea_core",
        CoordGrid(3261, 2506),
        marker = true,
        view = listOf(
            shot(0, true, 3260, 2507, 1500, 232, 100), shot(0, false, 3223, 2512, 250, 232, 100), shot(4, true, 3260, 2507, 1500, 10, 20),
            shot(4, false, 3223, 2512, 250, 1, 2), shot(10, true, 3260, 2507, 1500, 10, 20), shot(10, false, 3239, 2495, 100, 1, 2),
            shot(18, true, 3260, 2507, 1500, 10, 20), shot(18, false, 3257, 2473, 250, 1, 2),
        ),
        fadeOut = 26,
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_sea_of_shells_core",
        CoordGrid(2963, 2203),
        guide = 3,
        riddle = listOf(
            "Tell me the item that completes this sequence: Reinforced goggles, earmuffs, facemask...",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.slayer_nosepeg")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_bay_of_elidinis_core",
        CoordGrid(3338, 2622),
        guide = 4,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Adding fuel to an auspah only gets you more fuel!",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.charcoal")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_pearl_bank_core",
        CoordGrid(3276, 2130),
        guide = 5,
        riddle = listOf(
            "Tell me the items that continue this sequence: 3 redberries, 3 redberries and 2 onions, 2 onions...",
            "This puzzle has two answers and you'll need to tell me both of them. You'll also need to tell me the quantity of both items.",
        ),
        answers = listOf(listOf("obj.woadleaf"), listOf("obj.onion")),
        counts = listOf(2, 2),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_the_lonely_sea_core",
        CoordGrid(2528, 2149),
        guide = 1,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Plant confusion from 'Wed me wasp!'",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.dorgesh_swamp_weed")),
    )
    spot(
        "dbrow.sailing_charting_generic_bird_nest_core",
        CoordGrid(2963, 2264),
        flavour = listOf(
            "Whatever bird has settled here clearly has no regard for its life or that of its offspring. You note down to look out " +
                "for boiled eggs.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_golem_corpse_core",
        CoordGrid(3243, 2702),
        flavour = listOf("You wonder if this golem is beyond repair or not. You note it down in your charts."),
    )
    spot(
        "dbrow.sailing_charting_generic_ship_bottle_core",
        CoordGrid(3375, 2135),
        flavour = listOf("The bottle seems to be a model of one of the nearby wrecked ships. You note the location down."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_reddest_rum_core",
        CoordGrid(2778, 2523),
        drink = "ol' random's reddest rum",
        drinkLines = listOf("The rum is surprisingly smooth until...", "... that happened."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_life_water_core",
        CoordGrid(3239, 2598),
        drink = "elidinis's life water",
        drinkLines = listOf("Water is delightfully refreshing.", "You're cured from disease."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_possible_albumen_core",
        CoordGrid(3301, 2146),
        drink = "possible albumen",
        drinkLines = listOf("The liquid is viscous.", "Someone doesn't look happy with your decision to drink this."),
    )
    spot("dbrow.sailing_charting_drink_crate_alone_at_sea_core", CoordGrid(2522, 2248), drink = "alone at sea")
    spot(
        "dbrow.sailing_charting_weather_troll_aureum_coast_core",
        CoordGrid(1779, 2940),
        location2 = CoordGrid(1802, 2808),
        clockwise = false,
    )
    spot("dbrow.sailing_charting_weather_troll_the_everdeep_core", CoordGrid(1928, 2791), location2 = CoordGrid(1895, 2665))
    spot(
        "dbrow.sailing_charting_weather_troll_southern_expanse_core",
        CoordGrid(1881, 2445),
        location2 = CoordGrid(1809, 2184),
        clockwise = false,
    )
    spot(
        "dbrow.sailing_charting_spyglass_fortis_bay_core",
        CoordGrid(1823, 3046),
        marker = true,
        view = listOf(
            shot(0, true, 1824, 3045, 4000, 232, 100), shot(4, true, 1824, 3045, 4000, 10, 20), shot(10, true, 1824, 3045, 4000, 10, 20),
            shot(10, false, 1823, 3076, 100, 1, 2), shot(18, true, 1824, 3045, 4000, 10, 20),
        ),
        fadeOut = 26,
    )
    spot(
        "dbrow.sailing_charting_spyglass_aureum_coast_core",
        CoordGrid(1737, 2907),
        marker = true,
        view = listOf(
            shot(0, true, 1737, 2906, 1500, 232, 100), shot(0, false, 1729, 2929, 500, 232, 100), shot(4, true, 1737, 2906, 1500, 10, 20),
            shot(4, false, 1729, 2929, 500, 1, 2), shot(8, true, 1737, 2906, 1500, 10, 20), shot(8, false, 1753, 2921, 500, 1, 2),
        ),
        fadeOut = 16,
    )
    spot(
        "dbrow.sailing_charting_spyglass_wyrms_waters_core",
        CoordGrid(1634, 2883),
        marker = true,
        view = listOf(
            shot(0, true, 1636, 2886, 1500, 232, 100), shot(0, false, 1624, 2917, 500, 232, 100), shot(4, true, 1636, 2886, 1500, 10, 20),
            shot(4, false, 1624, 2917, 500, 1, 2), shot(10, true, 1636, 2886, 1500, 10, 20), shot(10, false, 1654, 2916, 500, 1, 2),
        ),
        fadeOut = 18,
    )
    spot(
        "dbrow.sailing_charting_spyglass_the_everdeep_core",
        CoordGrid(1943, 2737),
        marker = true,
        view = listOf(
            shot(0, true, 1945, 2738, 1000, 232, 100), shot(0, false, 1923, 2760, 250, 232, 100), shot(4, true, 1945, 2738, 1000, 10, 20),
            shot(4, false, 1923, 2760, 250, 1, 2), shot(10, true, 1945, 2738, 1000, 10, 20), shot(10, false, 1943, 2760, 250, 1, 2),
            shot(18, true, 1945, 2738, 1000, 10, 20), shot(18, false, 1963, 2760, 250, 1, 2),
        ),
        fadeOut = 26,
    )
    spot(
        "dbrow.sailing_charting_spyglass_sapphire_sea_core",
        CoordGrid(1796, 2664),
        marker = true,
        view = listOf(
            shot(0, true, 1794, 2666, 1000, 232, 100), shot(0, false, 1761, 2654, 100, 232, 100), shot(4, true, 1794, 2666, 1000, 10, 20),
            shot(4, false, 1761, 2654, 100, 1, 2), shot(10, true, 1794, 2666, 1000, 10, 20), shot(10, false, 1759, 2671, 100, 1, 2),
        ),
        fadeOut = 18,
    )
    spot("dbrow.sailing_charting_drink_crate_alco_sol_core", CoordGrid(1826, 2957), drink = "alco-sol")
    spot(
        "dbrow.sailing_charting_drink_crate_portal_perry_core",
        CoordGrid(1762, 2854),
        drink = "portal nexus perry",
        drinkLines = listOf("The flavour is delightfully sweet. You are enjoying it until..."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_congratulation_wine_core",
        CoordGrid(1570, 2808),
        drink = "self- congratulation wine",
        drinkLines = listOf("You feel really pleased with yourself."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_fish_stoutier_core",
        CoordGrid(2387, 2477),
        drink = "fish bladder stoutier",
        drinkLines = listOf("The stout is fantastic...", "... but as you drink it, something appears to defend it!"),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_crystal_vodka_core",
        CoordGrid(1854, 2771),
        drink = "crystal clear vodka",
        drinkLines = listOf("The drink makes your ears ring. Your brain resonates in pain."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_comp_kvass_core",
        CoordGrid(1675, 2478),
        drink = "spinning comp-kvass",
        drinkLines = listOf(
            "The drink makes your head spin.",
            "You have a sneaking suspicion that you would have received a medium scroll box.",
        ),
    )
    spot("dbrow.sailing_charting_drink_crate_puzzlers_poteen_core", CoordGrid(1821, 2439), drink = "puzzlers poteen", repeatable = true)
    spot(
        "dbrow.sailing_charting_generic_seagull_nest_core",
        CoordGrid(1896, 2994),
        flavour = listOf("The nest seems to be full of fried strips of potato. You note this exciting idea down."),
    )
    spot(
        "dbrow.sailing_charting_generic_wreck_weight_core",
        CoordGrid(1845, 2824),
        flavour = listOf("The ship seems to have been overfilled with large stones and subsequently sunk as a result."),
    )
    spot(
        "dbrow.sailing_charting_generic_atoll_dictionary_core",
        CoordGrid(1593, 2755),
        flavour = listOf(
            "According to the book, an atoll is a ring shaped coral island encircling a lagoon. Someone should tell the apes.",
        ),
    )
}

internal fun ChartingSpotRows.spots11() {
    spot(
        "dbrow.sailing_charting_generic_scary_shadow_core",
        CoordGrid(1976, 2680),
        flavour = listOf("You're not sure what is making that large shadow, but you feel like it is watching you."),
    )
    spot(
        "dbrow.sailing_charting_generic_sea_sapphires_core",
        CoordGrid(1762, 2580),
        flavour = listOf("The tiny creatures glow blue as they swim around. You wonder if this is what gave the sea its name."),
    )
    spot(
        "dbrow.sailing_charting_generic_nothing_sign_core",
        CoordGrid(1828, 2138),
        flavour = listOf("The sign proudly states there is nothing south of here, so you note that down."),
    )
    spot(
        "dbrow.sailing_charting_current_duck_fortis_bay_core",
        CoordGrid(1779, 2988),
        location2 = CoordGrid(1900, 2984),
        marker = true,
        route = listOf(
            CoordGrid(1781, 2986), CoordGrid(1787, 2980), CoordGrid(1796, 2980), CoordGrid(1798, 2982), CoordGrid(1809, 2982),
            CoordGrid(1813, 2986), CoordGrid(1824, 2986), CoordGrid(1831, 2979), CoordGrid(1832, 2979), CoordGrid(1833, 2980),
            CoordGrid(1854, 2980), CoordGrid(1869, 2995), CoordGrid(1870, 2995), CoordGrid(1871, 2994), CoordGrid(1884, 2994),
            CoordGrid(1890, 3000), CoordGrid(1893, 3000), CoordGrid(1894, 2999), CoordGrid(1906, 2999), CoordGrid(1907, 2998),
            CoordGrid(1907, 2987), CoordGrid(1904, 2984), CoordGrid(1900, 2984),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_wyrms_waters_core",
        CoordGrid(1543, 2785),
        location2 = CoordGrid(1583, 2773),
        marker = true,
        route = listOf(
            CoordGrid(1545, 2787), CoordGrid(1550, 2792), CoordGrid(1550, 2802), CoordGrid(1552, 2800), CoordGrid(1559, 2800),
            CoordGrid(1567, 2792), CoordGrid(1568, 2792), CoordGrid(1574, 2786), CoordGrid(1578, 2786), CoordGrid(1582, 2782),
            CoordGrid(1582, 2776), CoordGrid(1583, 2775), CoordGrid(1583, 2773), CoordGrid(1586, 2770), CoordGrid(1586, 2767),
            CoordGrid(1590, 2763), CoordGrid(1583, 2770), CoordGrid(1583, 2773),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_the_skullhorde_core",
        CoordGrid(2488, 2530),
        location2 = CoordGrid(2367, 2521),
        marker = true,
        route = listOf(
            CoordGrid(2486, 2532), CoordGrid(2482, 2536), CoordGrid(2482, 2538), CoordGrid(2480, 2540), CoordGrid(2474, 2540),
            CoordGrid(2472, 2542), CoordGrid(2468, 2542), CoordGrid(2466, 2544), CoordGrid(2466, 2551), CoordGrid(2461, 2546),
            CoordGrid(2456, 2546), CoordGrid(2448, 2538), CoordGrid(2448, 2537), CoordGrid(2441, 2530), CoordGrid(2438, 2530),
            CoordGrid(2433, 2525), CoordGrid(2432, 2525), CoordGrid(2424, 2517), CoordGrid(2414, 2517), CoordGrid(2410, 2521),
            CoordGrid(2367, 2521),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_sapphire_sea_core",
        CoordGrid(1745, 2662),
        location2 = CoordGrid(1695, 2662),
        marker = true,
        route = listOf(
            CoordGrid(1747, 2660), CoordGrid(1749, 2658), CoordGrid(1749, 2647), CoordGrid(1752, 2644), CoordGrid(1776, 2644),
            CoordGrid(1782, 2650), CoordGrid(1782, 2651), CoordGrid(1779, 2654), CoordGrid(1779, 2676), CoordGrid(1774, 2681),
            CoordGrid(1774, 2686), CoordGrid(1755, 2686), CoordGrid(1731, 2662), CoordGrid(1695, 2662),
        ),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_fortis_bay_core",
        CoordGrid(1898, 3048),
        guide = 2,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Fry's heater pit is dismantled to lure.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.hunting_stripy_bird_feather")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_aureum_coast_core",
        CoordGrid(1889, 2882),
        guide = 3,
        riddle = listOf(
            "I'd like to try making some of your land food. Can you tell me the raw ingredients and containers I need to make a " +
                "vegetable batta?",
            "This puzzle has eight answers and you'll need to tell me all of them. You'll also need to tell me the quantity of each item.",
        ),
        answers = listOf(
            listOf("obj.onion"), listOf("obj.cabbage"), listOf("obj.tomato"), listOf("obj.cheese"), listOf("obj.dwellberries"),
            listOf("obj.equa_leaves"), listOf("obj.batta_tin"), listOf("obj.gianne_dough"),
        ),
        counts = listOf(1, 1, 2, 1, 1, 1, 1, 1),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_wyrms_waters_core",
        CoordGrid(1711, 2818),
        guide = 4,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Letting incompetents make eggs starts tasting sour.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.lime", "obj.lime_slices", "obj.lime_chunks")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_the_skullhorde_core",
        CoordGrid(2460, 2449),
        guide = 5,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Coiffed or arranged hair held within.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.fedora")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_sea_of_souls_core",
        CoordGrid(2118, 2716),
        guide = 1,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: An odour losing its nose is often seen to be fishy.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.aerial_fishing_common_tench")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_the_everdeep_core",
        CoordGrid(1942, 2650),
        guide = 2,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: An idiot holding themselves horizontally?",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(
            
            listOf("obj.woodplank", "obj.plank_oak", "obj.plank_teak", "obj.plank_mahogany", "obj.plank_camphor", "obj.plank_ironwood", "obj.plank_rosewood"),
        ),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_southern_expanse_core",
        CoordGrid(2057, 2317),
        guide = 3,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: The sun and moon deities overlap on a platform into the sea to give this house a point.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.ghrazi_rapier")),
    )
    spot("dbrow.sailing_charting_weather_troll_crabclaw_bay_core", CoordGrid(1651, 3461), location2 = CoordGrid(1579, 3365))
    spot("dbrow.sailing_charting_weather_troll_litus_lucis_core", CoordGrid(1714, 3193), location2 = CoordGrid(1895, 3178))
    spot(
        "dbrow.sailing_charting_spyglass_great_sound_core",
        CoordGrid(1413, 3394),
        marker = true,
        view = listOf(
            shot(0, true, 1411, 3392, 2000, 232, 100), shot(0, false, 1387, 3388, 100, 232, 100), shot(4, true, 1411, 3392, 2000, 10, 20),
            shot(4, false, 1387, 3388, 100, 1, 2), shot(10, true, 1411, 3392, 2000, 10, 20), shot(10, false, 1399, 3372, 100, 1, 2),
            shot(21, true, 1411, 3392, 2000, 10, 20), shot(21, false, 1421, 3378, 100, 1, 2),
        ),
        fadeOut = 32,
    )
    spot(
        "dbrow.sailing_charting_spyglass_crabclaw_bay_1_core",
        CoordGrid(1600, 3310),
        marker = true,
        view = listOf(
            shot(0, true, 1600, 3309, 1000, 232, 100), shot(0, false, 1572, 3314, 100, 232, 100), shot(4, true, 1600, 3309, 1000, 10, 20),
            shot(4, false, 1572, 3314, 100, 1, 2), shot(13, true, 1600, 3309, 1000, 10, 20), shot(13, false, 1597, 3288, 100, 1, 2),
            shot(29, true, 1600, 3309, 1000, 10, 20), shot(29, false, 1620, 3296, 100, 1, 2),
        ),
        fadeOut = 45,
    )
    spot(
        "dbrow.sailing_charting_spyglass_crabclaw_bay_2_core",
        CoordGrid(1744, 3405),
        marker = true,
        view = listOf(
            shot(0, true, 1744, 3404, 1000, 232, 100), shot(0, false, 1755, 3428, 100, 232, 100), shot(4, true, 1744, 3404, 1000, 10, 20),
            shot(4, false, 1755, 3428, 100, 1, 2), shot(13, true, 1744, 3404, 1000, 10, 20), shot(13, false, 1768, 3411, 100, 1, 2),
        ),
        fadeOut = 24,
    )
    spot(
        "dbrow.sailing_charting_spyglass_crystal_sea_core",
        CoordGrid(1886, 3266),
        marker = true,
        view = listOf(
            shot(0, true, 1885, 3274, 1000, 232, 100), shot(0, false, 1866, 3293, 100, 232, 100), shot(4, true, 1885, 3274, 1000, 10, 20),
            shot(4, false, 1866, 3293, 100, 1, 2), shot(13, true, 1885, 3274, 1000, 10, 20), shot(13, false, 1887, 3294, 100, 1, 2),
            shot(24, true, 1885, 3274, 1000, 10, 20), shot(24, false, 1904, 3293, 100, 1, 2),
        ),
        fadeOut = 35,
    )
    spot(
        "dbrow.sailing_charting_spyglass_vagabonds_rest_core",
        CoordGrid(2101, 3702),
        marker = true,
        view = listOf(
            shot(0, true, 2099, 3701, 1500, 232, 100), shot(0, false, 2096, 3677, 100, 232, 100), shot(4, true, 2099, 3701, 1500, 10, 20),
            shot(4, false, 2096, 3677, 100, 1, 2), shot(10, true, 2099, 3701, 1500, 10, 20), shot(10, false, 2073, 3686, 300, 1, 2),
            shot(18, true, 2099, 3701, 1500, 10, 20), shot(18, false, 2071, 3704, 500, 1, 2),
        ),
        fadeOut = 26,
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_crabclaw_bay_core",
        CoordGrid(1681, 3380),
        guide = 4,
        riddle = listOf(
            "I'd like to try making some of your enchanted jewellery. Can you tell me the raw ingredients and tools I need to make a " +
                "ring of returning?",
            "This puzzle has six answers and you'll need to tell me all of them. You'll also need to tell me the quantity of each item.",
        ),
        answers = listOf(
            listOf("obj.silver_ore"), listOf("obj.airrune"), listOf("obj.cosmicrune"), listOf("obj.ring_mould"), listOf("obj.uncut_jade"),
            listOf("obj.chisel"),
        ),
        counts = listOf(1, 3, 1, 1, 1, 1),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_hosidian_sea_core",
        CoordGrid(1969, 3597),
        guide = 5,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. I've " +
                "removed all the vowels from what I'm looking for: PT TNDP TTCC TS.",
            "This puzzle has two answers and you'll need to tell me both of them.",
        ),
        answers = listOf(listOf("obj.potato"), listOf("obj.cactus_potato")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_pilgrims_passage_core",
        CoordGrid(1880, 3372),
        guide = 1,
        riddle = listOf(
            "Tell me the items that complete this sequence: Sandstone (2kg) and sandstone (1kg); sandstone (5kg); sandstone (5kg), " +
                "sandstone (2kg) and  sandstone (1kg); ...",
            "This puzzle has three answers and you'll need to tell me all of them.",
        ),
        answers = listOf(listOf("obj.enakh_sandstone_tiny"), listOf("obj.enakh_sandstone_small"), listOf("obj.enakh_sandstone_large")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_litus_lucis_core",
        CoordGrid(1821, 3166),
        guide = 2,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: Beastly launcher bind together, finishes an outfit.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.tuxedo_bowtie", "obj.tuxedo_bowtie_white")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_vagabonds_rest_core",
        CoordGrid(2018, 3705),
        guide = 3,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. I've " +
                "removed all the vowels from what I'm looking for: DB LYPT CH.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.double_eye_patch")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_moonshadow_core",
        CoordGrid(2044, 3792),
        guide = 4,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: A water mover ahead of the ship's wheel. Add a grand for the cap.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.bucket_helm_gold")),
    )
    spot(
        "dbrow.sailing_charting_current_duck_great_sound_core",
        CoordGrid(1384, 3465),
        location2 = CoordGrid(1492, 3448),
        marker = true,
        route = listOf(
            CoordGrid(1386, 3463), CoordGrid(1390, 3459), CoordGrid(1397, 3459), CoordGrid(1401, 3463), CoordGrid(1408, 3463),
            CoordGrid(1418, 3473), CoordGrid(1420, 3473), CoordGrid(1432, 3485), CoordGrid(1441, 3476), CoordGrid(1445, 3476),
            CoordGrid(1450, 3471), CoordGrid(1461, 3471), CoordGrid(1470, 3462), CoordGrid(1473, 3462), CoordGrid(1473, 3452),
            CoordGrid(1477, 3448), CoordGrid(1492, 3448),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_litus_lucis_core",
        CoordGrid(1721, 3237),
        location2 = CoordGrid(1785, 3197),
        marker = true,
        route = listOf(
            CoordGrid(1719, 3235), CoordGrid(1715, 3231), CoordGrid(1715, 3220), CoordGrid(1713, 3218), CoordGrid(1713, 3211),
            CoordGrid(1709, 3207), CoordGrid(1702, 3207), CoordGrid(1710, 3207), CoordGrid(1719, 3198), CoordGrid(1720, 3198),
            CoordGrid(1723, 3195), CoordGrid(1736, 3195), CoordGrid(1739, 3198), CoordGrid(1751, 3198), CoordGrid(1754, 3195),
            CoordGrid(1774, 3195), CoordGrid(1776, 3197), CoordGrid(1785, 3197),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_crystal_sea_core",
        CoordGrid(1920, 3296),
        location2 = CoordGrid(2059, 3299),
        marker = true,
        route = listOf(
            CoordGrid(1923, 3298), CoordGrid(1926, 3295), CoordGrid(1936, 3295), CoordGrid(1943, 3302), CoordGrid(1958, 3302),
            CoordGrid(1962, 3298), CoordGrid(1971, 3298), CoordGrid(1977, 3304), CoordGrid(1989, 3304), CoordGrid(1994, 3299),
            CoordGrid(2003, 3299), CoordGrid(2011, 3307), CoordGrid(2020, 3307), CoordGrid(2023, 3304), CoordGrid(2041, 3304),
            CoordGrid(2046, 3299), CoordGrid(2059, 3299),
        ),
    )
}

internal fun ChartingSpotRows.spots12() {
    spot(
        "dbrow.sailing_charting_current_duck_moonshadow_core",
        CoordGrid(2122, 3796),
        location2 = CoordGrid(2167, 3682),
        marker = true,
        route = listOf(
            CoordGrid(2122, 3796), CoordGrid(2120, 3794), CoordGrid(2120, 3787), CoordGrid(2121, 3786), CoordGrid(2125, 3786),
            CoordGrid(2128, 3783), CoordGrid(2128, 3774), CoordGrid(2135, 3767), CoordGrid(2135, 3759), CoordGrid(2139, 3755),
            CoordGrid(2139, 3750), CoordGrid(2148, 3741), CoordGrid(2149, 3741), CoordGrid(2158, 3732), CoordGrid(2162, 3732),
            CoordGrid(2172, 3722), CoordGrid(2174, 3722), CoordGrid(2171, 3719), CoordGrid(2171, 3710), CoordGrid(2163, 3702),
            CoordGrid(2160, 3702), CoordGrid(2157, 3699), CoordGrid(2157, 3693), CoordGrid(2158, 3692), CoordGrid(2158, 3682),
            CoordGrid(2167, 3682),
        ),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_wild_whisky_core",
        CoordGrid(1437, 3430),
        drink = "wild wood whisky",
        drinkLines = listOf("There is a party on your boat, and everyone worth inviting is invited."),
        repeatable = true,
    )
    spot(
        "dbrow.sailing_charting_drink_crate_roberts_port_core",
        CoordGrid(1926, 3394),
        drink = "robert's port",
        drinkLines = listOf(
            "The drink is very sippable... unfortunately. You down the lot.",
            "Your stomach groans. You are suddenly famished.",
        ),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_sea_shandy_core",
        CoordGrid(1783, 3252),
        drink = "sea shandy 2",
        drinkLines = listOf("The drink tastes fantastic..."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_monkfish_stout_core",
        CoordGrid(2248, 3744),
        drink = "monkfish bladder stout",
        drinkLines = listOf("The drink tastes... ugly?", "The waves around your boat start to writhe and flow in unnatural directions."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_lunarshine_core",
        CoordGrid(2030, 3829),
        drink = "lunarshine",
        drinkLines = listOf("The drink doesn't taste, it just burns in new and interesting ways.", "You feel your hair start to grow."),
    )
    spot(
        "dbrow.sailing_charting_generic_beginning_sign_core",
        CoordGrid(1529, 3405),
        flavour = listOf("The sign informs you that this is where the sea begins. You note it down in case it isn't a joke."),
    )
    spot(
        "dbrow.sailing_charting_generic_barracuda_advert_core",
        CoordGrid(1656, 3304),
        flavour = listOf("The advert describes a group of intrepid sailors known as the Barracudas. You make a note of them."),
    )
    spot(
        "dbrow.sailing_charting_generic_sabotaged_mooring_core",
        CoordGrid(1789, 3401),
        flavour = listOf(
            "Someone clearly didn't want people to be able to dock here for free. You note the lack of a suitable place to dock at " +
                "this island.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_chinchompa_table_core",
        CoordGrid(1887, 3424),
        flavour = listOf("Someone appears to have vivisected a chinchompa here, with predictable results."),
    )
    spot(
        "dbrow.sailing_charting_generic_kraken_skeleton_core",
        CoordGrid(1871, 3177),
        flavour = listOf("This dead kraken appears to be decaying very quickly. You note down what you notice about kraken weak spots."),
    )
    spot(
        "dbrow.sailing_charting_generic_jail_book_core",
        CoordGrid(1890, 3271),
        flavour = listOf(
            "The jail seems to have a startling lack of facilities, with most guests struggling to rate it more than 2 stars.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_lunar_wreck_core",
        CoordGrid(2170, 3773),
        flavour = listOf(
            "The ship seems to have been designed to float slightly above the water, and was subsequently sunk by a bird strike.",
        ),
    )
    spot(
        "dbrow.sailing_charting_spyglass_sunset_bay_core",
        CoordGrid(1470, 2980),
        marker = true,
        view = listOf(
            shot(0, true, 1469, 2979, 1500, 232, 100), shot(0, false, 1511, 2981, 100, 232, 100), shot(4, true, 1469, 2979, 1500, 10, 20),
            shot(4, false, 1511, 2981, 100, 1, 2), shot(18, true, 1469, 2979, 1500, 10, 20), shot(18, false, 1470, 2939, 100, 1, 2),
            shot(34, true, 1469, 2979, 1500, 10, 20), shot(34, false, 1445, 2968, 100, 1, 2),
        ),
        fadeOut = 50,
    )
    spot(
        "dbrow.sailing_charting_spyglass_misty_sea_core",
        CoordGrid(1387, 2840),
        marker = true,
        view = listOf(
            shot(0, true, 1387, 2840, 1500, 232, 100), shot(0, false, 1377, 2859, 100, 232, 100), shot(4, true, 1387, 2840, 1500, 10, 20),
            shot(4, false, 1377, 2859, 100, 1, 2), shot(13, true, 1387, 2840, 1500, 10, 20), shot(13, false, 1388, 2868, 100, 1, 2),
            shot(24, true, 1387, 2840, 2000, 10, 20),
        ),
        fadeOut = 35,
    )
    spot("dbrow.sailing_charting_weather_troll_dusks_maw_core", CoordGrid(1188, 2822), location2 = CoordGrid(1180, 2994), clockwise = false)
    spot(
        "dbrow.sailing_charting_current_duck_sunset_bay_core",
        CoordGrid(1422, 3046),
        location2 = CoordGrid(1387, 3148),
        marker = true,
        route = listOf(
            CoordGrid(1424, 3048), CoordGrid(1428, 3052), CoordGrid(1428, 3053), CoordGrid(1424, 3057), CoordGrid(1424, 3065),
            CoordGrid(1418, 3071), CoordGrid(1418, 3073), CoordGrid(1408, 3083), CoordGrid(1405, 3083), CoordGrid(1400, 3088),
            CoordGrid(1395, 3088), CoordGrid(1387, 3096), CoordGrid(1384, 3096), CoordGrid(1379, 3101), CoordGrid(1379, 3104),
            CoordGrid(1377, 3106), CoordGrid(1377, 3117), CoordGrid(1381, 3121), CoordGrid(1381, 3128), CoordGrid(1387, 3134),
            CoordGrid(1387, 3148),
        ),
    )
    spot(
        "dbrow.sailing_charting_current_duck_dusks_maw_core",
        CoordGrid(1259, 2876),
        location2 = CoordGrid(1104, 2900),
        marker = true,
        route = listOf(
            CoordGrid(1261, 2879), CoordGrid(1257, 2875), CoordGrid(1249, 2875), CoordGrid(1248, 2874), CoordGrid(1231, 2874),
            CoordGrid(1225, 2880), CoordGrid(1203, 2880), CoordGrid(1201, 2882), CoordGrid(1184, 2882), CoordGrid(1175, 2891),
            CoordGrid(1169, 2891), CoordGrid(1162, 2898), CoordGrid(1142, 2898), CoordGrid(1140, 2896), CoordGrid(1140, 2890),
            CoordGrid(1137, 2893), CoordGrid(1124, 2893), CoordGrid(1112, 2905), CoordGrid(1108, 2905), CoordGrid(1104, 2901),
            CoordGrid(1104, 2900),
        ),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_sunset_bay_core",
        CoordGrid(1575, 2942),
        guide = 5,
        riddle = listOf(
            "Tell me the item that completes this sequence: Unholy mould, tiara mould, sickle mould,...",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.ring_mould")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_misty_sea_core",
        CoordGrid(1322, 2628),
        guide = 1,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. I've " +
                "removed all the vowels from what I'm looking for: BBSB LSH RTNDB BSP RPLSH RT.",
            "This puzzle has two answers and you'll need to tell me both of them.",
        ),
        answers = listOf(listOf("obj.trail_bob_shirt_blue"), listOf("obj.trail_bob_shirt_purple")),
    )
    spot(
        "dbrow.sailing_charting_mermaid_guide_dusks_maw_core",
        CoordGrid(1314, 2931),
        guide = 2,
        riddle = listOf(
            "Me and my friends like playing word games and I've got a good one for you! Decipher it and tell me what it means. The " +
                "clue is: The smallest you can make your fortune teller's deck.",
            "This puzzle just has the one answer.",
        ),
        answers = listOf(listOf("obj.tarromin", "obj.unidentified_tarromin")),
    )
    spot(
        "dbrow.sailing_charting_generic_prop_wreck_core",
        CoordGrid(1448, 2896),
        flavour = listOf("This boat seems to be some sort of prop that was never intended to be seaworthy."),
    )
    spot(
        "dbrow.sailing_charting_generic_fishing_nets_core",
        CoordGrid(1439, 2716),
        flavour = listOf(
            "The wind dies down and your sails with it.",
            "There are some unfortunate fish struggling in this tangled mess of nets, weights and seaweed.",
        ),
    )
    spot(
        "dbrow.sailing_charting_generic_crab_hole_core",
        CoordGrid(1232, 3005),
        flavour = listOf(
            "The gemstone crab looks to have tried to escape here, but someone has collapsed the cave to trap it. Carcinister will " +
                "be displeased.",
        ),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_drunk_impling_core",
        CoordGrid(1426, 2865),
        drink = "impling surprise",
        drinkLines = listOf("You drink all of the fairly generic alcohol in the bottle...", "... to reveal a pre-jarred impling."),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_mystery_cider_core",
        CoordGrid(1561, 2655),
        drink = "mystery fruit cider",
        drinkLines = listOf(
            "The fruity taste is a bit like a plum.",
            "You feel you have learnt something about the nature of the mystery fruit by drinking this.",
        ),
    )
    spot(
        "dbrow.sailing_charting_drink_crate_sailing_cat_core",
        CoordGrid(1050, 2886),
        drink = "captain cat's black rum",
        drinkLines = listOf("After your drink, you hear an excited meow nearby."),
        repeatable = true,
    )
    spot(
        "dbrow.sailing_charting_spyglass_charting_tutor_core",
        CoordGrid(3051, 9388),
        marker = true,
        view = listOf(
            shot(0, true, 3051, 9388, 300, 232, 100), shot(0, false, 3045, 9388, 250, 232, 100), shot(4, true, 3051, 9388, 300, 10, 20),
            shot(4, false, 3045, 9388, 250, 1, 2),
        ),
        fadeOut = 10,
    )
}
