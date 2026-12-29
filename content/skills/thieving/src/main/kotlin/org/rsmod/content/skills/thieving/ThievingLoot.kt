package org.rsmod.content.skills.thieving

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import dtx.rs.RSDropTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.resolveObj
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

private const val COINS = "obj.coins"

internal typealias ThievingDropTable = RSDropTable<Player, DropRollItem>

internal data class LootDrop(val obj: String, val count: Int)

internal fun Player.rollDrops(table: ThievingDropTable): List<Pair<DropRollItem, String>> {
    val drops =
        when (val result = table.roll(this, ArgMap()).flatten()) {
            is RollResult.Nothing -> emptyList()
            is RollResult.Single -> listOf(result.result)
            is RollResult.ListOf -> result.results
        }
    return drops
        .flatMap { it.withBonusDrops() }
        .filter { !it.isNothing && it.condition(this) }
        .mapNotNull { drop -> drop.resolveObj(this)?.let { drop to it } }
}

private fun DropRollItem.withBonusDrops(): List<DropRollItem> =
    listOf(this) + bonusDrops.flatMap { it.withBonusDrops() }

internal fun LootDrop.doubled(pouch: String?, pouchCoins: () -> Int): List<LootDrop> =
    if (obj == pouch) {
        listOf(this, LootDrop(COINS, (1..count).sumOf { pouchCoins() }))
    } else {
        listOf(copy(count = count * 2))
    }

internal fun Player.takeGloveRepairMaterials(inv: Inventory): Boolean =
    invTransaction(inv) {
            val target = select(inv)
            delete(target, ThievingEquipment.DARK_KEBBIT_FUR.asRSCM(RSCMType.OBJ), 1)
            delete(target, ThievingEquipment.THREAD.asRSCM(RSCMType.OBJ), 1)
        }
        .success

internal fun Player.addLoot(inv: Inventory, loot: List<LootDrop>, commit: Boolean = true): Boolean =
    invTransaction(inv, autoCommit = commit) {
            val into = select(inv)
            for (drop in loot) {
                insert {
                    this.into = into
                    obj = drop.obj.asRSCM(RSCMType.OBJ)
                    strictCount = drop.count
                }
            }
        }
        .success
