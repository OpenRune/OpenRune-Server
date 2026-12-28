package org.rsmod.content.skills.farming.pack

internal val SPECIAL_CROPS: List<CropSpec> =
    listOf(
        CropSpec(
            key = "goutweed",
            index = 30,
            kind = "HERB",
            name = "goutweed",
            seed = "obj.village_rare_tuber",
            produce = "obj.eadgar_goutweed_herb",
            level = 29,
            plantXp = 105.0,
            harvestXp = 45.0,
            stages = 4,
            cycleMinutes = 20,
            healthy = listOf(
                "loc.goutweed_seed",
                "loc.goutweed_1",
                "loc.goutweed_2",
                "loc.goutweed_3",
                "loc.goutweed_fullygrown",
            ),
            diseased = listOf(
                null,
                "loc.goutweed_1_diseased",
                "loc.goutweed_2_diseased",
                "loc.goutweed_3_diseased",
                null,
            ),
            dead = listOf(null, "loc.goutweed_1_dead", "loc.goutweed_2_dead", "loc.goutweed_3_dead", null),
            saveLow = 39,
            saveHigh = 80,
            diseaseMax = 26,
            deathMinutes = HERB_DEATH_MINUTES,
            magicSecateurs = true,
        ),
    )
