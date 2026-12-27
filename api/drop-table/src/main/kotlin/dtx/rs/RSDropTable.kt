package dtx.rs

import dtx.core.ArgKey
import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.Rollable
import dtx.core.flattenToList
import dtx.table.TableHooks

public class RSDropTable<T, R>(
    public override val tableIdentifier: String,
    public val npcs: List<String> = emptyList(),
    public val locs: List<String> = emptyList(),
    public val areas: List<String> = emptyList(),
    private val guaranteed: RSTable<T, R> = RSGuaranteedTable.Empty(),
    private val preRoll: RSPreRollTable<T, R> = RSPreRollTable.Empty(),
    separateRolls: RSTable<T, R> = RSPreRollTable.Empty(),
    private val mainTable: RSTable<T, R> = RSWeightedTable.Empty(),
    private val tertiaries: RSTable<T, R> = RSPreRollTable.Empty(),
    private val hooks: TableHooks<T, R> = TableHooks.Default(),
    public val mainRolls: Int = 1,
    public val pickpockets: List<String> = emptyList(),
) : RSTable<T, R>, TableHooks<T, R> by hooks {

    private val separateRolls: RSTable<T, R> = mergeInlineSeparateRolls(separateRolls, mainTable)

    override val tableEntries: Collection<Rollable<T, R>> =
        listOf(guaranteed, preRoll, separateRolls, mainTable, tertiaries)

    override fun selectResult(target: T, otherArgs: ArgMap): RollResult<R> {
        val results = mutableListOf<RollResult<R>>()
        results.add(guaranteed.roll(target, otherArgs))
        repeat(otherArgs[ITEM_ROLLS]) { results.addAll(rollItem(target, otherArgs)) }
        results.add(tertiaries.roll(target, otherArgs))

        return results.flattenToList()
    }

    /** A pre-roll that gives something takes the place of one main roll. */
    private fun rollItem(target: T, otherArgs: ArgMap): List<RollResult<R>> {
        val early = preRoll.rollFirst(target, otherArgs)
        val left = if (early is RollResult.Nothing) mainRolls else mainRolls - 1
        if (left == 0) return listOf(early)
        val main = List(left) { mainTable.roll(target, otherArgs) }
        return listOf(early) + main + separateRolls.roll(target, otherArgs)
    }

    public companion object {
        /** Times everything but the guaranteed and tertiary drops is rolled in one go. */
        public val ITEM_ROLLS: ArgKey<Int> = ArgKey("item_rolls", 1)
    }
}
