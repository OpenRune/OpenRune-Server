package org.rsmod.content.areas.city.yanille.npcs

import jakarta.inject.Inject
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.invtx.invTakeFee
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.barcrawl.BarcrawlBar
import org.rsmod.content.quest.area.kandarin.barcrawl.canOrderBarcrawlDrink
import org.rsmod.content.quest.area.kandarin.barcrawl.orderBarcrawlDrink
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DragonInnBartender @Inject constructor(private val objRepo: ObjRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.dragon_bartender") { startDialogue(it.npc) { bartender() } }
    }

    private suspend fun Dialogue.bartender() {
        chatNpc(quiz, "What can I get you?")
        chatPlayer(quiz, "What's on the menu?")
        chatNpc(happy, "Dragon Bitter and Greenman's Ale, oh and some cheap beer.")
        val options = buildList {
            add("I'll give it a miss I think." to Topic.Nothing)
            add("I'll try the Dragon Bitter." to Topic.DragonBitter)
            add("Can I have some Greenman's Ale?" to Topic.GreenmansAle)
            if (player.canOrderBarcrawlDrink(BarcrawlBar.DragonInn)) {
                add("I'm doing Alfred Grimhand's Barcrawl." to Topic.Barcrawl)
            }
            add("One cheap beer please!" to Topic.CheapBeer)
        }
        when (menu(options)) {
            Topic.Nothing -> {
                chatPlayer(neutral, "I'll give it a miss I think.")
                chatNpc(neutral, "Come back when you're a little thirstier.")
            }
            Topic.DragonBitter -> dragonBitter()
            Topic.GreenmansAle -> greenmansAle()
            Topic.CheapBeer -> cheapBeer()
            Topic.Barcrawl -> orderBarcrawlDrink(BarcrawlBar.DragonInn)
        }
    }

    private suspend fun Dialogue.dragonBitter() {
        chatPlayer(happy, "I'll try the Dragon Bitter.")
        chatNpc(happy, "Ok, that'll be two coins.")
        if (sell("obj.dragon_bitter", DRAGON_BITTER_PRICE)) {
            access.mes("You buy a pint of Dragon Bitter.")
        }
    }

    private suspend fun Dialogue.greenmansAle() {
        chatPlayer(happy, "Can I have some Greenman's Ale?")
        chatNpc(happy, "Ok, that'll be ten coins.")
        if (sell("obj.greenmans_ale", GREENMANS_ALE_PRICE)) {
            access.mes("You buy a pint of Greenman's Ale.")
        }
    }

    private suspend fun Dialogue.cheapBeer() {
        chatPlayer(happy, "One cheap beer please!")
        chatNpc(happy, "That'll be 2 gold coins please!")
        if (sell("obj.beer", CHEAP_BEER_PRICE)) {
            objbox("obj.beer", "You buy a pint of cheap beer.")
            chatNpc(happy, "Have a super day!")
        }
    }

    private suspend fun Dialogue.sell(drink: String, price: Int): Boolean {
        if (!player.invTakeFee(price)) {
            chatPlayer(sad, "Oh dear. I don't seem to have enough money.")
            return false
        }
        player.invAddOrDrop(objRepo, drink)
        return true
    }

    private enum class Topic {
        Nothing,
        DragonBitter,
        GreenmansAle,
        CheapBeer,
        Barcrawl,
    }

    private companion object {
        const val DRAGON_BITTER_PRICE = 2
        const val GREENMANS_ALE_PRICE = 10
        const val CHEAP_BEER_PRICE = 2
    }
}
