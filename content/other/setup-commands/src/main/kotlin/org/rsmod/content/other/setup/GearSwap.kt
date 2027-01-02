package org.rsmod.content.other.setup

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.magic.Spellbook
import org.rsmod.api.config.refs.params
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.moveAll
import org.rsmod.api.invtx.select
import org.rsmod.api.player.events.PlayerWornEvents
import org.rsmod.api.player.events.interact.HeldEquipEvents
import org.rsmod.api.player.worn.WornUnequipOp
import org.rsmod.api.spells.autocast.MagicSpellbookManager
import org.rsmod.api.table.AdminGearChargeRow
import org.rsmod.api.table.AdminGearSetRow
import org.rsmod.content.interfaces.bank.BankTab
import org.rsmod.content.interfaces.bank.bankCapacity
import org.rsmod.content.interfaces.bank.growBankMainTab
import org.rsmod.content.skills.magic.runepouch.RunePouch
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.game.type.uncert
import org.rsmod.objtx.Transaction
import org.rsmod.objtx.TransactionInventory
import org.rsmod.objtx.TransactionResult
import org.rsmod.utils.bits.withBits

class GearSwap
@Inject
constructor(private val eventBus: EventBus, private val spellbooks: MagicSpellbookManager) {
    /**
     * Banks everything [player] wears and carries and hands out [set] in its place. It is one
     * transaction: unless the whole of it fits, nothing moves. Runes left in the rune pouch are
     * banked as well when the set brings its own, because every pouch shares the same contents.
     */
    fun wear(player: Player, set: AdminGearSetRow): Result {
        val carried = (player.inv.objs + player.worn.objs).filterNotNull()
        val unbankable =
            carried.map(::getInvObj).firstOrNull { uncert(it).param(params.no_bank) != 0 }
        if (unbankable != null) return Result.Unbankable(unbankable.name)

        val bank = player.invMap.getOrPut("inv.bank")
        val bankEnd = bank.lastOccupiedSlot()
        val before = player.worn.objs.copyOf()
        val oldRunes = if (set.pouch.isEmpty()) emptyList() else player.pouchRunes()

        val swap =
            player.invTransaction(player.inv, player.worn) {
                val inv = select(player.inv)
                val worn = select(player.worn)
                val bankInv = select(bank)
                val mainTab = BankTab.tabs.sumOf { player.vars[it.sizeVarBit] }
                for (from in listOf(worn, inv)) {
                    bankAll(from, bankInv, mainTab, player.bankCapacity)
                }
                for ((rune, count) in oldRunes) {
                    insert {
                        into = bankInv
                        obj = rune.id
                        strictCount = count
                        slot = mainTab
                        capacity = player.bankCapacity
                    }
                }
                for (type in set.worn) give(worn, type, 1, type.wearpos1)
                set.ammo.forEach { (type, count) -> give(worn, type, count, type.wearpos1) }
                for ((type, count) in set.inv) give(inv, type, count)
            }
        if (!swap.success) {
            check(swap.err == TransactionResult.NotEnoughSpace) {
                "Could not hand out gear set ${set.name} ${set.number}: ${swap.err}"
            }
            return Result.BankFull
        }

        player.growBankMainTab(bank.lastOccupiedSlot() - bankEnd)
        if (set.pouch.isNotEmpty()) player.fillPouch(set)
        player.publishWornChanges(before)
        set.spellbook?.let { book -> spellbooks.setSpellbook(player, Spellbook.entries[book]) }
        return Result.Worn
    }

    private fun Transaction<InvObj>.bankAll(
        from: TransactionInventory<InvObj>,
        bank: TransactionInventory<InvObj>,
        mainTab: Int,
        capacity: Int,
    ) {
        if (from.image.all { it == null }) return
        moveAll(
            from = from,
            into = bank,
            uncert = true,
            untransform = true,
            intoStartSlot = mainTab,
            intoCapacity = capacity,
        )
        execute {
            val left = from.image.count { it != null }
            if (left == 0) TransactionResult.Ok(0, 0) else TransactionResult.NotEnoughSpace
        }
    }

    private fun Transaction<InvObj>.give(
        into: TransactionInventory<InvObj>,
        type: ItemServerType,
        count: Int,
        slot: Int? = null,
    ) {
        insert {
            this.into = into
            this.obj = type.id
            this.strictCount = count
            this.strictSlot = slot
            this.vars = chargesByObj[type.id] ?: 0
        }
    }

    private fun Player.pouchRunes(): List<Pair<ItemServerType, Int>> =
        (0 until POUCH_SLOTS).mapNotNull { slot ->
            RunePouch.slot(this, slot)?.let { (rune, count) ->
                checkNotNull(ServerCacheManager.getItem(rune)) to count
            }
        }

    private fun Player.fillPouch(set: AdminGearSetRow) {
        for (slot in 0 until POUCH_SLOTS) {
            val rune = set.pouch.getOrNull(slot)
            RunePouch.setSlot(this, slot, rune?.component1()?.gameval, rune?.component2() ?: 0)
        }
    }

    private fun Player.publishWornChanges(before: Array<InvObj?>) {
        val changed =
            Wearpos.entries.filter { before.getOrNull(it.slot)?.id != worn.getOrNull(it)?.id }
        for (wearpos in changed) {
            val type = getInvObj(before[wearpos.slot] ?: continue)
            WornUnequipOp.notifyWornUnequip(this, wearpos, type, eventBus, rebuildAppearance = false)
        }
        for (wearpos in changed) {
            val type = getInvObj(worn.getOrNull(wearpos) ?: continue)
            eventBus.publish(HeldEquipEvents.WearposChange(this, wearpos, type))
            eventBus.publish(HeldEquipEvents.Equip(this, NO_INV_SLOT, wearpos, type))
            eventBus.publishIfHeard { PlayerWornEvents.Equip(this, type, wearpos) }
        }
        rebuildAppearance()
    }

    private fun Inventory.getOrNull(wearpos: Wearpos): InvObj? = objs.getOrNull(wearpos.slot)

    sealed class Result {
        data object Worn : Result()

        data object BankFull : Result()

        data class Unbankable(val obj: String) : Result()
    }

    private companion object {
        private const val POUCH_SLOTS = 4
        private const val NO_INV_SLOT = -1

        private val chargesByObj: Map<Int, Int> by lazy {
            AdminGearChargeRow.all().associate { row ->
                val varobj = checkNotNull(ServerCacheManager.getVarObj(row.varobj)) { row.varobj }
                row.obj.id to 0.withBits(varobj.bits, row.charges)
            }
        }
    }
}
