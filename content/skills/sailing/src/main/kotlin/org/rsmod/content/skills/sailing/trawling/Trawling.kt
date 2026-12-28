package org.rsmod.content.skills.sailing.trawling

import org.rsmod.api.table.sailing.SailingShoalRouteRow
import org.rsmod.api.table.sailing.SailingShoalRow
import org.rsmod.api.table.sailing.SailingTrawlingFishRow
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
 * A kind of shoal: its clickbox loc, the Fishing level, the depths it swims at, how long it stops,
 * its bait, the catch chance (Jagex's charts, out of 256, from the level each step starts at) and
 * what it yields. A mixed shoal's [fish] lists each fish with its weight; a plain shoal's is its own
 * fish.
 */
public class ShoalKind(
    public val key: String,
    /** The shoal's clickbox loc. */
    public val loc: String,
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
    /** The clickbox loc of the mixed shoal that can stand in for it. */
    internal val mixedLoc: String?,
) {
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
    }
}

/** A deep sea fish: its raw item, its Fishing XP for a net's catch, its rare form and its crate. */
public class Fish(
    public val obj: String,
    public val xp: Double,
    public val rare: String,
    public val crate: String,
) {
    /** A rod's catch gives a fifth of the net's XP. */
    public val rodXp: Double = xp / 5

    override fun toString(): String = obj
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

/** The fish, shoals and routes from the sailing pack, and trawling's rules. */
public object Trawling {
    public val FISH: List<Fish> by lazy {
        SailingTrawlingFishRow.all().map { Fish(it.raw.internalName, it.xp / XP_SCALE, it.rare.internalName, it.crate.internalName) }
    }

    public val KINDS: List<ShoalKind> by lazy { SailingShoalRow.all().map { it.toKind() } }

    public val ROUTES: List<ShoalRoute> by lazy {
        SailingShoalRouteRow.all().map { ShoalRoute(it.name, kindOfLoc(it.shoal.internalName), it.lapTicks, it.stops) }
    }

    public fun kind(key: String): ShoalKind = KINDS.first { it.key == key }

    private fun kindOfLoc(loc: String): ShoalKind = KINDS.first { it.loc == loc }

    /** The mixed shoal that can stand in for [kind]. */
    public fun mixedFor(kind: ShoalKind): ShoalKind = kindOfLoc(checkNotNull(kind.mixedLoc) { "$kind has no mixed shoal" })

    private fun SailingShoalRow.toKind(): ShoalKind =
        ShoalKind(
            key = key,
            loc = clickbox.internalName,
            level = level,
            depths = depths.map { checkNotNull(Depth.of(it)) },
            stopTicks = stopTicks,
            bait = Bait.entries[bait],
            chart = chart.chunked(2) { (from, chance) -> from to chance },
            fish = fish.map { obj -> FISH.first { it.obj == obj.internalName } }.zip(fishWeights),
            rareChance = rareChance,
            paintChance = paintChance,
            mixedLoc = mixed?.internalName,
        )

    private const val XP_SCALE = 10.0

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

    public fun fishOf(obj: String): Fish? = FISH.firstOrNull { it.obj == obj }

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
