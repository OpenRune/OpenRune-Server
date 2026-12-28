package org.rsmod.content.skills.sailing.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import org.rsmod.map.CoordGrid

/** The shipwrecks from the OSRS Wiki's shipwreck and salvage pages, and the wreck sites the cache's map places. */
object ShipwreckTables {
    const val KEY = 0
    const val ACTIVE = 1
    const val SUNKEN = 2
    const val LEVEL = 3
    const val XP = 4
    const val SALVAGE = 5
    const val SORT_XP = 6
    const val DESPAWN_SECONDS = 7
    const val SUCCESS = 8
    const val SALVAGE_NAME = 9
    const val INSPECT_NAME = 10
    const val IDLE = 11
    const val SUNKEN_IDLE = 12
    const val SINK = 13
    const val RISE = 14

    const val SITE_WRECK = 0
    const val SITE_RAISED = 1
    const val SITE_SPOTS = 2
    const val SITE_ROTATIONS = 3

    private const val FIRST_WRECK_ROW = 57800
    private const val FIRST_SITE_ROW = 57810

    /**
     * A kind of shipwreck: its raised (`active`) and sunken locs, the Sailing level for it and its
     * salvage, the hook's and the sorting XP in tenths, how long it stays up once salvaged, and the
     * success chart per hook tier (bronze to dragon, each out of 256 at levels 1 and 99).
     */
    fun wrecks(): DBTable =
        dbTable("dbtable.sailing_shipwreck", serverOnly = true) {
            column("key", KEY, VarType.STRING)
            column("active", ACTIVE, VarType.LOC)
            column("sunken", SUNKEN, VarType.LOC)
            column("level", LEVEL, VarType.INT)
            column("xp", XP, VarType.INT)
            column("salvage", SALVAGE, VarType.OBJ)
            column("sort_xp", SORT_XP, VarType.INT)
            column("despawn_seconds", DESPAWN_SECONDS, VarType.INT)
            column("success", SUCCESS, VarType.INT)
            column("salvage_name", SALVAGE_NAME, VarType.STRING)
            column("inspect_name", INSPECT_NAME, VarType.STRING)
            column("idle", IDLE, VarType.SEQ)
            column("sunken_idle", SUNKEN_IDLE, VarType.SEQ)
            column("sink", SINK, VarType.SEQ)
            column("rise", RISE, VarType.SEQ)

            var nextRow = FIRST_WRECK_ROW

            fun wreck(
                key: String,
                active: String,
                sunken: String,
                level: Int,
                xp: Int,
                salvage: String,
                sortXp: Int,
                despawnSeconds: Int,
                success: List<Int>,
                salvageName: String,
                inspectName: String,
                idle: String,
                sunkenIdle: String,
                sink: String,
                rise: String,
            ) = row(nextRow++) {
                column(KEY, key)
                columnRSCM(ACTIVE, active)
                columnRSCM(SUNKEN, sunken)
                column(LEVEL, level)
                column(XP, xp)
                columnRSCM(SALVAGE, salvage)
                column(SORT_XP, sortXp)
                column(DESPAWN_SECONDS, despawnSeconds)
                column(SUCCESS, *success.toTypedArray())
                column(SALVAGE_NAME, salvageName)
                column(INSPECT_NAME, inspectName)
                columnRSCM(IDLE, idle)
                columnRSCM(SUNKEN_IDLE, sunkenIdle)
                columnRSCM(SINK, sink)
                columnRSCM(RISE, rise)
            }

            wreck(
                key = "small",
                active = "loc.sailing_small_shipwreck",
                sunken = "loc.sailing_small_shipwreck_stump",
                level = 15,
                xp = 100,
                salvage = "obj.sailing_small_shipwreck_salvage",
                sortXp = 55,
                despawnSeconds = 150,
                success = listOf(50, 100, 52, 105, 55, 110, 57, 115, 60, 120, 62, 125, 67, 135),
                salvageName = "Small salvage",
                inspectName = "small",
                idle = "seq.small_shipwreck_full_idle",
                sunkenIdle = "seq.small_shipwreck_depleted_idle",
                sink = "seq.small_shipwreck_full_to_depleted",
                rise = "seq.small_shipwreck_depleted_to_full",
            )
            wreck(
                key = "fishermans",
                active = "loc.sailing_fisherman_shipwreck",
                sunken = "loc.sailing_fisherman_shipwreck_stump",
                level = 26,
                xp = 170,
                salvage = "obj.sailing_fisherman_shipwreck_salvage",
                sortXp = 90,
                despawnSeconds = 180,
                success = listOf(48, 96, 50, 100, 52, 105, 55, 110, 57, 115, 60, 120, 64, 129),
                salvageName = "Fishy salvage",
                inspectName = "fisherman's",
                idle = "seq.fisherman_shipwreck_full_idle",
                sunkenIdle = "seq.fisherman_shipwreck_depleted_idle",
                sink = "seq.fisherman_shipwreck_full_to_depleted",
                rise = "seq.fisherman_shipwreck_depleted_to_full",
            )
            wreck(
                key = "barracuda",
                active = "loc.sailing_barracuda_shipwreck",
                sunken = "loc.sailing_barracuda_shipwreck_stump",
                level = 35,
                xp = 310,
                salvage = "obj.sailing_barracuda_shipwreck_salvage",
                sortXp = 155,
                despawnSeconds = 180,
                success = listOf(45, 90, 47, 94, 49, 99, 51, 103, 54, 108, 56, 112, 60, 121),
                salvageName = "Barracuda salvage",
                inspectName = "Barracuda",
                idle = "seq.barracuda_shipwreck_full_idle",
                sunkenIdle = "seq.barracuda_shipwreck_depleted_idle",
                sink = "seq.barracuda_shipwreck_full_to_depleted",
                rise = "seq.barracuda_shipwreck_depleted_to_full",
            )
            wreck(
                key = "large",
                active = "loc.sailing_large_shipwreck",
                sunken = "loc.sailing_large_shipwreck_stump",
                level = 53,
                xp = 480,
                salvage = "obj.sailing_large_shipwreck_salvage",
                sortXp = 240,
                despawnSeconds = 180,
                success = listOf(42, 84, 44, 88, 46, 92, 48, 96, 50, 100, 52, 105, 56, 113),
                salvageName = "Large salvage",
                inspectName = "large",
                idle = "seq.large_shipwreck_full_idle",
                sunkenIdle = "seq.large_shipwreck_depleted_idle",
                sink = "seq.large_shipwreck_full_to_depleted",
                rise = "seq.large_shipwreck_depleted_to_full",
            )
            wreck(
                key = "pirate",
                active = "loc.sailing_pirate_shipwreck",
                sunken = "loc.sailing_pirate_shipwreck_stump",
                level = 64,
                xp = 760,
                salvage = "obj.sailing_pirate_shipwreck_salvage",
                sortXp = 315,
                despawnSeconds = 180,
                success = listOf(40, 80, 42, 84, 44, 88, 46, 92, 48, 96, 50, 100, 54, 108),
                salvageName = "Plundered salvage",
                inspectName = "pirate",
                idle = "seq.pirate_shipwreck_full_idle",
                sunkenIdle = "seq.pirate_shipwreck_depleted_idle",
                sink = "seq.pirate_shipwreck_full_to_depleted",
                rise = "seq.pirate_shipwreck_depleted_to_full",
            )
            wreck(
                key = "mercenary",
                active = "loc.sailing_mercenary_shipwreck",
                sunken = "loc.sailing_mercenary_shipwreck_stump",
                level = 73,
                xp = 1380,
                salvage = "obj.sailing_mercenary_shipwreck_salvage",
                sortXp = 635,
                despawnSeconds = 195,
                success = listOf(32, 64, 33, 67, 35, 70, 36, 73, 38, 76, 40, 80, 43, 86),
                salvageName = "Martial salvage",
                inspectName = "mercenary",
                idle = "seq.mercenary_shipwreck_full_idle",
                sunkenIdle = "seq.mercenary_shipwreck_depleted_idle",
                sink = "seq.mercenary_shipwreck_full_to_depleted",
                rise = "seq.mercenary_shipwreck_depleted_to_full",
            )
            wreck(
                key = "fremennik",
                active = "loc.sailing_fremennik_shipwreck",
                sunken = "loc.sailing_fremennik_shipwreck_stump",
                level = 80,
                xp = 1620,
                salvage = "obj.sailing_fremennik_shipwreck_salvage",
                sortXp = 750,
                despawnSeconds = 225,
                success = listOf(28, 58, 29, 60, 30, 63, 32, 66, 33, 69, 35, 72, 37, 78),
                salvageName = "Fremennik salvage",
                inspectName = "Fremennik",
                idle = "seq.fremennik_shipwreck_full_idle",
                sunkenIdle = "seq.fremennik_shipwreck_depleted_idle",
                sink = "seq.fremennik_shipwreck_full_to_depleted",
                rise = "seq.fremennik_shipwreck_depleted_to_full",
            )
            wreck(
                key = "merchant",
                active = "loc.sailing_merchant_shipwreck",
                sunken = "loc.sailing_merchant_shipwreck_stump",
                level = 87,
                xp = 2000,
                salvage = "obj.sailing_merchant_shipwreck_salvage",
                sortXp = 950,
                despawnSeconds = 240,
                success = listOf(24, 50, 25, 52, 26, 55, 27, 57, 28, 60, 30, 62, 32, 67),
                salvageName = "Opulent salvage",
                inspectName = "merchant",
                idle = "seq.merchant_shipwreck_full_idle",
                sunkenIdle = "seq.merchant_shipwreck_depleted_idle",
                sink = "seq.merchant_shipwreck_full_to_depleted",
                rise = "seq.merchant_shipwreck_depleted_to_full",
            )
        }

    /** Each site: its kind of wreck, how many of its wrecks are raised at once, and its wrecks. */
    fun sites(): DBTable =
        dbTable("dbtable.sailing_shipwreck_site", serverOnly = true) {
            column("wreck", SITE_WRECK, VarType.LOC)
            column("raised", SITE_RAISED, VarType.INT)
            column("spots", SITE_SPOTS, VarType.COORDGRID)
            column("rotations", SITE_ROTATIONS, VarType.INT)

            var nextRow = FIRST_SITE_ROW

            fun spot(x: Int, z: Int, rotation: Int): Pair<CoordGrid, Int> = CoordGrid(x, z) to rotation

            fun site(wreck: String, raised: Int, vararg spots: Pair<CoordGrid, Int>) = row(nextRow++) {
                columnRSCM(SITE_WRECK, wreck)
                column(SITE_RAISED, raised)
                column(SITE_SPOTS, *spots.map { it.first.packed }.toTypedArray())
                column(SITE_ROTATIONS, *spots.map { it.second }.toTypedArray())
            }

            site(
                "loc.sailing_merchant_shipwreck",
                4,
                spot(1029, 2957, 2), spot(1034, 2966, 2), spot(1060, 2967, 3), spot(1063, 2975, 1),
                spot(1083, 2949, 1), spot(1093, 2952, 3),
            )
            site(
                "loc.sailing_large_shipwreck",
                4,
                spot(1546, 2636, 2), spot(1554, 2643, 2), spot(1558, 2675, 0), spot(1559, 2662, 3),
                spot(1575, 2655, 1), spot(1580, 2665, 1),
            )
            site(
                "loc.sailing_small_shipwreck",
                5,
                spot(1568, 3330, 0), spot(1574, 3326, 3), spot(1590, 3339, 0), spot(1592, 3303, 2),
                spot(1596, 3334, 3), spot(1599, 3299, 1), spot(1599, 3313, 0), spot(1604, 3318, 3),
            )
            site(
                "loc.sailing_mercenary_shipwreck",
                4,
                spot(1673, 2384, 3), spot(1683, 2381, 1), spot(1686, 2428, 2), spot(1697, 2422, 1),
                spot(1705, 2402, 0), spot(1712, 2394, 2),
            )
            site(
                "loc.sailing_mercenary_shipwreck",
                4,
                spot(1739, 2232, 1), spot(1740, 2195, 3), spot(1747, 2189, 0), spot(1750, 2237, 2),
                spot(1769, 2210, 2), spot(1780, 2211, 2),
            )
            site(
                "loc.sailing_fremennik_shipwreck",
                4,
                spot(1763, 4111, 0), spot(1767, 4090, 0), spot(1773, 4148, 0), spot(1775, 4099, 1),
                spot(1786, 4151, 1), spot(1793, 4149, 0),
            )
            site(
                "loc.sailing_pirate_shipwreck",
                4,
                spot(1792, 2869, 0), spot(1797, 2878, 0), spot(1809, 2828, 3), spot(1818, 2836, 0),
                spot(1840, 2825, 1), spot(1847, 2817, 0),
            )
            site(
                "loc.sailing_merchant_shipwreck",
                4,
                spot(1794, 3995, 0), spot(1795, 3984, 2), spot(1817, 4022, 1), spot(1822, 4011, 3),
                spot(1848, 3970, 2), spot(1852, 3979, 1),
            )
            site(
                "loc.sailing_merchant_shipwreck",
                4,
                spot(1861, 2163, 0), spot(1873, 2168, 3), spot(1885, 2117, 0), spot(1893, 2124, 1),
                spot(1905, 2140, 3), spot(1914, 2145, 0),
            )
            site(
                "loc.sailing_large_shipwreck",
                4,
                spot(1861, 2546, 2), spot(1865, 2556, 2), spot(1888, 2554, 0), spot(1899, 2549, 3),
                spot(1910, 2530, 0), spot(1914, 2543, 2),
            )
            site(
                "loc.sailing_fisherman_shipwreck",
                4,
                spot(1863, 3832, 2), spot(1871, 3828, 3), spot(1887, 3830, 2), spot(1896, 3827, 0),
                spot(1906, 3844, 2), spot(1913, 3836, 3),
            )
            site(
                "loc.sailing_pirate_shipwreck",
                4,
                spot(2088, 3656, 0), spot(2098, 3654, 0), spot(2109, 3669, 1), spot(2120, 3664, 3),
                spot(2139, 3662, 0), spot(2146, 3668, 0),
            )
            site(
                "loc.sailing_mercenary_shipwreck",
                4,
                spot(2114, 2217, 1), spot(2120, 2226, 2), spot(2123, 2192, 1), spot(2131, 2189, 1),
                spot(2163, 2192, 0), spot(2170, 2200, 3),
            )
            site(
                "loc.sailing_barracuda_shipwreck",
                2,
                spot(2127, 3386, 1), spot(2153, 3375, 0), spot(2160, 3346, 3),
            )
            site(
                "loc.sailing_barracuda_shipwreck",
                1,
                spot(2133, 3291, 2), spot(2155, 3280, 1),
            )
            site(
                "loc.sailing_pirate_shipwreck",
                4,
                spot(2177, 3804, 1), spot(2180, 3815, 0), spot(2194, 3840, 0), spot(2202, 3845, 1),
                spot(2224, 3840, 0), spot(2230, 3834, 0),
            )
            site(
                "loc.sailing_barracuda_shipwreck",
                3,
                spot(2195, 3450, 2), spot(2204, 3445, 3), spot(2235, 3474, 0), spot(2269, 3460, 0),
                spot(2282, 3467, 1),
            )
            site(
                "loc.sailing_fremennik_shipwreck",
                4,
                spot(2246, 4115, 1), spot(2257, 4114, 0), spot(2257, 4147, 0), spot(2270, 4143, 1),
                spot(2283, 4107, 3), spot(2290, 4116, 2),
            )
            site(
                "loc.sailing_barracuda_shipwreck",
                4,
                spot(2456, 3017, 0), spot(2461, 3008, 1), spot(2477, 2964, 2), spot(2478, 2993, 2),
                spot(2481, 2953, 1), spot(2481, 3001, 3),
            )
            site(
                "loc.sailing_barracuda_shipwreck",
                4,
                spot(2473, 2836, 1), spot(2481, 2839, 2), spot(2487, 2813, 2), spot(2492, 2822, 3),
                spot(2509, 2833, 3), spot(2519, 2832, 0),
            )
            site(
                "loc.sailing_barracuda_shipwreck",
                1,
                spot(2489, 2694, 3),
            )
            site(
                "loc.sailing_large_shipwreck",
                4,
                spot(2496, 2289, 0), spot(2501, 2298, 0), spot(2519, 2240, 1), spot(2532, 2243, 0),
                spot(2551, 2294, 0), spot(2556, 2280, 3),
            )
            site(
                "loc.sailing_fremennik_shipwreck",
                4,
                spot(2571, 4152, 1), spot(2581, 4147, 2), spot(2599, 4097, 1), spot(2601, 4130, 3),
                spot(2606, 4106, 0), spot(2611, 4125, 1),
            )
            site(
                "loc.sailing_pirate_shipwreck",
                4,
                spot(2626, 2539, 2), spot(2629, 2547, 0), spot(2659, 2556, 1), spot(2667, 2558, 0),
                spot(2681, 2538, 2), spot(2683, 2548, 1),
            )
            site(
                "loc.sailing_fisherman_shipwreck",
                4,
                spot(2696, 3050, 1), spot(2704, 3050, 2), spot(2723, 3027, 2), spot(2726, 3066, 3),
                spot(2730, 3034, 1), spot(2736, 3066, 2),
            )
            site(
                "loc.sailing_fisherman_shipwreck",
                4,
                spot(2752, 3324, 3), spot(2759, 3318, 2), spot(2777, 3333, 2), spot(2779, 3324, 3),
                spot(2798, 3308, 1), spot(2805, 3311, 2),
            )
            site(
                "loc.sailing_large_shipwreck",
                4,
                spot(2795, 4028, 0), spot(2804, 4024, 3), spot(2809, 3996, 1), spot(2816, 3987, 1),
                spot(2877, 4044, 3), spot(2883, 4030, 1),
            )
            site(
                "loc.sailing_barracuda_shipwreck",
                5,
                spot(2977, 2890, 3), spot(2977, 2899, 0), spot(2982, 2918, 0), spot(2990, 2924, 1),
                spot(3002, 2934, 1), spot(3007, 2925, 2), spot(3024, 2878, 0),
            )
            site(
                "loc.sailing_small_shipwreck",
                5,
                spot(3085, 2955, 0), spot(3090, 2959, 1), spot(3095, 2928, 1), spot(3096, 2934, 0),
                spot(3120, 2989, 3), spot(3125, 2984, 0), spot(3126, 2957, 2), spot(3132, 2951, 3),
            )
            site(
                "loc.sailing_barracuda_shipwreck",
                4,
                spot(3097, 2759, 0), spot(3104, 2753, 1), spot(3106, 2776, 0), spot(3110, 2768, 3),
                spot(3123, 2814, 1), spot(3127, 2823, 0),
            )
            site(
                "loc.sailing_barracuda_shipwreck",
                1,
                spot(3103, 2841, 0),
            )
            site(
                "loc.sailing_barracuda_shipwreck",
                2,
                spot(3151, 6138, 1), spot(3177, 6127, 0), spot(3184, 6098, 3),
            )
            site(
                "loc.sailing_barracuda_shipwreck",
                1,
                spot(3157, 6043, 2), spot(3179, 6032, 1),
            )
            site(
                "loc.sailing_barracuda_shipwreck",
                1,
                spot(3225, 6200, 2),
            )
            site(
                "loc.sailing_large_shipwreck",
                4,
                spot(3372, 2112, 2), spot(3382, 2119, 2), spot(3386, 2161, 0), spot(3398, 2152, 1),
                spot(3419, 2132, 3), spot(3428, 2124, 0),
            )
        }
}
