package org.rsmod.content.raids.cox.reward

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invClear
import org.rsmod.api.invtx.invDel
import org.rsmod.api.invtx.invTransfer
import org.rsmod.api.player.ironman.isUltimateIronman
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.content.drops.clueScrollTransformObj
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxStorage
import org.rsmod.content.raids.cox.raid.CoxStorage.coxPrivateStore
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.uncert

/**
 * Each raider's ancient chest (tsps `Rewards.ChambersOfXeric`): the loot waits in the chest until
 * taken. The Wiki: what is left on leaving goes into private storage, or onto the ground outside
 * when it does not fit (or for an Ultimate Ironman); the dark journal is offered by the chest
 * itself to a raider without one (cache script raids_rewards_build).
 */
@Singleton
class CoxRewards
@Inject
constructor(private val pets: PetRewards, private val objRepo: ObjRepository) {
    fun rewards(player: Player): Inventory = player.invMap.getOrPut(REWARD_INV)

    fun stock(player: Player, items: List<CoxLootItem>, unique: Boolean) {
        val inv = rewards(player)
        player.invClear(inv)
        for (item in items) {
            if (item.obj == CoxLootRoller.OLMLET) {
                pets.give(player, item.obj)
                continue
            }
            val obj =
                if (item.obj == CoxLootRoller.ELITE_CLUE) {
                    player.clueScrollTransformObj(item.obj) ?: item.obj
                } else {
                    item.obj
                }
            player.invAdd(inv, obj, item.count, strict = false)
        }
        VarPlayerIntMapSetter.set(player, NEEDS_BOOK_VARBIT, if (owns(player, BOOK)) 0 else 1)
        refreshIndicator(player, unique)
    }

    fun isEmpty(player: Player): Boolean = rewards(player).objs.all { it == null }

    fun needsBook(player: Player): Boolean = player.vars[NEEDS_BOOK_VARBIT] == 1

    fun owns(player: Player, obj: String): Boolean =
        obj in player.inv ||
            obj in player.worn ||
            obj in player.invMap.getOrPut(BANK_INV) ||
            obj in player.coxPrivateStore

    fun takeBook(player: Player): Boolean {
        if (!needsBook(player)) return false
        if (player.invAdd(player.inv, BOOK, 1).failure) return false
        VarPlayerIntMapSetter.set(player, NEEDS_BOOK_VARBIT, 0)
        return true
    }

    fun moveAll(player: Player, into: Inventory, banking: Boolean) {
        for (slot in rewards(player).objs.indices) move(player, slot, Int.MAX_VALUE, into, banking)
    }

    /**
     * Hands each slot to [deposit] (the bank's own deposit, which un-notes and respects capacity and
     * tabs); whatever the bank refuses stays in the chest.
     */
    fun bankAll(player: Player, deposit: (slot: Int, count: Int, from: Inventory) -> Unit) {
        val pile = rewards(player)
        for (slot in pile.indices) {
            val obj = pile[slot] ?: continue
            deposit(slot, obj.count, pile)
            val moved = obj.count - (pile[slot]?.takeIf { it.id == obj.id }?.count ?: 0)
            if (moved > 0) log(player, obj.id, moved)
        }
        refreshIndicator(player, null)
    }

    /** Moves as much of a slot as fits, leaving the rest in the chest. Banked notes are un-noted. */
    fun move(player: Player, slot: Int, amount: Int, into: Inventory, banking: Boolean) {
        val pile = rewards(player)
        val obj = pile.objs.getOrNull(slot) ?: return
        val before = obj.count
        player.invTransfer(pile, slot, minOf(amount, before), into, strict = false, uncert = banking)
        val moved = before - (pile.objs.getOrNull(slot)?.count ?: 0)
        if (moved > 0) log(player, obj.id, moved)
        refreshIndicator(player, null)
    }

    fun discardAll(player: Player) {
        player.invClear(rewards(player))
        refreshIndicator(player, null)
    }

    /** Wiki: unclaimed loot goes into private storage, and onto the ground if it can't. */
    fun leave(player: Player) {
        VarPlayerIntMapSetter.set(player, NEEDS_BOOK_VARBIT, 0)
        if (isEmpty(player)) {
            refreshIndicator(player, null)
            return
        }
        val pile = rewards(player)
        if (!player.isUltimateIronman) {
            val store = player.coxPrivateStore
            for (slot in pile.indices) {
                val obj = pile[slot] ?: continue
                val type = ServerCacheManager.getItem(obj.id) ?: continue
                val fits = CoxStorage.room(store, STORE_CAPACITY, obj.id, type.isStackable, obj.count)
                if (fits <= 0) continue
                player.invTransfer(pile, slot, fits, store, strict = false)
                val moved = obj.count - (pile[slot]?.count ?: 0)
                if (moved > 0) log(player, obj.id, moved)
            }
            if (isEmpty(player)) {
                player.mes(STORED)
                refreshIndicator(player, null)
                return
            }
        }
        for (slot in pile.indices) {
            val obj = pile[slot] ?: continue
            val symbol = RSCM.getReverseMapping(RSCMType.OBJ, obj.id)
            if (player.invDel(pile, obj.id, obj.count, slot = slot).failure) continue
            objRepo.add(symbol, CoxRaids.OUTSIDE, DROP_DURATION, receiver = player, count = obj.count)
        }
        player.mes(DROPPED)
        refreshIndicator(player, null)
    }

    /** The chest's light: purple for a unique, white for anything else, dark once emptied. */
    private fun refreshIndicator(player: Player, unique: Boolean?) {
        val value =
            when {
                isEmpty(player) -> 0
                unique == true -> 2
                unique == false -> 1
                else -> player.vars[INDICATOR_VARBIT]
            }
        VarPlayerIntMapSetter.set(player, INDICATOR_VARBIT, value)
    }

    private fun log(player: Player, id: Int, count: Int) {
        val type = ServerCacheManager.getItem(id) ?: return
        CollectionLog.grant(player, uncert(type).id, count)
    }

    companion object {
        const val REWARD_INV = "inv.raids_rewards"
        const val BANK_INV = "inv.bank"
        const val BOOK = "obj.raids_reward_book"
        const val INDICATOR_VARBIT = "varbit.raids_client_rewardindicator"
        const val NEEDS_BOOK_VARBIT = "varbit.raids_client_needsrewardbook"
        const val DROP_DURATION = 200
        val STORE_CAPACITY = CoxStorage.TIERS.last().personal

        const val STORED =
            "Your unclaimed loot from the chest has been placed in your private storage."
        const val DROPPED = "Your unclaimed loot from the chest has been placed on the ground."
    }
}
