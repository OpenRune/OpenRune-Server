package org.rsmod.content.raids.tob.reward

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invClear
import org.rsmod.api.invtx.invDel
import org.rsmod.api.invtx.invTransfer
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.drops.clueScrollTransformObj
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.uncert

/**
 * Each raider's unclaimed vault loot (tsps `tob:loot`): kept in the chest inventory until taken,
 * claimable at the Rewards Chest in Ver Sinhaza, and lost on logging out or starting another raid.
 */
@Singleton
class TobRewards @Inject constructor(private val pets: PetRewards) {
    fun rewards(player: Player): Inventory = player.invMap.getOrPut(REWARD_INV)

    fun stock(player: Player, items: List<TobLootItem>) {
        val inv = rewards(player)
        player.invClear(inv)
        for (item in items) {
            val obj =
                if (item.obj == TobLootRoller.ELITE_CLUE) {
                    player.clueScrollTransformObj(item.obj) ?: item.obj
                } else {
                    item.obj
                }
            player.invAdd(inv, obj, item.count, strict = false)
        }
        refreshClaimChest(player)
    }

    fun isEmpty(player: Player): Boolean = rewards(player).objs.all { it == null }

    /** Lil' Zik follows rather than sitting in the chest; the pet rules handle a full backpack. */
    fun claimPet(player: Player) {
        val inv = rewards(player)
        val count = inv.count(TobLootRoller.PET)
        if (count <= 0) return
        player.invDel(inv, TobLootRoller.PET, count, strict = false)
        pets.give(player, TobLootRoller.PET)
        refreshClaimChest(player)
    }

    fun moveAll(player: Player, into: Inventory, banking: Boolean) {
        for (slot in rewards(player).objs.indices) move(player, slot, Int.MAX_VALUE, into, banking)
    }

    /** Moves as much of a slot as fits, leaving the rest in the chest. Banked notes are un-noted. */
    fun move(player: Player, slot: Int, amount: Int, into: Inventory, banking: Boolean) {
        val pile = rewards(player)
        val obj = pile.objs.getOrNull(slot) ?: return
        val before = obj.count
        player.invTransfer(pile, slot, minOf(amount, before), into, strict = false, uncert = banking)
        val moved = before - (pile.objs.getOrNull(slot)?.count ?: 0)
        if (moved > 0) log(player, obj.id, moved)
        refreshClaimChest(player)
    }

    fun discardAll(player: Player) {
        player.invClear(rewards(player))
        refreshClaimChest(player)
    }

    /** Unclaimed loot is lost (Wiki); the pet is delivered first so it never goes with it. */
    fun lose(player: Player) {
        if (isEmpty(player)) return
        claimPet(player)
        discardAll(player)
    }

    fun refreshClaimChest(player: Player) {
        VarPlayerIntMapSetter.set(player, CLAIM_VARBIT, if (isEmpty(player)) 0 else 1)
    }

    private fun log(player: Player, id: Int, count: Int) {
        val type = ServerCacheManager.getItem(id) ?: return
        CollectionLog.grant(player, uncert(type).id, count)
    }

    companion object {
        const val REWARD_INV = "inv.tob_chests"
        const val CLAIM_VARBIT = "varbit.tob_should_have_loot"
    }
}
