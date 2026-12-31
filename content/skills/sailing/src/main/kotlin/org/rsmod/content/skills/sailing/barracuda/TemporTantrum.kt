package org.rsmod.content.skills.sailing.barracuda

import org.rsmod.content.skills.sailing.BoatHull
import org.rsmod.content.skills.sailing.BoatPlacement
import org.rsmod.content.skills.sailing.DeckTile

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

    public val COURSE: TrialCourse =
        TrialCourse(
            key = KEY,
            name = NAME,
            row = "dbrow.sailing_bt_tempor_tantrum",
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
            paint = temporTantrumPaintDropTable,
        )
}
