package org.rsmod.content.skills.sailing.trawling

import org.rsmod.map.CoordGrid

/** How deep a shoal swims, or a net hangs (0 is a raised net). */
public enum class Depth(public val value: Int) {
    Shallow(1),
    Moderate(2),
    Deep(3);

    public companion object {
        public fun of(value: Int): Depth? = entries.firstOrNull { it.value == value }
    }
}

/** The offcuts a shoal takes as bait. */
public enum class Bait {
    Plain,
    Either,
    Fine,
}

/**
 * A kind of shoal, from the OSRS Wiki's shoal and raw fish pages: its clickbox loc, the Fishing
 * level, the depths it swims at, how long it stops, its bait, the catch chance (Jagex's charts,
 * out of 256, from the level each step starts at) and what it yields. A mixed shoal's [fish] lists
 * each fish with its weight; a plain shoal's is its own fish.
 */
public class ShoalKind(
    public val key: String,
    public val level: Int,
    public val depths: List<Depth>,
    public val stopTicks: Int,
    public val bait: Bait,
    public val chart: List<Pair<Int, Int>>,
    public val fish: List<Pair<Fish, Int>>,
    /** One in this many successful catches is the shoal's rare fish. */
    public val rareChance: Int,
    /** One in this many successful net catches is angler's paint. */
    public val paintChance: Int,
) {
    /** The shoal's clickbox loc. */
    public val loc: String = checkNotNull(CLICKBOXES[key]) { key }
    public val mixed: Boolean = fish.size > 1

    /** The net's chance (out of 256) at [level]; a fishing rod's is [ROD_PENALTY] less. */
    public fun chance(level: Int, rod: Boolean = false): Int {
        val net = chart.lastOrNull { level >= it.first }?.second ?: 0
        return if (rod) (net - ROD_PENALTY).coerceAtLeast(0) else net
    }

    override fun toString(): String = key

    public companion object {
        /** A fishing rod's chart is 5/256 under the net's for every shoal (Jagex's charts). */
        public const val ROD_PENALTY: Int = 5

        private val CLICKBOXES: Map<String, String> =
            mapOf(
                "giant_krill" to "loc.sailing_shoal_clickbox_giant_krill",
                "haddock" to "loc.sailing_shoal_clickbox_haddock",
                "yellowfin" to "loc.sailing_shoal_clickbox_yellowfin",
                "halibut" to "loc.sailing_shoal_clickbox_halibut",
                "bluefin" to "loc.sailing_shoal_clickbox_bluefin",
                "marlin" to "loc.sailing_shoal_clickbox_marlin",
                "shimmering" to "loc.sailing_shoal_clickbox_shimmering",
                "glistening" to "loc.sailing_shoal_clickbox_glistening",
                "vibrant" to "loc.sailing_shoal_clickbox_vibrant",
            )
    }
}

/** A deep sea fish: its raw item, its Fishing XP for a net's catch, and its rare form. */
public class Fish(
    public val key: String,
    public val obj: String,
    public val xp: Double,
    public val rare: String,
) {
    /** A rod's catch gives a fifth of the net's XP. */
    public val rodXp: Double = xp / 5

    override fun toString(): String = key
}

/** A trawling net's tier (the Wiki's net table): how deep it reaches and what it catches. */
public enum class NetTier(
    public val key: String,
    public val maxDepth: Depth,
    public val maxFish: Int,
    /** The token Sailing XP for each roll at the right depth (halved at the wrong one). */
    public val rollXp: Double,
) {
    Rope("rope", Depth.Shallow, 2, 7.0),
    Linen("linen", Depth.Moderate, 3, 9.0),
    Hemp("hemp", Depth.Deep, 4, 11.0),
    Cotton("cotton", Depth.Deep, 5, 15.0);

    public companion object {
        /** Every net loc, with its tier and hull size. */
        private val BY_LOC: Map<String, Pair<NetTier, NetSize>> by lazy {
            mapOf(
                "loc.sailing_rope_trawling_net" to (Rope to NetSize.Small),
                "loc.sailing_rope_trawling_net_3x8_starboard" to (Rope to NetSize.LargeStarboard),
                "loc.sailing_rope_trawling_net_3x8_port" to (Rope to NetSize.LargePort),
                "loc.sailing_linen_trawling_net" to (Linen to NetSize.Small),
                "loc.sailing_linen_trawling_net_3x8_starboard" to (Linen to NetSize.LargeStarboard),
                "loc.sailing_linen_trawling_net_3x8_port" to (Linen to NetSize.LargePort),
                "loc.sailing_hemp_trawling_net" to (Hemp to NetSize.Small),
                "loc.sailing_hemp_trawling_net_3x8_starboard" to (Hemp to NetSize.LargeStarboard),
                "loc.sailing_hemp_trawling_net_3x8_port" to (Hemp to NetSize.LargePort),
                "loc.sailing_cotton_trawling_net" to (Cotton to NetSize.Small),
                "loc.sailing_cotton_trawling_net_3x8_starboard" to (Cotton to NetSize.LargeStarboard),
                "loc.sailing_cotton_trawling_net_3x8_port" to (Cotton to NetSize.LargePort),
            )
        }

        /** The tier and hull size of the net loc [name] (with or without its `loc.`). */
        public fun of(name: String): Pair<NetTier, NetSize>? = BY_LOC["loc." + name.removePrefix("loc.")]

        public val LOCS: List<String>
            get() = BY_LOC.keys.toList()
    }
}

/**
 * A net's hull size, which picks its animations: the raft's and skiff's 2x5 net, or one of the
 * sloop's two 3x8 nets.
 */
public enum class NetSize(
    public val idle: String,
    /** The net lowered to depth 1, 2 and 3. */
    private val lower: List<String>,
    /** The net raised to depth 1 and 2. */
    private val raise: List<String>,
    /** The net raised all the way. */
    private val reset: String,
    /** The player lowering it from raised, and from a lower depth. */
    private val drop: List<String>,
    private val humanReset: String,
    private val humanRaise: String,
    public val engage: String,
    public val humanIdle: String,
) {
    Small(
        idle = "seq.sailing_boats_trawling_net_kandarin_2x5_idle01",
        lower = listOf("seq.sailing_boats_trawling_net_kandarin_2x5_lower_level_01", "seq.sailing_boats_trawling_net_kandarin_2x5_lower_level_02", "seq.sailing_boats_trawling_net_kandarin_2x5_lower_level_03"),
        raise = listOf("seq.sailing_boats_trawling_net_kandarin_2x5_raise_level_01", "seq.sailing_boats_trawling_net_kandarin_2x5_raise_level_02"),
        reset = "seq.sailing_boats_trawling_net_kandarin_2x5_reset_01",
        drop = listOf("seq.sailing_human_trawling_net_kandarin_2x5_drop_level01", "seq.sailing_human_trawling_net_kandarin_2x5_drop_level02"),
        humanReset = "seq.sailing_human_trawling_net_kandarin_2x5_reset01",
        humanRaise = "seq.sailing_human_trawling_net_kandarin_2x5_raise_level01",
        engage = "seq.sailing_human_trawling_net_kandarin_2x5_engage01",
        humanIdle = "seq.sailing_human_trawling_net_kandarin_2x5_idle01",
    ),
    LargeStarboard(
        idle = "seq.sailing_boats_trawling_net_kandarin_3x8_idle_01",
        lower = listOf("seq.sailing_boats_trawling_net_kandarin_3x8_lower_level_01", "seq.sailing_boats_trawling_net_kandarin_3x8_lower_level_02", "seq.sailing_boats_trawling_net_kandarin_3x8_lower_level_03"),
        raise = listOf("seq.sailing_boats_trawling_net_kandarin_3x8_raise_level_01", "seq.sailing_boats_trawling_net_kandarin_3x8_raise_level_02"),
        reset = "seq.sailing_boats_trawling_net_kandarin_3x8_reset_01",
        drop = listOf("seq.sailing_human_trawling_net_kandarin_3x8_drop_level01", "seq.sailing_human_trawling_net_kandarin_3x8_drop_level02"),
        humanReset = "seq.sailing_human_trawling_net_kandarin_3x8_reset01",
        humanRaise = "seq.sailing_human_trawling_net_kandarin_3x8_raise_level01",
        engage = "seq.sailing_human_trawling_net_kandarin_3x8_engage01",
        humanIdle = "seq.sailing_human_trawling_net_kandarin_3x8_idle01",
    ),
    LargePort(
        idle = "seq.sailing_boats_trawling_net_kandarin_3x8_idle_02",
        lower = listOf("seq.sailing_boats_trawling_net_kandarin_3x8_lower_level_01_port", "seq.sailing_boats_trawling_net_kandarin_3x8_lower_level_02_port", "seq.sailing_boats_trawling_net_kandarin_3x8_lower_level_03_port"),
        raise = listOf("seq.sailing_boats_trawling_net_kandarin_3x8_raise_level_01_port", "seq.sailing_boats_trawling_net_kandarin_3x8_raise_level_02_port"),
        reset = "seq.sailing_boats_trawling_net_kandarin_3x8_reset_01_port",
        drop = listOf("seq.sailing_human_trawling_net_kandarin_3x8_drop_level01", "seq.sailing_human_trawling_net_kandarin_3x8_drop_level02"),
        humanReset = "seq.sailing_human_trawling_net_kandarin_3x8_reset01",
        humanRaise = "seq.sailing_human_trawling_net_kandarin_3x8_raise_level01",
        engage = "seq.sailing_human_trawling_net_kandarin_3x8_engage01",
        humanIdle = "seq.sailing_human_trawling_net_kandarin_3x8_idle01",
    );

    /** The net's own animation from depth [from] to [to] (one level). */
    public fun locMove(from: Int, to: Int): String =
        when {
            to > from -> lower[to - 1]
            to == 0 -> reset
            else -> raise[to - 1]
        }

    /** The player's animation for moving the net from depth [from] to [to]. */
    public fun humanMove(from: Int, to: Int): String =
        when {
            to > from -> drop[if (from == 0) 0 else 1]
            to == 0 -> humanReset
            else -> humanRaise
        }

    /** Every animation, for checking against the cache. */
    public val seqs: List<String>
        get() = listOf(idle, reset, humanReset, humanRaise, engage, humanIdle) + lower + raise + drop
}

/** One shoal's route: where it stops, in order, round a loop that takes [lapTicks]. */
public class ShoalRoute(public val name: String, public val kind: ShoalKind, public val lapTicks: Int, public val stops: List<CoordGrid>)

public object Trawling {
    public val KRILL: Fish = Fish("giant_krill", "obj.raw_giant_krill", 112.5, "obj.poh_trophydrop_giant_krill")
    public val HADDOCK: Fish = Fish("haddock", "obj.raw_haddock", 128.5, "obj.poh_trophydrop_haddock")
    public val YELLOWFIN: Fish = Fish("yellowfin", "obj.raw_yellowfin", 155.5, "obj.poh_trophydrop_yellowfin")
    public val HALIBUT: Fish = Fish("halibut", "obj.raw_halibut", 195.5, "obj.poh_trophydrop_halibut")
    public val BLUEFIN: Fish = Fish("bluefin", "obj.raw_bluefin", 220.5, "obj.poh_trophydrop_bluefin")
    public val MARLIN: Fish = Fish("marlin", "obj.raw_marlin", 265.5, "obj.poh_trophydrop_marlin")
    public val FISH: List<Fish> = listOf(KRILL, HADDOCK, YELLOWFIN, HALIBUT, BLUEFIN, MARLIN)

    private val SHALLOW = listOf(Depth.Shallow)
    private val TWO = listOf(Depth.Shallow, Depth.Moderate)
    private val ALL = listOf(Depth.Shallow, Depth.Moderate, Depth.Deep)

    /** The plain shoals' paint chance; a mixed shoal's is better. */
    private const val PAINT = 18_000
    private const val MIXED_PAINT = 16_200

    public val GIANT_KRILL: ShoalKind =
        ShoalKind("giant_krill", 69, SHALLOW, 150, Bait.Plain, listOf(69 to 26, 70 to 27, 77 to 28, 83 to 29, 90 to 30, 96 to 31), listOf(KRILL to 1), 2_000, PAINT)
    public val HADDOCK_SHOAL: ShoalKind =
        ShoalKind("haddock", 73, SHALLOW, 120, Bait.Plain, listOf(73 to 25, 78 to 26, 84 to 27, 90 to 28, 96 to 29), listOf(HADDOCK to 1), 2_000, PAINT)
    public val YELLOWFIN_SHOAL: ShoalKind =
        ShoalKind("yellowfin", 79, TWO, 100, Bait.Either, listOf(79 to 24, 81 to 25, 87 to 26, 92 to 27, 97 to 28), listOf(YELLOWFIN to 1), 4_000, PAINT)
    public val HALIBUT_SHOAL: ShoalKind =
        ShoalKind("halibut", 83, TWO, 80, Bait.Fine, listOf(83 to 23, 87 to 24, 92 to 25, 97 to 26), listOf(HALIBUT to 1), 4_000, PAINT)
    public val BLUEFIN_SHOAL: ShoalKind =
        ShoalKind("bluefin", 87, ALL, 70, Bait.Fine, listOf(87 to 22, 91 to 23, 97 to 24), listOf(BLUEFIN to 1), 6_000, PAINT)
    public val MARLIN_SHOAL: ShoalKind =
        ShoalKind("marlin", 91, ALL, 50, Bait.Fine, listOf(91 to 20, 96 to 21), listOf(MARLIN to 1), 6_000, PAINT)

    /*
     * Mixed shoals take the place of the shoal they replace for two stops: its route, stop timer
     * and bait (the Wiki), with their own depths, chart and catch.
     */
    public val SHIMMERING: ShoalKind =
        ShoalKind(
            "shimmering", 69, SHALLOW, 0, Bait.Plain,
            listOf(69 to 30, 73 to 31, 77 to 32, 82 to 33, 87 to 34, 92 to 35, 97 to 36),
            listOf(KRILL to 45, HADDOCK to 40, YELLOWFIN to 10, HALIBUT to 5), 1_000, MIXED_PAINT,
        )
    public val GLISTENING: ShoalKind =
        ShoalKind(
            "glistening", 76, TWO, 0, Bait.Fine,
            listOf(76 to 27, 77 to 28, 81 to 29, 85 to 30, 89 to 31, 93 to 32, 97 to 33),
            listOf(YELLOWFIN to 45, HALIBUT to 40, BLUEFIN to 10, MARLIN to 5), 2_000, MIXED_PAINT,
        )
    public val VIBRANT: ShoalKind =
        ShoalKind(
            "vibrant", 86, ALL, 0, Bait.Fine,
            listOf(86 to 26, 89 to 27, 93 to 28, 97 to 29),
            listOf(BLUEFIN to 50, MARLIN to 50), 3_000, MIXED_PAINT,
        )

    public val KINDS: List<ShoalKind> =
        listOf(GIANT_KRILL, HADDOCK_SHOAL, YELLOWFIN_SHOAL, HALIBUT_SHOAL, BLUEFIN_SHOAL, MARLIN_SHOAL, SHIMMERING, GLISTENING, VIBRANT)

    /** The mixed shoal that can stand in for [kind]. */
    public fun mixedFor(kind: ShoalKind): ShoalKind =
        when (kind) {
            GIANT_KRILL, HADDOCK_SHOAL -> SHIMMERING
            YELLOWFIN_SHOAL, HALIBUT_SHOAL -> GLISTENING
            else -> VIBRANT
        }

    /** A tenth of the stops a shoal leaves turn it into a mixed shoal, for two stops. */
    public const val MIXED_CHANCE: Int = 10
    public const val MIXED_STOPS: Int = 2

    /** The angler's paint a net's catch can turn up. */
    public const val PAINT_OBJ: String = "obj.sailing_paint_anglers"

    /** The fish all of a player's nets hold between them. */
    public const val NET_CAPACITY: Int = 250

    /** Ticks between a player's rolls at the net, and a rod's. */
    public const val ROLL_TICKS: Int = 3
    public const val ROD_TICKS: Int = 5

    /** A catch's extra fish: trawler's trust gives one in 20. */
    public const val TRUST_CHANCE: Int = 20

    /** The fish an empty fish crate holds. */
    public const val CRATE_FISH: Int = 10
    public const val EMPTY_CRATE: String = "obj.fish_crate_empty"

    private val CRATES: Map<String, String> =
        mapOf(
            "giant_krill" to "obj.fish_crate_giant_krill",
            "haddock" to "obj.fish_crate_haddock",
            "yellowfin" to "obj.fish_crate_yellowfin",
            "halibut" to "obj.fish_crate_halibut",
            "bluefin" to "obj.fish_crate_bluefin",
            "marlin" to "obj.fish_crate_marlin",
        )

    public fun crateOf(fish: Fish): String = checkNotNull(CRATES[fish.key]) { fish.key }

    public fun fishOf(obj: String): Fish? = FISH.firstOrNull { it.obj == obj }

    private fun c(x: Int, z: Int) = CoordGrid(x, z, 0)

    /**
     * Every shoal's route, from the Wiki's route maps (each map's numbered stops, converted from
     * its region and tile to world tiles). Rainbow Reef's map numbers no stops, so its stops run in
     * the shortest loop through them; Buccaneers' Haven's has none to go by and isn't here.
     */
    public val ROUTES: List<ShoalRoute> =
        listOf(
            ShoalRoute("Great Sound", GIANT_KRILL, 1234, listOf(c(1616, 3379), c(1580, 3387), c(1561, 3364), c(1574, 3338), c(1580, 3379), c(1560, 3370), c(1580, 3365))),
            ShoalRoute("The Simian Sea", GIANT_KRILL, 1196, listOf(c(2764, 2608), c(2782, 2629), c(2806, 2608), c(2839, 2591), c(2829, 2572), c(2795, 2559), c(2787, 2588))),
            ShoalRoute("Sunset Bay", GIANT_KRILL, 1250, listOf(c(1503, 2949), c(1569, 2936), c(1576, 2904), c(1590, 2872), c(1522, 2896), c(1494, 2888), c(1497, 2921))),
            ShoalRoute("Turtle Belt", GIANT_KRILL, 1410, listOf(c(2963, 2525), c(2944, 2545), c(2971, 2566), c(2993, 2531), c(3017, 2512), c(2985, 2502), c(2968, 2477), c(2941, 2506))),
            ShoalRoute("Anglerfish's Light", HADDOCK_SHOAL, 1303, listOf(c(2817, 2377), c(2772, 2411), c(2741, 2378), c(2775, 2340), c(2770, 2314), c(2702, 2324), c(2713, 2419), c(2783, 2431))),
            ShoalRoute("Misty Sea", HADDOCK_SHOAL, 1687, listOf(c(1521, 2758), c(1599, 2723), c(1483, 2704), c(1594, 2686), c(1587, 2629), c(1519, 2619), c(1443, 2662), c(1387, 2674), c(1409, 2720), c(1429, 2768))),
            ShoalRoute("Sea of Shells", HADDOCK_SHOAL, 1674, listOf(c(3021, 2306), c(2951, 2313), c(2974, 2365), c(3041, 2351), c(3097, 2304), c(3086, 2256), c(3096, 2214), c(3059, 2198), c(3004, 2204), c(2975, 2221))),
            ShoalRoute("The Crown Jewel", YELLOWFIN_SHOAL, 1201, listOf(c(1750, 2721), c(1668, 2654), c(1662, 2591), c(1764, 2543), c(1746, 2589), c(1704, 2660), c(1760, 2619), c(1781, 2677))),
            ShoalRoute("Deepfin Point", YELLOWFIN_SHOAL, 1611, listOf(c(1870, 2782), c(1892, 2841), c(1821, 2867), c(1796, 2804), c(1823, 2734), c(1865, 2782), c(1934, 2842), c(2014, 2787), c(1997, 2733), c(1977, 2675), c(1900, 2721))),
            ShoalRoute("Sea of Souls", YELLOWFIN_SHOAL, 1765, listOf(c(2190, 2706), c(2270, 2674), c(2303, 2690), c(2354, 2651), c(2287, 2595), c(2223, 2610), c(2191, 2641), c(2269, 2674), c(2303, 2658), c(2354, 2697), c(2224, 2738))),
            ShoalRoute("Port Roberts", HALIBUT_SHOAL, 1198, listOf(c(1908, 3376), c(1963, 3408), c(2022, 3296), c(2003, 3234), c(1988, 3160), c(1911, 3139), c(1910, 3220), c(1843, 3213), c(1845, 3290))),
            ShoalRoute("Southern Expanse", HALIBUT_SHOAL, 1315, listOf(c(1960, 2405), c(1984, 2470), c(1922, 2463), c(1912, 2438), c(1905, 2357), c(1932, 2328), c(2001, 2292), c(2037, 2374), c(2063, 2436), c(1987, 2414))),
            ShoalRoute("Rainbow Reef", BLUEFIN_SHOAL, 1337, listOf(c(2109, 2248), c(2136, 2321), c(2153, 2337), c(2146, 2383), c(2338, 2303), c(2376, 2267), c(2271, 2257), c(2257, 2272), c(2199, 2275), c(2185, 2245))),
            ShoalRoute("Brittle Isle", MARLIN_SHOAL, 854, listOf(c(1932, 4037), c(2031, 4018), c(1928, 3983), c(1866, 4084), c(2026, 4087), c(2068, 3991), c(1884, 4008), c(1923, 4109), c(2016, 3985))),
            ShoalRoute("Weissmere", MARLIN_SHOAL, 735, listOf(c(2718, 3961), c(2612, 3968), c(2600, 4069), c(2708, 4010), c(2754, 3978), c(2812, 4011), c(2853, 4011), c(2746, 4135))),
        )

    /*
     * Messages. The Wiki quotes none of trawling's, so these are ours, worded as OSRS words its
     * fishing and salvaging lines.
     */
    public const val NO_BOAT: String = "You need to be on a boat to use the trawling net."
    public const val LOWERED: String = "You lower the trawling net."
    public const val RAISED: String = "You raise the trawling net."
    public const val NET_RAISED: String = "The trawling net is already raised."
    public const val NET_DEEPEST: String = "The trawling net can't go any deeper."
    public const val NETS_FULL: String = "Your trawling nets can't hold any more fish."
    public const val NETS_EMPTY: String = "There are no fish in your trawling nets."
    public const val NO_CARGO_HOLD: String = "Your boat has no cargo hold to store the fish in."
    public const val CARGO_FULL: String = "Your cargo hold is too full to take any more fish."
    public const val INV_FULL: String = "You don't have enough inventory space to take any more fish."
    public const val WRONG_DEPTH: String = "The shoal is swimming at a different depth to your net."
    public const val RIGHT_DEPTH: String = "Your net is at the same depth as the shoal."
    public const val NEED_ROD: String = "You need a fishing rod to fish from this shoal."
    public const val ROD_CAST: String = "You cast your line into the shoal."
    public const val DISCARDED: String = "The fish left in your trawling nets swim away."
    public const val TO_CARGO: String = "The fish in your trawling nets are moved to your cargo hold."
    public const val HANDS_NUMB: String =
        "Your hands grow numb from holding the net in place for a long time without moving."

    public fun needLevel(level: Int): String = "You need a Fishing level of at least $level to catch fish from this shoal."

    public fun needOffcuts(bait: Bait): String =
        when (bait) {
            Bait.Plain -> "You need some fish offcuts to use as bait for this shoal."
            Bait.Either -> "You need some fish offcuts or fine fish offcuts to use as bait for this shoal."
            Bait.Fine -> "You need some fine fish offcuts to use as bait for this shoal."
        }

    /** The offcuts [bait] takes, in the order they're used. */
    public fun offcutsFor(bait: Bait): List<String> =
        when (bait) {
            Bait.Plain -> listOf(PLAIN_OFFCUTS)
            Bait.Either -> listOf(PLAIN_OFFCUTS, FINE_OFFCUTS)
            Bait.Fine -> listOf(FINE_OFFCUTS)
        }

    public const val PLAIN_OFFCUTS: String = "obj.brut_fish_cuts"
    public const val FINE_OFFCUTS: String = "obj.sailing_fine_fish_offcuts"
}
