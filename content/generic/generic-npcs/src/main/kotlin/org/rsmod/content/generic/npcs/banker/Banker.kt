package org.rsmod.content.generic.npcs.banker

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.MoveRestrict
import jakarta.inject.Inject
import kotlin.math.min
import org.rsmod.api.enums.BankEnums.bank_space_purchase_block_cost
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.ironman.isUltimateIronman
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onApContentNpc1
import org.rsmod.api.script.onApContentNpc3
import org.rsmod.api.script.onApContentNpc4
import org.rsmod.api.script.onApNpcU
import org.rsmod.api.script.onGameStartup
import org.rsmod.api.script.onOpContentNpc1
import org.rsmod.api.script.onOpContentNpc3
import org.rsmod.api.script.onOpContentNpc4
import org.rsmod.api.script.onOpContentNpcU
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.content.interfaces.bank.confirmAndExchangeBanknote
import org.rsmod.content.interfaces.bank.confirmAndExchangeCurrency
import org.rsmod.content.interfaces.bank.isBankCurrency
import org.rsmod.content.interfaces.bank.openCollectionBox
import org.rsmod.content.interfaces.bank.scripts.BankTutorialScript
import org.rsmod.content.interfaces.bank.tryOpenBank
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.map.Direction
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Banker
@Inject
private constructor(
    private val spaceShop: BankSpaceShop,
    private val tutorial: BankTutorialScript,
    private val npcList: NpcList,
    private val locRepo: LocRepository,
) : PluginScript() {
    // TODO(content): Bank Tutor dialogue variation when player has a bank PIN set up.

    override fun ScriptContext.startup() {
        onGameStartup { alignStationaryBankers() }

        onApContentNpc4("content.banker") { apOpenCollectionBox(it.npc) }
        onOpContentNpc4("content.banker") { openCollectionBox() }
        onApContentNpc3("content.banker") { apOpenBank(it.npc) }
        onOpContentNpc3("content.banker") { openBank() }
        onApContentNpc1("content.banker") { apTalkToBanker(it.npc) }
        onOpContentNpc1("content.banker") { talkToBanker(it.npc) }
        onApNpcU("content.banker") { apBanknote(it.npc, it.invSlot, it.objType) }
        onOpContentNpcU("content.banker") { banknote(it.npc, it.invSlot, it.objType) }

        onApContentNpc4("content.banker_tutor") { apOpenCollectionBox(it.npc) }
        onOpContentNpc4("content.banker_tutor") { openCollectionBox() }
        onApContentNpc3("content.banker_tutor") { apOpenBank(it.npc) }
        onOpContentNpc3("content.banker_tutor") { openBank() }
        onApContentNpc1("content.banker_tutor") { apTalkToBanker(it.npc) }
        onOpContentNpc1("content.banker_tutor") { talkToBanker(it.npc) }
        onApNpcU("content.banker_tutor") { apBanknote(it.npc, it.invSlot, it.objType) }
        onOpContentNpcU("content.banker_tutor") { banknote(it.npc, it.invSlot, it.objType) }

        spaceShop.startup()
    }

    private fun alignStationaryBankers() {
        val geClerkIds =
            setOf(
                "npc.ge_clerk_1".asRSCM(RSCMType.NPC),
                "npc.ge_clerk_2".asRSCM(RSCMType.NPC),
                "npc.ge_clerk_3".asRSCM(RSCMType.NPC),
                "npc.ge_clerk_4".asRSCM(RSCMType.NPC),
            )
        val geBoothId = "loc.exchange_bank_wall_exchange".asRSCM(RSCMType.LOC)
        for (npc in npcList) {
            val isBankerOrClerk =
                npc.type.isContentType("content.banker") ||
                    npc.type.isContentType("content.banker_tutor") ||
                    npc.type.id in geClerkIds
            if (!isBankerOrClerk) continue
            val boothDir =
                CARDINAL_DIRECTIONS.firstOrNull { dir ->
                    val tile = npc.coords.translate(dir.xOff, dir.zOff)
                    locRepo.findAll(tile).any { loc ->
                        if (loc.id == geBoothId) return@any true
                        val locType = ServerCacheManager.getObject(loc.id) ?: return@any false
                        locType.isContentType("content.bank_booth")
                    }
                } ?: continue
            npc.moveRestrict = MoveRestrict.NoMove
            npc.faceDirection(boothDir)
        }
    }

    private fun ProtectedAccess.apOpenCollectionBox(npc: Npc) {
        if (isWithinApRange(npc, distance = 2)) {
            openCollectionBox()
        }
    }

    private fun ProtectedAccess.apOpenBank(npc: Npc) {
        if (isWithinApRange(npc, distance = 2)) {
            openBank()
        }
    }

    private fun ProtectedAccess.openBank() {
        tryOpenBank()
    }

    private suspend fun ProtectedAccess.apTalkToBanker(npc: Npc) {
        if (isWithinApRange(npc, distance = 2)) {
            talkToBanker(npc)
        }
    }

    private suspend fun ProtectedAccess.talkToBanker(npc: Npc) {
        startDialogue(npc, faceFar = true) {
            if (npc.type.isContentType("content.banker_tutor")) {
                talkToBankerTutor()
            } else {
                talkToBanker()
            }
        }
    }

    private suspend fun Dialogue.talkToBanker() {
        chatNpc(quiz, "Good day, how may I help you?")

        val blocks = access.vars["varbit.bank_extra_blocks_purchased"]
        if (spaceShop.hasPurchasedAll(blocks)) {
            talkToBankerPurchasedAllSlots()
            return
        }

        val option =
            choice5(
                "I'd like to access my bank account, please.",
                1,
                "I'd like to check my PIN settings.",
                2,
                "I'd like to collect items.",
                3,
                "I'd like to buy more bank slots.",
                4,
                "What is this place?",
                5,
            )
        when (option) {
            1 -> accessBankAccount()
            2 -> access.openPin()
            3 -> access.openCollectionBox()
            4 -> {
                chatPlayer(quiz, "I'd like to buy more bank slots.")
                buyBankSlots()
            }
            5 -> whatIsThisPlace()
        }
    }

    private suspend fun Dialogue.talkToBankerPurchasedAllSlots() {
        val option =
            choice4(
                "I'd like to access my bank account, please.",
                1,
                "I'd like to check my PIN settings.",
                2,
                "I'd like to collect items.",
                3,
                "What is this place?",
                4,
            )
        when (option) {
            1 -> accessBankAccount()
            2 -> access.openPin()
            3 -> access.openCollectionBox()
            4 -> whatIsThisPlace()
        }
    }

    private suspend fun Dialogue.talkToBankerTutor() {
        chatNpc(quiz, "Good day, how may I help you?")

        val blocks = access.vars["varbit.bank_extra_blocks_purchased"]
        if (spaceShop.hasPurchasedAll(blocks)) {
            talkToBankerTutorPurchasedAllSlots()
            return
        }

        val option =
            choice5(
                "How do I use the bank?",
                1,
                "I'd like to access my bank account, please.",
                2,
                "I'd like to check my PIN settings.",
                3,
                "I'd like to collect items.",
                4,
                "I'd like to buy more bank slots.",
                5,
            )
        when (option) {
            1 -> howToUseBank()
            2 -> accessBankAccount()
            3 -> access.openPin()
            4 -> access.openCollectionBox()
            5 -> {
                chatPlayer(quiz, "I'd like to buy more bank slots.")
                buyBankSlots()
            }
        }
    }

    private suspend fun Dialogue.talkToBankerTutorPurchasedAllSlots() {
        val option =
            choice5(
                "How do I use the bank?",
                1,
                "I'd like to access my bank account, please.",
                2,
                "I'd like to check my PIN settings.",
                3,
                "I'd like to collect items.",
                4,
                "What is this place?",
                5,
            )
        when (option) {
            1 -> howToUseBank()
            2 -> accessBankAccount()
            3 -> access.openPin()
            4 -> access.openCollectionBox()
            5 -> whatIsThisPlace()
        }
    }

    private suspend fun Dialogue.accessBankAccount() {
        if (access.player.isUltimateIronman) {
            chatNpc(quiz, "Why? You don't use the bank.")
            chatPlayer(confused, "Oh yeah... Never mind then.")
            return
        }
        access.openBank()
    }

    private fun ProtectedAccess.openPin() {
        ifOpenMainModal("interface.bankpin_settings")
    }

    private suspend fun Dialogue.buyBankSlots() {
        if (access.player.isUltimateIronman) {
            chatNpc(quiz, "Why? You don't use the bank.")
            chatPlayer(confused, "Oh yeah... Never mind then.")
            return
        }

        val blocks = access.vars["varbit.bank_extra_blocks_purchased"]
        val costs = spaceShop.listCosts(blocks)
        if (costs.isEmpty()) {
            // Note: Not sure if this is allowed or if the option to buy more bank slots is
            // completely removed once you have purchased them all. Either way, this dialogue
            // is not official.
            chatNpc(quiz, "I can't sell you any more bank slots.")
            return
        }
        val slotsLeft = costs.size * SLOTS_PER_BLOCK

        chatNpc(
            happy,
            "I can sell you up to $slotsLeft additional bank slots in sets of " +
                "$SLOTS_PER_BLOCK. How many are you interested in buying?",
        )

        val mappedCosts = costs.mapIndexed { index, cost -> (index + 1) * SLOTS_PER_BLOCK to cost }
        val choices =
            mappedCosts.map { (slots, cost) -> "$slots slots (${cost.formatAmount} coins)" }
        val selection =
            access.menu(
                "How many do you wish to purchase?",
                *choices.toTypedArray(),
                "Do I have any other options for extra bank space?",
                "(Cancel)",
            )
        val cancelSelection = mappedCosts.size + 1
        val otherOptionsSelection = cancelSelection - 1

        val mappedCost = mappedCosts.getOrNull(selection)
        if (mappedCost != null) {
            val (slots, cost) = mappedCost
            val block = selection + 1

            chatPlayer(happy, "$slots slots please.")
            chatNpc(
                happy,
                "Buying $slots additional bank slots will cost ${cost.formatAmount} " +
                    "coins. Be warned, this purchase is not reversible. Are " +
                    "you happy to proceed?",
            )

            if (access.invCoinTotal() < cost) {
                chatPlayer(
                    confused,
                    "Oh... I don't seem to have enough money for that. Never mind.",
                )
                return
            }

            val confirmation =
                choice2(
                    "Yes.",
                    true,
                    "No.",
                    false,
                    "Buy $slots bank slots for ${cost.formatAmount} coins?",
                )

            if (!confirmation) {
                chatPlayer(confused, "Actually, I've changed my mind.")
                return
            }

            chatPlayer(happy, "Yes, I'm happy with that.")

            val newCapacity = access.vars["varbit.bank_capacity"] + slots
            check(newCapacity > slots) { "`bank_capacity` should have been previously assigned." }

            val takeFee = access.invTakeFee(cost)
            if (!takeFee) {
                chatPlayer(
                    confused,
                    "Oh... I don't seem to have enough money for that. Never mind.",
                )
                return
            }

            access.vars["varbit.bank_extra_blocks_purchased"] += block
            access.soundSynth("synth.coins_jingle_1")
            access.vars["varbit.bank_capacity"] = min(newCapacity, access.bank.size)
            chatNpc(happy, "Your additional bank slots have been added.")
            return
        }

        if (selection == cancelSelection) {
            chatPlayer(confused, "Actually, I've changed my mind.")
            return
        }

        if (selection == otherOptionsSelection) {
            chatPlayer(quiz, "Do I have any other options for extra bank space?")
            chatNpc(
                shifty,
                "I'm not supposed to tell you this, but you can obtain " +
                    "more bank space by setting up a PIN.",
            )
            buyBankSlots()
            return
        }
    }

    private suspend fun Dialogue.whatIsThisPlace() {
        chatPlayer(quiz, "What is this place?")
        chatNpc(happy, "This is a branch of the Bank of Gielinor. We have branches in many towns.")
        chatPlayer(quiz, "And what do you do?")
        chatNpc(
            happy,
            "We will look after your items and money for you. " +
                "Leave your valuables with us if you want to keep them " +
                "safe.",
        )
    }

    private suspend fun Dialogue.howToUseBank() {
        val option =
            choice5(
                "Using the bank itself.",
                1,
                "Using Bank deposit boxes.",
                2,
                "What's this PIN thing that people keep talking about?",
                3,
                "Can you show me the bank tutorial please?",
                4,
                "Goodbye.",
                5,
            )
        when (option) {
            1 -> usingBankItself()
            2 -> usingDepositBoxes()
            3 -> whatsABankPinExtended()
            4 -> showTutorial()
            5 -> goodbye()
        }
    }

    private suspend fun Dialogue.usingBankItself() {
        chatPlayer(quiz, "Using the bank itself. I'm not sure how....?")
        chatNpc(
            happy,
            "To open your bank you can speak to any banker, as " +
                "well as use a bank booth or bank chest. If you have a " +
                "PIN setup you will be asked to enter the PIN before " +
                "you are given access to your bank.",
        )
        val option = choice2("What's a bank PIN?", 1, "Continue.", 2)
        if (option == 1) {
            whatsABankPin()
        } else if (option == 2) {
            usingBankItselfContinue()
        }
    }

    private suspend fun Dialogue.whatsABankPin() {
        chatPlayer(quiz, "What's a bank PIN?")
        chatNpc(
            happy,
            "The PIN - Personal Identification Number - can be " +
                "set on your bank account to protect your items in case " +
                "someone finds out your account password. It consists " +
                "of four numbers that you remember and tell no one.",
        )
        chatNpc(
            happy,
            "So if someone did manage to get your password they " +
                "couldn't steal your items if they were in the bank.",
        )
        chatPlayer(quiz, "Ok, so after I am in the bank, how do I use it?")
        usingBankItselfContinue()
    }

    private suspend fun Dialogue.usingBankItselfContinue() {
        chatNpc(
            happy,
            "To withdraw one item, left-click on it once. To withdraw " +
                "many, right-click on the item and select from the menu. " +
                "The same can be done for depositing items.",
        )
        chatNpc(
            happy,
            "While you are in your bank you can click and drag " +
                "items to move them around the bank. There are two " +
                "modes for moving items, Swap or Insert.",
        )
        chatNpc(
            happy,
            "If you are using swap, the two items will switch place. " +
                "If you are using Insert, the item you are moving will " +
                "be placed either in front or behind the item you " +
                "targeted with the item you are moving.",
        )
        chatNpc(
            happy,
            "You may withdraw 'notes' or 'certificates'. This will only " +
                "work for items which are tradable and do not stack. To " +
                "withdraw an Item as note, you need to select the 'note' " +
                "withdraw as button.",
        )
        doubleobjbox(
            "obj.shrimp",
            400,
            RSCM.getReverseMapping(RSCMType.OBJ, ocCert("obj.shrimp").id),
            400,
            "A noted item looks like a piece of paper with the image " +
                "of the actual item on top of it.",
        )
        chatNpc(
            happy,
            "You can use bank notes on any banker to un-note the " +
                "item. Alternatively, you can deposit the items into the " +
                "bank. Then withdraw them as an item instead of a note.",
        )
        howToUseBank()
    }

    private suspend fun Dialogue.usingDepositBoxes() {
        chatPlayer(quiz, "Using Bank deposit boxes.... what are they?")
        chatNpc(
            happy,
            "They look like grey pillars, there's one just over there, " +
                "near the desk. You can usually find a Bank deposit box " +
                "next to a bank.",
        )
        chatNpc(
            happy,
            " Bank deposit boxes save so much time as you do not " +
                "have to enter in your bank PIN. If you're simply " +
                "wanting to deposit a single item, 'Use' it on the deposit " +
                "box.",
        )
        chatNpc(
            happy,
            "Otherwise, simply click once on the box and it will give " +
                "you a choice of what to deposit in an interface very " +
                "similar to the bank itself. Very quick for when you're " +
                "simply fishing or mining etc.",
        )
        howToUseBank()
    }

    private suspend fun Dialogue.whatsABankPinExtended() {
        chatPlayer(quiz, "What's this PIN thing that people keep talking about?")
        chatNpc(
            happy,
            "The PIN - Personal Identification Number - can be " +
                "set on your bank account to protect your items in case " +
                "someone finds out your account password. It consists " +
                "of four numbers that you remember and tell no one.",
        )
        chatNpc(
            happy,
            "So if someone did manage to get your password they " +
                "couldn't steal your items if they were in the bank.",
        )
        bankPinExtendedOptions()
    }

    private suspend fun Dialogue.bankPinExtendedOptions() {
        val option =
            choice5(
                "How do I set my PIN?",
                1,
                "How do I remove my PIN?",
                2,
                "What happens if I forget my PIN?",
                3,
                "I know about the PIN, tell me about the bank.",
                4,
                "Goodbye.",
                5,
            )
        when (option) {
            1 -> howToSetPin()
            2 -> howToRemovePin()
            3 -> howToRecoverPin()
            4 -> howToUseBank()
            5 -> goodbye()
        }
    }

    private suspend fun Dialogue.howToSetPin() {
        chatPlayer(quiz, "How do I set my PIN?")
        chatNpc(
            happy,
            "You can set your PIN by talking to any banker, they " +
                "will allow you to access your bank pin settings. Here " +
                "you can choose to set your pin and recovery delay.",
        )
        chatNpc(
            happy,
            "Remember not to set it to anything personal such as " +
                "your real life bank PIN or birthday. The recovery " +
                "delay is to protect your banked items from account " +
                "thieves.",
        )
        chatNpc(
            happy,
            "If someone stole your account and asked to have the " +
                "PIN deleted, they would have to wait a few days before " +
                "accessing your bank account to steal your items. This " +
                "will give you time to recover your account.",
        )
        chatNpc(
            happy,
            "There will also be a delay in actually setting the PIN " +
                "to be used, this is so that if your account is stolen and " +
                "a PIN set, you can cancel it before it comes into use!",
        )
        chatNpc(quiz, "Would you like to setup a bank pin?")

        val setPin =
            choice2(
                "Yes please.",
                true,
                "No thanks.",
                false,
                title = "Would you like to setup a bank pin?",
            )

        if (setPin) {
            chatPlayer(neutral, "Yes please.")
            access.openPin()
        } else {
            chatPlayer(neutral, "No thanks.")
            bankPinExtendedOptions()
        }
    }

    private suspend fun Dialogue.howToRemovePin() {
        chatPlayer(quiz, "How do I remove my PIN?")
        chatNpc(
            happy,
            "Talking to any banker will enable you to access your " +
                "PIN settings. There you can cancel or change your " +
                "PIN, but you will need to wait for your recovery " +
                "delay to expire to be able to access your bank.",
        )
        chatNpc(
            happy,
            "This can be set in the settings page and will protect " +
                "your items should your account be stolen.",
        )
        bankPinExtendedOptions()
    }

    private suspend fun Dialogue.howToRecoverPin() {
        chatPlayer(quiz, "What happens if I forget my PIN?")
        chatNpc(
            happy,
            "If you find yourself faced with the PIN keypad and " +
                "you don't know the PIN, just look on the right-hand " +
                "side for a button marked 'I don't know it'. Click this " +
                "button. Your PIN will be deleted (after a delay of a few days) " +
                "and you'll be able to use your bank as before. You " +
                "may still use the bank deposit box without your PIN.",
        )
        bankPinExtendedOptions()
    }

    private suspend fun Dialogue.showTutorial() {
        tutorial.begin(access)
        access.ifClose()
        howToUseBank()
    }

    private suspend fun Dialogue.goodbye() {
        chatPlayer(neutral, "Goodbye.")
    }

    private suspend fun ProtectedAccess.apBanknote(
        npc: Npc,
        invSlot: Int,
        objType: ItemServerType,
    ) {
        if (isWithinApRange(npc, 3)) {
            banknote(npc, invSlot, objType)
        }
    }

    private suspend fun ProtectedAccess.banknote(npc: Npc, invSlot: Int, objType: ItemServerType) {
        if (objType.isBankCurrency) {
            startDialogue(npc) { confirmAndExchangeCurrency(objType) }
            return
        }

        if (!objType.isCert) {
            startDialogue(npc) {
                chatNpcNoTurn(sad, "Hand me a banknote, and I'll try to convert it to an item.")
            }
            return
        }

        if (inv.isFull()) {
            startDialogue(npc) { chatNpcNoTurn(sad, "You don't have any inventory space.") }
            return
        }

        startDialogue(npc) { confirmAndExchangeBanknote(invSlot, objType) }
    }

    private companion object {
        private const val SLOTS_PER_BLOCK = 40
        private val CARDINAL_DIRECTIONS =
            listOf(Direction.North, Direction.South, Direction.East, Direction.West)
    }
}

private class BankSpaceShop {
    private lateinit var blockCosts: List<Int>

    fun startup() {
        val costs = bank_space_purchase_block_cost.filterValuesNotNull()
        val maxBlock = costs.keys.maxOrNull() ?: error("`block_costs` enum should not be empty.")
        val blockCosts = MutableList(maxBlock) { 0 }
        for ((block, cost) in costs) {
            blockCosts[block - 1] = cost
        }
        this.blockCosts = blockCosts
    }

    fun listCosts(purchasedBlocks: Int): List<Int> {
        if (purchasedBlocks >= blockCosts.size) {
            return emptyList()
        }
        val blocks = blockCosts.drop(purchasedBlocks)
        return blocks.runningReduce { cumulative, cost -> cumulative + cost }
    }

    fun hasPurchasedAll(purchasedBlocks: Int): Boolean {
        return purchasedBlocks >= blockCosts.size
    }
}
