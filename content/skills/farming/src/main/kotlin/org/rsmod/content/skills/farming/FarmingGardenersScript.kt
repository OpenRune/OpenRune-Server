package org.rsmod.content.skills.farming

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.config.Constants
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.woodcuttingLvl
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpc5
import org.rsmod.api.shops.Shops
import org.rsmod.api.table.farming.FarmingGardenerRow
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.treeLevelReq
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.type.cert
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FarmingGardenersScript
@Inject
constructor(private val farming: FarmingService, private val shops: Shops) : PluginScript() {
    private class TendedPatch(val patch: PatchDef, val name: String)

    override fun ScriptContext.startup() {
        for (row in FarmingGardenerRow.all()) {
            val patches =
                row.patches.map {
                    TendedPatch(checkNotNull(FarmingPatches.byLoc(it.t0.internalName)), it.t1)
                }
            for (type in row.npc) {
                val gardener = type.internalName
                onOpNpc1(gardener) { startDialogue(it.npc) { talk(it.npc, patches) } }
                if (patches.size > 1 && type.hasOp(4)) {
                    onOpNpc3(gardener) {
                        startDialogue(it.npc) { quickPay(it.npc, patches[0].patch) }
                    }
                    onOpNpc4(gardener) {
                        startDialogue(it.npc) { quickPay(it.npc, patches[1].patch) }
                    }
                } else {
                    onOpNpc3(gardener) {
                        startDialogue(it.npc) { quickPay(it.npc, choosePayPatch(patches)) }
                    }
                }
                onOpNpc5(gardener) { openSupplies() }
            }
        }
    }

    private suspend fun Dialogue.talk(npc: Npc, patches: List<TendedPatch>) {
        val tree = patches.singleOrNull()?.patch?.takeIf { fellable(it) }
        val topic =
            choice4(
                if (tree != null) CHOP_REQUEST else "Would you look after my crops for me?",
                if (tree != null) Topic.Chop else Topic.LookAfter,
                "Can you give me any farming advice?",
                Topic.Advice,
                "Can you sell me something?",
                Topic.Shop,
                "I'll come back another time.",
                Topic.Leave,
            )
        when (topic) {
            Topic.Chop -> {
                chatPlayer(quiz, CHOP_REQUEST)
                offerChop(npc, checkNotNull(tree))
            }
            Topic.LookAfter -> {
                chatPlayer(quiz, "Would you look after my crops for me?")
                val patch = choosePatch(patches)
                if (!refuse(patch, quick = false)) offer(npc, patch)
            }
            Topic.Advice -> {
                chatPlayer(quiz, "Can you give me any farming advice?")
                chatNpc(happy, ADVICE[access.random.of(ADVICE.size)])
            }
            Topic.Shop -> {
                chatPlayer(quiz, "Can you sell me something?")
                chatNpc(
                    happy,
                    "That depends on whether I have it to sell. What is it that you're " +
                        "looking for?",
                )
                access.openSupplies()
            }
            Topic.Leave -> chatPlayer(neutral, "I'll come back another time.")
        }
    }

    private suspend fun Dialogue.choosePatch(patches: List<TendedPatch>): PatchDef {
        if (patches.size == 1) return patches.single().patch
        chatNpc(quiz, "I might - which one were you thinking of?")
        return pickPatch(patches)
    }

    private suspend fun Dialogue.choosePayPatch(patches: List<TendedPatch>): PatchDef {
        if (patches.size == 1) return patches.single().patch
        chatNpc(quiz, "Which patch would you like to pay protection for?")
        return pickPatch(patches)
    }

    private suspend fun Dialogue.pickPatch(patches: List<TendedPatch>): PatchDef {
        val (first, second) = patches
        return choice2(
            "The ${first.name} allotment",
            first.patch,
            "The ${second.name} allotment",
            second.patch,
        )
    }

    /** Explains why the patch cannot be looked after; false when it can be. */
    private suspend fun Dialogue.refuse(patch: PatchDef, quick: Boolean): Boolean {
        when (farming.guard(player, patch) { false }) {
            GuardResult.EMPTY -> {
                val line =
                    if (patch.kind.sapling) {
                        "You don't have a sapling planted in that patch. Plant one and I might " +
                            "agree to look after it for you."
                    } else {
                        "You don't have any seeds planted in that patch. Plant some and I might " +
                            "agree to look after it for you."
                    }
                chatNpc(neutral, line)
            }
            GuardResult.GROWN ->
                chatNpc(
                    confused,
                    "That patch is already fully grown! I don't know what you want me to do " +
                        "with it!",
                )
            GuardResult.DEAD ->
                chatNpc(
                    sad,
                    "That patch is dead - it's too late for me to do anything about it now.",
                )
            GuardResult.DISEASED ->
                chatNpc(
                    worried,
                    "That patch is diseased - you should cure it before asking me to be " +
                        "responsible for it!",
                )
            GuardResult.ALREADY ->
                if (quick) {
                    chatNpc(neutral, "I'm already looking after that patch for you.")
                } else {
                    chatNpc(
                        confused,
                        "I don't know what you're talking about - I'm already looking after that " +
                            "patch for you.",
                    )
                    chatPlayer(neutral, "Oh sorry, I forgot.")
                }
            GuardResult.UNPAID,
            GuardResult.GUARDED -> return false
        }
        return true
    }

    private suspend fun Dialogue.offer(npc: Npc, patch: PatchDef) {
        val crop = farming.state(player, patch).crop ?: return
        val payment = crop.payment ?: return
        chatNpc(neutral, "If you like, but I want ${payment.label} for that.")
        val held = player.held(payment)
        if (held < payment.count) {
            val amount = if (held == 0) "any" else "enough"
            chatPlayer(sad, "I'm afraid I don't have $amount of those at the moment.")
            chatNpc(neutral, "Well, I'm not wasting my time for free.")
            return
        }
        val deal =
            if (confirmsPayment()) {
                choice3(
                    "Okay, it's a deal.",
                    Deal.Accept,
                    "No, that's too much.",
                    Deal.Decline,
                    "Okay, it's a deal and don't ask again.",
                    Deal.AcceptAlways,
                )
            } else {
                choice2("Okay, it's a deal.", Deal.Accept, "No, that's too much.", Deal.Decline)
            }
        if (deal == Deal.Decline) {
            chatPlayer(neutral, "No, that's too much.")
            chatNpc(neutral, "Well, I'm not wasting my time for free.")
            return
        }
        if (deal == Deal.AcceptAlways) VarPlayerIntMapSetter.set(player, SKIP_CONFIRMATION, 1)
        chatPlayer(happy, "Okay, it's a deal.")
        pay(npc, patch, crop, payment)
    }

    private fun Dialogue.confirmsPayment(): Boolean = player.vars[SKIP_CONFIRMATION] == 0

    private suspend fun Dialogue.quickPay(npc: Npc, patch: PatchDef) {
        if (fellable(patch)) return quickChop(npc, patch)
        if (refuse(patch, quick = true)) return
        val crop = farming.state(player, patch).crop ?: return
        val payment = crop.payment ?: return
        if (player.held(payment) < payment.count) {
            chatNpc(neutral, "I want ${payment.label} for that.")
            return
        }
        if (!confirmsPayment() ||
            choice2("Yes.", true, "No.", false, title = "Pay ${payment.label}?")
        ) {
            pay(npc, patch, crop, payment)
        }
    }

    private fun Dialogue.fellable(patch: PatchDef): Boolean {
        val state = farming.state(player, patch)
        val crop = state.crop ?: return false
        return farming.fellable(state, crop)
    }

    private suspend fun Dialogue.offerChop(npc: Npc, patch: PatchDef) {
        val crop = farming.state(player, patch).crop ?: return
        if (canChopYourself(crop)) {
            chatNpc(neutral, "Why? You look like you could chop it down yourself!")
            val pay =
                choice2(
                    "Yes, you're right - I'll do it myself.",
                    false,
                    "I can't be bothered - I'd rather pay you to do it.",
                    true,
                )
            if (!pay) {
                chatPlayer(neutral, "Yes, you're right - I'll do it myself.")
                return
            }
            chatPlayer(neutral, "I can't be bothered - I'd rather pay you to do it.")
        }
        chatNpc(
            neutral,
            "Well, it's a lot of hard work - if you pay me $CHOP_PRICE Coins I'll chop it down " +
                "for you.",
        )
        if (player.inv.count(COINS) < CHOP_PRICE) {
            chatPlayer(sad, "I don't have $CHOP_PRICE Coins I'm afraid.")
            return
        }
        val accept =
            choice2(
                "Here's $CHOP_PRICE Coins - chop my tree down please.",
                true,
                "I don't want to pay that much, sorry.",
                false,
            )
        if (!accept) {
            chatPlayer(neutral, "I don't want to pay that much, sorry.")
            return
        }
        chatPlayer(neutral, "Here's $CHOP_PRICE Coins - chop my tree down please.")
        chop(npc, patch, crop)
    }

    private suspend fun Dialogue.quickChop(npc: Npc, patch: PatchDef) {
        val crop = farming.state(player, patch).crop ?: return
        if (player.inv.count(COINS) < CHOP_PRICE) {
            // UNVERIFIED: Pay on a grown tree without the coins (guess)
            chatPlayer(sad, "I don't have $CHOP_PRICE Coins I'm afraid.")
            return
        }
        val title = "Pay $CHOP_PRICE Coins to have your tree chopped down?"
        if (choice2("Yes.", true, "No.", false, title = title)) chop(npc, patch, crop)
    }

    private fun Dialogue.chop(npc: Npc, patch: PatchDef, crop: Crop) {
        if (!buyFelling(player, patch)) return
        access.publish(PlayerActivityEvent(player, "tree_felled:${npc.type.name}:${crop.name}"))
    }

    private fun Dialogue.canChopYourself(crop: Crop): Boolean {
        val tree = crop.woodLoc?.let(ServerCacheManager::getObject) ?: return false
        return player.woodcuttingLvl >= tree.treeLevelReq
    }

    /** Takes the fee from loose coins only if the tree is still there to fell. */
    internal fun buyFelling(player: Player, patch: PatchDef): Boolean =
        farming.fell(player, patch) {
            player.invTransaction(player.inv) {
                    delete(select(player.inv), COINS.asRSCM(RSCMType.OBJ), CHOP_PRICE)
                }
                .success
        } == FellResult.FELLED

    private suspend fun Dialogue.pay(npc: Npc, patch: PatchDef, crop: Crop, payment: Payment) {
        if (!buyProtection(player, patch, crop, payment)) return
        access.mes("You pay the gardener ${payment.label} to protect the patch.")
        access.publish(PlayerActivityEvent(player, "crop_protected:${npc.type.name}:${crop.name}"))
        val title = if (player.appearance.bodyType == Constants.bodytype_a) "sir" else "madam"
        chatNpc(
            happy,
            "That'll do nicely, $title. Leave it with me - I'll make sure that patch grows " +
                "for you.",
        )
    }

    /** Takes the payment, loose items before noted ones, only if [crop] can still be protected. */
    internal fun buyProtection(
        player: Player,
        patch: PatchDef,
        crop: Crop,
        payment: Payment,
    ): Boolean =
        farming.guard(player, patch, crop.index) { player.take(payment) } == GuardResult.GUARDED

    private fun Player.held(payment: Payment): Int =
        inv.physicalCount(payment.obj) + inv.physicalCount(cert(payment.obj).internalName)

    private fun Player.take(payment: Payment): Boolean {
        val loose = inv.physicalCount(payment.obj).coerceAtMost(payment.count)
        val noted = payment.count - loose
        return invTransaction(inv) {
                val target = select(inv)
                if (loose > 0) delete(target, payment.obj.asRSCM(RSCMType.OBJ), loose)
                if (noted > 0) delete(target, cert(payment.obj).id, noted)
            }
            .success
    }

    private fun ProtectedAccess.openSupplies() {
        shops.open(
            player = player,
            title = "Farming Supplies",
            shopInv = "inv.farmer_supplies",
            buyPercentage = 70.0,
            sellPercentage = 100.0,
            changePercentage = 1.0,
        )
    }

    private enum class Topic {
        Chop,
        LookAfter,
        Advice,
        Shop,
        Leave,
    }

    private enum class Deal {
        Accept,
        Decline,
        AcceptAlways,
    }

    private companion object {
        const val SKIP_CONFIRMATION = "varbit.settings_warning_confirmation_farming_protection"
        const val COINS = "obj.coins"
        const val CHOP_PRICE = 200
        const val CHOP_REQUEST = "Would you chop my tree down for me?"

        val ADVICE =
            listOf(
                "The only way to cure a bush or tree of disease is to prune away the diseased " +
                    "leaves with a pair of secateurs. For all other crops I would just apply " +
                    "some plant-cure.",
                "Don't just throw away your weeds after you've raked a patch - put them in a " +
                    "compost bin and make some compost.",
                "There are many Farming areas out there. I know of Elstan's area near Falador, " +
                    "Dantaera's area near Catherby, Kragen's area near Ardougne, Lyra's area in " +
                    "Morytania, Marisi's area in Hosidius and Alan's area in the Farming Guild. " +
                    "That said, I'm sure there's plenty more that I don't know about.",
                "Supercompost is far better than normal compost, but more expensive to make. You " +
                    "need to rot the right type of item; show me an item, and I'll tell you if " +
                    "it's super-compostable or not.",
                "There is a special patch for growing Belladonna - I believe that it is " +
                    "somewhere near Draynor Manor, where the ground is a tad 'unblessed'.",
                "If you want to grow fruit trees you could try a few places: Catherby, " +
                    "Brimhaven, Gnome Stronghold and the Farming Guild all have fruit tree " +
                    "patches.",
                "You don't have to buy all your plantpots you know, you can make them yourself " +
                    "on a pottery wheel. If you're good enough at crafting, that is.",
                "You can put up to five tomatoes, strawberries, apples, bananas or oranges into " +
                    "a fruit basket, although you can't have a mix in the same basket.",
                "Hops are good for brewing ales. I believe there's a brewery up in Keldagrim " +
                    "somewhere, and I've heard rumours that a place called Phasmatys used to be " +
                    "good for that type of thing. 'Fore they all died, of course.",
                "Applying compost to a patch will not only reduce the chance that your crops " +
                    "will get diseased, but you will also grow more crops to harvest.",
                "You can put up to ten potatoes, cabbages or onions in vegetable sacks, although " +
                    "you can't have a mix in the same sack.",
                "You can fill plantpots with soil from any empty patch, if you have a gardening " +
                    "trowel.",
                "Vegetables, hops and flowers need constant watering - if you ignore my advice, " +
                    "you will sooner or later find yourself in possession of a dead farming patch.",
                "You can buy all the farming tools from farming shops, which can be found close " +
                    "to the allotments.",
                "If you want to make your own sacks and baskets you'll need to use the loom " +
                    "that's near the Farming shop in Falador. If you're good enough at crafting, " +
                    "that is.",
                "Bittercap mushrooms can only be grown in a special patch in Morytania, near the " +
                    "Mort Myre swamp. There the ground is especially dank and suited to growing " +
                    "poisonous fungii.",
                "Tree seeds must be grown in a plantpot of soil into a sapling, and then " +
                    "transferred to a tree patch to continue growing to adulthood.",
            )
    }
}
