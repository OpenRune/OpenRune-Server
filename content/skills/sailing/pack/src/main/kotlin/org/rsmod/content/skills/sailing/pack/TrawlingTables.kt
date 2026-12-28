package org.rsmod.content.skills.sailing.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import org.rsmod.map.CoordGrid

/** Deep sea trawling's fish, shoals and routes, from the OSRS Wiki's shoal and raw fish pages. */
object TrawlingTables {
    const val FISH_RAW = 0
    const val FISH_XP = 1
    const val FISH_RARE = 2
    const val FISH_CRATE = 3

    const val KEY = 0
    const val CLICKBOX = 1
    const val LEVEL = 2
    const val DEPTHS = 3
    const val STOP_TICKS = 4
    const val BAIT = 5
    const val CHART = 6
    const val FISH = 7
    const val FISH_WEIGHTS = 8
    const val RARE_CHANCE = 9
    const val PAINT_CHANCE = 10
    const val MIXED = 11

    const val ROUTE_NAME = 0
    const val ROUTE_SHOAL = 1
    const val ROUTE_LAP_TICKS = 2
    const val ROUTE_STOPS = 3

    private const val FIRST_FISH_ROW = 57850
    private const val FIRST_SHOAL_ROW = 57860
    private const val FIRST_ROUTE_ROW = 57870

    /** Each deep sea fish: its raw item, a net catch's Fishing XP in tenths, its rare form and its crate. */
    fun fish(): DBTable =
        dbTable("dbtable.sailing_trawling_fish", serverOnly = true) {
            column("raw", FISH_RAW, VarType.OBJ)
            column("xp", FISH_XP, VarType.INT)
            column("rare", FISH_RARE, VarType.OBJ)
            column("crate", FISH_CRATE, VarType.OBJ)

            var nextRow = FIRST_FISH_ROW

            fun fish(raw: String, xp: Int, rare: String, crate: String) = row(nextRow++) {
                columnRSCM(FISH_RAW, raw)
                column(FISH_XP, xp)
                columnRSCM(FISH_RARE, rare)
                columnRSCM(FISH_CRATE, crate)
            }

            fish("obj.raw_giant_krill", 1125, "obj.poh_trophydrop_giant_krill", "obj.fish_crate_giant_krill")
            fish("obj.raw_haddock", 1285, "obj.poh_trophydrop_haddock", "obj.fish_crate_haddock")
            fish("obj.raw_yellowfin", 1555, "obj.poh_trophydrop_yellowfin", "obj.fish_crate_yellowfin")
            fish("obj.raw_halibut", 1955, "obj.poh_trophydrop_halibut", "obj.fish_crate_halibut")
            fish("obj.raw_bluefin", 2205, "obj.poh_trophydrop_bluefin", "obj.fish_crate_bluefin")
            fish("obj.raw_marlin", 2655, "obj.poh_trophydrop_marlin", "obj.fish_crate_marlin")
        }

    /**
     * Each kind of shoal: its clickbox loc, the Fishing level, the depths it swims at (1 shallow to
     * 3 deep), how long it stops, its bait (0 plain offcuts, 1 either, 2 fine), the catch chance out
     * of 256 from each level it steps up at, its fish and their weights, one in how many catches is a
     * rare fish and angler's paint, and the mixed shoal that can stand in for it.
     */
    fun shoals(): DBTable =
        dbTable("dbtable.sailing_shoal", serverOnly = true) {
            column("key", KEY, VarType.STRING)
            column("clickbox", CLICKBOX, VarType.LOC)
            column("level", LEVEL, VarType.INT)
            column("depths", DEPTHS, VarType.INT)
            column("stop_ticks", STOP_TICKS, VarType.INT)
            column("bait", BAIT, VarType.INT)
            column("chart", CHART, VarType.INT)
            column("fish", FISH, VarType.OBJ)
            column("fish_weights", FISH_WEIGHTS, VarType.INT)
            column("rare_chance", RARE_CHANCE, VarType.INT)
            column("paint_chance", PAINT_CHANCE, VarType.INT)
            column("mixed", MIXED, VarType.LOC)

            var nextRow = FIRST_SHOAL_ROW

            fun shoal(
                key: String,
                clickbox: String,
                level: Int,
                depths: List<Int>,
                bait: Int,
                chart: List<Int>,
                fish: List<Pair<String, Int>>,
                rareChance: Int,
                paintChance: Int,
                stopTicks: Int = 0,
                mixed: String? = null,
            ) = row(nextRow++) {
                column(KEY, key)
                columnRSCM(CLICKBOX, clickbox)
                column(LEVEL, level)
                column(DEPTHS, *depths.toTypedArray())
                column(STOP_TICKS, stopTicks)
                column(BAIT, bait)
                column(CHART, *chart.toTypedArray())
                columnRSCM(FISH, *fish.map { it.first }.toTypedArray())
                column(FISH_WEIGHTS, *fish.map { it.second }.toTypedArray())
                column(RARE_CHANCE, rareChance)
                column(PAINT_CHANCE, paintChance)
                if (mixed != null) columnRSCM(MIXED, mixed)
            }

            shoal(
                key = "giant_krill",
                clickbox = "loc.sailing_shoal_clickbox_giant_krill",
                level = 69,
                depths = listOf(1),
                stopTicks = 150,
                bait = 0,
                chart = listOf(69, 26, 70, 27, 77, 28, 83, 29, 90, 30, 96, 31),
                fish = listOf("obj.raw_giant_krill" to 1),
                rareChance = 2000,
                paintChance = 18000,
                mixed = "loc.sailing_shoal_clickbox_shimmering",
            )
            shoal(
                key = "haddock",
                clickbox = "loc.sailing_shoal_clickbox_haddock",
                level = 73,
                depths = listOf(1),
                stopTicks = 120,
                bait = 0,
                chart = listOf(73, 25, 78, 26, 84, 27, 90, 28, 96, 29),
                fish = listOf("obj.raw_haddock" to 1),
                rareChance = 2000,
                paintChance = 18000,
                mixed = "loc.sailing_shoal_clickbox_shimmering",
            )
            shoal(
                key = "yellowfin",
                clickbox = "loc.sailing_shoal_clickbox_yellowfin",
                level = 79,
                depths = listOf(1, 2),
                stopTicks = 100,
                bait = 1,
                chart = listOf(79, 24, 81, 25, 87, 26, 92, 27, 97, 28),
                fish = listOf("obj.raw_yellowfin" to 1),
                rareChance = 4000,
                paintChance = 18000,
                mixed = "loc.sailing_shoal_clickbox_glistening",
            )
            shoal(
                key = "halibut",
                clickbox = "loc.sailing_shoal_clickbox_halibut",
                level = 83,
                depths = listOf(1, 2),
                stopTicks = 80,
                bait = 2,
                chart = listOf(83, 23, 87, 24, 92, 25, 97, 26),
                fish = listOf("obj.raw_halibut" to 1),
                rareChance = 4000,
                paintChance = 18000,
                mixed = "loc.sailing_shoal_clickbox_glistening",
            )
            shoal(
                key = "bluefin",
                clickbox = "loc.sailing_shoal_clickbox_bluefin",
                level = 87,
                depths = listOf(1, 2, 3),
                stopTicks = 70,
                bait = 2,
                chart = listOf(87, 22, 91, 23, 97, 24),
                fish = listOf("obj.raw_bluefin" to 1),
                rareChance = 6000,
                paintChance = 18000,
                mixed = "loc.sailing_shoal_clickbox_vibrant",
            )
            shoal(
                key = "marlin",
                clickbox = "loc.sailing_shoal_clickbox_marlin",
                level = 91,
                depths = listOf(1, 2, 3),
                stopTicks = 50,
                bait = 2,
                chart = listOf(91, 20, 96, 21),
                fish = listOf("obj.raw_marlin" to 1),
                rareChance = 6000,
                paintChance = 18000,
                mixed = "loc.sailing_shoal_clickbox_vibrant",
            )

            // Mixed shoals keep the route, stop timer and bait of the shoal they stand in for.
            shoal(
                key = "shimmering",
                clickbox = "loc.sailing_shoal_clickbox_shimmering",
                level = 69,
                depths = listOf(1),
                bait = 0,
                chart = listOf(69, 30, 73, 31, 77, 32, 82, 33, 87, 34, 92, 35, 97, 36),
                fish = listOf("obj.raw_giant_krill" to 45, "obj.raw_haddock" to 40, "obj.raw_yellowfin" to 10, "obj.raw_halibut" to 5),
                rareChance = 1000,
                paintChance = 16200,
            )
            shoal(
                key = "glistening",
                clickbox = "loc.sailing_shoal_clickbox_glistening",
                level = 76,
                depths = listOf(1, 2),
                bait = 2,
                chart = listOf(76, 27, 77, 28, 81, 29, 85, 30, 89, 31, 93, 32, 97, 33),
                fish = listOf("obj.raw_yellowfin" to 45, "obj.raw_halibut" to 40, "obj.raw_bluefin" to 10, "obj.raw_marlin" to 5),
                rareChance = 2000,
                paintChance = 16200,
            )
            shoal(
                key = "vibrant",
                clickbox = "loc.sailing_shoal_clickbox_vibrant",
                level = 86,
                depths = listOf(1, 2, 3),
                bait = 2,
                chart = listOf(86, 26, 89, 27, 93, 28, 97, 29),
                fish = listOf("obj.raw_bluefin" to 50, "obj.raw_marlin" to 50),
                rareChance = 3000,
                paintChance = 16200,
            )
        }

    /**
     * Every shoal's route, from the Wiki's route maps (each map's numbered stops, converted from its
     * region and tile to world tiles), and the ticks a lap takes. Rainbow Reef's map numbers no
     * stops, so its stops run in the shortest loop through them; Buccaneers' Haven's has none to go
     * by and isn't here.
     */
    fun routes(): DBTable =
        dbTable("dbtable.sailing_shoal_route", serverOnly = true) {
            column("name", ROUTE_NAME, VarType.STRING)
            column("shoal", ROUTE_SHOAL, VarType.LOC)
            column("lap_ticks", ROUTE_LAP_TICKS, VarType.INT)
            column("stops", ROUTE_STOPS, VarType.COORDGRID)

            var nextRow = FIRST_ROUTE_ROW

            fun route(name: String, shoal: String, lapTicks: Int, stops: List<CoordGrid>) = row(nextRow++) {
                column(ROUTE_NAME, name)
                columnRSCM(ROUTE_SHOAL, shoal)
                column(ROUTE_LAP_TICKS, lapTicks)
                column(ROUTE_STOPS, *stops.map { it.packed }.toTypedArray())
            }

            route(
                "Great Sound",
                "loc.sailing_shoal_clickbox_giant_krill",
                1234,
                listOf(
                    CoordGrid(1616, 3379), CoordGrid(1580, 3387), CoordGrid(1561, 3364), CoordGrid(1574, 3338),
                    CoordGrid(1580, 3379), CoordGrid(1560, 3370), CoordGrid(1580, 3365),
                ),
            )
            route(
                "The Simian Sea",
                "loc.sailing_shoal_clickbox_giant_krill",
                1196,
                listOf(
                    CoordGrid(2764, 2608), CoordGrid(2782, 2629), CoordGrid(2806, 2608), CoordGrid(2839, 2591),
                    CoordGrid(2829, 2572), CoordGrid(2795, 2559), CoordGrid(2787, 2588),
                ),
            )
            route(
                "Sunset Bay",
                "loc.sailing_shoal_clickbox_giant_krill",
                1250,
                listOf(
                    CoordGrid(1503, 2949), CoordGrid(1569, 2936), CoordGrid(1576, 2904), CoordGrid(1590, 2872),
                    CoordGrid(1522, 2896), CoordGrid(1494, 2888), CoordGrid(1497, 2921),
                ),
            )
            route(
                "Turtle Belt",
                "loc.sailing_shoal_clickbox_giant_krill",
                1410,
                listOf(
                    CoordGrid(2963, 2525), CoordGrid(2944, 2545), CoordGrid(2971, 2566), CoordGrid(2993, 2531),
                    CoordGrid(3017, 2512), CoordGrid(2985, 2502), CoordGrid(2968, 2477), CoordGrid(2941, 2506),
                ),
            )
            route(
                "Anglerfish's Light",
                "loc.sailing_shoal_clickbox_haddock",
                1303,
                listOf(
                    CoordGrid(2817, 2377), CoordGrid(2772, 2411), CoordGrid(2741, 2378), CoordGrid(2775, 2340),
                    CoordGrid(2770, 2314), CoordGrid(2702, 2324), CoordGrid(2713, 2419), CoordGrid(2783, 2431),
                ),
            )
            route(
                "Misty Sea",
                "loc.sailing_shoal_clickbox_haddock",
                1687,
                listOf(
                    CoordGrid(1521, 2758), CoordGrid(1599, 2723), CoordGrid(1483, 2704), CoordGrid(1594, 2686),
                    CoordGrid(1587, 2629), CoordGrid(1519, 2619), CoordGrid(1443, 2662), CoordGrid(1387, 2674),
                    CoordGrid(1409, 2720), CoordGrid(1429, 2768),
                ),
            )
            route(
                "Sea of Shells",
                "loc.sailing_shoal_clickbox_haddock",
                1674,
                listOf(
                    CoordGrid(3021, 2306), CoordGrid(2951, 2313), CoordGrid(2974, 2365), CoordGrid(3041, 2351),
                    CoordGrid(3097, 2304), CoordGrid(3086, 2256), CoordGrid(3096, 2214), CoordGrid(3059, 2198),
                    CoordGrid(3004, 2204), CoordGrid(2975, 2221),
                ),
            )
            route(
                "The Crown Jewel",
                "loc.sailing_shoal_clickbox_yellowfin",
                1201,
                listOf(
                    CoordGrid(1750, 2721), CoordGrid(1668, 2654), CoordGrid(1662, 2591), CoordGrid(1764, 2543),
                    CoordGrid(1746, 2589), CoordGrid(1704, 2660), CoordGrid(1760, 2619), CoordGrid(1781, 2677),
                ),
            )
            route(
                "Deepfin Point",
                "loc.sailing_shoal_clickbox_yellowfin",
                1611,
                listOf(
                    CoordGrid(1870, 2782), CoordGrid(1892, 2841), CoordGrid(1821, 2867), CoordGrid(1796, 2804),
                    CoordGrid(1823, 2734), CoordGrid(1865, 2782), CoordGrid(1934, 2842), CoordGrid(2014, 2787),
                    CoordGrid(1997, 2733), CoordGrid(1977, 2675), CoordGrid(1900, 2721),
                ),
            )
            route(
                "Sea of Souls",
                "loc.sailing_shoal_clickbox_yellowfin",
                1765,
                listOf(
                    CoordGrid(2190, 2706), CoordGrid(2270, 2674), CoordGrid(2303, 2690), CoordGrid(2354, 2651),
                    CoordGrid(2287, 2595), CoordGrid(2223, 2610), CoordGrid(2191, 2641), CoordGrid(2269, 2674),
                    CoordGrid(2303, 2658), CoordGrid(2354, 2697), CoordGrid(2224, 2738),
                ),
            )
            route(
                "Port Roberts",
                "loc.sailing_shoal_clickbox_halibut",
                1198,
                listOf(
                    CoordGrid(1908, 3376), CoordGrid(1963, 3408), CoordGrid(2022, 3296), CoordGrid(2003, 3234),
                    CoordGrid(1988, 3160), CoordGrid(1911, 3139), CoordGrid(1910, 3220), CoordGrid(1843, 3213),
                    CoordGrid(1845, 3290),
                ),
            )
            route(
                "Southern Expanse",
                "loc.sailing_shoal_clickbox_halibut",
                1315,
                listOf(
                    CoordGrid(1960, 2405), CoordGrid(1984, 2470), CoordGrid(1922, 2463), CoordGrid(1912, 2438),
                    CoordGrid(1905, 2357), CoordGrid(1932, 2328), CoordGrid(2001, 2292), CoordGrid(2037, 2374),
                    CoordGrid(2063, 2436), CoordGrid(1987, 2414),
                ),
            )
            route(
                "Rainbow Reef",
                "loc.sailing_shoal_clickbox_bluefin",
                1337,
                listOf(
                    CoordGrid(2109, 2248), CoordGrid(2136, 2321), CoordGrid(2153, 2337), CoordGrid(2146, 2383),
                    CoordGrid(2338, 2303), CoordGrid(2376, 2267), CoordGrid(2271, 2257), CoordGrid(2257, 2272),
                    CoordGrid(2199, 2275), CoordGrid(2185, 2245),
                ),
            )
            route(
                "Brittle Isle",
                "loc.sailing_shoal_clickbox_marlin",
                854,
                listOf(
                    CoordGrid(1932, 4037), CoordGrid(2031, 4018), CoordGrid(1928, 3983), CoordGrid(1866, 4084),
                    CoordGrid(2026, 4087), CoordGrid(2068, 3991), CoordGrid(1884, 4008), CoordGrid(1923, 4109),
                    CoordGrid(2016, 3985),
                ),
            )
            route(
                "Weissmere",
                "loc.sailing_shoal_clickbox_marlin",
                735,
                listOf(
                    CoordGrid(2718, 3961), CoordGrid(2612, 3968), CoordGrid(2600, 4069), CoordGrid(2708, 4010),
                    CoordGrid(2754, 3978), CoordGrid(2812, 4011), CoordGrid(2853, 4011), CoordGrid(2746, 4135),
                ),
            )
        }
}
