package org.rsmod.content.skills.sailing.barracuda

import dtx.rs.RSDropTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.table.sailing.SailingBtTrialCoreRow
import org.rsmod.api.table.sailing.SailingTrialCourseRow
import org.rsmod.api.table.sailing.SailingTrialPoolRow
import org.rsmod.content.skills.sailing.BoatPlacement
import org.rsmod.game.entity.Player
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
        /** Every rapid's square, in tiles. */
        public const val SIZE: Int = 5
        public val TIER_NAMES: List<String> = listOf("gentle", "strong", "powerful", "deadly")
    }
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
 * One Barracuda Trial: its cache row, the sailing pack's data for it, its master, its boats, its start,
 * the arrow's boat, its bounds and its lost supplies. Each trial's own variables are
 * `sailing_bt_<key>_...` (master state, previous attempt, each rank's first time and best) and
 * `sailing_bt_trial_<key>_completed`.
 */
public class TrialCourse(
    public val key: String,
    public val name: String,
    /** Its `sailing_bt_trial_core` row. */
    private val row: String,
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
    /** What an on-time Marlin finish rolls on top of the rank's reward. */
    public val paint: RSDropTable<Player, DropRollItem>,
) {
    private val core: SailingBtTrialCoreRow by lazy { SailingBtTrialCoreRow.getRow(row) }

    private val data: SailingTrialCourseRow by lazy { SailingTrialCourseRow.all().single { it.trial.rowId == dbrow } }

    public val dbrow: Int
        get() = core.rowId

    /** Objective k's lost supplies, shown while `sailing_bt_objective{k}` is 1. */
    public val crates: List<CoordGrid>
        get() = data.crates

    public val ranks: List<TrialRank> by lazy { loadRanks() }

    /** The course's rapids (any tier). */
    public val rapids: List<CourseRapid> by lazy {
        data.rapids.map { CourseRapid(it, CourseRapid.SIZE, checkNotNull(data.rapidTier) { "No rapid tier for the $name." }) }
    }

    /** Where the Tempor Tantrum's lightning clouds keep to. */
    public val stormClouds: List<CoordGrid>
        get() = data.stormClouds

    /** The Gwenith Glide's crystal motes. */
    public val motes: List<CourseLoc> by lazy { data.motes.map { CourseLoc(it, 1) } }

    /** The Gwenith Glide's resonance crystals. */
    public val crystals: List<CoordGrid>
        get() = data.crystals

    /** Every tile a fetid pool covers (the Jubbly Jive's). */
    public val poolTiles: Set<CoordGrid> by lazy { loadPoolTiles() }

    public fun inBounds(x: Int, z: Int): Boolean = x in minX..maxX && z in minZ..maxZ

    public val completedVarp: String
        get() = VARP_BT_TRIAL_COMPLETED.getValue("$key")

    public val masterStateVarbit: String
        get() = VARBIT_BT_MASTER_STATE.getValue("$key")

    public val previousVarbit: String
        get() = VARBIT_BT_PREVIOUS_ATTEMPT.getValue("$key")

    public fun firstVarbit(rank: Int): String = VARBIT_BT_FIRST.getValue("$key|${TrialRank.RANK_KEYS[rank]}")

    public fun pbVarbit(rank: Int): String = VARBIT_BT_PB.getValue("$key|${TrialRank.RANK_KEYS[rank]}")

    /** Each rank's time limit, objectives, lost supplies, bonus XP and XP (both in tenths), and its reward. */
    private fun loadRanks(): List<TrialRank> {
        val ranks = core.rankData.chunked(RANK_FIELDS)
        check(ranks.size == TrialRank.NAMES.size) { "$row has ${ranks.size} ranks." }
        val rewards = listOf(NO_REWARD, core.rewardSwordfish.id, core.rewardShark.id, core.rewardMarlin.id)
        return ranks.mapIndexed { rank, (limit, objectives, supplies, bonus, xp) ->
            TrialRank(rank, TrialRank.NAMES[rank], limit, objectives, supplies, bonus / 10, xp / 10.0, rewards[rank])
        }
    }

    private fun loadPoolTiles(): Set<CoordGrid> =
        SailingTrialPoolRow.all()
            .filter { it.trial.rowId == dbrow }
            .flatMap { row ->
                row.spots.flatMap { spot ->
                    (0 until row.pool.width).flatMap { x -> (0 until row.pool.length).map { z -> spot.translate(x, z) } }
                }
            }
            .toSet()

    /** Reads the course's data now, so a gap in it stops the server from starting. */
    internal fun load() {
        val supplies = ranks.maxOf { it.supplies }
        check(crates.size >= supplies) { "The $name has ${crates.size} lost supplies of $supplies." }
        rapids
        poolTiles
    }

    override fun toString(): String = "TrialCourse($key)"

    private companion object {
        const val RANK_FIELDS = 5

        /** An unranked finish earns no reward. */
        const val NO_REWARD = -1
    }
}

/** Every Barracuda Trial, in the order the Wiki lists them. */
public object TrialCourses {
    public val all: List<TrialCourse> by lazy { listOf(TemporTantrum.COURSE, JubblyJive.COURSE, GwenithGlide.COURSE) }

    /** Reads every course's data, at startup. */
    public fun load() {
        all.forEach(TrialCourse::load)
        check(GwenithGlide.RETURN_PORTALS.map { it.clan }.containsAll(GwenithGlide.CLANS)) { "A clan has no return portal." }
    }

    public fun byKey(key: String): TrialCourse? = all.firstOrNull { it.key == key }

    /** The course whose bounds hold the tile, if any. */
    public fun at(x: Int, z: Int): TrialCourse? = all.firstOrNull { it.inBounds(x, z) }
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
