package org.rsmod.content.skills.sailing.charting

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.dbcol.DbHelper
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.sailing.SailingChartingCoreRow
import org.rsmod.api.table.sailing.SailingSeaRow
import org.rsmod.content.skills.sailing.KegBonuses
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

/** A charting task's kind, by its type table (cache `charting_type`). */
public enum class ChartingType(public val table: Int, public val key: String) {
    Generic(155, "generic"),
    Spyglass(156, "spyglass"),
    CurrentDuck(157, "current_duck"),
    DrinkCrate(158, "drink_crate"),
    WeatherTroll(159, "weather_troll"),
    MermaidGuide(160, "mermaid_guide");

    public companion object {
        public fun of(table: Int): ChartingType = entries.firstOrNull { it.table == table } ?: Generic
    }
}

/**
 * A sea, an ocean, a group of seas or the Miscellaneous groups' "ocean" (cache `sailing_sea`):
 * [type] 0 sea, 1 ocean, 2 group, 3 Miscellaneous.
 */
public class ChartingSea(
    public val row: Int,
    public val uid: Int,
    public val oceanId: Int,
    public val key: String,
    public val name: String,
    public val type: Int,
    public val oceanRow: Int,
    public val level: Int,
    public val xpLevel: Int,
    public val rapids: Boolean,
) {
    public var ocean: ChartingSea? = null
        internal set

    public val spots: MutableList<ChartingSpot> = ArrayList()

    public val isOceanLike: Boolean
        get() = type == OCEAN || type == MISCELLANEOUS

    public companion object {
        public const val SEA: Int = 0
        public const val OCEAN: Int = 1
        public const val GROUP: Int = 2
        public const val MISCELLANEOUS: Int = 3
    }
}

/** One of the 358 charting tasks (cache `sailing_charting_core`), with [data] the cache leaves out. */
public class ChartingSpot(
    public val row: Int,
    public val uid: Int,
    public val key: String,
    public val type: ChartingType,
    public val hint: String,
    public val sea: ChartingSea?,
    public val repeatXp: Boolean,
    public val data: ChartingSpotData,
)

/**
 *: the tasks and seas from the cache, each player's
 * charts kept in the varps the Captain's log and the rapids read (one bit per task in
 * `sailing_charting_completion_0..11`, per sea in `sailing_charting_sea_completion_*` and
 * `_ever_complete_*`, the oceans whose training is owed in `sailing_charting_sea_xp_owed_0`), and
 * [complete], the one way a task is charted, with live's messages, popups, sound and XP.
 */
public object Charting {
    public const val SAILING: String = "stat.sailing"
    public const val SOUND_CHARTED: String = "synth.sailing_charting_small_task_complete_01"
    public const val FULLY_CHARTED_JINGLE: String = "jingle.advance_sailing_charting"
    public const val POPUP_TITLE: String = "Charting Complete!"
    public const val POPUP_DISABLED: String = "varbit.settings_sailing_charting_popup"
    public const val TOTAL_ENTRIES: String = "varp.sailing_charting_total_entries"
    public const val XP_OWED: String = "varp.sailing_charting_sea_xp_owed_0"
    public const val FULL_COMPLETION: String = "varbit.sailing_charting_full_completion"
    public const val FULL_COMPLETION_EVER: String = "varbit.sailing_charting_full_completion_ever_complete"
    public const val FULL_XP_OWED: String = "varbit.sailing_charting_full_completion_xp_owed"
    public const val TUTOR_MET: String = "varbit.sailing_charting_tutor_met"
    private const val SPOT_WORDS = 12

    public val seas: Map<Int, ChartingSea> by lazy { loadSeas() }

    public val spots: Map<Int, ChartingSpot> by lazy { loadSpots() }

    public val spotsByKey: Map<String, ChartingSpot> by lazy { spots.values.associateBy { it.key } }

    public fun spot(key: String): ChartingSpot? = spotsByKey[key]

    public fun spotsOf(type: ChartingType): List<ChartingSpot> = spots.values.filter { it.type == type }

    /** The tasks charted towards an ocean (or the Miscellaneous groups): its seas' tasks. */
    public fun oceanSpots(ocean: ChartingSea): List<ChartingSpot> =
        seas.values.filter { it.ocean === ocean }.flatMap { it.spots }

    /* The player's charts */

    private fun spotVarp(uid: Int): String = VARP_CHARTING_COMPLETION.getValue("${uid shr 5}")

    private fun seaVarp(uid: Int, ever: Boolean): String =
        if (ever) SEA_EVER_COMPLETE_VARPS.getValue("${uid shr 5}") else SEA_COMPLETION_VARPS.getValue("${uid shr 5}")

    public fun isCharted(player: Player, spot: ChartingSpot): Boolean =
        spot.uid in 0 until SPOT_WORDS * 32 && player.vars[spotVarp(spot.uid)] and (1 shl (spot.uid and 31)) != 0

    public fun chartedCount(player: Player, list: Collection<ChartingSpot>): Int = list.count { isCharted(player, it) }

    public fun isComplete(player: Player, sea: ChartingSea): Boolean {
        val list = if (sea.isOceanLike) oceanSpots(sea) else sea.spots
        return list.isNotEmpty() && list.all { isCharted(player, it) }
    }

    /** How many seas (type 0) of [ocean], or of every ocean when null, are fully charted. */
    public fun completeSeas(player: Player, ocean: ChartingSea? = null): Int =
        seas.values.count { it.type == ChartingSea.SEA && (ocean == null || it.ocean === ocean) && isComplete(player, it) }

    public fun isOwed(player: Player, ocean: ChartingSea): Boolean =
        ocean.oceanId >= 0 && player.vars[XP_OWED] and (1 shl ocean.oceanId) != 0

    private fun setBit(player: Player, varp: String, bit: Int, on: Boolean = true) {
        val value = player.vars[varp]
        val next = if (on) value or (1 shl bit) else value and (1 shl bit).inv()
        if (next != value) {
            VarPlayerIntMapSetter.set(player, varp, next)
        }
    }

    private fun setVar(player: Player, name: String, value: Int) {
        if (player.vars[name] != value) {
            VarPlayerIntMapSetter.set(player, name, value)
        }
    }

    private fun markBits(player: Player, spot: ChartingSpot) {
        setBit(player, spotVarp(spot.uid), spot.uid and 31)
        setVar(player, TOTAL_ENTRIES, spots.values.count { isCharted(player, it) })
        setVar(player, TUTOR_MET, 1)
    }

    /** Marks a task charted without its messages or XP (charted by a quest's own step). */
    public fun mark(player: Player, spot: ChartingSpot) {
        if (!isCharted(player, spot)) {
            markBits(player, spot)
            val sea = spot.sea
            if (sea != null && isComplete(player, sea)) {
                setBit(player, seaVarp(sea.uid, ever = false), sea.uid and 31)
            }
        }
    }

    public fun blue(text: String): String = "<col=0090bc>$text</col>"

    /** The bonus for fully charting a sea or group, by its XP level (the Wiki's table). */
    public fun seaBonusXp(sea: ChartingSea): Int {
        val level = if (sea.xpLevel > 0) sea.xpLevel else sea.level
        val table = ChartingData.seaBonusXp
        return (table.lastOrNull { it.first <= level } ?: table.first()).second
    }

    public fun xpFor(spot: ChartingSpot): Int = ChartingData.xp[spot.type.key] ?: 0

    /**
     * Charts a task as every kind does on success: its own [lines], its bit, the
     * task, the sea's and ocean's counts, then a sea, group, ocean or the whole map completed with
     * its lines and the sea's bonus XP; the popups, the sound and the task's XP. A task already
     * charted only repeats its lines, and gives a current duck's repeat XP. True when newly charted.
     */
    public fun ProtectedAccess.chart(
        spot: ChartingSpot,
        lines: List<String> = spot.data.flavour,
        xp: Int = xpFor(spot),
    ): Boolean {
        if (isCharted(player, spot)) {
            lines.forEach { mes(it) }
            if (spot.repeatXp && xp > 0) {
                statAdvance(SAILING, KegBonuses.sailingXp(player, xp.toDouble()))
            }
            return false
        }
        lines.forEach { mes(it) }
        markBits(player, spot)
        mes("Charting complete: ${blue(spot.hint)}")
        val sea = spot.sea
        val ocean = sea?.ocean
        if (sea != null) {
            mes("${sea.name} charting completion: ${blue("${chartedCount(player, sea.spots)}/${sea.spots.size}")}")
        }
        if (ocean != null) {
            val list = oceanSpots(ocean)
            mes("${ocean.name} charting completion: ${blue("${chartedCount(player, list)}/${list.size}")}")
        }
        var bonus = 0
        val completed = ArrayList<String>()
        if (sea != null && isComplete(player, sea)) {
            val kind = if (sea.type == ChartingSea.GROUP) "a group" else "a sea"
            mes("You have completed charting $kind: ${blue(sea.name)}")
            if (sea.rapids) {
                mes("Fully charting this sea has unlocked the use of some ${blue("rapids")} within it.")
            }
            bonus = seaBonusXp(sea)
            mes("You are awarded an additional ${blue("%,d".format(bonus))} Sailing XP.")
            setBit(player, seaVarp(sea.uid, ever = false), sea.uid and 31)
            completed += sea.name
        }
        if (ocean != null && isComplete(player, ocean)) {
            // The Miscellaneous groups' "ocean" is called a group in its lines.
            val (kind, article) = if (ocean.type == ChartingSea.MISCELLANEOUS) "group" to "a" else "ocean" to "an"
            mes("You have completed charting $article $kind: ${blue(ocean.name)}")
            setBit(player, seaVarp(ocean.uid, ever = true), ocean.uid and 31)
            if (ocean.oceanId >= 0) {
                setBit(player, XP_OWED, ocean.oceanId)
            }
            mes(
                "For fully charting this $kind, Chartin' Charles McAtless on the Pandemonium will provide " +
                    "you with some training when you next speak to him."
            )
            setBit(player, seaVarp(ocean.uid, ever = false), ocean.uid and 31)
            completed += ocean.name
        }
        if (spots.values.all { isCharted(player, it) }) {
            setVar(player, FULL_COMPLETION, 1)
            // Live leaves this colour tag open.
            mes("<col=0090bc>You have fully charted the entire sea!")
            mes(
                "For fully charting the entire sea, Chartin' Charles McAtless on the Pandemonium will " +
                    "provide you with some final training when you next speak to him."
            )
            setVar(player, FULL_XP_OWED, 1)
            setVar(player, FULL_COMPLETION_EVER, 1)
            completed += "Entire sea"
        }
        if (player.vars[POPUP_DISABLED] != 1) {
            ClientScripts.notificationDisplay(player, POPUP_TITLE, spot.hint)
            for (name in completed) {
                ClientScripts.notificationDisplay(player, POPUP_TITLE, "$name fully charted!")
            }
        }
        if (completed.isNotEmpty()) {
            midiJingle(FULLY_CHARTED_JINGLE)
        }
        soundSynth(SOUND_CHARTED)
        if (xp + bonus > 0) {
            statAdvance(SAILING, KegBonuses.sailingXp(player, (xp + bonus).toDouble()))
        }
        return true
    }

    /** How near a Port Sarim loc must be to its task's spot for using it to chart the task. */
    public const val PORT_SARIM_REACH: Int = 3

    /**
     * The two generic tasks with no loc of their own: using the Port Sarim port task board
     * (Inspect) or salvaging station (Sort-salvage) charts its task first, then goes on as usual.
     */
    public fun ProtectedAccess.chartUsedAt(key: String, at: CoordGrid) {
        val spot = spot(key) ?: return
        val loc = spot.data.location ?: return
        if (loc.level != at.level || loc.chebyshevDistance(at) > PORT_SARIM_REACH) return
        if (!isCharted(player, spot)) {
            chart(spot)
        }
    }

    /* Chartin' Charles's training */

    public const val FULL_LEVEL: Int = 78
    public val CAPTAINS_LOGS: List<String> = listOf("obj.sailing_log_initial", "obj.sailing_log")

    public class Claim(public val owed: Boolean, public val oceans: List<ChartingSea>, public val full: Boolean) {
        public val xp: Int =
            oceans.sumOf { ChartingData.oceanBonusXp[it.key] ?: 0 } + if (full) ChartingData.FULL_BONUS_XP else 0
    }

    /**
     * The bonuses the player may take now: owed oceans within their level, and everything charted
     * at 78. The Wiki: the captain's log must be in the inventory, or nothing is paid.
     */
    public fun ProtectedAccess.claimable(): Claim {
        if (CAPTAINS_LOGS.none { inv.contains(it) }) {
            return Claim(false, emptyList(), false)
        }
        val level = stat(SAILING)
        val owed = seas.values.filter { it.isOceanLike && isOwed(player, it) }
        val fullOwed = player.vars[FULL_XP_OWED] == 1
        return Claim(
            owed = owed.isNotEmpty() || fullOwed,
            oceans = owed.filter { level >= it.level },
            full = fullOwed && level >= FULL_LEVEL,
        )
    }

    /** Pays the claim: the owed bits back to 0 and the XP. */
    public fun ProtectedAccess.payTraining(claim: Claim) {
        for (ocean in claim.oceans) {
            setBit(player, XP_OWED, ocean.oceanId, on = false)
        }
        if (claim.full) {
            setVar(player, FULL_XP_OWED, 0)
        }
        mes(
            "You are awarded <col=0090bc>${"%,d".format(claim.xp)}</col> Sailing XP for sharing charting " +
                "information from the entire ocean!"
        )
        statAdvance(SAILING, KegBonuses.sailingXp(player, claim.xp.toDouble()))
    }

    /* Loading */

    private fun ints(row: Int, column: String): List<Int> =
        runCatching { DbHelper.row(row).getColumn(column).column.values?.mapNotNull { (it as? Number)?.toInt() } }
            .getOrNull()
            .orEmpty()

    private fun string(row: Int, column: String): String =
        runCatching { DbHelper.row(row).getColumn(column).column.values?.firstOrNull() as? String }.getOrNull() ?: ""

    private fun rowName(row: Int): String =
        runCatching { RSCM.getReverseMapping(RSCMType.DBROW, row) }.getOrNull().orEmpty().removePrefix("dbrow.")

    private fun loadSeas(): Map<Int, ChartingSea> {
        val out = LinkedHashMap<Int, ChartingSea>()
        for (each in SailingSeaRow.all()) {
            val row = each.rowId
            val col = { name: String -> ints(row, CHARTING_DBCOLS.getValue("sailing_sea:$name")).firstOrNull() }
            out[row] =
                ChartingSea(
                    row = row,
                    uid = col("unique_id") ?: -1,
                    oceanId = col("ocean_id") ?: -1,
                    key = rowName(row).removePrefix("sailing_sea_"),
                    name = string(row, "dbcol.sailing_sea:name"),
                    type = col("type") ?: ChartingSea.SEA,
                    oceanRow = col("ocean") ?: -1,
                    level = col("required_level") ?: 1,
                    xpLevel = col("xp_level") ?: -1,
                    rapids = col("has_charting_rapids") == 1,
                )
        }
        for (sea in out.values) {
            sea.ocean = out[sea.oceanRow]
        }
        return out
    }

    private fun loadSpots(): Map<Int, ChartingSpot> {
        val out = LinkedHashMap<Int, ChartingSpot>()
        for (each in SailingChartingCoreRow.all()) {
            val row = each.rowId
            val col = { name: String -> ints(row, CHARTING_DBCOLS.getValue("sailing_charting_core:$name")).firstOrNull() }
            val key = rowName(row).removePrefix("sailing_charting_").removeSuffix("_core")
            val spot =
                ChartingSpot(
                    row = row,
                    uid = col("unique_id") ?: continue,
                    key = key,
                    type = ChartingType.of(col("charting_type") ?: -1),
                    hint = string(row, "dbcol.sailing_charting_core:hint"),
                    sea = seas[col("sailing_sea") ?: -1],
                    repeatXp = col("give_repeat_xp") == 1,
                    data = ChartingData.spots[key] ?: ChartingSpotData(location = null),
                )
            out[spot.uid] = spot
            spot.sea?.spots?.add(spot)
        }
        return out
    }
}

private val SEA_EVER_COMPLETE_VARPS: Map<String, String> =
    mapOf(
        "0" to "varp.sailing_charting_sea_ever_complete_0",
        "1" to "varp.sailing_charting_sea_ever_complete_1",
        "2" to "varp.sailing_charting_sea_ever_complete_2",
    )

private val SEA_COMPLETION_VARPS: Map<String, String> =
    mapOf(
        "0" to "varp.sailing_charting_sea_completion_0",
        "1" to "varp.sailing_charting_sea_completion_1",
        "2" to "varp.sailing_charting_sea_completion_2",
    )

private val CHARTING_DBCOLS: Map<String, String> =
    mapOf(
        "sailing_charting_core:unique_id" to "dbcol.sailing_charting_core:unique_id",
        "sailing_charting_core:hint" to "dbcol.sailing_charting_core:hint",
        "sailing_charting_core:sailing_sea" to "dbcol.sailing_charting_core:sailing_sea",
        "sailing_charting_core:sailing_sea_secondary" to "dbcol.sailing_charting_core:sailing_sea_secondary",
        "sailing_charting_core:give_repeat_xp" to "dbcol.sailing_charting_core:give_repeat_xp",
        "sailing_charting_core:charting_type" to "dbcol.sailing_charting_core:charting_type",
        "sailing_charting_core:hazard" to "dbcol.sailing_charting_core:hazard",
        "sailing_charting_core:required_dock" to "dbcol.sailing_charting_core:required_dock",
        "sailing_sea:unique_id" to "dbcol.sailing_sea:unique_id",
        "sailing_sea:ocean_id" to "dbcol.sailing_sea:ocean_id",
        "sailing_sea:name" to "dbcol.sailing_sea:name",
        "sailing_sea:type" to "dbcol.sailing_sea:type",
        "sailing_sea:ocean" to "dbcol.sailing_sea:ocean",
        "sailing_sea:required_level" to "dbcol.sailing_sea:required_level",
        "sailing_sea:xp_level" to "dbcol.sailing_sea:xp_level",
        "sailing_sea:has_charting_rapids" to "dbcol.sailing_sea:has_charting_rapids",
        "sailing_sea:centre_coord" to "dbcol.sailing_sea:centre_coord",
    )

private val VARP_CHARTING_COMPLETION: Map<String, String> =
    mapOf(
        "0" to "varp.sailing_charting_completion_0",
        "1" to "varp.sailing_charting_completion_1",
        "2" to "varp.sailing_charting_completion_2",
        "3" to "varp.sailing_charting_completion_3",
        "4" to "varp.sailing_charting_completion_4",
        "5" to "varp.sailing_charting_completion_5",
        "6" to "varp.sailing_charting_completion_6",
        "7" to "varp.sailing_charting_completion_7",
        "8" to "varp.sailing_charting_completion_8",
        "9" to "varp.sailing_charting_completion_9",
        "10" to "varp.sailing_charting_completion_10",
        "11" to "varp.sailing_charting_completion_11",
    )
