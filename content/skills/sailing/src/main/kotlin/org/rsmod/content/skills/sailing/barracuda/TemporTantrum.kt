package org.rsmod.content.skills.sailing.barracuda

import org.rsmod.content.skills.sailing.BoatHull
import org.rsmod.content.skills.sailing.BoatPlacement
import org.rsmod.content.skills.sailing.DeckTile
import org.rsmod.map.CoordGrid

/**
 * A Barracuda Trial rank, unranked (0) to Marlin (3), as the trial's cache row (DB table 143,
 * column 22) gives it: the time limit in ticks (0 unranked), the rum shipments to deliver, the
 * lost supplies to collect, the first completion's bonus XP and the trial's XP; and the reward a
 * rank's first completion hands out (columns 23-25).
 */
public data class TrialRank(
    val rank: Int,
    val name: String,
    val limitTicks: Int,
    val objectives: Int,
    val supplies: Int,
    val bonusXp: Int,
    val xp: Double,
    val reward: Int,
) {
    val key: String
        get() = RANK_KEYS[rank]

    public companion object {
        public val NAMES: List<String> = listOf("Unranked", "Swordfish", "Shark", "Marlin")
        public val RANK_KEYS: List<String> = listOf("unranked", "swordfish", "shark", "marlin")
    }
}

/** A Barracuda boat out on a course: its template zone, the loc players use on it, who stands on it. */
public data class StaticShipSpec(
    val key: String,
    val placement: BoatPlacement,
    val templateZoneX: Int,
    val templateZoneZ: Int,
    /** The loc players use from their own boat (the rum crates, the toads), on deck level 0. */
    val loc: String?,
    val locTile: DeckTile?,
    val npcs: List<Pair<String, DeckTile>>,
    /** The hull players' boats can't sail through, about the ship's centre (fine units). */
    val hull: BoatHull = STATIC_SHIP_HULL,
)

/** The trial boats' hull: about three tiles across and five long, like a skiff. */
public val STATIC_SHIP_HULL: BoatHull = BoatHull(offsetX = 0, offsetZ = 0, width = 256, length = 640)

/**
 * The Tempor Tantrum, the first Barracuda Trial (OSRS Wiki: The Tempor Tantrum; layout, course
 * south of Tempoross Cove. The lost supplies and rapids are the cache map's locs in the trial's
 * area, as the map has them (the server doesn't read map locs off the sea for these).
 */
public object TemporTantrum {
    public const val KEY: String = "tempor_tantrum"
    public const val NAME: String = "Tempor Tantrum"
    public const val DBROW: Int = 7243
    public const val LEVEL: Int = 30
    public const val SAILING_STAT: String = "stat.sailing"
    public const val STORM_RESISTANCE: Int = 1
    public const val RAPID_RESISTANCE: Int = 1
    public const val CRATE_XP: Double = 15.0
    public const val COUPON: String = "obj.sawmill_coupon_oak"

    /** About one crate in 7.5 holds a sawmill coupon. */
    public const val COUPON_CHANCE: Double = 0.1333

    public const val MASTER_PARENT: String = "npc.sailing_bt_trial_master_1_parent"
    public const val MASTER_INTRO: String = "npc.sailing_bt_trial_master_1_1op"
    public const val MASTER_READY: String = "npc.sailing_bt_trial_master_1_3op"
    public const val RAT: String = "npc.sailing_bt_rat"

    public const val DELIVER_PARENT: String = "loc.sailing_bt_tempor_tantrum_north_loc_parent"
    public const val DELIVER: String = "loc.sailing_bt_tempor_tantrum_north_loc_child"
    public const val COLLECT_PARENT: String = "loc.sailing_bt_tempor_tantrum_south_loc_parent"
    public const val COLLECT: String = "loc.sailing_bt_tempor_tantrum_south_loc_child"

    /** Both boats are type 10: one zone, its deck drawn on level 1 about its centre. */
    public const val SHIP_CONFIG: Int = 10
    public const val SHIP_DECK_CENTRE: Int = 448
    public const val SHIP_DECK_LEVEL: Int = 1

    public val RALPH: StaticShipSpec =
        StaticShipSpec(
            key = "bt_ralph",
            placement = BoatPlacement(388544, 374592, 0, 1536),
            templateZoneX = 481,
            templateZoneZ = 794,
            loc = DELIVER_PARENT,
            locTile = DeckTile(3, 2),
            npcs = listOf(MASTER_PARENT to DeckTile(3, 4)),
        )

    public val RUM_BOAT: StaticShipSpec =
        StaticShipSpec(
            key = "bt_rum_boat",
            placement = BoatPlacement(388800, 354240, 0, 512),
            templateZoneX = 482,
            templateZoneZ = 794,
            loc = COLLECT_PARENT,
            locTile = DeckTile(3, 2),
            npcs = listOf(RAT to DeckTile(3, 4)),
        )

    public val SHIPS: List<StaticShipSpec> = listOf(RALPH, RUM_BOAT)

    /** Where a run starts: beside Ralph's boat, facing south. */
    public val START: BoatPlacement = BoatPlacement(388544, 373824, 0, 0)

    /** The hint arrow stands this high over the rum boat. */
    public const val HINT_HEIGHT: Int = 150

    public const val MIN_X: Int = 2940
    public const val MAX_X: Int = 3135
    public const val MIN_Z: Int = 2745
    public const val MAX_Z: Int = 2945

    public fun inBounds(x: Int, z: Int): Boolean = x in MIN_X..MAX_X && z in MIN_Z..MAX_Z

    /**
     * Objective k's lost supplies: loc `sailing_bt_tempor_tantrum_collectable_{k+1}` in the cache
     * map, shown while varbit `sailing_bt_objective{k}` is 1.
     */
    public val CRATES: List<CoordGrid> =
        listOf(
            2994 to 2891, 2978 to 2866, 2981 to 2848, 2990 to 2808, 3012 to 2768, 3057 to 2792,
            3065 to 2811, 3077 to 2825, 3078 to 2863, 3053 to 2920, 2978 to 2828, 3001 to 2788,
            3082 to 2875, 3084 to 2896, 3018 to 2889, 3001 to 2866, 3004 to 2834, 3006 to 2819,
            3028 to 2789, 3077 to 2776, 3082 to 2801, 3093 to 2835, 3093 to 2882, 3059 to 2904,
            3079 to 2906, 2963 to 2882, 2965 to 2865, 2957 to 2829, 2953 to 2809, 2966 to 2795,
            2987 to 2777, 3037 to 2762, 3030 to 2815, 3095 to 2775, 3119 to 2855, 3060 to 2883,
        ).map { (x, z) -> CoordGrid(x, z, 0) }

    /** The gentle rapids (`sailing_rapids`, 5x5) in the cache map: each one's south-west tile. */
    public val RAPIDS: List<CoordGrid> =
        listOf(
            2981 to 2785, 2981 to 2800, 2998 to 2779, 3000 to 2767, 3000 to 2808, 2952 to 2817,
            2954 to 2870, 2958 to 2840, 2975 to 2854, 2980 to 2837, 2985 to 2817, 3000 to 2856,
            3002 to 2825, 2979 to 2882, 2992 to 2880, 2993 to 2895, 3008 to 2789, 3017 to 2812,
            3018 to 2760, 3026 to 2796, 3035 to 2756, 3043 to 2774, 3052 to 2759, 3064 to 2766,
            3066 to 2791, 3068 to 2812, 3011 to 2908, 3012 to 2883, 3015 to 2897, 3025 to 2911,
            3058 to 2919, 3064 to 2895, 3071 to 2914, 3079 to 2811, 3086 to 2764, 3097 to 2771,
            3101 to 2794, 3072 to 2832, 3075 to 2853, 3091 to 2840, 3103 to 2874, 3107 to 2823,
            3114 to 2848, 3117 to 2834, 3119 to 2862, 3080 to 2898, 3099 to 2908, 3113 to 2896,
        ).map { (x, z) -> CoordGrid(x, z, 0) }

    public const val RAPID_SIZE: Int = 5

    /** The Storm Tempor's 61 lightning clouds, each kept within 2 tiles of its spot. */
    public val STORM_CLOUDS: List<CoordGrid> =
        listOf(
            2946 to 2868, 2948 to 2837, 2951 to 2801, 2962 to 2846, 2967 to 2817, 2971 to 2786,
            2973 to 2826, 2973 to 2880, 2977 to 2808, 2986 to 2846, 2990 to 2886, 2990 to 2901,
            2994 to 2795, 3002 to 2845, 3003 to 2913, 3004 to 2764, 3012 to 2779, 3016 to 2910,
            3020 to 2765, 3021 to 2801, 3025 to 2902, 3027 to 2908, 3030 to 2887, 3034 to 2784,
            3034 to 2909, 3038 to 2807, 3038 to 2893, 3039 to 2884, 3042 to 2911, 3047 to 2889,
            3047 to 2900, 3048 to 2908, 3049 to 2771, 3053 to 2914, 3055 to 2890, 3055 to 2786,
            3055 to 2900, 3059 to 2805, 3064 to 2924, 3074 to 2883, 3074 to 2903, 3075 to 2841,
            3080 to 2765, 3082 to 2796, 3082 to 2861, 3088 to 2913, 3089 to 2808, 3089 to 2892,
            3091 to 2819, 3090 to 2884, 3093 to 2855, 3100 to 2780, 3100 to 2845, 3104 to 2885,
            3107 to 2803, 3112 to 2790, 3113 to 2874, 3115 to 2827, 3116 to 2842, 3121 to 2856,
            3121 to 2887,
        ).map { (x, z) -> CoordGrid(x, z, 0) }

    /**
     * The ranks, from the cache when it has the row, else as the 242 cache has them: unranked
     * (10 supplies, 150 XP), Swordfish (180 ticks, 1:48), Shark (285 ticks) and Marlin (450 ticks).
     */
    public val RANKS: List<TrialRank>
        get() = COURSE.ranks

    private val FALLBACK = intArrayOf(0, 1, 10, 0, 1500, 180, 1, 14, 10000, 3850, 285, 2, 25, 20000, 6500, 450, 3, 36, 30000, 12500)
    private val FALLBACK_REWARDS = intArrayOf(31732, 31733, 31734)

    public val COURSE: TrialCourse =
        TrialCourse(
            key = KEY,
            name = NAME,
            dbrow = DBROW,
            level = LEVEL,
            crateXp = CRATE_XP,
            masterName = "Rum-dashed Ralph",
            masterIntro = MASTER_INTRO,
            masterReady = MASTER_READY,
            masterShip = RALPH.key,
            ships = SHIPS,
            start = START,
            hint = RUM_BOAT.key to HINT_HEIGHT,
            minX = MIN_X,
            maxX = MAX_X,
            minZ = MIN_Z,
            maxZ = MAX_Z,
            requires = TrialRequirements(stormResistance = STORM_RESISTANCE, rapidResistance = RAPID_RESISTANCE),
            coupon = COUPON,
            couponChance = COUPON_CHANCE,
            paintChance = 240,
            crateList = { CRATES },
            rapidList = { COURSE_RAPIDS },
            fallbackRanks = FALLBACK,
            fallbackRewards = FALLBACK_REWARDS,
        )

    /** The gentle rapids as a course's rapids. */
    public val COURSE_RAPIDS: List<CourseRapid> by lazy { RAPIDS.map { CourseRapid(it, RAPID_SIZE, 1) } }
}
