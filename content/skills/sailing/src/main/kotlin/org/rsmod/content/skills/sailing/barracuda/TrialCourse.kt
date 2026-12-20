package org.rsmod.content.skills.sailing.barracuda

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.dbcol.DbHelper
import org.rsmod.content.skills.sailing.BoatPlacement
import org.rsmod.map.CoordGrid

/** What a trial asks of the boat's parts, and of the player (ours: checked at the master). */
public data class TrialRequirements(
    val stormResistance: Int = 0,
    val rapidResistance: Int = 0,
    val crystalFleckedResistance: Int = 0,
    val regicide: Boolean = false,
)

/** A rapid on a course: its 5x5 square's south-west tile and its tier (1 gentle to 4 deadly). */
public data class CourseRapid(val southWest: CoordGrid, val size: Int, val tier: Int) {
    val name: String
        get() = TIER_NAMES[tier - 1]

    public fun covers(x: Int, z: Int): Boolean = x in southWest.x until southWest.x + size && z in southWest.z until southWest.z + size

    public companion object {
        public val TIER_NAMES: List<String> = listOf("gentle", "strong", "powerful", "deadly")
    }
}

/** A fetid pool on the Jubbly Jive: its south-west tile and size. */
public data class CoursePool(val southWest: CoordGrid, val size: Int) {
    public fun covers(x: Int, z: Int): Boolean = x in southWest.x until southWest.x + size && z in southWest.z until southWest.z + size
}

/** A loc on a course that the boat sails into (a Gwenith Glide portal or crystal mote). */
public data class CourseLoc(val southWest: CoordGrid, val size: Int) {
    /** Within [reach] tiles of the loc's square. */
    public fun near(tile: CoordGrid, reach: Int): Boolean {
        val dx = maxOf(southWest.x - tile.x, 0, tile.x - (southWest.x + size - 1))
        val dz = maxOf(southWest.z - tile.z, 0, tile.z - (southWest.z + size - 1))
        return maxOf(dx, dz) <= reach
    }
}

/**
 * the arrow's boat, its bounds and its lost supplies. Each trial's own variables are
 * `sailing_bt_<key>_...` (master state, previous attempt, each rank's first time and best) and
 * `sailing_bt_trial_<key>_completed`.
 */
public class TrialCourse(
    public val key: String,
    public val name: String,
    public val dbrow: Int,
    public val level: Int,
    public val crateXp: Double,
    public val masterName: String,
    public val masterIntro: String,
    public val masterReady: String,
    public val masterShip: String,
    public val ships: List<StaticShipSpec>,
    public val start: BoatPlacement,
    /** The boat the arrow points at, and how high over it; none for the Gwenith Glide. */
    public val hint: Pair<String, Int>?,
    public val minX: Int,
    public val maxX: Int,
    public val minZ: Int,
    public val maxZ: Int,
    public val requires: TrialRequirements,
    /** Asks before each attempt whether to turn off full screen effects (the Gwenith Glide). */
    public val effectsPrompt: Boolean = false,
    public val coupon: String? = null,
    public val couponChance: Double = 0.0,
    /** One on-time Marlin finish in this many gives Barracuda paint. */
    public val paintChance: Int = 0,
    private val crateList: () -> List<CoordGrid>,
    private val rapidList: () -> List<CourseRapid> = { CourseLocs.rapids(key) },
    private val fallbackRanks: IntArray? = null,
    private val fallbackRewards: IntArray? = null,
) {
    /** Objective k's lost supplies, shown while `sailing_bt_objective{k}` is 1. */
    public val crates: List<CoordGrid> by lazy(crateList)

    public val ranks: List<TrialRank> by lazy { loadRanks() }

    /** The course's rapids (any tier). */
    public val rapids: List<CourseRapid> by lazy(rapidList)

    /** Every tile a fetid pool covers (the Jubbly Jive's), packed by [CourseLocs.pack]. */
    public val poolTiles: Set<Int> by lazy { CourseLocs.poolTiles(key) }

    public fun inBounds(x: Int, z: Int): Boolean = x in minX..maxX && z in minZ..maxZ

    public val completedVarp: String
        get() = VARP_BT_TRIAL_COMPLETED.getValue("$key")

    public val masterStateVarbit: String
        get() = VARBIT_BT_MASTER_STATE.getValue("$key")

    public val previousVarbit: String
        get() = VARBIT_BT_PREVIOUS_ATTEMPT.getValue("$key")

    public fun firstVarbit(rank: Int): String = VARBIT_BT_FIRST.getValue("$key|${TrialRank.RANK_KEYS[rank]}")

    public fun pbVarbit(rank: Int): String = VARBIT_BT_PB.getValue("$key|${TrialRank.RANK_KEYS[rank]}")

    /**
     * The ranks from the trial's cache row (DB table 143): column 22 holds each rank's time limit,
     * objectives, lost supplies, bonus XP and XP (in tenths), columns 23-25 the ranks' rewards.
     */
    private fun loadRanks(): List<TrialRank> {
        val flat =
            runCatching { DbHelper.row(dbrow).getColumn(COLUMN_RANKS).column.values?.map { (it as Number).toInt() } }
                .getOrNull()
                ?.takeIf { it.size >= 20 }
                ?: fallbackRanks?.toList()
                ?: error("No ranks for the $name (dbrow $dbrow).")
        return TrialRank.NAMES.indices.map { rank ->
            val (limit, objectives, supplies, bonus, xp) = flat.subList(rank * 5, rank * 5 + 5)
            val reward =
                if (rank == 0) {
                    -1
                } else {
                    runCatching {
                            (DbHelper.row(dbrow).getColumn(COLUMN_REWARDS + rank - 1).column.values?.firstOrNull() as Number?)?.toInt()
                        }
                        .getOrNull() ?: fallbackRewards?.getOrNull(rank - 1) ?: -1
                }
            TrialRank(rank, TrialRank.NAMES[rank], limit, objectives, supplies, bonus / 10, xp / 10.0, reward)
        }
    }

    override fun toString(): String = "TrialCourse($key)"

    private companion object {
        const val COLUMN_RANKS = 22
        const val COLUMN_REWARDS = 23
    }
}

/** Every Barracuda Trial, in the order the Wiki lists them. */
public object TrialCourses {
    public val all: List<TrialCourse> by lazy { listOf(TemporTantrum.COURSE, JubblyJive.COURSE, GwenithGlide.COURSE) }

    public fun byKey(key: String): TrialCourse? = all.firstOrNull { it.key == key }

    /** The course whose bounds hold the tile, if any. */
    public fun at(x: Int, z: Int): TrialCourse? = all.firstOrNull { it.inBounds(x, z) }
}

/**
 * The courses' locs from the cache map that the server doesn't otherwise load at sea (the lost
 * supplies, rapids and fetid pools), dumped to `sailing/barracuda-course-locs.tsv`.
 */
public object CourseLocs {
    private const val RESOURCE = "sailing/barracuda-course-locs.tsv"

    private class Row(val course: String, val kind: String, val key: String, val x: Int, val z: Int)

    private val rows: List<Row> by lazy {
        val stream = CourseLocs::class.java.classLoader.getResourceAsStream(RESOURCE) ?: return@lazy emptyList()
        stream.bufferedReader().useLines { lines ->
            lines
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val cols = line.split('\t')
                    if (cols.size < 5) return@mapNotNull null
                    Row(cols[0], cols[1], cols[2], cols[3].toInt(), cols[4].toInt())
                }
                .toList()
        }
    }

    public fun crates(course: String): List<CoordGrid> =
        rows.filter { it.course == course && it.kind == "crate" }.sortedBy { it.key.toInt() }.map { CoordGrid(it.x, it.z, 0) }

    public fun rapids(course: String): List<CourseRapid> =
        rows
            .filter { it.course == course && it.kind == "rapid" }
            .map { CourseRapid(CoordGrid(it.x, it.z, 0), sizeOf(it.key, RAPID_SIZE), RAPID_TIERS.getValue(it.key)) }

    public fun pools(course: String): List<CoursePool> =
        rows.filter { it.course == course && it.kind == "pool" }.map { CoursePool(CoordGrid(it.x, it.z, 0), sizeOf(it.key, 1)) }

    public fun poolTiles(course: String): Set<Int> {
        val tiles = HashSet<Int>()
        for (pool in pools(course)) {
            for (dx in 0 until pool.size) {
                for (dz in 0 until pool.size) {
                    tiles += pack(pool.southWest.x + dx, pool.southWest.z + dz)
                }
            }
        }
        return tiles
    }

    /** The course's locs of a kind ("portal", "mote") with their size. */
    public fun locs(course: String, kind: String): List<CourseLoc> =
        rows.filter { it.course == course && it.kind == kind }.map { CourseLoc(CoordGrid(it.x, it.z, 0), sizeOf(it.key, 1)) }

    public fun pack(x: Int, z: Int): Int = (x shl 14) or z

    private fun sizeOf(loc: String, default: Int): Int =
        runCatching { ServerCacheManager.getObject("loc.$loc".asRSCM(RSCMType.LOC))?.width }.getOrNull() ?: default

    private const val RAPID_SIZE = 5
    private val RAPID_TIERS =
        mapOf("sailing_rapids" to 1, "sailing_rapids_strong" to 2, "sailing_rapids_powerful" to 3, "sailing_rapids_deadly" to 4)
}

private val VARP_BT_TRIAL_COMPLETED: Map<String, String> =
    mapOf(
        "jubbly_jive" to "varp.sailing_bt_trial_jubbly_jive_completed",
        "gwenith_glide" to "varp.sailing_bt_trial_gwenith_glide_completed",
        "tempor_tantrum" to "varp.sailing_bt_trial_tempor_tantrum_completed",
    )

private val VARBIT_BT_MASTER_STATE: Map<String, String> =
    mapOf(
        "jubbly_jive" to "varbit.sailing_bt_jubbly_jive_master_state",
        "gwenith_glide" to "varbit.sailing_bt_gwenith_glide_master_state",
        "tempor_tantrum" to "varbit.sailing_bt_tempor_tantrum_master_state",
    )

private val VARBIT_BT_PREVIOUS_ATTEMPT: Map<String, String> =
    mapOf(
        "jubbly_jive" to "varbit.sailing_bt_jubbly_jive_previous_attempt",
        "gwenith_glide" to "varbit.sailing_bt_gwenith_glide_previous_attempt",
        "tempor_tantrum" to "varbit.sailing_bt_tempor_tantrum_previous_attempt",
    )

private val VARBIT_BT_FIRST: Map<String, String> =
    mapOf(
        "jubbly_jive|shark" to "varbit.sailing_bt_jubbly_jive_shark_first",
        "jubbly_jive|marlin" to "varbit.sailing_bt_jubbly_jive_marlin_first",
        "gwenith_glide|shark" to "varbit.sailing_bt_gwenith_glide_shark_first",
        "gwenith_glide|marlin" to "varbit.sailing_bt_gwenith_glide_marlin_first",
        "tempor_tantrum|shark" to "varbit.sailing_bt_tempor_tantrum_shark_first",
        "jubbly_jive|swordfish" to "varbit.sailing_bt_jubbly_jive_swordfish_first",
        "tempor_tantrum|marlin" to "varbit.sailing_bt_tempor_tantrum_marlin_first",
        "gwenith_glide|swordfish" to "varbit.sailing_bt_gwenith_glide_swordfish_first",
        "tempor_tantrum|swordfish" to "varbit.sailing_bt_tempor_tantrum_swordfish_first",
    )

private val VARBIT_BT_PB: Map<String, String> =
    mapOf(
        "jubbly_jive|shark" to "varbit.sailing_bt_jubbly_jive_pb_shark",
        "jubbly_jive|marlin" to "varbit.sailing_bt_jubbly_jive_pb_marlin",
        "gwenith_glide|shark" to "varbit.sailing_bt_gwenith_glide_pb_shark",
        "gwenith_glide|marlin" to "varbit.sailing_bt_gwenith_glide_pb_marlin",
        "tempor_tantrum|shark" to "varbit.sailing_bt_tempor_tantrum_pb_shark",
        "jubbly_jive|swordfish" to "varbit.sailing_bt_jubbly_jive_pb_swordfish",
        "tempor_tantrum|marlin" to "varbit.sailing_bt_tempor_tantrum_pb_marlin",
        "gwenith_glide|swordfish" to "varbit.sailing_bt_gwenith_glide_pb_swordfish",
        "tempor_tantrum|swordfish" to "varbit.sailing_bt_tempor_tantrum_pb_swordfish",
    )
