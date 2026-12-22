package org.rsmod.content.areas.city.desert.shantay

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.shops.Shops
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.metShantay by boolVarBit("varbit.shantay_met")
private val Player.touristTrap by intVarp("varp.desertrescue")

class Shantay
@Inject
constructor(private val shops: Shops, private val jail: ShantayJail) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(SHANTAY) { startDialogue(it.npc) { talk(it.npc) } }
        onOpNpc1(PORTER) { startDialogue(it.npc) { talkToPorter(it.npc) } }
        onOpNpc1("npc.shantay_guard") {
            startDialogue(it.npc) {
                chatNpc(
                    neutral,
                    "Go talk to Shantay. I'm on duty and I don't have time to talk to the likes " +
                        "of you!",
                )
            }
        }
        for (seller in listOf(SHANTAY, PORTER)) {
            onOpNpc3(seller) { player.openShop(it.npc) }
            onOpNpc4(seller) { startDialogue(it.npc) { buyPass() } }
        }
        onOpLoc1("loc.shantay_prisondoor") { with(jail) { openCellDoor(it.loc) } }
    }

    private fun Player.openShop(npc: Npc) =
        shops.open(this, npc, "Shantay Pass Shop", "inv.shantayshop")

    private suspend fun Dialogue.talk(npc: Npc) {
        if (player.metShantay) {
            chatNpc(
                neutral,
                "Hello again friend. Please read the billboard poster before going into the " +
                    "desert. It'll give yer details on the dangers you can face.",
            )
        } else {
            player.metShantay = true
            chatNpc(neutral, "Hello effendi, I am Shantay.")
            chatNpc(
                neutral,
                "I see you're new. Please read the billboard poster before going into the " +
                    "desert. It'll give yer details on the dangers you can face.",
            )
        }
        mentionIrena()
        val topic =
            choice4(
                "What is this place?",
                Topic.Place,
                SEE_SHOP,
                Topic.Shop,
                LEAVE,
                Topic.Leave,
                BUY_PASS,
                Topic.Pass,
            )
        when (topic) {
            Topic.Place -> askAboutPlace(npc)
            Topic.Pass -> {
                chatPlayer(neutral, BUY_PASS)
                buyPass()
            }
            else -> shopOrLeave(npc, topic)
        }
    }

    private suspend fun Dialogue.mentionIrena() {
        when (player.touristTrap) {
            0 ->
                chatNpc(
                    neutral,
                    "There is a heartbroken mother just past the gates and in the desert. Her " +
                        "name is Irena and she mourns her lost daughter. Such a shame.",
                )
            in 1 until TOURIST_TRAP_COMPLETE ->
                chatNpc(
                    neutral,
                    "Hope the quest is going well friend. Irena told me you were looking for " +
                        "Ana. Very brave of you!",
                )
        }
    }

    private suspend fun Dialogue.askAboutPlace(npc: Npc) {
        chatPlayer(neutral, "What is this place?")
        if (player.owesJailTime) {
            with(jail) { forgiveEscape() }
            return
        }
        chatNpc(
            neutral,
            "This is the pass of Shantay. I guard this area with my men. I am responsible for " +
                "keeping this pass open and repaired.",
        )
        chatNpc(
            neutral,
            "My men and I prevent outlaws from getting out of the desert. And we stop the " +
                "inexperienced from a dry death in the sands. Which would you say you were?",
        )
        val answer =
            choice3(
                "I am definitely an outlaw, prepare to die!",
                1,
                "I am a little inexperienced.",
                2,
                "Er, neither, I'm an adventurer.",
                3,
            )
        when (answer) {
            1 -> jail.arrest(this)
            2 -> {
                chatPlayer(neutral, "I am a little inexperienced.")
                chatNpc(
                    neutral,
                    "Can I recommend that you purchase a full waterskin and a knife! These items " +
                        "will no doubt save your life. A waterskin will keep water from " +
                        "evaporating in the desert.",
                )
                chatNpc(
                    neutral,
                    "And a keen woodsman with a knife can extract the juice from a cactus. " +
                        "Before you go into the desert, it's advisable to wear desert clothes. " +
                        "It's very hot in the desert and you'll surely cook if you wear armour.",
                )
                chatNpc(
                    neutral,
                    "To keep the pass bandit free, we charge a small toll of five gold pieces. " +
                        "You can buy a desert pass from me, just ask me to open the shop. You " +
                        "can also use our free banking services by clicking on the chest.",
                )
                askWhyPay(npc)
            }
            else -> {
                chatPlayer(neutral, "Er, neither, I'm an adventurer.")
                chatNpc(
                    neutral,
                    "Great, I have just the thing for the desert adventurer. I sell desert " +
                        "clothes which will keep you cool in the heat of the desert. I also " +
                        "sell waterskins so that you won't die in the desert.",
                )
                chatNpc(
                    neutral,
                    "A waterskin and a knife help you survive from the juice of a cactus. Use " +
                        "the chest to store your items, we'll take them to the bank. It's hot " +
                        "in the desert, you'll bake in all that armour.",
                )
                chatNpc(
                    neutral,
                    "To keep the pass open we ask for 5 gold pieces. And we give you a Shantay " +
                        "Pass, just ask to see what I sell to buy one.",
                )
                askWhyPay(npc)
            }
        }
    }

    private suspend fun Dialogue.askWhyPay(npc: Npc) {
        val why = "Why do I have to pay to go into the desert?"
        val topic = choice3(SEE_SHOP, Topic.Shop, LEAVE, Topic.Leave, why, Topic.WhyPay)
        if (topic != Topic.WhyPay) {
            shopOrLeave(npc, topic)
            return
        }
        access.mes("Shantay opens his arms wide as if to embrace you.")
        chatPlayer(neutral, why)
        chatNpc(
            neutral,
            "Effendi, you insult me! I am not interested in making a profit from you! I merely " +
                "seek to cover my expenses in keeping this pass open.",
        )
        chatNpc(
            neutral,
            "There is repair work to carry out and also the men's wages to consider. For the " +
                "paltry sum of 5 Gold pieces, I think we offer a great service.",
        )
        shopOrLeave(npc, choice2(SEE_SHOP, Topic.Shop, LEAVE, Topic.Leave))
    }

    private suspend fun Dialogue.shopOrLeave(npc: Npc, topic: Topic) {
        if (topic == Topic.Shop) {
            chatPlayer(neutral, SEE_SHOP)
            chatNpc(neutral, "Absolutely Effendi!")
            player.openShop(npc)
        } else {
            chatPlayer(neutral, LEAVE)
            chatNpc(neutral, "So long...")
        }
    }

    // UNVERIFIED: the expressions of the guard at Unkah; his lines are from the wiki's transcript.
    private suspend fun Dialogue.talkToPorter(npc: Npc) {
        val why = "Why is there a Shantay Pass here?"
        val topic = choice3(why, Topic.WhyPay, SEE_SHOP, Topic.Shop, BUY_PASS, Topic.Pass)
        if (topic != Topic.WhyPay) {
            tradeWithPorter(npc, topic)
            return
        }
        chatPlayer(quiz, why)
        chatNpc(
            neutral,
            "There's been an influx of new business to these ruins. Shantay sent us out here to " +
                "make some money.",
        )
        chatPlayer(neutral, "Shantay once told me that he's not interested in profit!")
        chatNpc(
            neutral,
            "Have you seen the state of this place? We're helping to provide vital repair costs " +
                "to the people!",
        )
        chatPlayer(neutral, "I see.")
        chatNpc(neutral, "Not really our fault if they spend their cut on fancy outfits!")
        chatPlayer(neutral, "...")
        tradeWithPorter(
            npc,
            choice3(SEE_SHOP, Topic.Shop, LEAVE, Topic.Leave, BUY_PASS, Topic.Pass),
        )
    }

    private suspend fun Dialogue.tradeWithPorter(npc: Npc, topic: Topic) {
        when (topic) {
            Topic.Shop -> {
                chatPlayer(neutral, SEE_SHOP)
                chatNpc(neutral, "Absolutely, friend.")
                player.openShop(npc)
            }
            Topic.Pass -> {
                chatPlayer(neutral, BUY_PASS)
                chatNpc(neutral, "Absolutely, friend.")
                buyPass()
            }
            else -> {
                chatPlayer(neutral, LEAVE)
                chatNpc(neutral, "Safe travels, friend.")
            }
        }
    }

    private suspend fun Dialogue.buyPass() {
        if (player.inv.count("obj.coins") < PASS_PRICE) {
            chatNpc(
                neutral,
                "Sorry friend, the Shantay Pass is 5 gold coins. You don't seem to have enough " +
                    "money!",
            )
            return
        }
        if (!player.payForPass()) {
            chatNpc(neutral, "Sorry friend, you'll need more inventory space to buy a pass.")
            return
        }
        objbox("obj.shantay_pass", "You purchase a Shantay Pass.")
    }

    private fun Player.payForPass(): Boolean =
        invTransaction(inv) {
                val carried = select(inv)
                delete(carried, "obj.coins".asRSCM(RSCMType.OBJ), PASS_PRICE)
                add(carried, "obj.shantay_pass".asRSCM(RSCMType.OBJ), count = 1)
            }
            .success

    private enum class Topic {
        Place,
        Shop,
        Leave,
        Pass,
        WhyPay,
    }

    private companion object {
        const val SHANTAY = "npc.shantay"
        const val PORTER = "npc.tempoross_pass_guard"
        const val PASS_PRICE = 5
        const val TOURIST_TRAP_COMPLETE = 30

        const val SEE_SHOP = "Can I see what you have to sell please?"
        const val LEAVE = "I must be going."
        const val BUY_PASS = "I want to buy a Shantay pass for 5 gold coins."
    }
}
