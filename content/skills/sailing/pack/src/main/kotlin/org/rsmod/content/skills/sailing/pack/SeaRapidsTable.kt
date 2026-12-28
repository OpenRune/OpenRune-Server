package org.rsmod.content.skills.sailing.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import org.rsmod.map.CoordGrid

/** The open sea's rapids, from the cache map. The Barracuda Trials' own are in [TrialTables]. */
object SeaRapidsTable {
    const val RAPID = 0
    const val SPOTS = 1

    private const val FIRST_ROW = 57900

    /** Each kind of rapid, and where it stands by its south-west tile. */
    fun rapids(): DBTable =
        dbTable("dbtable.sailing_sea_rapid", serverOnly = true) {
            column("rapid", RAPID, VarType.LOC)
            column("spots", SPOTS, VarType.COORDGRID)

            var nextRow = FIRST_ROW

            // Tiles as x, z after x, z.
            fun rapids(loc: String, vararg tiles: Int) = row(nextRow++) {
                columnRSCM(RAPID, loc)
                column(SPOTS, *tiles.toList().chunked(2) { (x, z) -> CoordGrid(x, z).packed }.toTypedArray())
            }

            rapids(
                "loc.sailing_charting_rapids_dusks_maw",
                1166, 2904, 1182, 2923, 1185, 2886, 1216, 2851, 1250, 2864,
            )
            rapids(
                "loc.sailing_charting_rapids_misty_sea",
                1290, 2680, 1301, 2625, 1308, 2661, 1498, 2743,
            )
            rapids(
                "loc.sailing_charting_rapids_sunset_bay",
                1385, 3009, 1403, 3028, 1541, 2902, 1551, 2914, 1552, 2883, 1559, 2934,
                1568, 2893, 1570, 2928, 1572, 2915, 1575, 2903, 1585, 2887,
            )
            rapids(
                "loc.sailing_charting_rapids_wyrms_waters",
                1570, 2841, 1595, 2824, 1669, 2808, 1695, 2790,
            )
            rapids(
                "loc.sailing_charting_rapids_great_sound",
                1537, 3337, 1558, 3330, 1543, 3409, 1571, 3405,
            )
            rapids(
                "loc.sailing_charting_rapids_sapphire_sea",
                1687, 2604, 1730, 2663, 1768, 2643, 1881, 2549, 1899, 2515,
            )
            rapids(
                "loc.sailing_charting_rapids_southern_expanse",
                1754, 2449, 1792, 2304, 1809, 2324, 1997, 2425, 2015, 2411,
            )
            rapids(
                "loc.sailing_charting_rapids_aureum_coast",
                1751, 2868, 1757, 2845, 1731, 2905, 1758, 2912, 1761, 2889, 1773, 2927,
            )
            rapids(
                "loc.sailing_charting_rapids_litus_lucis",
                1743, 3194, 1772, 3194, 1797, 3160, 1824, 3154, 1849, 3149,
            )
            rapids(
                "loc.sailing_charting_rapids_crabclaw_bay",
                1753, 3446, 1777, 3449, 1813, 3345, 1832, 3367,
            )
            rapids(
                "loc.sailing_charting_rapids_everwinter_sea",
                1767, 4011, 1773, 4121, 1808, 3983, 1809, 4020, 1834, 3991,
            )
            rapids(
                "loc.sailing_charting_rapids_the_everdeep",
                1810, 2711, 1847, 2743, 1941, 2604, 1975, 2606, 1922, 2637, 1955, 2659,
                1979, 2625,
            )
            rapids(
                "loc.sailing_charting_rapids_fortis_bay",
                1792, 2961, 1829, 2983, 1833, 2953, 1798, 3040, 1820, 3048, 1844, 3057,
                1904, 2973, 1906, 2992, 1865, 3075, 1866, 3130, 1873, 3095, 1874, 3114,
            )
            rapids(
                "loc.sailing_charting_rapids_crystal_sea",
                1854, 3280, 1860, 3318, 1908, 3267, 1916, 3324,
            )
            rapids(
                "loc.sailing_charting_rapids_pilgrims_passage",
                1882, 3334, 1883, 3356, 1884, 3378, 1857, 3406, 1863, 3416, 1866, 3434,
                1878, 3446, 1894, 3447, 1906, 3450,
            )
            rapids(
                "loc.sailing_charting_rapids_hosidian_sea",
                1877, 3563, 1879, 3541, 2007, 3533, 2013, 3549, 2034, 3578,
            )
            rapids(
                "loc.sailing_charting_rapids_gulf_of_kourend",
                1856, 3721, 1856, 3742, 1856, 3757, 1862, 3732, 1862, 3767, 1863, 3751,
                1856, 3835, 1886, 3835,
            )
            rapids(
                "loc.sailing_charting_rapids_winters_edge",
                1871, 3963, 1878, 3950, 2005, 3885, 2014, 3879,
            )
            rapids(
                "loc.sailing_charting_rapids_western_gate",
                1927, 2871, 1929, 2827, 1956, 2849, 2025, 2901, 2043, 2914,
            )
            rapids(
                "loc.sailing_charting_rapids_vagabonds_rest",
                2007, 3690, 2016, 3661, 2070, 3627, 2080, 3639, 2086, 3623, 2096, 3637,
                2064, 3669, 2107, 3648, 2113, 3686, 2115, 3667, 2130, 3678,
            )
            rapids(
                "loc.sailing_charting_rapids_barracuda_belt",
                2052, 2646, 2080, 2648, 2178, 2603, 2209, 2587, 2234, 2570,
            )
            rapids(
                "loc.sailing_charting_rapids_soul_bay",
                2073, 2742, 2078, 2694, 2076, 2857, 2078, 2875, 2088, 2846, 2104, 2835,
                2132, 2802, 2120, 2820,
            )
            rapids(
                "loc.sailing_charting_rapids_zul_egil",
                2076, 3027, 2102, 3059, 2196, 3009, 2200, 3031,
            )
            rapids(
                "loc.sailing_charting_rapids_porth_neigwl",
                2060, 3136, 2091, 3196, 2122, 3154, 2141, 3166, 2145, 3144, 2150, 3181,
                2153, 3194, 2143, 3222, 2146, 3204, 3167, 5974, 3170, 5956,
            )
            rapids(
                "loc.sailing_charting_rapids_tirannwn_bight",
                2063, 3315, 2066, 3290, 2121, 3397, 2133, 3392, 3145, 6149, 3157, 6144,
            )
            rapids(
                "loc.sailing_charting_rapids_moonshadow",
                2063, 3797, 2105, 3788, 2122, 3786, 2149, 3787,
            )
            rapids(
                "loc.sailing_charting_rapids_lunar_sea",
                2055, 3933, 2088, 3958, 2196, 4013, 2213, 4024,
            )
            rapids(
                "loc.sailing_charting_rapids_lunar_bay",
                2150, 3842, 2161, 3875, 2166, 3851, 2170, 3866, 2148, 3914, 2160, 3920,
                2164, 3951, 2172, 3924, 2174, 3938,
            )
            rapids(
                "loc.sailing_charting_rapids_sea_of_souls",
                2188, 2704, 2210, 2739, 2185, 2767, 2203, 2761, 2224, 2759, 2249, 2736,
                2286, 2698, 2246, 2770, 2258, 2776, 2272, 2777, 2286, 2775, 2304, 2781,
            )
            rapids(
                "loc.sailing_charting_rapids_rainbow_reef",
                2276, 2202, 2293, 2194, 2240, 2368, 2270, 2407,
            )
            rapids(
                "loc.sailing_charting_rapids_piscatoris_sea",
                2269, 3697, 2274, 3683, 2261, 3734, 2281, 3712,
            )
            rapids(
                "loc.sailing_charting_rapids_kannski_tides",
                2287, 3949, 2297, 3924, 2392, 3900, 2415, 3897,
            )
            rapids(
                "loc.sailing_charting_rapids_breakbone_strait",
                2330, 2863, 2355, 2828, 2368, 2896, 2407, 2880,
            )
            rapids(
                "loc.sailing_charting_rapids_fremennik_strait",
                2352, 3779, 2378, 3697, 2404, 3690, 2419, 3658,
            )
            rapids(
                "loc.sailing_charting_rapids_the_skullhorde",
                2384, 2382, 2386, 2419, 2416, 2385, 2453, 2466, 2466, 2440, 2456, 2531,
            )
            rapids(
                "loc.sailing_charting_rapids_vs_belt",
                2427, 3831, 2428, 3817, 2430, 3787, 2430, 3799, 2423, 3859, 2425, 3842,
                2529, 3827, 2551, 3830,
            )
            rapids(
                "loc.sailing_charting_rapids_stoneheart_sea",
                2416, 4019, 2427, 3993, 2442, 4013, 2486, 4004,
            )
            rapids(
                "loc.sailing_charting_rapids_the_lonely_sea",
                2465, 2274, 2489, 2281,
            )
            rapids(
                "loc.sailing_charting_rapids_mythic_sea",
                2467, 2747, 2476, 2745, 2488, 2742, 2432, 2765, 2442, 2801, 2497, 2743,
                2508, 2736, 2496, 2788, 2555, 2752,
            )
            rapids(
                "loc.sailing_charting_rapids_grandroot_bay",
                2484, 3639, 2445, 3659, 2476, 3704, 2484, 3665,
            )
            rapids(
                "loc.sailing_charting_rapids_fremensund",
                2516, 3705, 2528, 3705, 2497, 3719, 2505, 3713, 2547, 3714, 2555, 3727,
                2582, 3650, 2609, 3687, 2652, 3731, 2683, 3739,
            )
            rapids(
                "loc.sailing_charting_rapids_ooglog_channel",
                2575, 2829, 2626, 2755, 2661, 2753, 2626, 2887,
            )
            rapids(
                "loc.sailing_charting_rapids_the_simian_sea",
                2633, 2620, 2662, 2618, 2643, 2624, 2655, 2628, 2679, 2625, 2697, 2561,
                2817, 2643, 2843, 2658,
            )
            rapids(
                "loc.sailing_charting_rapids_feldip_gulf",
                2653, 2971, 2688, 2997, 2689, 2968, 2697, 2989, 2698, 2969, 2703, 2979,
                2748, 2979,
            )
            rapids(
                "loc.sailing_charting_rapids_idestia_strait",
                2624, 3857, 2624, 3884, 2721, 3857, 2730, 3870,
            )
            rapids(
                "loc.sailing_charting_rapids_kharazi_strait",
                2697, 2804, 2717, 2810, 2736, 2814, 2756, 2818, 2773, 2819, 2793, 2819,
                2808, 2817, 2848, 2795, 2882, 2817, 2890, 2851, 2915, 2836,
            )
            rapids(
                "loc.sailing_charting_rapids_gutanoth_bay",
                2705, 3061, 2730, 3055, 2736, 3010,
            )
            rapids(
                "loc.sailing_charting_rapids_strait_of_khazard",
                2714, 3102, 2723, 3101, 2695, 3193, 2701, 3145,
            )
            rapids(
                "loc.sailing_charting_rapids_brimhaven_passage",
                2756, 3267, 2759, 3291, 2791, 3290, 2793, 3266,
            )
            rapids(
                "loc.sailing_charting_rapids_catherby_bay",
                2784, 3331, 2784, 3358, 2866, 3357, 2874, 3344,
            )
            rapids(
                "loc.sailing_charting_rapids_weissmere",
                2792, 3890, 2761, 3980, 2772, 3992, 2782, 4003, 2796, 4009, 2807, 4004,
                2825, 3924,
            )
            rapids(
                "loc.sailing_charting_rapids_anglerfishs_light",
                2821, 2338, 2829, 2317, 2856, 2304, 2858, 2359, 2883, 2312, 2915, 2347,
            )
            rapids(
                "loc.sailing_charting_rapids_red_reef",
                2819, 2529, 2819, 2544, 2833, 2530, 2847, 2524, 2848, 2512, 2856, 2500,
                2897, 2551, 2915, 2496, 2923, 2535,
            )
            rapids(
                "loc.sailing_charting_rapids_arrow_passage",
                2885, 2743, 2886, 2701, 2925, 2739, 2935, 2694,
            )
            rapids(
                "loc.sailing_charting_rapids_rimmington_strait",
                2894, 3228, 2887, 3312, 2903, 3273,
            )
            rapids(
                "loc.sailing_charting_rapids_weiss_melt",
                2941, 3966, 2880, 4037, 2890, 4083, 2916, 4053,
            )
            rapids(
                "loc.sailing_charting_rapids_turtle_belt",
                2987, 2632, 3011, 2613, 3018, 2561, 3068, 2601, 3009, 2637, 3013, 2649,
                3025, 2662, 3036, 2671, 3051, 2681,
            )
            rapids(
                "loc.sailing_charting_rapids_mudskipper_sound",
                3004, 3024, 3005, 3066, 3006, 3039, 3006, 3054, 2975, 3105, 2994, 3074,
                2951, 3162, 3041, 3049,
            )
            rapids(
                "loc.sailing_charting_rapids_kharidian_sea",
                3017, 2958, 3033, 2955, 3087, 3004, 3131, 2966,
            )
            rapids(
                "loc.sailing_charting_rapids_bay_of_sarim",
                3008, 3109, 3037, 3100, 3062, 3143, 3085, 3141, 3127, 3143,
            )
            rapids(
                "loc.sailing_charting_rapids_sea_of_shells",
                3080, 2269, 3117, 2267, 3121, 2295, 3079, 2399, 3081, 2412, 3088, 2425,
                3102, 2389, 3114, 2384, 3128, 2380,
            )
            rapids(
                "loc.sailing_charting_rapids_menaphite_sea",
                3102, 2726, 3127, 2710, 3169, 2624, 3191, 2664,
            )
            rapids(
                "loc.sailing_charting_rapids_lumbridge_basin",
                3124, 3010, 3165, 3124, 3167, 3085,
            )
            rapids(
                "loc.sailing_charting_rapids_bay_of_elidinis",
                3221, 2586, 3201, 2624, 3227, 2672, 3300, 2696,
            )
            rapids(
                "loc.sailing_charting_rapids_pearl_bank",
                3274, 2257, 3310, 2293, 3275, 2304, 3294, 2308, 3305, 2314, 3310, 2342,
                3315, 2319, 3317, 2335, 3363, 2289,
            )
            rapids(
                "loc.sailing_charting_rapids_tortugan_sea",
                3332, 2419, 3353, 2369, 3359, 2412, 3381, 2373,
            )
            rapids(
                "loc.sailing_rapids_strong",
                2400, 2909, 2432, 2907,
            )
        }
}
