package dtx.impl.chance

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import dtx.core.flattenToList
import dtx.table.Table
import dtx.table.TableHooks
import dtx.util.NoTransform
import kotlin.random.Random

public interface MultiChanceTable<T, R> : Table<T, R> {

    override val tableEntries: List<ChanceRollable<T, R>>

    public val maxRollChance: Double get() = 100.0 + Double.MIN_VALUE

    /** Tries the entries in order and stops at the first one that gives something. */
    public fun rollFirst(target: T, otherArgs: ArgMap): RollResult<R>
}

public open class MultiChanceTableImpl<T, R>(
    public override val tableIdentifier: String,
    entries: List<ChanceRollable<T, R>>,
    internal val hooks: TableHooks<T, R>,
) : MultiChanceTable<T, R>, TableHooks<T, R> by hooks {

    public override val tableEntries: List<ChanceRollable<T, R>> = entries.map(NoTransform())

    public override fun selectResult(target: T, otherArgs: ArgMap): RollResult<R> {

        val entries = tableEntries.filter { it.includeInRoll(target, otherArgs) }

        if (entries.isEmpty()) {
            return RollResult.Nothing()
        }

        val modifier = rollModifier(target, baseRollFor(target))

        val filtered = entries.filter { entry -> isHit(entry, target, otherArgs, modifier) }

        val rolled = filtered.map { entry -> entry.roll(target, otherArgs) }
        val flattened = rolled.flattenToList()

        return flattened
    }

    public override fun rollFirst(target: T, otherArgs: ArgMap): RollResult<R> {
        val modifier = rollModifier(target, baseRollFor(target))
        for (entry in tableEntries) {
            if (!entry.includeInRoll(target, otherArgs)) continue
            if (!isHit(entry, target, otherArgs, modifier)) continue
            val result = entry.roll(target, otherArgs).flatten()
            if (result !is RollResult.Nothing) return result
        }
        return RollResult.Nothing()
    }

    private fun isHit(
        entry: ChanceRollable<T, R>,
        target: T,
        otherArgs: ArgMap,
        modifier: Double,
    ): Boolean {
        if (entry.chance >= 100.0) return true
        val roll = Random.nextDouble(0.0, maxRollChance)
        return (roll * modifier) <= entry.chanceFor(target, otherArgs)
    }
}
