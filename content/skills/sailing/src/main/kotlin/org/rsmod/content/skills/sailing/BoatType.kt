package org.rsmod.content.skills.sailing

/**
 * A deck tile relative to the boat template zone's south-west tile.
 */
public data class DeckTile(val x: Int, val z: Int)

/**
 * A loc on a boat's deck, relative to the template zone's south-west tile. [level] is the template
 * level the client draws it on; the server keeps interactive copies ([interactive]) on deck
 * level 0, where everyone aboard stands.
 */
public data class BoatLocSpec(
    val loc: String,
    val x: Int,
    val z: Int,
    val level: Int,
    val shape: Int,
    val angle: Int = 0,
    val interactive: Boolean = false,
    /** The ops the client shows, one bit each from op 1 (all set: every op). */
    val opFlags: Int = ALL_OPS,
) {
    public companion object {
        public const val ALL_OPS: Int = 0xFF
    }
}

/** The hull rectangle in fine units around the boat's position, used for collision. */
public data class BoatHull(val offsetX: Int, val offsetZ: Int, val width: Int, val length: Int)

/** The boat's `sailing_boat` row, which the sidepanel and the customisation interface read. */
public val BoatType.boatRow: Int
    get() = org.rsmod.api.table.sailing.SailingBoatRow.all().first { it.typeId == typeId }.rowId

/**
 * Everything needed to put a boat of one type at sea. Template data, hulls, deck tiles and loc
 */
public enum class BoatType(
    /** Row id in the cache table `sailing_boat` and the value of `sailing_boat_N_type`. */
    public val typeId: Int,
    public val displayName: String,
    /** The worldentity config the client draws. */
    public val configId: Int,
    public val templateZoneX: Int,
    public val templateZoneZ: Int,
    public val zoneWidth: Int,
    public val zoneLength: Int,
    public val hull: BoatHull,
    /** Fine offset of the boat's centre from the template's south-west corner. */
    public val deckCentreX: Int,
    public val deckCentreZ: Int,
    /** The template level that holds the deck. */
    public val deckLevel: Int,
    public val walkable: List<DeckTile>,
    public val boardingTile: DeckTile,
    public val helm: DeckTile,
    public val helmStand: DeckTile,
    public val helmEnterSound: Int,
    public val helmExitSound: Int,
    public val locs: List<BoatLocSpec>,
    /** Full sail speed in fine units a tick (wooden hull: 1.5 tiles). */
    public val baseSpeed: Int = WOODEN_HULL_SPEED,
    public val acceleration: Int = BASE_ACCELERATION,
) {
    Raft(
        typeId = 0,
        displayName = "Raft",
        configId = 1,
        templateZoneX = 480,
        templateZoneZ = 807,
        zoneWidth = 1,
        zoneLength = 1,
        hull = BoatHull(offsetX = 0, offsetZ = 0, width = 128, length = 384),
        deckCentreX = 448,
        deckCentreZ = 448,
        deckLevel = 1,
        walkable = tiles(3 to 2, 3 to 3, 3 to 4),
        boardingTile = DeckTile(3, 4),
        helm = DeckTile(3, 4),
        helmStand = DeckTile(3, 4),
        helmEnterSound = 10792,
        helmExitSound = 10793,
        locs =
            listOf(
                BoatLocSpec("loc.sailing_boat_steering_kandarin_1x3_wood", 3, 4, 1, 10, interactive = true),
                BoatLocSpec("loc.sailing_boat_sail_kandarin_1x3_wood", 3, 3, 1, 10),
                BoatLocSpec("loc.sailing_boat_sail_kandarin_1x3_linen", 3, 5, 1, 10, interactive = true),
            ) + ambience(left = 2, right = 4, rows = 2..5, gulls = 3, water = 4),
    ),
    Skiff(
        typeId = 1,
        displayName = "Skiff",
        configId = 2,
        templateZoneX = 480,
        templateZoneZ = 806,
        zoneWidth = 1,
        zoneLength = 1,
        hull = BoatHull(offsetX = 0, offsetZ = 0, width = 256, length = 640),
        deckCentreX = 512,
        deckCentreZ = 448,
        deckLevel = 1,
        walkable = tiles(3 to 2, 3 to 3, 3 to 4, 3 to 5, 4 to 2, 4 to 3, 4 to 4, 4 to 5),
        boardingTile = DeckTile(4, 4),
        helm = DeckTile(4, 6),
        helmStand = DeckTile(4, 5),
        helmEnterSound = 10807,
        helmExitSound = 10808,
        locs =
            listOf(
                BoatLocSpec("loc.sailing_boat_steering_kandarin_2x5_wood", 4, 6, 1, 10, interactive = true),
                BoatLocSpec("loc.sailing_boat_sail_kandarin_2x5_wood", 4, 4, 1, 10),
                BoatLocSpec("loc.sailing_boat_sail_kandarin_2x5_linen", 4, 5, 1, 10, interactive = true),
                BoatLocSpec("loc.sailing_keel_kandarin_2x5_bronze", 2, 1, 0, 10),
                BoatLocSpec("loc.sailing_boat_skiff_trim_wooden", 1, 1, 0, 10),
            ) + ambience(left = 2, right = 5, rows = 2..5, gulls = 3, water = 4),
    ),
    Sloop(
        typeId = 2,
        displayName = "Sloop",
        configId = 3,
        templateZoneX = 480,
        templateZoneZ = 804,
        zoneWidth = 1,
        zoneLength = 2,
        hull = BoatHull(offsetX = 0, offsetZ = -256, width = 384, length = 1280),
        deckCentreX = 448,
        deckCentreZ = 1024,
        deckLevel = 1,
        walkable = (2..4).flatMap { x -> (5..10).map { z -> DeckTile(x, z) } },
        boardingTile = DeckTile(3, 8),
        helm = DeckTile(3, 11),
        helmStand = DeckTile(4, 10),
        helmEnterSound = 10807,
        helmExitSound = 10808,
        locs =
            listOf(
                BoatLocSpec("loc.sailing_boat_steering_kandarin_3x8_wood", 3, 11, 1, 10, interactive = true),
                BoatLocSpec("loc.sailing_boat_sail_kandarin_3x8_wood", 4, 10, 1, 10),
                BoatLocSpec("loc.sailing_boat_sail_kandarin_3x8_linen", 4, 11, 1, 10, interactive = true),
                BoatLocSpec("loc.sailing_keel_kandarin_3x8_bronze", 1, 3, 0, 10),
                BoatLocSpec("loc.sailing_boat_sloop_trim_wooden", 1, 2, 0, 10),
            ) + ambience(left = 1, right = 5, rows = 6..9, gulls = 7, water = 8),
    );

    public val helmLoc: String
        get() = locs.first { it.interactive && it.x == helm.x && it.z == helm.z }.loc

    /** The sail cloth: its ops set, un-set and trim the sails. */
    public val sailLoc: String
        get() = locs.first { it.interactive && it.loc != helmLoc }.loc

    public fun isWalkable(x: Int, z: Int): Boolean = walkable.any { it.x == x && it.z == z }

    /**
     * The "Facility hotspot" loc each empty hotspot shows in the shipyard, by hotspot id (the
     * cache's `sailing_boat_facility_placeholder_*` locs).
     */
    public val placeholders: List<String>
        get() =
            when (this) {
                Raft -> listOf("loc.sailing_boat_facility_placeholder_raft_0")
                Skiff -> (0..6).map { LOC_BOAT_FACILITY_PLACEHOLDER_2X5.getValue("$it") }
                Sloop -> (0..12).map { LOC_BOAT_FACILITY_PLACEHOLDER_3X8.getValue("$it") }
            }

    public companion object {
        /** A wooden hull's base speed: one and a half tiles a tick. */
        public const val WOODEN_HULL_SPEED: Int = 192

        /** Speed gained or lost a tick without better sails: half a tile. */
        public const val BASE_ACCELERATION: Int = 64

        public fun fromTypeId(typeId: Int): BoatType? = entries.firstOrNull { it.typeId == typeId }
    }
}

private fun tiles(vararg pairs: Pair<Int, Int>): List<DeckTile> = pairs.map { DeckTile(it.first, it.second) }

/**
 * Invisible deck scenery: sound emitters at the corners of the deck (gulls on one side, waves
 * on the other and the water loop), as live places them.
 */
private fun ambience(left: Int, right: Int, rows: IntRange, gulls: Int, water: Int): List<BoatLocSpec> {
    val locs = mutableListOf<BoatLocSpec>()
    locs += BoatLocSpec("loc.randomsound_ardent_ocean_gulls", right, gulls, 1, 22)
    locs += BoatLocSpec("loc.bgsound_sailing_ocean_water_loop_01", left, water, 1, 22)
    locs += BoatLocSpec("loc.randomsound_ardent_ocean_crashing_waves", right, water, 1, 22)
    for (z in rows) {
        if (z == gulls || z == water) {
            continue
        }
        locs += BoatLocSpec("loc.invisible_type0_nonblocking", left, z, 1, 22)
        locs += BoatLocSpec("loc.invisible_type0_nonblocking", right, z, 1, 22)
    }
    if (gulls != water) {
        locs += BoatLocSpec("loc.invisible_type0_nonblocking", left, gulls, 1, 22)
    }
    return locs
}

private val LOC_BOAT_FACILITY_PLACEHOLDER_2X5: Map<String, String> =
    mapOf(
        "0" to "loc.sailing_boat_facility_placeholder_2x5_0",
        "1" to "loc.sailing_boat_facility_placeholder_2x5_1",
        "2" to "loc.sailing_boat_facility_placeholder_2x5_2",
        "3" to "loc.sailing_boat_facility_placeholder_2x5_3",
        "4" to "loc.sailing_boat_facility_placeholder_2x5_4",
        "5" to "loc.sailing_boat_facility_placeholder_2x5_5",
        "6" to "loc.sailing_boat_facility_placeholder_2x5_6",
    )

private val LOC_BOAT_FACILITY_PLACEHOLDER_3X8: Map<String, String> =
    mapOf(
        "0" to "loc.sailing_boat_facility_placeholder_3x8_0",
        "1" to "loc.sailing_boat_facility_placeholder_3x8_1",
        "2" to "loc.sailing_boat_facility_placeholder_3x8_2",
        "3" to "loc.sailing_boat_facility_placeholder_3x8_3",
        "4" to "loc.sailing_boat_facility_placeholder_3x8_4",
        "5" to "loc.sailing_boat_facility_placeholder_3x8_5",
        "6" to "loc.sailing_boat_facility_placeholder_3x8_6",
        "7" to "loc.sailing_boat_facility_placeholder_3x8_7",
        "8" to "loc.sailing_boat_facility_placeholder_3x8_8",
        "9" to "loc.sailing_boat_facility_placeholder_3x8_9",
        "10" to "loc.sailing_boat_facility_placeholder_3x8_10",
        "11" to "loc.sailing_boat_facility_placeholder_3x8_11",
        "12" to "loc.sailing_boat_facility_placeholder_3x8_12",
    )
