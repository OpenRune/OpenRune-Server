package org.rsmod.content.minigames.gnomerestaurant

import jakarta.inject.Inject
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseCookingLvl
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Gianne jnr. hands out the orders of Aluft Aloft and the tokens earned with them.
 *
 * The recording takes only easy orders and never refuses one, so the chatheads of everything else
 * are UNVERIFIED.
 */
class GianneJnrScript
@Inject
constructor(private val deliveries: Deliveries, private val objRepo: ObjRepository) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(GIANNE_JNR) { startDialogue(it.npc) { talk { askForOrder() } } }
        onOpNpc3(GIANNE_JNR) { quickOrder(it.npc, hard = false) }
        onOpNpc4(GIANNE_JNR) { quickOrder(it.npc, hard = true) }
    }

    // UNVERIFIED: what the two quick options say. A maxed token turns them into a normal talk.
    private suspend fun ProtectedAccess.quickOrder(npc: Npc, hard: Boolean) {
        startDialogue(npc) {
            talk {
                val refused = if (hard) player.refusedHardOrder else player.refusedEasyOrder
                if (!isTrained() || (refused && deliveries.minutesToWait(player) != null)) {
                    takeOrders()
                } else {
                    offer(hard)
                }
            }
        }
    }

    private suspend fun Dialogue.talk(order: suspend Dialogue.() -> Unit) {
        when {
            !player.knowsDeliveries -> introduce()
            player.isOwedToken -> giveToken()
            player.hasMaxedToken -> suggestHoliday()
            player.isDelivering -> remindOfOrder()
            else -> order()
        }
    }

    private suspend fun Dialogue.introduce() {
        chatNpc(
            happy,
            "Hello, welcome to Aluft Aloft, the gnome food delivery service. We deliver gnome " +
                "foods to customers all over Gielinor. Do you want a job? We are always looking " +
                "for new staff.",
        )
        if (!choice2("Yes, tell me more.", true, "Not right now, thanks.", false)) {
            return
        }
        chatPlayer(quiz, "Yes, tell me more.")
        if (!isTrained()) {
            chatNpc(
                happy,
                "First of all you will need some basic Gnome Cooking and Cocktail making " +
                    "training. Go and talk to my Father, Aluft Gianne snr. and Blurberry, if you " +
                    "haven't already, and they'll tell you what you need to do.",
            )
            chatNpc(
                happy,
                "Once you have got recommendations from both of them I'd be happy to take you on " +
                    "at Aluft Aloft!",
            )
        }
        explainWork()
        player.knowsDeliveries = true
        answerQuestions()
    }

    private suspend fun Dialogue.explainWork() {
        chatNpc(
            happy,
            "Once you are working for us, I will give you a choice of either an easy or hard job. " +
                "I will then ask you to make a piece of Gnome Cuisine, and tell you who ordered " +
                "it, with some information about how to find him",
        )
        chatNpc(
            happy,
            "or her. Don't take too long, the order is only valid for a short period of time. ",
        )
        chatNpc(
            happy,
            "If you complete the delivery successfully, you will be given a tip by the customer " +
                "and credit towards your own 'free delivery token'.",
        )
    }

    private suspend fun Dialogue.answerQuestions() {
        while (true) {
            val answer =
                choice5(
                    DIFFERENCE,
                    1,
                    TOKENS,
                    2,
                    TRAINING,
                    3,
                    "I'm ready to take a job on now.",
                    4,
                    "I've changed my mind, there's something else I need to do now.",
                    5,
                )
            when (answer) {
                1 -> explainDifference()
                2 -> explainTokens()
                3 -> explainTraining()
                4 -> return askForOrder()
                else -> return
            }
        }
    }

    private suspend fun Dialogue.explainDifference() {
        chatPlayer(quiz, DIFFERENCE)
        chatNpc(
            happy,
            "The foods that you need to cook for the easy jobs are more straight forward than the " +
                "hard ones, and the customers will be within the Gnome Stronghold, or one of the " +
                "Gnome Glider Pilots on duty. You will get one",
        )
        chatNpc(
            happy,
            "credit for completing a delivery, and the tips you get will be a small amount of cash.",
        )
        chatNpc(
            happy,
            "The hard jobs could require you to cook any piece of gnome cuisine or cocktail. The " +
                "customers could be anywhere in Gielinor, If you are going to complete the " +
                "delivery in time, you'll probably have to use some form",
        )
        chatNpc(happy, "of transport. Gnome gliders are especially useful here.")
        chatNpc(
            happy,
            "For the hard jobs you will be given more time to complete the delivery though. You " +
                "get three credits for completing it, and the tips you get tend to be useful " +
                "objects, and even a few unusual items, that you won't",
        )
        chatNpc(happy, "be able to get hold of anywhere else!")
    }

    private suspend fun Dialogue.explainTokens() {
        chatPlayer(quiz, TOKENS)
        chatNpc(
            happy,
            "I'll give you a free delivery token when you earn 12 credits. You can then use the " +
                "token to make a food order yourself! This is a great privilege, we normally only " +
                "deliver to gnomes. You may only have one token",
        )
        chatNpc(happy, "at a time, and they are non-transferrable.")
        chatNpc(
            happy,
            "If you gain more credits then for every 12 extra credits you earn, you will receive " +
                "an extra item of food or drink per delivery, up to a maximum of ten items. You " +
                "can continue to make deliveries after this, but you",
        )
        chatNpc(
            happy,
            "will not get any more credits - just the normal tip and cooking training.",
        )
        chatNpc(
            happy,
            "Once you call for a delivery your token will be used up, and you'll have to earn " +
                "another one, if you want another delivery.",
        )
    }

    private suspend fun Dialogue.explainTraining() {
        chatPlayer(quiz, TRAINING)
        chatNpc(
            happy,
            "You will be able to develop your cooking skills during deliveries - you'll get the " +
                "normal training for making the items, but also a bonus for successfully " +
                "delivering the goods.",
        )
    }

    private suspend fun Dialogue.askForOrder() {
        chatPlayer(happy, "I'm ready to take an order now...")
        takeOrders()
    }

    private suspend fun Dialogue.takeOrders() {
        if (!isTrained()) {
            requireTraining()
            return
        }
        val refused = player.refusedEasyOrder || player.refusedHardOrder
        val minutes = if (refused) deliveries.minutesToWait(player) else null
        when {
            minutes == null -> chooseOrder()
            player.refusedEasyOrder && player.refusedHardOrder ->
                chatNpc(
                    neutral,
                    "Since you've refused both the last hard and easy job I've offered you, " +
                        "you'll have to wait for new orders to come through - come back in " +
                        "${waitingTime(minutes)}.",
                )
            player.refusedEasyOrder -> offerOnlyHard(minutes)
            else -> offerOnlyEasy(minutes)
        }
    }

    private suspend fun Dialogue.requireTraining() {
        if (player.baseCookingLvl < COOKING_LEVEL) {
            chatNpc(
                neutral,
                "I'm afraid you don't have the required cooking experience for this job. If you " +
                    "want to work for me you'll have to train up to level 29 cooking, talk to my " +
                    "father Aluft Gianne snr. for cooking training and",
            )
            chatNpc(
                neutral,
                "Blurberry the barman for cocktail making training. Once I get recommendations " +
                    "from both of them, you'll be able to start work for me.",
            )
            return
        }
        chatNpc(
            neutral,
            "I'm afraid you don't have the required training for this job. If you want to work " +
                "for me you'll have to talk to my father Aluft Gianne snr. for cooking training " +
                "and Blurberry the barman for cocktail making training.",
        )
        chatNpc(
            neutral,
            "Once I get recommendations from both of them, you'll be able to start work for me.",
        )
        chatPlayer(
            quiz,
            "So that's Aluft Gianne snr. for cooking training, and Blurberry for Cocktail training?",
        )
        chatNpc(happy, "That's right - Good luck!")
    }

    private suspend fun Dialogue.chooseOrder() {
        val answer =
            choice3(
                EASY,
                1,
                HARD,
                2,
                REMINDER,
                3,
                title = "Do you want to take on an easy or a hard delivery?",
            )
        when (answer) {
            1 -> {
                chatPlayer(happy, EASY)
                offerEasy()
            }
            2 -> {
                chatPlayer(happy, HARD)
                offerHard()
            }
            else -> remindOfWork()
        }
    }

    private suspend fun Dialogue.remindOfWork() {
        chatPlayer(quiz, REMINDER)
        explainWork()
        answerQuestions()
    }

    private suspend fun Dialogue.offerOnlyHard(minutes: Int) {
        chatNpc(
            neutral,
            "Since you've just refused an easy job, I only have a hard job available for you at " +
                "the moment.  If you want to wait for another easy one - come back in " +
                "${waitingTime(minutes)}.",
        )
        val answer =
            choice3(
                TRY_IT,
                1,
                REMINDER,
                2,
                "I think I'll wait for another easy one.",
                3,
                title = "Do you want to take the hard job?",
            )
        when (answer) {
            1 -> {
                chatPlayer(happy, TRY_IT)
                chatPlayer(happy, HARD)
                offerHard()
            }
            2 -> remindOfWork()
        }
    }

    private suspend fun Dialogue.offerOnlyEasy(minutes: Int) {
        chatNpc(
            neutral,
            "Since you've just refused a hard job, I only have a easy job available for you at " +
                "the moment.  If you want to wait for another hard one - come back in " +
                "${waitingTime(minutes)}.",
        )
        val answer =
            choice3(
                TRY_IT,
                1,
                REMINDER,
                2,
                "I think I'll wait for another hard job.",
                3,
                title = "Do you want to take the easy job?",
            )
        when (answer) {
            1 -> {
                chatPlayer(happy, TRY_IT)
                offerEasy()
            }
            2 -> remindOfWork()
        }
    }

    private suspend fun Dialogue.offer(hard: Boolean) = if (hard) offerHard() else offerEasy()

    private suspend fun Dialogue.offerEasy() {
        deliveries.start(player, hard = false)
        val customer = deliveries.customer(player)
        chatNpc(happy, "${customer.orderName} wants ${deliveries.order(player).text}")
        chatNpc(happy, customer.hint)
        val accept = "Easy-peasy! I'll get started."
        val decline = "I don't think I can complete this one."
        if (choice2(accept, true, decline, false, title = TAKE_ORDER)) {
            chatPlayer(happy, accept)
            chatNpc(happy, "You'd better get a move on then. The clock is already running!")
            return
        }
        chatPlayer(sad, decline)
        chatNpc(
            neutral,
            "Are you sure you want to turn this order down, you'll have to wait 5 minutes before I " +
                "can give you another easy order. I may have a hard one available for you though...",
        )
        if (choice2(KEEP_ORDER, true, REFUSE_ORDER, false, title = REFUSING)) {
            chatPlayer(happy, KEEP_ORDER)
            chatNpc(happy, "You'd better get a move on then. The clock is already running!")
            return
        }
        deliveries.refuse(player, hard = false)
        chatNpc(
            neutral,
            "Fine, your loss. If you want another easy job one come back in five minutes and " +
                "maybe I'll be able to find you one.",
        )
    }

    private suspend fun Dialogue.offerHard() {
        chatNpc(happy, "That's the spirit!")
        deliveries.start(player, hard = true)
        val customer = deliveries.customer(player)
        chatNpc(happy, "${customer.orderName} wants ${deliveries.order(player).text}.")
        chatNpc(happy, customer.hint)
        chatNpc(
            happy,
            "Are you willing to take this order on? If you turn it down you'll have to wait five " +
                "minutes for another hard delivery.",
        )
        val accept = "Easy-peasy! I'm on the job."
        val decline = "I won't be able to do this order."
        if (choice2(accept, true, decline, false, title = TAKE_ORDER)) {
            chatPlayer(happy, accept)
            chatNpc(happy, "You'd better get started, you have a long way to go...")
            return
        }
        chatPlayer(sad, decline)
        chatNpc(
            neutral,
            "Are you sure you want to turn this order down, you'll have to wait 5 minutes for " +
                "another hard order, although I may be able to give you an easy one.",
        )
        if (choice2(KEEP_ORDER, true, REFUSE_ORDER, false, title = REFUSING)) {
            chatPlayer(happy, accept)
            chatNpc(happy, "You'd better get started, you have a long way to go...")
            return
        }
        deliveries.refuse(player, hard = true)
        chatPlayer(neutral, REFUSE_ORDER)
        chatNpc(
            neutral,
            "Fine, your loss. I may have an easier job for you, since you chickened out of that " +
                "one, If you want another hard one come back in five minutes and maybe I'll be " +
                "able to find you a something.",
        )
    }

    // UNVERIFIED: what he says while an order is running.
    private suspend fun Dialogue.remindOfOrder() {
        deliveries.replaceBox(player)
        mesbox(deliveries.describe(player))
        chatNpc(happy, deliveries.customer(player).hint)
    }

    private suspend fun Dialogue.suggestHoliday() {
        chatNpc(
            happy,
            "Clearly you are a very hard worker - I think you need a holiday. You have collected " +
                "all the tokens I can give you. Of course, if you use the tokens up, you can come " +
                "back and do some more deliveries. I can still give",
        )
        chatNpc(
            happy,
            "you a job if you're really keen, but you'll only be able to collect tips.",
        )
        val ready = "I'm ready to take an order now..."
        if (choice2(ready, true, "I'll pass in that case.", false)) {
            askForOrder()
        }
    }

    private suspend fun Dialogue.giveToken() {
        // UNVERIFIED: when the token changes hands.
        player.invAddOrDrop(objRepo, REWARD_TOKEN)
        chatNpc(
            happy,
            "Well done. You have worked hard for Aluft Aloft Delivery, and as a reward you are now " +
                "eligible for a food delivery token that you can use to get food delivered to you!",
        )
        val explain = "Yes, please."
        val know = "No I already know."
        val title = "Do you want me to explain how to use the token?"
        if (!choice2(explain, true, know, false, title = title)) {
            chatPlayer(happy, know)
            return
        }
        chatPlayer(happy, explain)
        chatNpc(
            happy,
            "If you activate your token, a delivery rider will arrive and try to deliver some food " +
                "to you. This uses up your token. If you want another delivery, you will have to " +
                "earn more credits from Aluft jnr.",
        )
        chatNpc(
            happy,
            "You may only have one token at a time. When you first earn a delivery token (having " +
                "gained 12 delivery credits, you will be able to receive a single random gnome " +
                "food or cocktail as your order. If you continue",
        )
        chatNpc(
            happy,
            "to earn credits, you will receive an extra random item per 12 credits.",
        )
        chatNpc(
            happy,
            "If you have enough credits to get more than 10 you can still play the game, but you " +
                "will not get any more delivery credits - you may pick up a nice tip though.",
        )
        chatNpc(
            happy,
            "These tokens are not transferrable by the way - this is just a bonus for hard workers!",
        )
    }

    private fun Dialogue.isTrained(): Boolean =
        player.baseCookingLvl >= COOKING_LEVEL && player.isTrainedCook && player.isTrainedBartender

    private fun waitingTime(minutes: Int): String =
        when (minutes) {
            0 -> "less than a minute"
            1 -> "a minute"
            else -> "$minutes minutes"
        }

    private companion object {
        const val GIANNE_JNR = "npc.aluft_gnome_delivery_controller"
        const val COOKING_LEVEL = 29

        const val DIFFERENCE = "What's the difference between an easy and a hard job?"
        const val TOKENS = "What are these free delivery tokens?"
        const val TRAINING = "Will this help me with my cooking?"
        const val EASY = "I think I'll warm up with an easy one."
        const val HARD = "The edge of the world is no limit for Aluft Aloft Food Deliveries!"
        const val REMINDER = "I could do with a reminder of how this game works."
        const val TRY_IT = "I'll give it a go."
        const val TAKE_ORDER = "Take this order?"
        const val REFUSING = "Do you want to refuse this order"
        const val KEEP_ORDER = "I'll take this order then!"
        const val REFUSE_ORDER = "Yes I'm sure."
    }
}
