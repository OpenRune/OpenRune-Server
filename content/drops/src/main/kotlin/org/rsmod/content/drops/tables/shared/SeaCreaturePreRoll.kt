package org.rsmod.content.drops.tables.shared

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.SingleByFun
import dtx.impl.chance.RateBoostChanceRollable
import org.rsmod.api.droptable.DropChanceTableScope
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

/**
 * A sea creature's pre-roll at 1 in [denominator], scaled by the player's share of the damage. On a
 * bounty that still wants parts it is 1 in [bountyDenominator] and gives [bountyCount].
 */
public fun DropChanceTableScope.seaCreaturePreRoll(
    denominator: Int,
    obj: String,
    count: IntRange = 1..1,
    bountyDenominator: Int = denominator,
    bountyCount: IntRange = count,
) {
    val usual = DropRollItem(obj, count)
    val bounty = DropRollItem(obj, bountyCount)
    val boost = denominator.toDouble() / bountyDenominator
    onBuilder {
        addEntry(
            RateBoostChanceRollable<Player, DropRollItem>(
                numerator = 1,
                denominator = denominator,
                rollable =
                    SingleByFun({ _, args ->
                        RollResult.Single(if (args[KillRollContext.activeBounty]) bounty else usual)
                    }),
                multiplier = { _, args -> seaCreatureRate(args, boost) },
            )
        )
    }
}

/**
 * A sea creature's one roll for dragon materials at 1 in [denominator], twice as likely on a bounty
 * that still wants parts and scaled by the player's share of the damage: sheets at [sheetWeight] to
 * one each of the keel parts and the large keel parts.
 */
public fun DropChanceTableScope.dragonMaterials(denominator: Int, sheetWeight: Int) {
    onBuilder {
        addEntry(
            RateBoostChanceRollable<Player, DropRollItem>(
                numerator = 1,
                denominator = denominator,
                rollable =
                    rsPlayerWeightedTable(total = sheetWeight + 2) {
                        name("Dragon materials")
                        sheetWeight weight "obj.dragon_sheet" count 1..2
                        1 weight "obj.sailing_boat_keel_part_dragon" count 1
                        1 weight "obj.sailing_boat_large_keel_part_dragon" count 1
                    },
                multiplier = { _, args -> seaCreatureRate(args, BOUNTY_BOOST) },
            )
        )
    }
}

private const val BOUNTY_BOOST = 2.0

private fun seaCreatureRate(args: ArgMap, boost: Double): Double =
    args[KillRollContext.damageShare] * if (args[KillRollContext.activeBounty]) boost else 1.0
