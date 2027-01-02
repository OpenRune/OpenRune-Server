package org.rsmod.content.interfaces.bank.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.ObjStackability
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.rsmod.api.combat.weapon.WeaponSpeeds
import org.rsmod.api.config.constants
import org.rsmod.api.config.refs.params
import org.rsmod.api.enums.BankEnums.bank_equipment_tab_to_slots_map
import org.rsmod.api.invtx.invCompress
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.moveAll
import org.rsmod.api.invtx.select
import org.rsmod.api.player.bonus.WornBonuses
import org.rsmod.api.player.events.interact.HeldBanksideEvents
import org.rsmod.api.player.events.interact.HeldDropEvents
import org.rsmod.api.player.output.ClientScripts.mesLayerClose
import org.rsmod.api.player.output.UpdateInventory.resendSlot
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.IfModalDrag
import org.rsmod.api.player.worn.WornUnequipOp
import org.rsmod.api.player.worn.WornUnequipResult
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfModalDrag
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.content.interfaces.bank.BankHook
import org.rsmod.content.interfaces.bank.BankTab
import org.rsmod.content.interfaces.bank.QuantityMode
import org.rsmod.content.interfaces.bank.alwaysPlacehold
import org.rsmod.content.interfaces.bank.bankCapacity
import org.rsmod.content.interfaces.bank.bankCloseGaps
import org.rsmod.content.interfaces.bank.compactEmptyTabs
import org.rsmod.content.interfaces.bank.configs.bank_comsubs
import org.rsmod.content.interfaces.bank.configs.bank_constants
import org.rsmod.content.interfaces.bank.insertMode
import org.rsmod.content.interfaces.bank.lastQtyInput
import org.rsmod.content.interfaces.bank.leftClickQtyMode
import org.rsmod.content.interfaces.bank.lockedInvSlots
import org.rsmod.content.interfaces.bank.notifySlotUpdate
import org.rsmod.content.interfaces.bank.selectedTab
import org.rsmod.content.interfaces.bank.setBankWornBonuses
import org.rsmod.content.interfaces.bank.setBanksideExtraOps
import org.rsmod.content.interfaces.bank.slotLockOpReplacesExamine
import org.rsmod.content.interfaces.bank.toggleSlotLock
import org.rsmod.content.interfaces.bank.trimGapsAndReturnTrailingGaps
import org.rsmod.content.interfaces.bank.util.bulkShift
import org.rsmod.content.interfaces.bank.util.leftShift
import org.rsmod.content.interfaces.bank.util.offset
import org.rsmod.content.interfaces.bank.util.rightShift
import org.rsmod.content.interfaces.bank.util.shiftInsert
import org.rsmod.content.interfaces.bank.withdrawCert
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isType
import org.rsmod.game.type.getInvObj
import org.rsmod.game.type.getOrNull
import org.rsmod.game.type.placeholder
import org.rsmod.game.type.uncert
import org.rsmod.game.type.untransform
import org.rsmod.objtx.TransactionResult
import org.rsmod.objtx.isOk
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

/*
 * Note: This implementation prioritizes correctness in emulating the expected bank quirks over raw
 * performance and "elegant" solutions. Most inventory transactions here could be optimized for
 * speed, but they remain structured this way to closely match the intended banking mechanics.
 *
 * While the performance trade-off is expected to be negligible under normal conditions, any future
 * changes or optimizations should be informed by benchmarking.
 *
 * If performance becomes a priority, a complete rewrite of this class with efficiency in mind would
 * likely be the best approach. This should be straightforward as long as strict accuracy to the
 * original system is not a requirement.
 */
class BankInvScript
@Inject
constructor(
    private val eventBus: EventBus,
    private val wornBonuses: WornBonuses,
    private val weaponSpeeds: WeaponSpeeds,
    private val hooks: Set<@JvmSuppressWildcards BankHook>,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogin { player.setDefaultCapacity() }

        onIfModalButton("component.bankside:items") { sideInvOp(it.comsub, it.op) }
        onIfModalButton("component.bankmain:items") { mainInvOp(it.comsub, it.op) }
        onIfModalButton("component.bankside:wornops") { wornInvOp(it.comsub, it.op) }
        onIfModalButton("component.bankmain:depositinv") { depositInv() }
        onIfModalButton("component.bankmain:depositworn") { depositWorn() }
        onIfModalButton("component.bankmain:tabs") { selectTab(it.comsub, it.op) }
        onIfModalButton("component.bankmain:incinerator_confirm") { incinerate(it.comsub, it.obj) }
        onIfModalDrag("component.bankmain:tabs") { dragTab(it) }
        onIfModalDrag("component.bankside:items") { dragSideInv(it) }
        onIfModalDrag("component.bankmain:items") { dragMainInv(it) }
        onIfModalDrag("component.bankside:wornops") { dragSideInv(it) }
        onIfModalDrag("component.bankmain:items", "component.bankmain:tabs") { dragIntoTab(it) }

        val wornComponents = bank_equipment_tab_to_slots_map.filterValuesNotNull().map { it.key to RSCM.getReverseMapping(RSCMType.COMPONENT, it.value.packed) }
        for ((slot, component) in wornComponents) {
            onIfModalButton(component) { wornOp(slot, it.op) }
        }

        onPlayerQueue("queue.bank_compress") { compressBank() }
    }

    private suspend fun ProtectedAccess.mainInvOp(slot: Int, op: IfButtonOp) {
        if (op == IfButtonOp.Op11) {
            objExamine(bank, slot)
            return
        }
        if (op == IfButtonOp.Op9) {
            // TODO(content): `Configure-Charges` (auto-charging on withdrawal).
            return
        }
        mainInvWithdraw(slot, op)
    }

    private suspend fun ProtectedAccess.mainInvWithdraw(slot: Int, op: IfButtonOp) {
        val obj = bank[slot] ?: return resendSlot(bank, 0)
        val objType = getInvObj(obj)
        if (objType.isPlaceholder) {
            bank.set(slot, null)
            notifySlotUpdate(slot)
            return
        } else if (objType.isType("obj.bank_filler")) {
            if (op == IfButtonOp.Op7) {
                bank.set(slot, null)
                soundSynth("synth.paper_turn")
                notifySlotUpdate(slot)
            } else if (op == IfButtonOp.Op8) {
                removeFillers()
            }
            return
        }
        val count =
            when (op) {
                IfButtonOp.Op1 -> resolveLeftClickQty()
                IfButtonOp.Op2 -> 1
                IfButtonOp.Op3 -> 5
                IfButtonOp.Op4 -> 10
                IfButtonOp.Op5 -> resolveLastDepositQty()
                IfButtonOp.Op6 -> {
                    val input = countDialog()
                    lastQtyInput = input
                    input
                }
                IfButtonOp.Op7 -> obj.count
                IfButtonOp.Op8 -> obj.count - 1
                IfButtonOp.Op10 -> obj.count
                else -> throw IllegalStateException("Invalid main inv op: $op")
            }
        val placehold = alwaysPlacehold || op == IfButtonOp.Op10
        val result =
            if (count > 1 && objType.stacks == ObjStackability.Never && isGrouped(obj)) {
                withdrawGrouped(slot, count, placehold)
            } else {
                withdraw(slot, count, placehold)
            }

        if (result == TransactionResult.NotEnoughSpace) {
            mes("You don't have enough inventory space.")
            return
        }

        if (!result.isOk()) {
            return
        }

        if (withdrawCert && !objType.canCert) {
            mes("This item cannot be withdrawn as a note.")
        }

        if (!result.fullSuccess) {
            mes("You don't have enough inventory space to withdraw that many.")
        }

        bankCloseGaps()

        setBanksideExtraOps()
    }

    private fun ProtectedAccess.withdraw(
        slot: Int,
        count: Int,
        placehold: Boolean,
    ): TransactionResult? =
        invMoveFromSlot(
            from = bank,
            into = inv,
            fromSlot = slot,
            count = count,
            strict = false,
            cert = withdrawCert,
            placehold = placehold,
        )[0]

    private fun ProtectedAccess.isGrouped(obj: InvObj): Boolean =
        bank.any { it?.id == obj.id && it.count > 1 }

    /**
     * Older saves can hold several objs that never stack in one bank slot. A transaction moves such
     * objs slot by slot and can only take one from each, so these are withdrawn one at a time.
     */
    private fun ProtectedAccess.withdrawGrouped(
        slot: Int,
        count: Int,
        placehold: Boolean,
    ): TransactionResult? {
        val id = checkNotNull(bank[slot]).id
        val order = (slot until bank.size) + (0 until slot)
        val held = bank.sumOf { if (it?.id == id) it.count.toLong() else 0L }
        val requested = min(held, count.toLong()).toInt()
        for (moved in 0 until requested) {
            val from = order.first { bank[it]?.id == id }
            val result = withdraw(from, 1, placehold && moved + 1L == held)
            if (!result.isOk()) {
                return if (moved == 0) result else TransactionResult.Ok(requested, moved)
            }
        }
        return TransactionResult.Ok(requested, requested)
    }

    private suspend fun ProtectedAccess.sideInvOp(slot: Int, op: IfButtonOp) {
        if (op == IfButtonOp.Op10) {
            if (slotLockOpReplacesExamine) {
                toggleSlotLock(slot)
            } else {
                objExamine(inv, slot)
            }
            return
        }
        if (op == IfButtonOp.Op1) {
            hooks.any { it.banksideView(this, slot) }
            return
        }
        val count =
            when (op) {
                IfButtonOp.Op2 -> resolveLeftClickQty()
                IfButtonOp.Op3 -> 1
                IfButtonOp.Op4 -> 5
                IfButtonOp.Op5 -> 10
                IfButtonOp.Op6 -> resolveLastDepositQty()
                IfButtonOp.Op7 -> {
                    val input = countDialog()
                    lastQtyInput = input
                    input
                }
                IfButtonOp.Op8 -> Int.MAX_VALUE
                IfButtonOp.Op9 -> {
                    clickBanksideExtraOp(slot)
                    return
                }
                else -> throw IllegalStateException("Invalid main inv op: $op")
            }
        invDeposit(slot, count, inv)
    }

    public fun ProtectedAccess.invDeposit(slot: Int, count: Int, inventory: Inventory): Boolean {
        val obj = inventory[slot]
        if (obj == null) {
            resendSlot(inventory, 0)
            return false
        }

        val objType = getInvObj(obj)

        if (objType.param(params.no_bank) != 0) {
            mes("A magical force prevents you from banking this item!")
            return false
        }

        val lockedSlots = if (inventory === inv) lockedInvSlots() else emptySet()
        val fromSlot =
            resolveUnlockedSlot(slot, obj, objType, inventory, lockedSlots) ?: return false
        if (hooks.any { it.deposit(this, inventory, fromSlot, count, lockedSlots) }) {
            setBanksideExtraOps()
            return true
        }

        val tab = selectedTab

        val bankType = untransform(uncert(objType))
        val placeholder = placeholder(bankType)
        val individual =
            checkNotNull(inventory[fromSlot]).vars != 0 ||
                bankType.stacks == ObjStackability.Never
        val placeholderSlot =
            if (placeholder.id != bankType.id) bank.indexOfFirst { it?.id == placeholder.id }
            else -1
        val stackSlot = if (individual) -1 else bank.indexOfFirst { it?.id == bankType.id }
        val newSlots =
            if (individual) {
                val held =
                    inventory.indices.count { it !in lockedSlots && inventory[it]?.id == obj.id }
                val moving = min(count, held)
                moving - if (placeholderSlot != -1) 1 else 0
            } else if (stackSlot != -1 || placeholderSlot != -1) {
                0
            } else {
                1
            }
        val emptyTabSlots = tab.slotRange(this).count { bank[it] == null }
        val shiftSlots = if (tab.isMainTab) 0 else (newSlots - emptyTabSlots).coerceAtLeast(0)

        // Mainly done for emulation purposes - compress all other bank tabs. This is not done
        // for main bank tab.
        if (shiftSlots > 0) {
            val others = BankTab.entries - tab
            for (other in others) {
                val slots = other.slotRange(this)
                compressTabObjs(other)
                trimGapsAndReturnTrailingGaps(slots)
            }
        }

        val tabSlots = tab.slotRange(this)
        var insertedSlots = 0
        val insertQuery =
            player.invTransaction(inventory, bank) {
                val fromInv = select(inventory)
                val bankInv = select(bank)
                if (shiftSlots > 0) {
                    rightShift {
                        this.from = bankInv
                        this.startSlot = tabSlots.last + 1
                        this.shiftCount = shiftSlots
                    }
                }
                // `transfer` also takes matching objs from other slots, so locked ones are hidden.
                val lockedObjs = lockedSlots.associateWith { fromInv.image[it] }
                lockedSlots.forEach { fromInv.image[it] = null }
                transfer {
                    this.from = fromInv
                    this.into = bankInv
                    this.fromSlot = fromSlot
                    this.intoSlot =
                        when {
                            stackSlot != -1 -> stackSlot
                            placeholderSlot != -1 -> placeholderSlot
                            else -> tabSlots.first
                        }
                    this.intoCapacity = bankCapacity
                    this.count = count
                    this.uncert = true
                    this.untransform = true
                    this.strict = false
                }
                lockedObjs.forEach { (lockedSlot, locked) -> fromInv.image[lockedSlot] = locked }
                if (shiftSlots > 0) {
                    val insertedRange = tabSlots.last + 1 until tabSlots.last + 1 + shiftSlots
                    insertedSlots = insertedRange.count { bankInv.image[it] != null }
                    val unusedSlots = shiftSlots - insertedSlots
                    val nextTabStart = tabSlots.last + 1 + shiftSlots
                    if (unusedSlots > 0 && nextTabStart < bank.size) {
                        leftShift {
                            this.from = bankInv
                            this.startSlot = nextTabStart
                            this.toSlot = nextTabStart - unusedSlots
                        }
                    }
                }
            }
        val result = insertQuery.results.getOrNull(if (shiftSlots > 0) 1 else 0)

        // TODO(content): This message may be incorrect.
        if (result == TransactionResult.NotEnoughSpace && bank.occupiedSpace() >= bankCapacity) {
            mes("You don't have enough space in your bank account.")
            return false
        }

        if (result == TransactionResult.NotEnoughSpace) {
            mes("You already have a full stack of that item in the bank.")
            return false
        }

        if (!result.isOk()) {
            return false
        }

        if (tab.isMainTab) {
            insertedSlots = (tabSlots.last + 1 until bank.size).count { bank[it] != null }
        }
        if (insertedSlots > 0) {
            tab.increaseSize(this, insertedSlots)
        }

        if (!result.fullSuccess && individual) {
            mes("You don't have enough space in your bank account.")
        } else if (!result.fullSuccess) {
            mes("You already have a full stack of that item in the bank.")
        }

        setBanksideExtraOps()
        return true
    }

    private fun ProtectedAccess.resolveUnlockedSlot(
        slot: Int,
        obj: InvObj,
        type: ItemServerType,
        inventory: Inventory,
        lockedSlots: Set<Int>,
    ): Int? {
        if (slot !in lockedSlots) {
            return slot
        }
        if (type.isStackable) {
            mes("You have locked this slot. View the bank's Lock settings to unlock it.")
            return null
        }
        val unlocked =
            inventory.indices.firstOrNull { it !in lockedSlots && inventory[it]?.id == obj.id }
        if (unlocked == null) {
            mes("The inventory has locked slots. View the bank's Lock settings to unlock slots.")
        }
        return unlocked
    }

    private suspend fun ProtectedAccess.wornInvOp(slot: Int, op: IfButtonOp) {
        if (op == IfButtonOp.Op10) {
            objExamine(inv, slot)
            return
        }

        val obj = inv[slot] ?: return resendSlot(inv, 0)
        if (op == IfButtonOp.Op9) {
            invDeposit(slot, obj.count, inv)
            return
        }

        if (op == IfButtonOp.Op1) {
            val type = getInvObj(obj)
            if (type.wearpos1 != -1) equipFromBankside(slot, type)
            return
        }
    }

    public fun ProtectedAccess.depositInv() {
        if (inv.isEmpty()) {
            mes("You have nothing to deposit.")
            return
        }
        val lockedSlots = lockedInvSlots()
        if (inv.indices.all { inv[it] == null || it in lockedSlots }) {
            mes("Items in locked slots are not deposited")
            return
        }
        depositInventory(inv, lockedSlots)
    }

    public fun ProtectedAccess.depositWorn() {
        if (worn.isEmpty()) {
            mes("You have nothing to deposit.")
            return
        }
        val startWearposObjs = Wearpos.entries.associateWith { worn[it.slot] }
        depositInventory(worn)

        for ((wearpos, oldObj) in startWearposObjs) {
            if (oldObj == null || oldObj == worn[wearpos.slot]) {
                continue
            }
            WornUnequipOp.notifyWornUnequip(player, wearpos, getInvObj(oldObj), eventBus)
        }
    }

    private fun ProtectedAccess.depositInventory(
        from: Inventory,
        lockedSlots: Set<Int> = emptySet(),
    ) {
        if (hooks.isNotEmpty()) {
            for (slot in from.indices) {
                if (slot in lockedSlots) {
                    continue
                }
                val obj = from[slot] ?: continue
                hooks.any { it.deposit(this, from, slot, obj.count, lockedSlots) }
            }
            if (from.indices.all { from[it] == null || it in lockedSlots }) {
                setBanksideExtraOps()
                return
            }
        }

        val unbankableSlots =
            from.indices
                .filter {
                    val obj = from[it]
                    it !in lockedSlots &&
                        obj != null &&
                        getInvObj(obj).param(params.no_bank) != 0
                }
                .toHashSet()
        val keepSlots = unbankableSlots + lockedSlots

        val tab = selectedTab
        if (tab.isMainTab) {
            val startLastOccupiedSpace = bank.lastOccupiedSlot()
            val transaction =
                invMoveInv(
                    from = from,
                    into = bank,
                    untransform = true,
                    intoStartSlot = tab.firstSlot(this),
                    intoCapacity = bankCapacity,
                    keepSlots = keepSlots,
                )
            val result = transaction[0]

            if (result == TransactionResult.NotEnoughSpace) {
                mes("Your bank cannot hold your items.")
                return
            }

            if (transaction.completed() == 0 && unbankableSlots.isNotEmpty()) {
                mes("Your items cannot be stored in the bank.")
            } else if (unbankableSlots.isNotEmpty()) {
                mes("Some of your items cannot be stored in the bank.")
            }

            val lastOccupiedSlotDiff = bank.lastOccupiedSlot() - startLastOccupiedSpace
            if (lastOccupiedSlotDiff < 0) {
                throw IllegalStateException(
                    "`lastOccupiedSlotDiff` should not be negative: " +
                        "start=$startLastOccupiedSpace, curr=${bank.lastOccupiedSlot()}"
                )
            }

            if (lastOccupiedSlotDiff > 0) {
                tab.increaseSize(this, lastOccupiedSlotDiff)
            }

            setBanksideExtraOps()
            return
        }

        if (from.indices.all { from[it] == null || it in keepSlots }) {
            mes("Your items cannot be stored in the bank.")
            return
        }

        val containedBankObjs = bank.mapNotNull { it?.id }.toHashSet()

        val uniqueInvObjs = mutableSetOf<Int>()
        val individualInvObjs = mutableMapOf<Int, Int>()
        for (slot in from.indices) {
            if (slot in lockedSlots) {
                continue
            }
            val invObj = from[slot] ?: continue
            val type = getOrNull(invObj) ?: continue
            val uncert = uncert(type)
            if (uncert.param(params.no_bank) != 0) {
                continue
            }
            if (invObj.vars != 0 || uncert.stacks == ObjStackability.Never) {
                individualInvObjs.merge(uncert.id, 1, Int::plus)
            } else {
                uniqueInvObjs += uncert.id
            }
        }

        val containedObjMatches =
            uniqueInvObjs.count { obj ->
                val type = untransform(ServerCacheManager.getItem(obj)!!)
                val containsType = type.id in containedBankObjs
                val containsPlaceholder =
                    type.hasPlaceholder && placeholder(type).id in containedBankObjs
                containsType || containsPlaceholder
            } +
                individualInvObjs.keys.count { obj ->
                    val type = untransform(ServerCacheManager.getItem(obj)!!)
                    type.hasPlaceholder && placeholder(type).id in containedBankObjs
                }
        val requiredSlots = uniqueInvObjs.size + individualInvObjs.values.sum()
        val emptySlotCount = tab.slotRange(this).count { bank[it] == null }
        val requiredInsertSlots = (requiredSlots - containedObjMatches - emptySlotCount).coerceAtLeast(0)

        if (requiredInsertSlots > 0) {
            val others = BankTab.entries - tab
            for (other in others) {
                val slots = other.slotRange(this)
                compressTabObjs(other)
                trimGapsAndReturnTrailingGaps(slots)
            }
        }

        val tabSlots = tab.slotRange(this)
        val bankCapacity = bankCapacity
        val availableSlots = (min(bank.size, bankCapacity) - bank.lastOccupiedSlot()).coerceAtLeast(0)
        val newInsertSlots = min(requiredInsertSlots, availableSlots)
        var insertedSlots = 0
        val transferQuery =
            player.invTransaction(from, bank) {
                val fromInv = select(from)
                val bankInv = select(bank)
                if (newInsertSlots > 0) {
                    rightShift {
                        this.from = bankInv
                        this.startSlot = tabSlots.last + 1
                        this.shiftCount = newInsertSlots
                    }
                }
                moveAll(
                    from = fromInv,
                    into = bankInv,
                    uncert = true,
                    untransform = true,
                    intoStartSlot = tabSlots.first,
                    intoCapacity = bankCapacity,
                    keepSlots = keepSlots,
                )
                val insertedRange = tabSlots.last + 1 until tabSlots.last + 1 + newInsertSlots
                insertedSlots = insertedRange.count { bankInv.image[it] != null }
                val unusedSlots = newInsertSlots - insertedSlots
                val nextTabStart = tabSlots.last + 1 + newInsertSlots
                if (unusedSlots > 0 && nextTabStart < bank.size) {
                    leftShift {
                        this.from = bankInv
                        this.startSlot = nextTabStart
                        this.toSlot = nextTabStart - unusedSlots
                    }
                }
            }
        if (transferQuery.failure) {
            mes("Your bank cannot hold your items.")
            return
        }

        if (unbankableSlots.isNotEmpty()) {
            mes("Some of your items cannot be stored in the bank.")
        }

        if (insertedSlots > 0) {
            tab.increaseSize(this, insertedSlots)
        }
    }

    private fun ProtectedAccess.dragTab(drag: IfModalDrag) {
        val fromTabIndex = drag.selectedSlot ?: return resendSlot(bank, 0)
        val intoTabIndex = drag.targetSlot ?: return resendSlot(bank, 0)
        val fromTab = BankTab.forIndex(fromTabIndex - bank_comsubs.other_tabs.first)
        val intoTab = BankTab.forIndex(intoTabIndex - bank_comsubs.other_tabs.first)

        if (fromTab == null || fromTab.isMainTab || fromTab.isEmpty(this)) {
            resendSlot(bank, 0)
            return
        }

        if (intoTab == null || intoTab.isMainTab || intoTab.isEmpty(this)) {
            resendSlot(bank, 0)
            return
        }

        val fromSlots = fromTab.slotRange(this)
        val intoSlots = intoTab.slotRange(this)
        val intoSlot = if (fromTab.index > intoTab.index) intoSlots.first else intoSlots.last

        val transaction =
            player.invTransaction(bank) {
                val bankInv = select(bank)
                bulkShift {
                    this.from = bankInv
                    this.fromSlots = fromSlots
                    this.intoSlot = intoSlot
                }
            }

        if (transaction.failure) {
            return
        }

        val fromTabSize = fromTab.occupiedSpace(this)
        if (fromTab.index > intoTab.index) {
            val tabShiftRange = fromTab.index - 1 downTo intoTab.index
            for (index in tabShiftRange) {
                val curr = BankTab.forIndex(index)
                checkNotNull(curr) { "`curr` tab should not be null: $index" }

                val next = BankTab.forIndex(index + 1)
                checkNotNull(next) { "`next` tab should not be null: ${index + 1}" }

                vars[next.sizeVarBit] = vars[curr.sizeVarBit]
            }
        } else {
            val tabShiftRange = fromTab.index until intoTab.index
            for (index in tabShiftRange) {
                val curr = BankTab.forIndex(index)
                checkNotNull(curr) { "`curr` tab should not be null: $index" }

                val next = BankTab.forIndex(index + 1)
                checkNotNull(next) { "`next` tab should not be null: ${index + 1}" }

                vars[curr.sizeVarBit] = vars[next.sizeVarBit]
            }
        }
        vars[intoTab.sizeVarBit] = fromTabSize
    }

    private fun ProtectedAccess.dragSideInv(drag: IfModalDrag) {
        val fromSlot = drag.selectedSlot ?: return resendSlot(inv, 0)
        val intoSlot = drag.targetSlot ?: return resendSlot(inv, 0)
        invMoveToSlot(inv, inv, fromSlot, intoSlot)
        setBanksideExtraOps()
    }

    private fun ProtectedAccess.dragMainInv(drag: IfModalDrag) {
        val fromSlot = drag.selectedSlot ?: return resendSlot(bank, 0)
        val intoSlot = drag.targetSlot ?: return resendSlot(bank, 0)
        val fromTab = BankTab.forSlot(this, fromSlot) ?: return resendSlot(bank, fromSlot)

        // Intercept drag buttons that target tab "extended" slots. These are special subcomponents
        // created by the client to represent tab slots beyond their current capacity. (e.g., the
        // slot right next to the last obj in a tab)
        val extendedTabSlots = bank_comsubs.tab_extended_slots_offset.offset(bank.size - 1)
        if (intoSlot in extendedTabSlots) {
            val tabIndex = intoSlot - extendedTabSlots.first
            val intoTab = BankTab.forIndex(tabIndex - 1) ?: BankTab.Main

            // Any attempt to insert an obj into the "extended" slot of the tab it already belongs
            // to will be rejected and have its slot resynced.
            if (fromTab == intoTab) {
                resendSlot(bank, fromSlot)
                return
            }

            dragMainInvExtendedSlot(fromTab, fromSlot, intoTab)
            return
        }

        val intoTab = BankTab.forSlot(this, intoSlot) ?: BankTab.Main
        dragMainInv(fromTab, fromSlot, intoTab, intoSlot)
    }

    private fun ProtectedAccess.dragMainInvExtendedSlot(
        fromTab: BankTab,
        fromSlot: Int,
        intoTab: BankTab,
    ) {
        val intoSlots = intoTab.slotRange(this)
        val emptySlot = intoSlots.firstOrNull { bank[it] == null }
        val intoSlot = emptySlot ?: intoSlots.last
        val intoSlotOffset = if (emptySlot == null && fromSlot > intoSlot) 1 else 0
        val targetSlot = intoSlot + intoSlotOffset
        val targetSlotEmpty = bank[targetSlot] == null

        val transaction =
            player.invTransaction(bank) {
                val bankInv = select(bank)
                if (!targetSlotEmpty) {
                    shiftInsert {
                        this.from = bankInv
                        this.fromSlot = fromSlot
                        this.intoSlot = targetSlot
                    }
                } else {
                    swap {
                        this.from = bankInv
                        this.into = bankInv
                        this.fromSlot = fromSlot
                        this.intoSlot = targetSlot
                    }
                    leftShift {
                        this.from = bankInv
                        this.startSlot = fromSlot + 1
                        this.toSlot = fromSlot
                    }
                }
            }

        if (transaction.failure) {
            resendSlot(bank, fromSlot)
            return
        }

        fromTab.decreaseSize(this)
        if (emptySlot == null) {
            intoTab.increaseSize(this)
        }

        notifySlotUpdate(fromTab)
        if (fromTab.isEmpty(this)) {
            compactEmptyTabs(fromTab.index)
        }
    }

    private fun ProtectedAccess.dragMainInv(
        fromTab: BankTab,
        fromSlot: Int,
        intoTab: BankTab,
        intoSlot: Int,
    ) {
        if (!insertMode) {
            dragMainInvSwap(fromTab, fromSlot, intoTab, intoSlot)
            return
        }

        if (fromTab == intoTab && abs(fromSlot - intoSlot) == 1) {
            dragMainInvSwap(fromTab, fromSlot, intoTab, intoSlot)
            return
        }

        dragMainInvShift(fromTab, fromSlot, intoTab, intoSlot)
    }

    private fun ProtectedAccess.dragMainInvSwap(
        fromTab: BankTab,
        fromSlot: Int,
        intoTab: BankTab,
        intoSlot: Int,
    ) {
        val intoSlots = intoTab.slotRange(this)

        val transaction =
            player.invTransaction(bank) {
                val bankInv = select(bank)
                swap {
                    this.from = bankInv
                    this.into = bankInv
                    this.fromSlot = fromSlot
                    this.intoSlot = intoSlot
                }
            }

        if (transaction.failure) {
            resendSlot(bank, fromSlot)
            return
        }

        // Allows for size expansion if an obj is dragged outside the tab's current capacity.
        // This is technically only possible for the main bank tab.
        val sizeExpansion = intoSlot - intoSlots.last
        if (sizeExpansion > 0) {
            intoTab.increaseSize(this, sizeExpansion)
        }

        notifySlotUpdate(fromSlot)
        if (fromTab.isEmpty(this)) {
            compactEmptyTabs(fromTab.index)
        }
    }

    private fun ProtectedAccess.dragMainInvShift(
        fromTab: BankTab,
        fromSlot: Int,
        intoTab: BankTab,
        intoSlot: Int,
    ) {
        val intoSameTab = fromTab == intoTab
        val intoEmptySlot = bank[intoSlot] == null
        val intoSlotOffset = if (!intoEmptySlot && fromSlot < intoSlot && !intoSameTab) 1 else 0
        val intoMainTabEmptySlot = fromTab.isMainTab && intoTab.isMainTab && intoEmptySlot
        val targetSlot = intoSlot - intoSlotOffset

        val transaction =
            player.invTransaction(bank) {
                val bankInv = select(bank)
                if (!intoEmptySlot) {
                    shiftInsert {
                        this.from = bankInv
                        this.fromSlot = fromSlot
                        this.intoSlot = targetSlot
                    }
                } else {
                    swap {
                        this.from = bankInv
                        this.into = bankInv
                        this.fromSlot = fromSlot
                        this.intoSlot = targetSlot
                    }
                    if (!intoMainTabEmptySlot) {
                        leftShift {
                            this.from = bankInv
                            this.startSlot = fromSlot + 1
                            this.toSlot = fromSlot
                        }
                    }
                }
            }

        if (transaction.failure) {
            resendSlot(bank, fromSlot)
            return
        }

        if (!intoMainTabEmptySlot) {
            fromTab.decreaseSize(this)
        }

        if (!intoEmptySlot) {
            intoTab.increaseSize(this)
        } else {
            // Allows for size expansion if an obj is dragged outside the tab's current capacity.
            // This is technically only possible for the main bank tab.
            val sizeExpansion = intoSlot - intoTab.slotRange(this).last
            if (sizeExpansion > 0) {
                intoTab.increaseSize(this, sizeExpansion)
            }
        }

        notifySlotUpdate(fromTab)
        if (fromTab.isEmpty(this)) {
            compactEmptyTabs(fromTab.index)
        }
    }

    private fun ProtectedAccess.dragIntoTab(drag: IfModalDrag) {
        val fromSlot = drag.selectedSlot ?: return resendSlot(bank, 0)
        val comsub = drag.targetSlot ?: return resendSlot(bank, 0)

        if (comsub != bank_comsubs.main_tab && comsub !in bank_comsubs.other_tabs) {
            resendSlot(bank, fromSlot)
            return
        }

        val obj = bank[fromSlot]
        if (obj == null || obj.id != drag.selectedObj) {
            resendSlot(bank, fromSlot)
            return
        }

        val fromTab = BankTab.forSlot(this, fromSlot) ?: return resendSlot(bank, 0)
        if (comsub == bank_comsubs.main_tab) {
            dragIntoTab(fromTab, fromSlot, BankTab.Main)
            return
        }

        val tabIndex = comsub - bank_comsubs.other_tabs.first
        val intoTab = BankTab.forIndex(tabIndex) ?: return resendSlot(bank, fromSlot)
        dragIntoTab(fromTab, fromSlot, intoTab)
    }

    private fun ProtectedAccess.dragIntoTab(fromTab: BankTab, fromSlot: Int, intoTab: BankTab) {
        if (intoTab == fromTab) {
            resendSlot(bank, fromSlot)
            return
        }
        dragMainInvExtendedSlot(fromTab, fromSlot, intoTab)
    }

    private fun ProtectedAccess.selectTab(comsub: Int, op: IfButtonOp) {
        val tabIndex = comsub - bank_comsubs.other_tabs.first
        val tab = BankTab.forIndex(tabIndex) ?: BankTab.Main
        if (tab == BankTab.Main) {
            if (op == IfButtonOp.Op1) {
                selectedTab = tab
            } else if (op == IfButtonOp.Op7) {
                removePlaceholders(tab)
            }
            return
        }

        if (tab.isEmpty(this)) {
            mes("To create a new tab, drag items from your bank onto this tab.")
            return
        }

        mesLayerClose(player, constants.meslayer_mode_objsearch)
        when (op) {
            IfButtonOp.Op1 -> selectedTab = tab
            IfButtonOp.Op6 -> collapseTab(tab)
            IfButtonOp.Op7 -> removePlaceholders(tab)
            else -> throw NotImplementedError("Bank tab op not implemented: op=$op")
        }
    }

    private fun ProtectedAccess.removePlaceholders(tab: BankTab) {
        val slots = tab.slotRange(this)
        if (slots.isEmpty()) {
            mes("You don't have any placeholders to release.")
            return
        }
        var removed = 0
        for (slot in slots) {
            val obj = bank[slot] ?: continue
            if (getInvObj(obj).isPlaceholder) {
                bank.set(slot, null)
                removed++
            }
        }
        if (removed == 0) {
            mes("You don't have any placeholders to release.")
            return
        }
        notifySlotUpdate(slots.first)
    }

    private fun ProtectedAccess.removePlaceholders() {
        val tabUpdates = mutableSetOf<BankTab>()
        for (slot in bank.indices) {
            val obj = bank[slot] ?: continue
            if (getInvObj(obj).isPlaceholder) {
                bank.set(slot, null)

                val tab = BankTab.forSlot(this, slot)
                tab?.let(tabUpdates::add)
            }
        }
        if (tabUpdates.isEmpty()) {
            return
        }
        soundSynth("synth.paper_turn")
        for (tab in tabUpdates.sortedByDescending(BankTab::index)) {
            notifySlotUpdate(tab)
        }
    }

    private suspend fun ProtectedAccess.removeFillers() {
        val confirmation =
            confirmOverlay(
                target = "component.bankmain:popup",
                title = "Clear all fillers?",
                text =
                    "This option will clear <col=ffb83f>all</col> the bank fillers throughout " +
                        "your <col=ffb83f>whole bank</col>.<br><br>Are you sure?",
                cancel = "<col=ff0000>Cancel</col>",
                confirm = "<col=0dc10d>Clear them all</col>",
            )
        if (!confirmation) {
            return
        }
        val tabUpdates = mutableSetOf<BankTab>()
        for (slot in bank.indices) {
            val obj = bank[slot] ?: continue
            if (getInvObj(obj).isType("obj.bank_filler")) {
                bank.set(slot, null)

                val tab = BankTab.forSlot(this, slot)
                tab?.let(tabUpdates::add)
            }
        }
        soundSynth("synth.paper_turn")
        for (tab in tabUpdates.sortedByDescending(BankTab::index)) {
            notifySlotUpdate(tab)
        }
    }

    private fun ProtectedAccess.collapseTab(tab: BankTab) {
        require(!tab.isMainTab) { "Main bank tab cannot be collapsed." }

        for (tab in BankTab.tabs) {
            compressTabObjs(tab)
        }

        val collapseObjCount = tab.occupiedSpace(this)
        val collapseTabSlots = tab.slotRange(this)

        val targetTab = BankTab.Main
        val targetTabSlots = targetTab.slotRange(this)
        val targetEmptySlots =
            targetTabSlots.asSequence().filter { bank[it] == null }.take(collapseObjCount).toList()

        val newSlotsCount = collapseObjCount - targetEmptySlots.size
        val swapQuery =
            player.invTransaction(bank) {
                val bankInv = select(bank)
                for (i in targetEmptySlots.indices) {
                    val fromSlot = collapseTabSlots.first + i
                    if (fromSlot > collapseTabSlots.last) {
                        break
                    }
                    swap {
                        this.from = bankInv
                        this.into = bankInv
                        this.fromSlot = fromSlot
                        this.intoSlot = targetEmptySlots[i]
                        this.strict = true
                    }
                }
                if (newSlotsCount > 0) {
                    val shiftStartSlot = collapseTabSlots.first + targetEmptySlots.size
                    val shiftSlots = shiftStartSlot..collapseTabSlots.last
                    bulkShift {
                        this.from = bankInv
                        this.fromSlots = shiftSlots
                        this.intoSlot = targetTabSlots.last
                    }
                }
            }
        check(swapQuery.success) { "Could not collapse tab: tab=$tab, err=${swapQuery.err}" }

        targetTab.increaseSize(this, newSlotsCount)

        val trailingNullCount = trimGapsAndReturnTrailingGaps(tab)
        tab.decreaseSize(this, trailingNullCount)
        if (collapseObjCount > trailingNullCount) {
            tab.decreaseSize(this, collapseObjCount - trailingNullCount)
        }

        compactEmptyTabs(tab.index)
    }

    private fun ProtectedAccess.compressTabObjs(tab: BankTab) {
        if (tab.isEmpty(this)) {
            return
        }
        val tabSlots = tab.slotRange(this)
        if (tabSlots.first != tabSlots.last) {
            val compactQuery = player.invCompress(bank, tabSlots)
            check(compactQuery.success) {
                "Could not compress tab: tab=$tab, err=${compactQuery.err}"
            }
        }
        val trailingNullCount = tabSlots.count { bank[it] == null }
        if (trailingNullCount > 0) {
            tab.decreaseSize(this, trailingNullCount)
        }
    }

    private fun ProtectedAccess.compressBank() {
        for (tab in BankTab.entries) {
            val slots = tab.slotRange(this)
            compressTabObjs(tab)
            trimGapsAndReturnTrailingGaps(slots)
        }
    }

    private fun ProtectedAccess.resolveLeftClickQty(): Int =
        when (leftClickQtyMode) {
            QuantityMode.One -> 1
            QuantityMode.Five -> 5
            QuantityMode.Ten -> 10
            QuantityMode.X -> resolveLastDepositQty()
            QuantityMode.All -> Int.MAX_VALUE
        }

    private fun ProtectedAccess.resolveLastDepositQty(): Int = max(1, lastQtyInput)

    private fun ProtectedAccess.incinerate(comsub: Int, objType: ItemServerType?) {
        if (objType == null || objType.isPlaceholder) {
            return
        }
        val slot = comsub - 1
        val obj = bank[slot] ?: return resendSlot(bank, 0)

        if (!obj.isType(objType)) {
            resendSlot(bank, slot)
            return
        }

        bank.set(slot, null)
        soundSynth("synth.firebreath")
        notifySlotUpdate(slot)

        val dispose = HeldDropEvents.Dispose(player, "inv.bank", slot, obj)
        publish(dispose)
    }

    private fun ProtectedAccess.setBanksideExtraOps() {
        player.setBanksideExtraOps()
    }

    private fun ProtectedAccess.setBankWornBonuses() {
        player.setBankWornBonuses(wornBonuses, weaponSpeeds)
    }

    private suspend fun ProtectedAccess.equipFromBankside(
        slot: Int,
        type: dev.openrune.types.ItemServerType,
    ) {
        val wearOpIndex = type.param(params.wear_op_index)
        if (!type.hasInvOp(wearOpIndex)) return
        val previous = worn[type.wearpos1]
        when (wearOpIndex) {
            1 -> opHeld1(slot)
            3 -> opHeld3(slot)
            4 -> opHeld4(slot)
            5 -> opHeld5(slot)
            else -> opHeld2(slot)
        }
        if (worn[type.wearpos1] !== previous) {
            setBanksideExtraOps()
            setBankWornBonuses()
        }
    }

    private suspend fun ProtectedAccess.clickBanksideExtraOp(slot: Int) {
        val obj = inv[slot] ?: return resendSlot(inv, 0)
        val type = getInvObj(obj)

        if (type.wearpos1 != -1) {
            equipFromBankside(slot, type)
            return
        }

        val isFood = type.isContentType("content.food")
        val isPotion = type.isContentType("content.potion")

        val isConsumable = isFood || isPotion
        if (isConsumable) {
            opHeld1(slot)
            return
        }

        val event = HeldBanksideEvents.Type(player, slot, type)
        publish(event)
    }

    private fun ProtectedAccess.wornOp(wornSlot: Int, op: IfButtonOp) {
        if (op == IfButtonOp.Op10) {
            objExamine(worn, wornSlot)
            return
        }
        val obj = worn[wornSlot] ?: return resendSlot(worn, wornSlot)

        if (op == IfButtonOp.Op2) {
            val type = getInvObj(obj)
            val deposited = invDeposit(wornSlot, obj.count, worn)
            if (deposited) {
                val wearpos = Wearpos[type.wearpos1]
                checkNotNull(wearpos) {
                    "Wearpos should not be null for worn obj: " +
                        "wornSlot=$wornSlot, obj=$obj, type=$type"
                }
                WornUnequipOp.notifyWornUnequip(player, wearpos, type, eventBus)
            }
            return
        }

        if (op == IfButtonOp.Op1) {
            val result = wornUnequip(wornSlot)
            if (result is WornUnequipResult.Fail) {
                result.message?.let(::mes)
                return
            }
            setBanksideExtraOps()
            setBankWornBonuses()
            return
        }
    }

    suspend fun releasePlaceholders(access: ProtectedAccess) {
        val confirmation =
            access.confirmOverlay(
                target = "component.bankmain:popup",
                title = "Release all placeholders?",
                text =
                    "This option will release <col=ffb83f>all</col> the placeholders " +
                        "throughout your <col=ffb83f>whole bank</col>." +
                        "<br><br>Are you sure?",
                cancel = "<col=ff0000>Cancel</col>",
                confirm = "<col=0dc10d>Release them all</col>",
            )
        if (confirmation) {
            access.removePlaceholders()
        }
    }

    suspend fun addBankFillers(access: ProtectedAccess, requestedCount: Int?) {
        val bank = access.bank
        val bankCapacity = access.bankCapacity

        val freeSpace = bankCapacity - bank.occupiedSpace()
        if (freeSpace <= 0) {
            access.mes("Your bank is already full, so there is no reason to add any bank fillers.")
            return
        }

        val count = requestedCount ?: access.countDialog()
        val cappedCount = min(freeSpace, count)
        if (cappedCount == 0) {
            return
        }

        val targetTab = BankTab.Main
        val tabSlots = targetTab.slotRange(access)
        var completed = 0
        var lastFilledSlot = -1
        for (slot in tabSlots.first until bankCapacity) {
            if (completed >= count) {
                break
            }
            if (bank[slot] == null) {
                // Give the filler vars to avoid any sort of merging through later transactions.
                val filler = InvObj("obj.bank_filler", vars = 1)
                bank.set(slot, filler)
                lastFilledSlot = slot
                completed++
            }
        }

        if (completed == 0) {
            access.mes("Your bank is already full, so there is no reason to add any bank fillers.")
        } else {
            val formatCount = if (completed == 1) "bank filler" else "bank fillers"
            access.mes("You add $completed $formatCount to your bank.")
            if (lastFilledSlot > tabSlots.last) {
                targetTab.increaseSize(access, lastFilledSlot - tabSlots.last)
            }
        }
    }

    private fun Player.setDefaultCapacity() {
        if (bankCapacity == 0) {
            bankCapacity = bank_constants.default_capacity
        }
    }
}
