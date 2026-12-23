package org.rsmod.content.drops

import dtx.core.RollResult
import dtx.core.singleRollable
import dtx.rs.RSPrerollTableBuilder
import kotlin.random.Random
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.game.entity.Player

private const val FOSSIL_ROLL_SIZE = 175
private const val NUMULITE_WEIGHT = 9
private const val NUMULITE_MINIMUM = 5

public fun RSPrerollTableBuilder<Player, DropRollItem>.fossilRoll(chance: Int, numulites: Int) {
    100 outOf 100 rolls
        singleRollable {
            selectResult { player, _ ->
                val drop = rollFossil(player, chance, numulites)
                if (drop == null) RollResult.Nothing() else RollResult.Single(drop)
            }
        }
}

/**
 * The roll shared by everything that turns up fossils on Fossil Island: out of 175, [chance] give an
 * unidentified fossil and nine times as many give 5 to [numulites] + 4 numulites. A kind of fossil
 * the player had Peter switch off gives nothing instead.
 */
public fun rollFossil(
    player: Player,
    chance: Int,
    numulites: Int,
    random: Random = Random,
): DropRollItem? {
    val roll = random.nextInt(FOSSIL_ROLL_SIZE)
    if (roll < chance) {
        return randomFossil(player, random)
    }
    if (roll < chance + chance * NUMULITE_WEIGHT) {
        return DropRollItem("obj.fossil_numulite", NUMULITE_MINIMUM + random.nextInt(numulites))
    }
    return null
}

private fun randomFossil(player: Player, random: Random): DropRollItem? {
    val fossil =
        when (random.nextInt(20)) {
            in 0..9 -> "obj.fossil_small_unid"
            in 10..14 -> "obj.fossil_medium_unid"
            in 15..18 -> "obj.fossil_large_unid"
            else -> "obj.fossil_rare_unid"
        }
    val blocked =
        if (fossil == "obj.fossil_rare_unid") {
            player.vars["varbit.fossil_drop_rare_blocked"] != 0
        } else {
            player.vars["varbit.fossil_drop_blocked"] != 0
        }
    return if (blocked) null else DropRollItem(fossil, 1)
}
