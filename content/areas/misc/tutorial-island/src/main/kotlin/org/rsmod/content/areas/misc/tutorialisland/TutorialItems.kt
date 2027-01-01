package org.rsmod.content.areas.misc.tutorialisland

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invConsumeAndAdd
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

internal fun ProtectedAccess.giveTutorialItems(
    vararg items: Pair<String, Int>,
    notifyFailure: Boolean = true,
): Boolean {
    if (items.isEmpty()) {
        return true
    }
    val transaction =
        player.invTransaction(inv, autoCommit = false) {
            val inventory = select(inv)
            for ((item, count) in items) {
                add(inventory, item.asRSCM(RSCMType.OBJ), count)
            }
        }
    if (transaction.failure) {
        if (notifyFailure) {
            player.mes("You don't have enough inventory space to hold that item.")
        }
        return false
    }
    transaction.commitAll()
    return true
}

internal fun Player.smeltBronzeBar(): Boolean {
    val result =
        invConsumeAndAdd(
            inv = inv,
            consume =
                listOf(
                    InvCost(TutorialObj.TIN_ORE.asRSCM(RSCMType.OBJ), 1),
                    InvCost(TutorialObj.COPPER_ORE.asRSCM(RSCMType.OBJ), 1),
                ),
            obj = TutorialObj.BRONZE_BAR.asRSCM(RSCMType.OBJ),
            count = 1,
        )
    return result.success
}

internal fun Player.canFitTutorialExitKit(kit: List<Pair<Int, Int>>): Boolean =
    kit.size <= inv.size

internal fun Player.clearTutorialExitInventory(bank: Inventory): Boolean {
    val invSlots = inv.objs.mapIndexedNotNull { index, obj -> obj?.let { index to it } }
    val wornSlots = worn.objs.mapIndexedNotNull { index, obj -> obj?.let { index to it } }
    val bankSlots = bank.objs.mapIndexedNotNull { index, obj -> obj?.let { index to it } }
    val transaction =
        invTransaction(inv, autoCommit = false) {
            val invTarget = select(inv)
            val wornTarget = select(worn)
            val bankTarget = select(bank)
            for ((slot, obj) in invSlots) {
                delete(invTarget, obj.id, obj.count, slot)
            }
            for ((slot, obj) in wornSlots) {
                delete(wornTarget, obj.id, obj.count, slot)
            }
            for ((slot, obj) in bankSlots) {
                delete(bankTarget, obj.id, obj.count, slot)
            }
            add(bankTarget, TutorialObj.COINS.asRSCM(RSCMType.OBJ), EXIT_BANK_COINS)
        }
    if (transaction.failure) {
        return false
    }
    transaction.commitAll()
    return true
}

internal fun Player.grantTutorialExitKit(kit: List<Pair<Int, Int>>): Boolean {
    val transaction =
        invTransaction(inv, autoCommit = false) {
            val invTarget = select(inv)
            for ((item, count) in kit) {
                add(invTarget, item, count)
            }
        }
    if (transaction.failure) {
        return false
    }
    transaction.commitAll()
    return true
}

private const val EXIT_BANK_COINS = 25
