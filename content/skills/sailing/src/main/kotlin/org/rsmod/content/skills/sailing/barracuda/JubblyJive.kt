package org.rsmod.content.skills.sailing.barracuda

import org.rsmod.content.skills.sailing.BoatPlacement
import org.rsmod.content.skills.sailing.DeckTile
import org.rsmod.map.CoordGrid

/** One of the Jubbly Jive's eight outcrops: its loc, where a toad lands, the bird's tile, the throw's heights. */
public data class JubblyPillar(
    val loc: String,
    val click: CoordGrid,
    val landing: CoordGrid,
    val bird: CoordGrid,
    val startHeight: Int,
    val endHeight: Int,
    val progress: Int = 70,
)

/**
 * The Jubbly Jive, the second Barracuda Trial (OSRS Wiki: Jubbly Jive; Gurtob's transcript; the
 * their boat at Backwater; the toad boat lies at the course's far west. The lost supplies, strong
 * rapids and fetid pools are the cache map's.
 */
public object JubblyJive {
    public const val KEY: String = "jubbly_jive"
    public const val NAME: String = "Jubbly Jive"
    public const val DBROW: Int = 7244
    public const val LEVEL: Int = 55
    public const val RAPID_RESISTANCE: Int = 2
    public const val CRATE_XP: Double = 25.0

    public const val MASTER_PARENT: String = "npc.sailing_bt_trial_master_2_parent"
    public const val MASTER_INTRO: String = "npc.sailing_bt_trial_master_2_1op"
    public const val MASTER_READY: String = "npc.sailing_bt_trial_master_2_3op"
    public const val ROS_PARENT: String = "npc.sailing_bt_trial_master_2_assistant_parent"
    public const val ROS_TALK: String = "npc.sailing_bt_trial_master_2_assistant_1op"
    public const val BIRD: String = "npc.sailing_bt_jubbly_jive_bird"

    public const val TOADS_PARENT: String = "loc.sailing_bt_jubbly_jive_toad_supplies_parent"
    public const val TOADS: String = "loc.sailing_bt_jubbly_jive_toad_supplies_child"
    public const val DECK_TOADS: String = "loc.sailing_bt_jubbly_jive_fatsy_toadies"

    /** Ros steps between her two tiles now and then (rsprox: every 8 ticks). */
    public val ROS_TILES: List<DeckTile> = listOf(DeckTile(3, 2), DeckTile(3, 3))
    public const val ROS_STEP_TICKS: Int = 8

    public val GURTOB: StaticShipSpec =
        StaticShipSpec(
            key = "bt_gurtob",
            placement = BoatPlacement(312128, 387520, 0, 1536),
            templateZoneX = 483,
            templateZoneZ = 794,
            loc = null,
            locTile = null,
            npcs = listOf(MASTER_PARENT to DeckTile(3, 3), ROS_PARENT to ROS_TILES[0]),
        )

    public val TOAD_BOAT: StaticShipSpec =
        StaticShipSpec(
            key = "bt_toad_boat",
            placement = BoatPlacement(287424, 385216, 0, 0),
            templateZoneX = 484,
            templateZoneZ = 794,
            loc = TOADS_PARENT,
            locTile = DeckTile(3, 2),
            npcs = listOf(TemporTantrum.RAT to DeckTile(3, 4)),
        )

    public val START: BoatPlacement = BoatPlacement(311872, 386368, 0, 512)

    /** The toads a full load holds, by rank (unranked, Swordfish, Shark, Marlin). */
    public val TOADS_BY_RANK: IntArray = intArrayOf(4, 4, 12, 9)

    public val PILLARS: List<JubblyPillar> =
        listOf(
            JubblyPillar("loc.sailing_bt_jubbly_jive_pillar_clickbox_0_parent", tile(2264, 3003), tile(2265, 3003), tile(2266, 3003), 100, 250),
            JubblyPillar("loc.sailing_bt_jubbly_jive_pillar_clickbox_1_parent", tile(2294, 2989), tile(2294, 2989), tile(2295, 2990), 100, 30, progress = 10),
            JubblyPillar("loc.sailing_bt_jubbly_jive_pillar_clickbox_2_parent", tile(2309, 3011), tile(2310, 3011), tile(2310, 3012), 100, 30),
            JubblyPillar("loc.sailing_bt_jubbly_jive_pillar_clickbox_3_parent", tile(2349, 3000), tile(2352, 3001), tile(2351, 3001), 100, 620),
            JubblyPillar("loc.sailing_bt_jubbly_jive_pillar_clickbox_4_parent", tile(2375, 2955), tile(2377, 2955), tile(2377, 2955), 100, 128),
            JubblyPillar("loc.sailing_bt_jubbly_jive_pillar_clickbox_5_parent", tile(2422, 2950), tile(2425, 2951), tile(2424, 2951), 100, 620),
            JubblyPillar("loc.sailing_bt_jubbly_jive_pillar_clickbox_6_parent", tile(2422, 2998), tile(2424, 2998), tile(2424, 2998), 20, 150),
            JubblyPillar("loc.sailing_bt_jubbly_jive_pillar_clickbox_7_parent", tile(2442, 3018), tile(2443, 3018), tile(2443, 3019), 20, 0),
        )

    public fun pillarVarbit(n: Int): String = VARBIT_BT_JUBBLY_JIVE_PILLAR_STATE_PLAYER.getValue("$n")

    public val COURSE: TrialCourse =
        TrialCourse(
            key = KEY,
            name = NAME,
            dbrow = DBROW,
            level = LEVEL,
            crateXp = CRATE_XP,
            masterName = "Gurtob",
            masterIntro = MASTER_INTRO,
            masterReady = MASTER_READY,
            masterShip = GURTOB.key,
            ships = listOf(GURTOB, TOAD_BOAT),
            start = START,
            hint = TOAD_BOAT.key to TemporTantrum.HINT_HEIGHT,
            minX = 2225,
            maxX = 2480,
            minZ = 2910,
            maxZ = 3055,
            requires = TrialRequirements(rapidResistance = RAPID_RESISTANCE),
            paintChance = 220,
            crateList = { CourseLocs.crates(KEY) },
        )

    private fun tile(x: Int, z: Int): CoordGrid = CoordGrid(x, z, 0)
}

private val VARBIT_BT_JUBBLY_JIVE_PILLAR_STATE_PLAYER: Map<String, String> =
    mapOf(
        "0" to "varbit.sailing_bt_jubbly_jive_pillar_0_state_player",
        "1" to "varbit.sailing_bt_jubbly_jive_pillar_1_state_player",
        "2" to "varbit.sailing_bt_jubbly_jive_pillar_2_state_player",
        "3" to "varbit.sailing_bt_jubbly_jive_pillar_3_state_player",
        "4" to "varbit.sailing_bt_jubbly_jive_pillar_4_state_player",
        "5" to "varbit.sailing_bt_jubbly_jive_pillar_5_state_player",
        "6" to "varbit.sailing_bt_jubbly_jive_pillar_6_state_player",
        "7" to "varbit.sailing_bt_jubbly_jive_pillar_7_state_player",
    )
