package dtx.rs

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.Rollable
import dtx.core.flatten
import dtx.core.flattenToList
import dtx.table.TableHooks

/**
 * A hit in the pre-roll yields one item and takes the place of a main roll. Guaranteed drops,
 * tertiaries and separate rolls that always hit are not affected by it.
 */
public class RSDropTable<T, R>(
    public override val tableIdentifier: String,
    public val npcs: List<String> = emptyList(),
    public val locs: List<String> = emptyList(),
    public val areas: List<String> = emptyList(),
    private val guaranteed: RSTable<T, R> = RSGuaranteedTable.Empty(),
    preRoll: RSTable<T, R> = RSPreRollTable.Empty(),
    separateRolls: RSTable<T, R> = RSPreRollTable.Empty(),
    private val mainTable: RSTable<T, R> = RSWeightedTable.Empty(),
    private val tertiaries: RSTable<T, R> = RSPreRollTable.Empty(),
    private val hooks: TableHooks<T, R> = TableHooks.Default(),
    public val mainRolls: Int = 1,
    public val pickpockets: List<String> = emptyList(),
) : RSTable<T, R>, TableHooks<T, R> by hooks {

    private val preRoll: RSTable<T, R> =
        (preRoll as? RSPreRollTable<T, R>)?.singleHit() ?: preRoll

    private val separateRolls: RSTable<T, R> = mergeInlineSeparateRolls(separateRolls, mainTable)

    private val certainSeparateRolls: RSTable<T, R> =
        (this.separateRolls as? RSPreRollTable<T, R>)?.certainOnly() ?: RSPreRollTable.Empty()

    override val tableEntries: Collection<Rollable<T, R>> =
        listOf(guaranteed, preRoll, separateRolls, mainTable, tertiaries)

    override fun selectResult(target: T, otherArgs: ArgMap): RollResult<R> {
        val results = mutableListOf<RollResult<R>>()
        results.add(guaranteed.roll(target, otherArgs))
        val preRolled = preRoll.roll(target, otherArgs)
        results.add(preRolled)
        val preRollHit = preRolled.flatten() !is RollResult.Nothing
        val separate = if (preRollHit) certainSeparateRolls else separateRolls
        results.add(separate.roll(target, otherArgs))
        val remainingRolls = if (preRollHit) mainRolls - 1 else mainRolls
        repeat(remainingRolls) { results.add(mainTable.roll(target, otherArgs)) }
        results.add(tertiaries.roll(target, otherArgs))

        return results.flattenToList()
    }
}
