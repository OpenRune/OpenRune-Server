package org.rsmod.content.areas.wilderness

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.enums.WildyLootEnums.wildy_loot_inventories
import org.rsmod.api.enums.WildyLootEnums.wildy_loot_keys
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invDel
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.invtx.transfer
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.ironman.isAnyIronman
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.content.interfaces.bank.bankAppend
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isType
import org.rsmod.game.type.getInvObj
import org.rsmod.game.type.uncert

internal const val UNLOCK_PRICE = 1_000_000
internal const val TAB_SIZE = 28

internal data class LootTab(val index: Int, val key: ItemServerType, val inventory: String) {
    fun heldBy(player: Player): Boolean = player.inv.physicalCount(key.internalName) > 0

    fun contents(player: Player): Inventory? =
        player.invMap[inventory]?.takeIf { it.isNotEmpty() && heldBy(player) }
}

internal val LOOT_TABS by lazy {
    wildy_loot_keys.keys.sorted().map { index ->
        val inventory = RSCM.getReverseMapping(RSCMType.INV, wildy_loot_inventories.getValue(index))
        LootTab(index, wildy_loot_keys.getValue(index), inventory)
    }
}

internal var Player.keysUnlocked by boolVarBit("varbit.wildy_keys_unlocked")
internal var Player.keysEnabled by boolVarBit("varbit.wildy_keys_enabled")
internal var Player.dropSupplies by boolVarBit("varbit.wildy_keys_drop_supplies")
internal var Player.dropValuables by boolVarBit("varbit.wildy_keys_drop_valuables")
internal var Player.valuableThreshold by intVarp("varp.wildy_key_threshold")
internal var Player.keysClaimed by intVarp("varp.wildy_keys_claimed")
internal var Player.lootTab by intVarBit("varbit.deadman_loot_tab")
internal var Player.lootNotes by boolVarBit("varbit.deadman_loot_withdrawnotes")
internal var Player.chestHasLoot by boolVarBit("varbit.wildy_loot_chest_has_loot")
private var Player.claimedLow by intVarp("varp.wildy_loot_claimed_low")
private var Player.claimedHigh by intVarp("varp.wildy_loot_claimed_high")
private var Player.destroyedLow by intVarp("varp.wildy_loot_destroyed_low")
private var Player.destroyedHigh by intVarp("varp.wildy_loot_destroyed_high")

internal var Player.lootClaimed: Long
    get() = (claimedHigh.toLong() shl 32) or (claimedLow.toLong() and 0xffffffffL)
    private set(value) {
        claimedLow = value.toInt()
        claimedHigh = (value ushr 32).toInt()
    }

internal var Player.lootDestroyed: Long
    get() = (destroyedHigh.toLong() shl 32) or (destroyedLow.toLong() and 0xffffffffL)
    private set(value) {
        destroyedLow = value.toInt()
        destroyedHigh = (value ushr 32).toInt()
    }

internal fun Player.unlockKeys(): Boolean {
    if (keysUnlocked || invDel(inv, "obj.coins", UNLOCK_PRICE, ignoreVirtualStorage = true).failure) {
        return false
    }
    keysUnlocked = true
    keysEnabled = true
    valuableThreshold = 100_000
    return true
}

internal class LootKeys @Inject constructor(private val prices: MarketPrices) {
    fun value(obj: InvObj): Long {
        val type = uncert(getInvObj(obj))
        val price = if (obj.isType("obj.coins")) 1 else prices[type] ?: type.cost
        return price.coerceAtLeast(0).toLong() * obj.count
    }

    fun value(contents: Inventory): Long = contents.sumOf { if (it == null) 0L else value(it) }

    fun open(player: Player, tab: LootTab): Boolean {
        if (tab.contents(player) == null) return false
        player.lootTab = tab.index
        return true
    }

    fun destroyKey(player: Player, tab: LootTab, slot: Int, dangerous: Boolean): Boolean {
        if (!player.inv[slot].isType(tab.key)) return false
        val contents = tab.contents(player) ?: return false
        if (dangerous && value(contents) > DESTROY_LIMIT) return false
        return take(player, tab, Destination.Destroy, slot = null, count = Int.MAX_VALUE)
    }

    fun withdraw(player: Player, bank: Boolean, slot: Int? = null, count: Int = Int.MAX_VALUE): Boolean {
        if (player.isAnyIronman) return false
        val tab = LOOT_TABS.getOrNull(player.lootTab) ?: return false
        val destination = if (bank) Destination.Bank else Destination.Inventory
        return take(player, tab, destination, slot, count)
    }

    fun destroyLoot(player: Player, slot: Int? = null, count: Int = Int.MAX_VALUE): Boolean {
        if (player.isAnyIronman && slot != null) return false
        val tab = LOOT_TABS.getOrNull(player.lootTab) ?: return false
        return take(player, tab, Destination.Destroy, slot, count)
    }

    private fun take(
        player: Player,
        tab: LootTab,
        destination: Destination,
        slot: Int?,
        count: Int,
    ): Boolean {
        if (count <= 0) return false
        val chest = tab.contents(player) ?: return false
        val quantities = if (slot == null) {
            chest.indices.filter { chest[it] != null }.associateWith { chest.getValue(it).count }
        } else {
            val item = chest[slot] ?: return false
            mapOf(slot to minOf(item.count, count))
        }
        val bank = destination == Destination.Bank
        val notes = destination == Destination.Inventory && player.lootNotes
        if ((bank || notes) && quantities.keys.any { chest.getValue(it).vars != 0 }) return false
        val exhausted = slot == null || (chest.occupiedSpace() == 1 && count >= chest.getValue(slot).count)
        val amount = quantities.entries.sumOf { (index, quantity) ->
            value(chest.getValue(index).copy(count = quantity))
        }
        val success = if (bank) {
            player.bankAppend(chest, quantities) {
                if (exhausted) delete(select(player.inv), tab.key.id, 1)
            }
        } else {
            player.invTransaction(chest, player.inv) {
                val source = select(chest)
                val target = select(player.inv)
                // A final withdrawal can use the key's slot, but only if the entire move succeeds.
                if (exhausted) delete(target, tab.key.id, 1)
                for ((index, quantity) in quantities) {
                    if (destination == Destination.Destroy) {
                        delete(source, chest.getValue(index).id, quantity, slot = index)
                    } else {
                        transfer(source, index, quantity, target, cert = notes, uncert = !notes)
                    }
                }
            }.success
        }
        if (!success) return false
        if (exhausted) player.keysClaimed++
        player.lootClaimed += amount
        if (destination == Destination.Destroy) player.lootDestroyed += amount
        return true
    }

    private enum class Destination { Inventory, Bank, Destroy }

    companion object {
        const val DESTROY_LIMIT = 1_000_000L
    }
}
