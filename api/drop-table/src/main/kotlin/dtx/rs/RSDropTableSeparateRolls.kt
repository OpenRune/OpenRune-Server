package dtx.rs

import dtx.impl.chance.ChanceRollableImpl
import dtx.impl.chance.MultiChanceTable
import dtx.impl.chance.RateBoostChanceRollable
import dtx.impl.chance.RateBoosts
import dtx.table.Table

internal fun <T, R> mergeInlineSeparateRolls(
    explicit: RSTable<T, R>,
    mainTable: RSTable<T, R>,
): RSTable<T, R> {
    val inline = (mainTable as? RSWeightedTable<T, R>)?.inlineSeparateRolls.orEmpty()
    if (inline.isEmpty()) {
        return explicit
    }

    val explicitEntries = (explicit as? MultiChanceTable<T, R>)?.tableEntries.orEmpty()
    val mergedEntries =
        buildList {
            addAll(explicitEntries)
            addAll(
                inline.map { roll ->
                    if (roll.boosted || roll.contributionScaled) {
                        RateBoostChanceRollable(
                            numerator = roll.numerator,
                            denominator = roll.denominator,
                            rollable = roll.rollable,
                            multiplier = { target, args ->
                                val boost = if (roll.boosted) RateBoosts.multiplierFor(target, args) else 1.0
                                val share = if (roll.contributionScaled) RollContribution.shareOf(args) else 1.0
                                boost * share
                            },
                        )
                    } else {
                        ChanceRollableImpl(
                            chance = roll.numerator.toDouble() / roll.denominator.toDouble() * 100.0,
                            rollable = roll.rollable,
                        )
                    }
                },
            )
        }

    if (mergedEntries.isEmpty()) {
        return RSPreRollTable.Empty()
    }

    val tableName =
        (explicit as? Table<T, R>)?.tableIdentifier?.takeUnless { it.isBlank() }
            ?: "Separate Rolls"

    return RSPreRollTable(tableName, mergedEntries)
}
