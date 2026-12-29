package org.rsmod.content.minigames.gnomerestaurant

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.minigames.gnomerestaurant.TrainingTask.CHEESE_TOMATO_BATTA
import org.rsmod.content.minigames.gnomerestaurant.TrainingTask.CHOCCHIP_CRUNCHIES
import org.rsmod.content.minigames.gnomerestaurant.TrainingTask.TOAD_BATTA
import org.rsmod.content.minigames.gnomerestaurant.TrainingTask.TOAD_CRUNCHIES
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

const val COOK_BOOK = "obj.giannes_cook_book"

/** Aluft Gianne snr. teaches gnome cooking. */
class CookingTrainingScript @Inject constructor(private val objRepo: ObjRepository) :
    PluginScript() {
    override fun ScriptContext.startup() {
        check(TrainingTask.entries.all { it.supplies.isNotEmpty() })
        onOpNpc1("npc.aluft_gianne") { startDialogue(it.npc) { talk() } }
    }

    private suspend fun Dialogue.talk() {
        when (player.cookingTraining) {
            TrainingTask.NOT_STARTED -> offerTraining()
            TOAD_CRUNCHIES.toAsk -> askForToadCrunchies()
            TOAD_CRUNCHIES.making -> checkToadCrunchies()
            CHOCCHIP_CRUNCHIES.toAsk -> askForChocchipCrunchies()
            CHOCCHIP_CRUNCHIES.making -> checkChocchipCrunchies()
            TOAD_BATTA.toAsk -> askForToadBatta()
            TOAD_BATTA.making -> checkToadBatta()
            CHEESE_TOMATO_BATTA.toAsk -> askForCheeseTomatoBatta()
            CHEESE_TOMATO_BATTA.making -> checkCheeseTomatoBatta()
            else -> recommendWork()
        }
    }

    private suspend fun Dialogue.offerTraining() {
        chatPlayer(neutral, "Hello.")
        chatNpc(
            happy,
            "Well hello there. Are you hungry? If so you've come to the right place. Eat green, eat " +
                "gnome cuisine. My waiter will be glad to take your order.",
        )
        chatPlayer(neutral, "Thanks.")
        chatNpc(
            quiz,
            "On the other hand, if you're looking for some gnome cooking training, this is also " +
                "the place to be. My son Lufty is looking for staff at the moment.",
        )
        if (!choice2("No thanks, I'm no cook.", false, "Ok, I'll give it a go.", true)) {
            // UNVERIFIED: chatheads, the recording takes the training.
            chatPlayer(neutral, "No thank, I'm no cook.")
            chatNpc(neutral, "In that case, please eat and enjoy.")
            return
        }
        chatPlayer(happy, "Ok, I'll give it a go.")
        chatNpc(
            happy,
            "Well that's great. I'm Aluft Gianne, owner of this restaurant, and you are...?",
        )
        chatPlayer(neutral, "Most people call me ${player.displayName}.")
        chatNpc(
            happy,
            "Really? Sorry, how rude of me. It just takes a little while to get used to the funny " +
                "names you humans have.",
        )
        chatNpc(
            happy,
            "Of course if you're going to work for me I'll have to see what you're like first. " +
                "Here, take a look at our menu.",
        )
        handOver(objRepo, listOf(COOK_BOOK))
        player.cookingTraining = TOAD_CRUNCHIES.toAsk
        mesbox("Aluft hands you a cook book.")
        chatNpc(
            neutral,
            "When you've had a look at the book, come back here and I'll let you prepare a few " +
                "dishes.",
        )
        chatPlayer(happy, "Ok then.")
    }

    private suspend fun Dialogue.askForToadCrunchies() {
        chatPlayer(neutral, "Hi Mr. Gianne.")
        chatNpc(happy, "Hello ${player.displayName}. So what did you think of the book?")
        chatPlayer(confused, "I'm not too sure about toad's legs.")
        chatNpc(
            happy,
            "They're a gnome delicacy, very tasty. Chicken tastes like toad's legs you know. " +
                "You'll love them. If I give you what you need, can you make me some Toad " +
                "Crunchies?",
        )
        chatPlayer(neutral, "I'll give it a go.")
        supply(TOAD_CRUNCHIES)
        mesbox(
            "Aluft gives you two pairs of toad's legs, some gnome spice, some equa leaves, some " +
                "dough and a crunchy tray."
        )
        chatPlayer(happy, "Thanks.")
        chatNpc(
            neutral,
            "The dough is made according to a secret family recipe. If you need any more, I " +
                "suggest you speak to Hudo the grocer. He's very reliable.",
        )
        chatNpc(happy, "Let me know how you get on.")
    }

    private suspend fun Dialogue.checkToadCrunchies() {
        chatPlayer(neutral, "Hi Mr Gianne.")
        if (carries(TOAD_CRUNCHIES.dish)) {
            chatNpc(quiz, "Call me Aluft. So how did you get on with the toad crunchies?")
            chatPlayer(happy, "No problem, it was easy.")
            if (taste(TOAD_CRUNCHIES, "You give Aluft the toad crunchies. He takes a bite...")) {
                chatNpc(happy, "Not bad, not bad at all.")
                askForChocchipCrunchies()
            }
            return
        }
        chatNpc(quiz, "So how did you get on with the toad crunchies?")
        when {
            carries(TOAD_CRUNCHIES.premade) -> refusePremade("crunchies")
            carries(TOAD_CRUNCHIES.utensil) -> {
                chatPlayer(confused, "Erm, I've not quite finished it yet.")
                chatNpc(neutral, "Ok, let me know when you have.")
            }
            else -> replaceTray()
        }
    }

    private suspend fun Dialogue.askForChocchipCrunchies() {
        chatNpc(
            neutral,
            "Ok, now for something you might prefer. Try making some chocolate chip crunchies for " +
                "me. They're my favourite. Here's everything you need. You can re-use the spice " +
                "from the last recipe - one tin goes a long way.",
        )
        supply(CHOCCHIP_CRUNCHIES)
        mesbox("Aluft gives you two bars of chocolate, some chocolate dust, and some dough.")
        chatPlayer(happy, "Ok Aluft, I'll be back soon.")
    }

    private suspend fun Dialogue.checkChocchipCrunchies() {
        chatPlayer(neutral, "Hello Aluft.")
        chatNpc(quiz, "Hello there, how did you get on.")
        when {
            carries(CHOCCHIP_CRUNCHIES.dish) -> {
                chatPlayer(happy, "Here you go.")
                val text = "You give Aluft the chocolate crunchies. He takes a bite..."
                if (taste(CHOCCHIP_CRUNCHIES, text)) {
                    chatNpc(happy, "Yes, yes, yes, that's superb. I'm really impressed.")
                    askForToadBatta()
                }
            }
            carries(CHOCCHIP_CRUNCHIES.premade) -> refusePremade("crunchies")
            carries(CHOCCHIP_CRUNCHIES.utensil) -> {
                // UNVERIFIED: chatheads.
                chatPlayer(neutral, "I haven't made it yet.")
                chatNpc(
                    neutral,
                    "It's one trayful of chocolate chip crunchies that I need. Just follow the " +
                        "instructions carefully.",
                )
            }
            else -> replaceTray()
        }
    }

    private suspend fun Dialogue.askForToadBatta() {
        chatNpc(neutral, "Ok then, can you make me a toad batta?  Here's what you need.")
        supply(TOAD_BATTA)
        mesbox(
            "Aluft gives you some cheese, some dough, some equa leaves, a pair of toad's legs and " +
                "some more gnome spice."
        )
        chatNpc(neutral, "Let me know when the batta is ready.")
    }

    private suspend fun Dialogue.checkToadBatta() {
        chatPlayer(neutral, "Hi Mr Gianne.")
        chatNpc(neutral, "Aluft.")
        chatPlayer(neutral, "Sorry, Aluft.")
        chatNpc(quiz, "So where's my toad batta?")
        if (!carries(TOAD_BATTA.dish)) {
            missingBatta(TOAD_BATTA, "toad batta")
            return
        }
        chatPlayer(happy, "Here you go, that was no problem.")
        if (taste(TOAD_BATTA, "You give Aluft the toad batta. He takes a bite...")) {
            chatNpc(happy, "Ooh, that's some good toad. Very nice.")
            askForCheeseTomatoBatta()
        }
    }

    private suspend fun Dialogue.askForCheeseTomatoBatta() {
        chatNpc(neutral, "Let's see if you can make a cheese and tomato batta next.")
        supply(CHEESE_TOMATO_BATTA)
    }

    private suspend fun Dialogue.checkCheeseTomatoBatta() {
        chatPlayer(neutral, "Hello again Aluft.")
        chatNpc(quiz, "Hello ${player.displayName} have you made my Cheese and tomato Batta?")
        if (!carries(CHEESE_TOMATO_BATTA.dish)) {
            missingBatta(CHEESE_TOMATO_BATTA, "cheese and tomato batta")
            return
        }
        chatPlayer(happy, "Here, see what you think.")
        val text = "You give Aluft the batta. He sniffs it then takes a bite..."
        if (!taste(CHEESE_TOMATO_BATTA, text)) {
            return
        }
        chatNpc(happy, "Hmm, that's actually really good.")
        chatNpc(
            neutral,
            "How about this? Hmmm. I think you may well be ready for real cooking. Well I'm happy " +
                "to give you my recommendation to Jnr, if that's what you want.",
        )
        chatPlayer(happy, "Great thanks.")
        recommendWork()
    }

    private suspend fun Dialogue.recommendWork() {
        if (player.isTrainedBartender) {
            // UNVERIFIED: chatheads, the recording trains with Aluft first.
            chatNpc(
                happy,
                "Blurberry tells me that you have finished training with him, so I think you're " +
                    "ready to do some work for my son Aluft Gianne Jnr. He is in charge of our " +
                    "new family venture: Gnome Food Delivery.  There's good tips to be made if " +
                    "you make and deliver gnome foods - though you may have to travel all over " +
                    "Gielinor to fulfil some of the other orders...",
            )
            chatPlayer(neutral, "Sounds interesting....")
            chatNpc(
                quiz,
                "Go and have a chat with my son Lufty Jnr. and he'll fill you in with details.",
            )
        } else {
            chatNpc(
                happy,
                "Well your training with me is over ${player.displayName}. Are you interested in " +
                    "some work?",
            )
            chatPlayer(neutral, "I may be...")
            chatNpc(
                happy,
                "I think you're almost ready to do some work for my son Aluft Gianne Jnr. He is " +
                    "in charge of our new family venture: Gnome Food Delivery.  There's good " +
                    "tips to be made if you make and deliver gnome foods - though you may have " +
                    "to travel all over Gielinor to fulfil some of the other orders...",
            )
            chatNpc(
                happy,
                "However, some of the orders Aluft aloft gets are for gnome cocktails, so if you " +
                    "want to work for Lufty, you'll need to undergo some basic cocktail making " +
                    "training. Go and have a chat with him. He's not that scary...",
            )
            chatPlayer(neutral, "Thanks for your help!")
        }
        if (!player.receivedTrainingDough) {
            giveDough()
        }
    }

    private suspend fun Dialogue.giveDough() {
        chatNpc(
            happy,
            "Oh, one last thing. My special dough, can be occasionally tricky to get hold of. I " +
                "wouldn't want to stop you from cooking gnome delicacies for want of dough!",
        )
        player.receivedTrainingDough = true
        access.invAddOrDrop(objRepo, "obj.cert_gianne_dough", DOUGH_VOUCHER)
        objbox(
            "obj.gianne_dough",
            DOUGH_ZOOM,
            "Aluft Gianne gives you a voucher for 100 balls of Gianne Dough.",
        )
        chatNpc(
            happy,
            "That should last you for a small while eh? That's all the free dough I'm going to " +
                "give you so don't waste it!",
        )
        chatPlayer(happy, "Thanks!")
    }

    private fun Dialogue.supply(task: TrainingTask) {
        handOver(objRepo, task.supplies)
        player.cookingTraining = task.making
    }

    private suspend fun Dialogue.taste(task: TrainingTask, text: String): Boolean {
        if (access.invDel(player.inv, task.dish).failure) {
            return false
        }
        player.cookingTraining = task.done
        mesbox(text)
        return true
    }

    // UNVERIFIED: the chatheads of everything below, the recording never comes back without a dish.
    private suspend fun Dialogue.refusePremade(dish: String) {
        chatPlayer(happy, "I think I've got one.")
        chatNpc(
            neutral,
            "That looks identical to the $dish I cooked not five minutes ago. You'll have to prove " +
                "to me that you can make one yourself if you want my recommendation.",
        )
    }

    private suspend fun Dialogue.missingBatta(task: TrainingTask, dish: String) {
        when {
            carries(task.premade) -> refusePremade(dish)
            carries(task.utensil) -> {
                chatPlayer(neutral, "I've not finished yet.")
                chatNpc(neutral, "Ok, be as quick as you can.")
            }
            else -> {
                val lost = "I'm afraid I've lost the batta tin you gave to me."
                replaceUtensil(task.utensil, choice = lost, spoken = lost)
            }
        }
    }

    private suspend fun Dialogue.replaceTray() {
        replaceUtensil(
            TOAD_CRUNCHIES.utensil,
            choice = "I'm afraid I've lost the crunchy tray you gave to me.",
            spoken = "I'm afraid I've lost the crunchie tray you gave to me.",
        )
    }

    private suspend fun Dialogue.replaceUtensil(utensil: String, choice: String, spoken: String) {
        if (choice2(choice, true, "I've not finished yet.", false)) {
            chatPlayer(sad, spoken)
            chatNpc(
                neutral,
                "Ok, I'll give you another one. Obviously I can't expect you to cook without the " +
                    "proper utensils.",
            )
            handOver(objRepo, listOf(utensil))
        } else {
            chatPlayer(neutral, "I've not finished yet.")
            chatNpc(neutral, "Ok, well let me know when you're done.")
        }
    }

    private companion object {
        const val DOUGH_VOUCHER = 100
        const val DOUGH_ZOOM = 400
    }
}
