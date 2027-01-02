package dtx.impl.chance

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flattenToList
import dtx.table.Table
import dtx.table.TableHooks
import dtx.util.NoTransform
import kotlin.random.Random

public interface MultiChanceTable<T, R> : Table<T, R> {

    override val tableEntries: List<ChanceRollable<T, R>>

    public val maxRollChance: Double get() = 100.0 + Double.MIN_VALUE
}

public open class MultiChanceTableImpl<T, R>(
    public override val tableIdentifier: String,
    entries: List<ChanceRollable<T, R>>,
    internal val hooks: TableHooks<T, R>,
    private val singleHit: Boolean = false,
) : MultiChanceTable<T, R>, TableHooks<T, R> by hooks {

    public override val tableEntries: List<ChanceRollable<T, R>> = entries.map(NoTransform())

    public override fun selectResult(target: T, otherArgs: ArgMap): RollResult<R> {

        val entries = tableEntries.filter { it.includeInRoll(target, otherArgs) }

        if (entries.isEmpty()) {
            return RollResult.Nothing()
        }

        val modifier = rollModifier(target, baseRollFor(target))

        if (singleHit) {
            val hit = selectSingleHit(entries, modifier, target, otherArgs)
            return hit?.roll(target, otherArgs) ?: RollResult.Nothing()
        }

        val filtered = entries.filter { entry ->

            if (entry.chance >= 100.0) {
                return@filter true
            }

            val roll = Random.nextDouble(0.0, maxRollChance)
            val select = (roll * modifier) <= entry.chanceFor(target, otherArgs)

            select
        }

        val rolled = filtered.map { entry -> entry.roll(target, otherArgs) }
        val flattened = rolled.flattenToList()

        return flattened
    }

    /** One roll over all [entries], which keeps every entry at its own rate. */
    private fun selectSingleHit(
        entries: List<ChanceRollable<T, R>>,
        modifier: Double,
        target: T,
        otherArgs: ArgMap,
    ): ChanceRollable<T, R>? {
        val chances = entries.map { it.chanceFor(target, otherArgs) }
        val roll = Random.nextDouble(0.0, maxOf(maxRollChance, chances.sum())) * modifier
        var bound = 0.0
        val hit = chances.indexOfFirst { chance ->
            bound += chance
            roll < bound
        }
        return entries.getOrNull(hit)
    }
}
