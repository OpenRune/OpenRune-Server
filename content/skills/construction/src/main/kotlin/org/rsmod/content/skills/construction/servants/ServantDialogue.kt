package org.rsmod.content.skills.construction.servants

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseConstructionLvl
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc2
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.game.entity.Npc
import org.rsmod.game.type.uncert
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ServantDialogue
@Inject
constructor(
    private val servantNpc: ServantNpc,
    private val pohInstance: PohInstance,
) : PluginScript() {

    override fun ScriptContext.startup() {
        for (type in ServantType.entries) {
            onOpNpc1(type.npcName) { handleServantClick(it.npc, type) }
            onOpNpc2(type.npcName) { quickFetch(it.npc) }
            onOpNpcU(type.npcName) { unnoteItem(it) }
        }

        onOpNpc1("npc.poh_chief_servant") { chiefServantDialogue(it.npc) }

        onProtectedEvent<LocEvents.Op1>(MONEY_BAG_LOC) { moneyBagInteract() }

        onPlayerSoftTimer(ServantNpc.SERVANT_RETURN_TIMER) {
            if (pohInstance.isInHouse(player)) {
                servantNpc.checkReturn(player)
            }
        }
    }

    private suspend fun ProtectedAccess.handleServantClick(npc: Npc, type: ServantType) {
        if (pohInstance.isInHouse(player)) {
            val state = servantNpc.getState(player)
            if (state == null) {
                mes("This servant doesn't seem to work for you.")
                return
            }
            startDialogue(npc) { handlePhase(state, type) }
            reapplyFollow(npc)
        } else {
            startDialogue(npc) { hireDialogue(type) }
        }
    }

    private fun ProtectedAccess.debugServant() {
        mes("isInHouse=${pohInstance.isInHouse(player)}, state=${servantNpc.getState(player)?.type?.displayName ?: "none"}")
    }

    private suspend fun ProtectedAccess.quickFetch(npc: Npc) {
        val state = servantNpc.getState(player)
        if (state == null) {
            mes("This servant doesn't seem to work for you.")
            return
        }
        if (state.phase == ServantState.Phase.Fetching) {
            mes("Your servant is already out on a task.")
            return
        }
        if (state.phase == ServantState.Phase.AwaitingPickup) {
            giveItems(state)
            reapplyFollow(npc)
            return
        }
        if (state.phase == ServantState.Phase.AwaitingPayment) {
            startDialogue(npc) { paymentDialogue(state) }
            reapplyFollow(npc)
            return
        }
        startDialogue(npc) { bankFetchDialogue(state) }
        reapplyFollow(npc)
    }

    private suspend fun Dialogue.handlePhase(state: ServantState, type: ServantType) {
        when (state.phase) {
            ServantState.Phase.Idle -> idleMenu(state, type)
            ServantState.Phase.Fetching -> {
                chatNpc(neutral, "I'm on my way, please wait.")
            }
            ServantState.Phase.AwaitingPickup -> {
                chatNpc(happy, "I have returned with your items.")
                access.giveItems(state)
            }
            ServantState.Phase.AwaitingPayment -> paymentDialogue(state)
        }
    }

    private suspend fun Dialogue.idleMenu(state: ServantState, type: ServantType) {
        chatNpc(neutral, "What would you like me to do?")
        if (type.canSawmill) {
            when (
                choice5(
                    "Fetch from bank...",
                    1,
                    "Take items to bank",
                    2,
                    "Go to the sawmill...",
                    3,
                    "You're fired!",
                    4,
                    "Never mind.",
                    5,
                )
            ) {
                1 -> bankFetchDialogue(state)
                2 -> bankDepositDialogue(state)
                3 -> sawmillDialogue(state)
                4 -> fireDialogue()
            }
        } else {
            when (
                choice4(
                    "Fetch from bank...",
                    1,
                    "Take items to bank",
                    2,
                    "You're fired!",
                    3,
                    "Never mind.",
                    4,
                )
            ) {
                1 -> bankFetchDialogue(state)
                2 -> bankDepositDialogue(state)
                3 -> fireDialogue()
            }
        }
    }

    private suspend fun Dialogue.bankFetchDialogue(state: ServantState) {
        chatPlayer(neutral, "I'd like you to fetch some items from the bank.")
        chatNpc(neutral, "What would you like me to bring?")
        val objName =
            when (
                choice5(
                    "Planks",
                    1,
                    "Oak planks",
                    2,
                    "Teak planks",
                    3,
                    "Mahogany planks",
                    4,
                    "Something else...",
                    5,
                )
            ) {
                1 -> "obj.woodplank"
                2 -> "obj.plank_oak"
                3 -> "obj.plank_teak"
                4 -> "obj.plank_mahogany"
                5 -> {
                    bankFetchOtherDialogue(state)
                    return
                }
                else -> return
            }
        askBankFetchCount(state, objName)
    }

    private suspend fun Dialogue.bankFetchOtherDialogue(state: ServantState) {
        val objName =
            when (
                choice5(
                    "Soft clay",
                    1,
                    "Limestone bricks",
                    2,
                    "Steel bars",
                    3,
                    "Bolts of cloth",
                    4,
                    "More...",
                    5,
                )
            ) {
                1 -> "obj.softclay"
                2 -> "obj.limestonebrick"
                3 -> "obj.steel_bar"
                4 -> "obj.cloth"
                5 -> {
                    bankFetchRareDialogue(state)
                    return
                }
                else -> return
            }
        askBankFetchCount(state, objName)
    }

    private suspend fun Dialogue.bankFetchRareDialogue(state: ServantState) {
        val objName =
            when (
                choice3(
                    "Gold leaves",
                    1,
                    "Marble blocks",
                    2,
                    "Magic stones",
                    3,
                )
            ) {
                1 -> "obj.gold_leaf"
                2 -> "obj.marble_block"
                3 -> "obj.poh_magic_crystal"
                else -> return
            }
        askBankFetchCount(state, objName)
    }

    private suspend fun Dialogue.askBankFetchCount(state: ServantState, objName: String) {
        val count = access.countDialog("How many should I bring? (max ${state.type.capacity})")
        if (count <= 0) return
        val capped = minOf(count, state.type.capacity)
        val items = ServantBankFetch.fetchFromBank(access, state, objName, capped)
        if (items.isEmpty()) {
            chatNpc(sad, "You don't seem to have any of those in your bank.")
            return
        }
        servantNpc.sendOnTrip(player, items)
        chatNpc(happy, "Very well, I'll be right back.")
    }

    private suspend fun Dialogue.bankDepositDialogue(state: ServantState) {
        chatPlayer(neutral, "Could you take some items to the bank for me?")
        chatNpc(neutral, "Of course. Give me the items and I'll take them right away.")

        val toDeposit = mutableListOf<Pair<Int, Int>>()
        for (slot in access.inv.indices) {
            val obj = access.inv[slot] ?: continue
            val type = dev.openrune.ServerCacheManager.getItem(obj.id) ?: continue
            if (type.internalName == "obj.hammer" || type.internalName == "obj.poh_saw" ||
                type.internalName == "obj.eyeglo_crystal_saw" || type.internalName == "obj.coins"
            ) continue
            toDeposit.add(obj.id to obj.count)
        }

        if (toDeposit.isEmpty()) {
            chatNpc(neutral, "You don't seem to have any items for me to take.")
            return
        }

        for ((objId, count) in toDeposit) {
            val type = dev.openrune.ServerCacheManager.getItem(objId) ?: continue
            access.invDel(access.inv, type.internalName, count)
            access.invAdd(access.bank, type.internalName, count)
        }

        chatNpc(happy, "I've deposited your items in the bank.")
    }

    private suspend fun Dialogue.sawmillDialogue(state: ServantState) {
        chatPlayer(neutral, "I'd like you to take some logs to the sawmill.")
        chatNpc(neutral, "What kind of logs?")
        val logObj =
            when (
                choice4(
                    "Logs",
                    1,
                    "Oak logs",
                    2,
                    "Teak logs",
                    3,
                    "Mahogany logs",
                    4,
                )
            ) {
                1 -> "obj.logs"
                2 -> "obj.oak_logs"
                3 -> "obj.teak_logs"
                4 -> "obj.mahogany_logs"
                else -> return
            }
        val count = access.countDialog("How many should I convert? (max ${state.type.capacity})")
        if (count <= 0) return
        val capped = minOf(count, state.type.capacity)
        val items = ServantSawmill.sendToSawmill(access, state, logObj, capped)
        if (items == null) {
            chatNpc(sad, "I'm unable to do that right now. Check you have enough logs and coins.")
            return
        }
        servantNpc.sendOnTrip(player, items)
        chatNpc(happy, "Very well, I'll be right back with your planks.")
    }

    private suspend fun Dialogue.paymentDialogue(state: ServantState) {
        val wage = state.type.wagePerTrip
        chatNpc(neutral, "You owe me $wage coins for my services.")
        when (
            choice2(
                "Pay $wage coins.",
                1,
                "I'll pay you later.",
                2,
            )
        ) {
            1 -> {
                val result = access.invDel(access.inv, "obj.coins", wage, strict = true)
                if (result.failure) {
                    chatNpc(sad, "You don't have enough coins.")
                    return
                }
                state.tripsUntilPay = ServantState.TRIPS_PER_PAYMENT
                state.phase = ServantState.Phase.Idle
                servantNpc.setState(player, state)
                chatNpc(happy, "Thank you. What would you like me to do next?")
            }
            2 -> {
                chatNpc(neutral, "Very well, but I won't do anything else until I'm paid.")
            }
        }
    }

    private suspend fun Dialogue.fireDialogue() {
        chatPlayer(neutral, "You're fired!")
        when (
            choice2(
                "Yes, I'm sure.",
                1,
                "No, I've changed my mind.",
                2,
                title = "Really fire your servant?",
            )
        ) {
            1 -> {
                servantNpc.fireServant(player)
                chatNpc(sad, "If you say so. Goodbye.")
            }
        }
    }

    private fun ProtectedAccess.giveItems(state: ServantState) {
        for ((objId, count) in state.heldItems) {
            val freeSlots = inv.freeSpace()
            val canFit = minOf(count, freeSlots)
            if (canFit > 0) {
                player.invAdd(inv, objId, canFit)
            }
            val overflow = count - canFit
            if (overflow > 0) {
                player.invAdd(bank, objId, overflow)
                mes("Some items have been sent to your bank.")
            }
        }
        state.heldItems.clear()
        state.tripsUntilPay--
        if (state.tripsUntilPay <= 0) {
            val wage = state.type.wagePerTrip
            val bagCoins = player.attr[ServantState.MONEY_BAG_ATTR] ?: 0
            if (bagCoins >= wage) {
                player.attr[ServantState.MONEY_BAG_ATTR] = bagCoins - wage
                state.tripsUntilPay = ServantState.TRIPS_PER_PAYMENT
                state.phase = ServantState.Phase.Idle
                mes("Your servant takes ${wage} coins from the money bag.")
            } else {
                state.phase = ServantState.Phase.AwaitingPayment
            }
        } else {
            state.phase = ServantState.Phase.Idle
        }
        servantNpc.setState(player, state)
    }

    private suspend fun Dialogue.hireDialogue(type: ServantType) {
        val existing = servantNpc.getState(player)
        if (existing != null) {
            chatNpc(neutral, "You already have a servant. Fire them first if you want to hire me.")
            return
        }

        if (player.baseConstructionLvl < type.levelReq) {
            chatNpc(neutral, "You need a Construction level of ${type.levelReq} to hire me.")
            return
        }

        if (!PohInstance.hasAnyRoom(player)) {
            chatNpc(neutral, "You need to own a house before you can hire a servant.")
            return
        }

        chatNpc(neutral, "I'm ${type.displayName}. I can " +
            (if (type.canSawmill) "fetch items, take logs to the sawmill, " else "fetch items ") +
            "and carry up to ${type.capacity} items at once.")
        chatNpc(neutral, "My fee is ${type.hireCost} coins to hire, then ${type.wagePerTrip} coins per trip.")

        when (
            choice2(
                "Hire ${type.displayName} for ${type.hireCost} coins.",
                1,
                "No thanks.",
                2,
            )
        ) {
            1 -> {
                if (access.inv.count("obj.coins") < type.hireCost) {
                    chatNpc(sad, "You don't have enough coins.")
                    return
                }
                access.invDel(access.inv, "obj.coins", type.hireCost)
                servantNpc.hireServant(player, type)
                chatNpc(happy, "Thank you! I'll be waiting for you in your house.")
            }
        }
    }

    private suspend fun ProtectedAccess.chiefServantDialogue(npc: Npc) {
        val state = servantNpc.getState(player)
        if (state == null) {
            startDialogue(npc) {
                chatNpc(neutral, "Welcome to the Servants' Guild. Talk to any of the servants here to hire one.")
            }
            return
        }
        startDialogue(npc) {
            chatNpc(neutral, "You currently have ${state.type.displayName} employed. Would you like to fire them?")
            when (
                choice2(
                    "Yes, fire my servant.",
                    1,
                    "No, keep them.",
                    2,
                )
            ) {
                1 -> {
                    servantNpc.fireServant(player)
                    chatNpc(neutral, "Done. You may now hire a new servant.")
                }
            }
        }
    }

    private suspend fun ProtectedAccess.moneyBagInteract() {
        val current = player.attr[ServantState.MONEY_BAG_ATTR] ?: 0
        mes("The money bag contains $current coins.")
        val choice = choice3(
            choice1 = "Deposit coins",
            result1 = 1,
            choice2 = "Withdraw coins",
            result2 = 2,
            choice3 = "Never mind",
            result3 = 3,
        )
        when (choice) {
            1 -> {
                val amount = countDialog("How many coins to deposit? (max ${ServantState.MONEY_BAG_MAX - current})")
                if (amount <= 0) return
                val space = ServantState.MONEY_BAG_MAX - current
                val toDeposit = minOf(amount, space, inv.count("obj.coins"))
                if (toDeposit <= 0) {
                    mes("You don't have any coins to deposit.")
                    return
                }
                invDel(inv, "obj.coins", toDeposit)
                player.attr[ServantState.MONEY_BAG_ATTR] = current + toDeposit
                mes("You deposit $toDeposit coins. Total: ${current + toDeposit}.")
            }
            2 -> {
                if (current <= 0) {
                    mes("The money bag is empty.")
                    return
                }
                val amount = countDialog("How many coins to withdraw? (max $current)")
                if (amount <= 0) return
                val toWithdraw = minOf(amount, current)
                player.attr[ServantState.MONEY_BAG_ATTR] = current - toWithdraw
                invAdd(inv, "obj.coins", toWithdraw)
                mes("You withdraw $toWithdraw coins. Remaining: ${current - toWithdraw}.")
            }
        }
    }

    private suspend fun ProtectedAccess.unnoteItem(event: org.rsmod.api.player.events.interact.NpcUDefaultEvents.OpType) {
        val state = servantNpc.getState(player)
        if (state == null || state.phase != ServantState.Phase.Idle) {
            mes("Your servant is busy.")
            return
        }
        val itemType = event.objType
        if (!itemType.isCert) {
            mes("Nothing interesting happens.")
            return
        }
        val uncertedType = uncert(itemType)
        val slot = event.invSlot
        val obj = inv[slot] ?: return
        val maxAmount = minOf(obj.count, state.type.capacity)
        val count = countDialog("How many should I un-note? (max $maxAmount)")
        if (count <= 0) return
        val toUnnote = minOf(count, maxAmount)

        val logConversion = if (state.type.canSawmill) {
            ServantSawmill.CONVERSIONS.find { it.logObj == uncertedType.internalName }
        } else null

        invDel(inv, itemType.internalName, toUnnote)

        if (logConversion != null) {
            val items = listOf(uncertedType.id to toUnnote)
            servantNpc.sendOnTrip(player, items)
            mes("Your servant takes the noted logs to un-note them.")
        } else {
            val items = listOf(uncertedType.id to toUnnote)
            servantNpc.sendOnTrip(player, items)
            mes("Your servant takes the items to un-note them.")
        }
    }

    private fun ProtectedAccess.reapplyFollow(npc: Npc) {
        npc.facePlayer(player)
        npc.mode = NpcMode.PlayerFollow
    }

    private companion object {
        private val MONEY_BAG_LOC: Int by lazy {
            "loc.poh_servant_moneybag".asRSCM(RSCMType.LOC)
        }
    }
}
