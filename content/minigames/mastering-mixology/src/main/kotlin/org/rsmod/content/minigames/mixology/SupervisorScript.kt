package org.rsmod.content.minigames.mixology

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.interfaces.omnishop.openOmnishop
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SupervisorScript @Inject constructor() : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(SUPERVISOR) { talk(it.npc) }
        onOpNpc3(SUPERVISOR) { openOmnishop(REWARDS_SHOP) }
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) {
        var wantsRewards = false
        startDialogue(npc) {
            if (player.metSupervisor) {
                wantsRewards = returningMenu()
            } else {
                firstMeeting()
            }
        }
        if (wantsRewards) {
            openOmnishop(REWARDS_SHOP)
        }
    }

    private suspend fun Dialogue.firstMeeting() {
        chatPlayer(neutral, "Hello there.")
        chatNpc(
            neutral,
            "I've not seen your face before. Given they let you come down here, I'm assuming " +
                "you've been allowed to join the Alchemical Society?",
        )
        chatPlayer(happy, "That's right!")
        chatNpc(
            neutral,
            "Well in that case, just through there is the lab we use to produce potions for " +
                "the kingdom. However, before you head in and get started, there's a couple of " +
                "things to note.",
        )
        chatNpc(
            neutral,
            "First, I can see you're not from around here, so I'll point out that Varlamorian " +
                "Alchemy is a little different from the Druidic Herblore that you'll be " +
                "familiar with.",
        )
        chatPlayer(quiz, "How so?")
        chatNpc(
            neutral,
            "We discovered that the majority of herbs in the world can be broken down into " +
                "three alchemical reagents: Mox, Aga and Lye.",
        )
        chatNpc(
            neutral,
            "When mixed in the correct way, these three components produce drastically " +
                "different results. As such, in the lab you will be using these components to " +
                "create various potions.",
        )
        chatPlayer(quiz, "What potions do I need to make?")
        chatNpc(
            neutral,
            "That depends. We get orders in from across the kingdom. You'll need to keep an " +
                "eye out for what potions are currently desired and ensure you're making the " +
                "right ones.",
        )
        player.metSupervisor = true
        chatNpc(
            neutral,
            "Now, as you produce these potions, you'll collect resin from each of the three " +
                "reagents. This resin will demonstrate how well you've worked and can be " +
                "traded in for some rewards.",
        )
        chatNpc(
            neutral,
            "Right, that covers the basics. You can head in and get started now if you want, " +
                "but first I'd suggest we do a quick run through of the step-by-step process " +
                "you'll need to follow.",
        )
        val runThrough =
            choice2("Let's do that run through.", true, "I'm sure I can work it out.", false)
        if (runThrough) {
            chatPlayer(neutral, "Let's do that run through.")
            runThrough()
            chatPlayer(
                happy,
                "Got it! So, refine herbs, deposit into the hopper, mix some products, " +
                    "process them, and then throw them on the conveyor. Seems easy enough!",
            )
        } else {
            chatPlayer(neutral, "I'm sure I can work it out.")
            chatNpc(neutral, "Suit yourself. I'll be here if you change your mind.")
        }
    }

    private suspend fun Dialogue.returningMenu(): Boolean {
        chatNpc(neutral, "What is it?")
        while (true) {
            val topic =
                choice4(
                    "Can you explain how to make potions?",
                    1,
                    "Can I have some rewards?",
                    2,
                    "Can you tell me more about the Alchemical Society?",
                    3,
                    "Nothing, I'll be going now.",
                    4,
                )
            when (topic) {
                1 -> {
                    chatPlayer(quiz, "Can you explain how to make potions?")
                    runThrough()
                    return false
                }
                2 -> {
                    chatPlayer(neutral, "Can I have some rewards?")
                    chatNpc(neutral, "As you wish.")
                    return true
                }
                3 -> aboutSociety()
                else -> {
                    chatPlayer(neutral, "Nothing, I'll be going now.")
                    return false
                }
            }
        }
    }

    private suspend fun Dialogue.aboutSociety() {
        chatPlayer(quiz, "Can you tell me more about the Alchemical Society?")
        chatNpc(
            neutral,
            "Can't imagine there's much to tell beyond what you already know. We exist to " +
                "bring about advancements in Herblore, but in truth, a lot of what we produce " +
                "doesn't directly contribute to that.",
        )
        chatNpc(
            neutral,
            "Instead, many of the potions we make here are simply to sell. Doing so is what " +
                "provides the funding we need to further our true goals.",
        )
        chatPlayer(happy, "Makes sense. So how did the society first get established?")
        chatNpc(
            neutral,
            "For a long time, it was just a couple of us operating out of a makeshift lab " +
                "we'd built in my garden. Our big break came when the Moonrise Brewery and " +
                "Winery learnt about us.",
        )
        chatNpc(
            neutral,
            "They provided us with some initial funding to properly get things going, but " +
                "more importantly, they provided this lab space. This was actually one of " +
                "their old wine cellars before we moved in.",
        )
        chatPlayer(quiz, "Why were they so interested in your work?")
        chatNpc(
            neutral,
            "They never properly said why, just that they were very keen to see us grow. " +
                "Maybe they're hoping our work can help them create new beers and wines.",
        )
        chatPlayer(neutral, "I see. I suppose that makes sense.")
    }

    private suspend fun Dialogue.runThrough() {
        chatNpc(neutral, "Very well... Listen closely.")
        chatNpc(
            neutral,
            "Start by breaking down herbs or unfinished potions over at the Refiner. This " +
                "will give you your reagents: Mox, Aga, and Lye paste. The type you get will " +
                "depend on the quality of what you put in.",
        )
        chatNpc(
            neutral,
            "Insert the paste into the Hopper and it will become available to use in the " +
                "Mixer.",
        )
        chatNpc(
            neutral,
            "From here, you'll need to pull the Mixer Levers to create the right combination " +
                "of reagents.",
        )
        chatPlayer(quiz, "But how do I know what the combinations are?")
        if (playerContainsObj(LAB_NOTES)) {
            chatNpc(
                neutral,
                "I see you've already found our book of lab notes. That'll give you the " +
                    "formulas for our various products.",
            )
        } else {
            chatNpc(
                neutral,
                "Have a look on the bookshelf for a book of lab notes. That'll give you the " +
                    "formulas for our various products.",
            )
        }
        chatNpc(
            neutral,
            "To know what needs making, you'll need to check the order list. There will " +
                "always be three orders to choose from. You can work on just one or them, or " +
                "multiple. It's up to you.",
        )
        chatNpc(
            neutral,
            "Just be aware that demand shifts fast here. Every time you fulfil one or more " +
                "orders, a new set will come through.",
        )
        chatNpc(
            neutral,
            "Now, once you have set your desired combination of reagents, collect the " +
                "unfinished mixture from the Mixing Vessel. This will then need to be " +
                "processed on one of the three tables to finish it off.",
        )
        chatNpc(neutral, "The Alembic will Crystalise the mixture.")
        chatNpc(neutral, "The Agitator will Homogenise the mixture.")
        chatNpc(neutral, "And finally, the Retort will Concentrate the mixture.")
        chatNpc(
            neutral,
            "After processing, place the finished mixture on the Conveyor Belt and move on " +
                "to the next order.",
        )
        chatPlayer(quiz, "What if I get an order wrong, or am unable to fulfil any of the orders?")
        chatNpc(
            neutral,
            "We always have need for spares, so fulfilling an incorrect order will still " +
                "grant you a small reward and will refresh the orders.",
        )
        chatNpc(
            neutral,
            "One final thing to mention... We have some Digweed growing in the lab.",
        )
        chatNpc(
            neutral,
            "These rare herbs will occasionally come into maturity for a short period of " +
                "time. Harvest them while you can!",
        )
        chatNpc(
            neutral,
            "Mixing some into your product will increase its potency and grant you bonus " +
                "rewards.",
        )
        chatPlayer(quiz, "Bonus rewards?")
        chatNpc(
            neutral,
            "That's right. As you produce potions, you'll find yourself collecting three " +
                "types of Resin. The types obtained depend on what reagents are used, with " +
                "the quantities being determined by the complexity of the potion.",
        )
        chatNpc(
            neutral,
            "Potions using Digweed will reward additional Resin, as will handing in multiple " +
                "potions in one go.",
        )
    }

    private companion object {
        const val SUPERVISOR = "npc.mm_lab_supervisor"
        const val REWARDS_SHOP = "dbrow.mixology_rewards"
        const val LAB_NOTES = "obj.mm_lab_notes"
    }
}
