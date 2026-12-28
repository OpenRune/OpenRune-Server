package org.rsmod.content.skills.sailing.charting

import dev.openrune.ServerCacheManager
import dev.openrune.types.enums.EnumTypeMap
import org.rsmod.api.table.sailing.SailingChartingSpotRow
import org.rsmod.map.CoordGrid

/** The charting XP and what the cache's charting tasks leave out, from the sailing pack. */
public object ChartingData {
    public const val FULL_BONUS_XP: Int = 100000

    private val xp: EnumTypeMap<Int, Int> by lazy { intEnum("enum.sailing_charting_xp") }

    private val seaBonusXp: EnumTypeMap<Int, Int> by lazy { intEnum("enum.sailing_charting_sea_bonus_xp") }

    private val oceanBonusXp: EnumTypeMap<Int, Int> by lazy { intEnum("enum.sailing_charting_ocean_bonus_xp") }

    /** Each task's data by its `sailing_charting_core` row. */
    public val spots: Map<Int, ChartingSpotData> by lazy {
        SailingChartingSpotRow.all().associate { it.task.rowId to it.toData() }
    }

    public fun xp(type: ChartingType): Int = xp[type.table] ?: 0

    /** The bonus for fully charting a sea or group: the one for the highest level up to [level]. */
    public fun seaBonusXp(level: Int): Int {
        val levels = seaBonusXp.keys
        return seaBonusXp.getValue(levels.filter { it <= level }.maxOrNull() ?: levels.min())
    }

    public fun oceanBonusXp(ocean: ChartingSea): Int = oceanBonusXp[ocean.uid] ?: 0

    private fun intEnum(name: String): EnumTypeMap<Int, Int> =
        EnumTypeMap(checkNotNull(ServerCacheManager.getEnum(name)) { "No $name" })

    private fun SailingChartingSpotRow.toData(): ChartingSpotData =
        ChartingSpotData(
            location = location,
            location2 = location2,
            flavour = flavour,
            marker = marker,
            view = fadeOut?.let { SpyglassView(view.chunked(SHOT_VALUES) { values -> shot(values) }, it) },
            route = route,
            clockwise = clockwise,
            mermaid = guide?.let { MermaidRiddle(it, guideAt ?: location, riddle, answers(), counts.ifEmpty { null }) },
            drink = drink?.let { CrateDrink(it, drinkLines, repeatable) },
        )

    private fun shot(values: List<Int>): SpyglassShot {
        val (tick, moveTo, x, z, height) = values
        return SpyglassShot(tick, moveTo == 1, x, z, height, rate = values[5], rate2 = values[6])
    }

    private fun SailingChartingSpotRow.answers(): List<List<Int>> =
        answer.zip(answerQuestion).groupBy({ it.second }, { it.first.id }).toSortedMap().values.toList()

    private const val SHOT_VALUES = 7
}

public data class ChartingSpotData(
    val location: CoordGrid?,
    val location2: CoordGrid? = null,
    val flavour: List<String> = emptyList(),
    val marker: Boolean = false,
    val view: SpyglassView? = null,
    val route: List<CoordGrid> = emptyList(),
    val clockwise: Boolean? = null,
    val mermaid: MermaidRiddle? = null,
    val drink: CrateDrink? = null,
)

/** A camera shot `tick` ticks into a view: move the camera to, or look at, a tile and height. */
public data class SpyglassShot(val tick: Int, val moveTo: Boolean, val x: Int, val z: Int, val height: Int, val rate: Int, val rate2: Int)

public data class SpyglassView(val shots: List<SpyglassShot>, val fadeOut: Int)

public data class MermaidRiddle(
    val guide: Int,
    val at: CoordGrid,
    val riddle: List<String>,
    val answers: List<List<Int>>,
    /** Where the riddle asks for quantities, the count each answer needs. */
    val counts: List<Int>? = null,
)

public data class CrateDrink(val name: String, val lines: List<String>, val repeatable: Boolean)
