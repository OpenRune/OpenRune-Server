package org.rsmod.content.minigames.gnomerestaurant

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.minigames.gnomerestaurant.TrainingTask.FRUIT_BLAST
import org.rsmod.content.minigames.gnomerestaurant.TrainingTask.PINEAPPLE_PUNCH
import org.rsmod.content.minigames.gnomerestaurant.TrainingTask.SHORT_GREEN_GUY
import org.rsmod.content.minigames.gnomerestaurant.TrainingTask.WIZARD_BLIZZARD
import org.rsmod.content.quest.area.kandarin.barcrawl.BarcrawlBar
import org.rsmod.content.quest.area.kandarin.barcrawl.canOrderBarcrawlDrink
import org.rsmod.content.quest.area.kandarin.barcrawl.orderBarcrawlDrink
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

const val COCKTAIL_GUIDE = "obj.cocktail_guide"

/** Blurberry teaches cocktail making. */
class CocktailTrainingScript @Inject constructor(private val objRepo: ObjRepository) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.blurberry") {
            startDialogue(it.npc) {
                if (player.canOrderBarcrawlDrink(BarcrawlBar.Blurberry)) {
                    orderBarcrawlDrink(BarcrawlBar.Blurberry)
                } else {
                    talk()
                }
            }
        }
    }

    private suspend fun Dialogue.talk() {
        when (player.cocktailTraining) {
            TrainingTask.NOT_STARTED -> offerTraining()
            FRUIT_BLAST.toAsk -> askForFruitBlast()
            FRUIT_BLAST.making -> checkFruitBlast()
            PINEAPPLE_PUNCH.toAsk -> askForPineapplePunch()
            PINEAPPLE_PUNCH.making -> checkPineapplePunch()
            WIZARD_BLIZZARD.toAsk -> askForWizardBlizzard()
            WIZARD_BLIZZARD.making -> checkWizardBlizzard()
            SHORT_GREEN_GUY.toAsk -> askForShortGreenGuy()
            SHORT_GREEN_GUY.making -> checkShortGreenGuy()
            else -> recommendWork()
        }
    }

    private suspend fun Dialogue.offerTraining() {
        chatPlayer(neutral, "Hello.")
        chatNpc(
            happy,
            "Well hello there traveller. If you're looking for a cocktail the barman will happily " +
                "make you one.",
        )
        chatNpc(
            happy,
            "Or if you're looking for some training in cocktail making, then I'm your gnome! Aluft " +
                "Gianne jnr. is looking for gnome cooks and bartenders to help in his new venture, " +
                "so it's a useful skill to have.",
        )
        val refusal = "No thanks, I prefer to stay this side of the bar."
        if (!choice2(refusal, false, "Ok then I'll give it a go.", true)) {
            // UNVERIFIED: chathead, the recording takes the training.
            chatPlayer(neutral, refusal)
            return
        }
        chatPlayer(happy, "Ok then I'll give it a go.")
        chatNpc(
            happy,
            "Excellent. It's not an easy job, I'll have to try you out first. I'm sure you'll be " +
                "great though.",
        )
        handOver(objRepo, listOf(COCKTAIL_GUIDE))
        player.cocktailTraining = FRUIT_BLAST.toAsk
        chatNpc(
            happy,
            "Here, take this cocktail guide. The book tells you how to make all the cocktails we " +
                "serve. I'll tell you what I need and you can make them.",
        )
        chatPlayer(happy, "Sounds easy enough.")
        chatNpc(neutral, "Take a look at the book then come and talk to me.")
    }

    private suspend fun Dialogue.askForFruitBlast() {
        chatPlayer(neutral, "Hello Blurberry.")
        chatNpc(happy, "Hi, are you ready to make your first cocktail?")
        chatPlayer(happy, "Absolutely.")
        chatNpc(
            happy,
            "Ok then, to start with make a Fruit Blast. Here, you'll need these ingredients, but " +
                "I'm afraid I can't give you any more if you mess up.",
        )
        supply(FRUIT_BLAST)
        mesbox(
            "Blurberry gives you two lemons, one orange, one pineapple, a cocktail shaker, a glass " +
                "and a knife."
        )
    }

    private suspend fun Dialogue.checkFruitBlast() {
        chatNpc(quiz, "So where's my Fruit Blast?")
        when {
            carries(FRUIT_BLAST.dish) -> {
                chatPlayer(happy, "Here you go.")
                if (sip(FRUIT_BLAST, "Fruit Blast")) {
                    chatNpc(happy, "Hmmm... not bad, not bad at all.")
                    askForPineapplePunch()
                }
            }
            carries(FRUIT_BLAST.premade) -> refusePremade("Fruit Blast")
            carries(FRUIT_BLAST.utensil) -> notWhatIAskedFor()
            else -> replaceShaker()
        }
    }

    private suspend fun Dialogue.askForPineapplePunch() {
        chatNpc(
            quiz,
            "Now can you make me a Pineapple Punch? I can give you what you need, but again I " +
                "won't be able to give you any more if you make a mistake.",
        )
        supply(PINEAPPLE_PUNCH)
        mesbox(
            "Blurberry gives you three pineapples, a pair of oranges, a lemon and a lime."
        )
        chatNpc(neutral, "Let me know when it's done.")
    }

    private suspend fun Dialogue.checkPineapplePunch() {
        chatPlayer(neutral, "Hello Blurberry.")
        chatNpc(quiz, "How are you faring with the Pineapple Punch?")
        when {
            carries(PINEAPPLE_PUNCH.dish) -> {
                chatPlayer(happy, "Here you go.")
                if (sip(PINEAPPLE_PUNCH, "Pineapple Punch")) {
                    chatNpc(
                        happy,
                        "Not bad, not bad at all.... I can certainly sell drinks of that quality.",
                    )
                    askForWizardBlizzard()
                }
            }
            carries(PINEAPPLE_PUNCH.premade) -> refusePremade("Pineapple Punch")
            // UNVERIFIED: what is said here with an empty shaker.
            carries(PINEAPPLE_PUNCH.utensil) -> notFinished()
            else -> replaceShaker()
        }
    }

    private suspend fun Dialogue.askForWizardBlizzard() {
        chatNpc(
            neutral,
            "Okay then let's try something with some real booze in it! Make me a Wizard Blizzard.",
        )
        supply(WIZARD_BLIZZARD)
        mesbox(
            "Blurberry gives you some vodka, gin, a lemon, a pineapple, a pair of limes and an " +
                "orange."
        )
    }

    private suspend fun Dialogue.checkWizardBlizzard() {
        chatPlayer(neutral, "Hello Blurberry.")
        chatNpc(neutral, "Hello, how did it go with the Wizard Blizzard.")
        when {
            carries(WIZARD_BLIZZARD.dish) -> {
                chatPlayer(happy, "Here, try some.")
                if (sip(WIZARD_BLIZZARD, "Wizard Blizzard")) {
                    chatNpc(
                        happy,
                        "Well that is both Wizardy and Blizzardy. You're quite a bartender.",
                    )
                    askForShortGreenGuy()
                }
            }
            carries(WIZARD_BLIZZARD.premade) -> refusePremade("Wizard Blizzard")
            carries(WIZARD_BLIZZARD.utensil) -> {
                // UNVERIFIED: chatheads.
                chatPlayer(neutral, "I haven't managed to make it yet.")
                chatNpc(
                    neutral,
                    "Ok, it's one Wizard Blizzard I need.  Let me know when it's done.",
                )
            }
            else -> replaceShaker()
        }
    }

    private suspend fun Dialogue.askForShortGreenGuy() {
        chatNpc(
            neutral,
            "Okay, let's test you once more. Make me a SGG, then we'll see if you have what it " +
                "takes.",
        )
        chatPlayer(confused, "A what?")
        chatNpc(
            neutral,
            "A Short Green Guy, and don't bring me a gnome. Here's all you need.",
        )
        supply(SHORT_GREEN_GUY)
        chatPlayer(neutral, "Ok, I'll try my best.")
        chatNpc(neutral, "I'm sure you'll make a great bartender.")
    }

    private suspend fun Dialogue.checkShortGreenGuy() {
        chatPlayer(neutral, "Hi Blurberry.")
        chatNpc(quiz, "So, have you got my Short Green Guy?")
        when {
            carries(SHORT_GREEN_GUY.dish) -> {
                chatPlayer(happy, "Here you go.")
                if (sip(SHORT_GREEN_GUY, "SGG")) {
                    chatNpc(
                        happy,
                        "Ooh, that's a frisky little number. Very tart, how it should be. " +
                            "Excellent. Well I'm happy to recommend you to the Giannes. You truly " +
                            "are a gnomish bartender now..",
                    )
                    recommendWork()
                }
            }
            carries(SHORT_GREEN_GUY.premade) -> refusePremade("SGG")
            carries(SHORT_GREEN_GUY.utensil) -> notWhatIAskedFor()
            else -> replaceShaker()
        }
    }

    private suspend fun Dialogue.recommendWork() {
        if (player.isTrainedCook) {
            chatNpc(
                happy,
                "Aluft Gianne Snr. tells me that you have finished training with him, so I think " +
                    "you're ready to do some work for Aluft Gianne Jnr. He is in charge of the " +
                    "new Gnome Food Delivery service. I've heard there are good tips to be made " +
                    "if you make and deliver gnome foods - though you may have to travel all over " +
                    "Gielinor to fulfill some of the other orders...",
            )
            chatPlayer(neutral, "Sounds interesting....")
            chatNpc(
                quiz,
                "Go and have a chat with my young Lufty Jnr. and he'll fill you in with details.",
            )
            return
        }
        // UNVERIFIED: chatheads, the recording trains with Aluft first.
        chatNpc(
            happy,
            "Well your training is over ${player.displayName}. Are you interested in some work?",
        )
        chatPlayer(neutral, "I may be...")
        chatNpc(
            happy,
            "I think you're almost ready to do some work for Aluft Gianne Jnr. He is in charge of " +
                "a new family venture: Gnome Food Delivery. There are good tips to be made if you " +
                "make and deliver gnome foods - though you may have to travel all over Gielinor " +
                "to fulfil some of the other orders...",
        )
        chatNpc(
            happy,
            "However, you'll need some basic gnome cooking training if you want to work for Lufty. " +
                "Go and have a chat with his Dad, Aluft Gianne Snr. He'll tell you what you need " +
                "to do.",
        )
        chatPlayer(neutral, "Thanks for your help!")
    }

    private fun Dialogue.supply(task: TrainingTask) {
        handOver(objRepo, task.supplies)
        player.cocktailTraining = task.making
    }

    private suspend fun Dialogue.sip(task: TrainingTask, name: String): Boolean {
        if (access.invDel(player.inv, task.dish).failure) {
            return false
        }
        player.cocktailTraining = task.done
        mesbox("You give Blurberry the $name. He takes a sip...")
        return true
    }

    // UNVERIFIED: the chatheads of everything below, the recording never comes back without a drink.
    private suspend fun Dialogue.refusePremade(name: String) {
        chatPlayer(happy, "I think I've got one.")
        chatNpc(
            neutral,
            "No, I need you to make the $name yourself. I'm afraid it doesn't really work if you " +
                "try to sell the bar its own drinks.",
        )
    }

    private suspend fun Dialogue.notWhatIAskedFor() {
        chatNpc(neutral, "I don't know what you have there but it's no Fruit Blast!")
    }

    private suspend fun Dialogue.replaceShaker() {
        val lost = "I'm afraid I lost the cocktail shaker you gave to me."
        if (choice2(lost, true, "I've not finished yet.", false)) {
            chatPlayer(sad, lost)
            chatNpc(
                neutral,
                "I can see how that would make it hard to mix cocktails. I'll give you another " +
                    "one, but please try not lose any more.",
            )
            handOver(objRepo, listOf(FRUIT_BLAST.utensil))
        } else {
            notFinished()
        }
    }

    private suspend fun Dialogue.notFinished() {
        chatPlayer(neutral, "I've not finished yet.")
        chatNpc(neutral, "Ok, well let me know when you're done.")
    }
}
