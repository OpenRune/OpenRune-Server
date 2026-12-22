package org.rsmod.content.areas.city.gnomestronghold.npcs

import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invTakeFee
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.subjectPronoun
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.shops.Shops
import org.rsmod.content.quest.area.kandarin.barcrawl.BarcrawlBar
import org.rsmod.content.quest.area.kandarin.barcrawl.canOrderBarcrawlDrink
import org.rsmod.content.quest.area.kandarin.barcrawl.orderBarcrawlDrink
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BlurberryBar @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        // TODO: Blurberry's cocktail training, which he offers everyone who is not on the barcrawl.
        onOpNpc1("npc.blurberry") {
            if (player.canOrderBarcrawlDrink(BarcrawlBar.Blurberry)) {
                startDialogue(it.npc) { orderBarcrawlDrink(BarcrawlBar.Blurberry) }
            } else {
                mes(constants.dm_default)
            }
        }
        onOpNpc1("npc.blurberrybarmen") { startDialogue(it.npc) { barman() } }
        onOpNpc3("npc.blurberrybarmen") { player.openBar() }
    }

    private suspend fun Dialogue.barman() {
        chatNpc(happy, "Good day to you. What can I get you to drink?")
        val options = buildList {
            if (player.canOrderBarcrawlDrink(BarcrawlBar.Blurberry)) {
                add("I'm trying to do Alfred Grimhand's barcrawl." to Topic.Barcrawl)
            }
            add("What do you have?" to Topic.Menu)
            add("Nothing thanks." to Topic.Nothing)
            add("Can I buy some ingredients?" to Topic.Ingredients)
        }
        when (menu(options)) {
            Topic.Barcrawl -> barcrawl()
            Topic.Menu -> {
                chatPlayer(quiz, "What do you have.")
                chatNpc(happy, "Here, take a look at our menu.")
                player.openBar()
            }
            Topic.Nothing -> {
                chatPlayer(neutral, "Nothing thanks.")
                chatNpc(happy, "Ok, take it easy.")
            }
            Topic.Ingredients -> ingredients()
        }
    }

    private suspend fun Dialogue.barcrawl() {
        val possessive =
            when (player.subjectPronoun()) {
                "He" -> "his"
                "She" -> "her"
                else -> "their"
            }
        chatPlayer(neutral, "I'm trying to do Alfred Grimhand's barcrawl.")
        chatNpc(
            laugh,
            "Oh, another silly human come to have $possessive mind melted? You should take that " +
                "barcrawl card to Blurberry - he always likes to serve the Fire Toad Blast himself!",
        )
        chatPlayer(confused, "Um... thanks?!")
    }

    private suspend fun Dialogue.ingredients() {
        chatPlayer(neutral, "I was just wanting to buy a cocktail ingredient actually.")
        chatNpc(quiz, "Sure thing, what did you want?")
        when (
            menu(
                "A lemon" to Ingredient.Lemon,
                "An orange." to Ingredient.Orange,
                "A cocktail shaker." to Ingredient.Shaker,
                "Nothing thanks." to null,
            )
        ) {
            Ingredient.Lemon -> buy("A lemon.", "obj.lemon")
            Ingredient.Orange -> buy("An orange.", "obj.orange")
            Ingredient.Shaker -> buy("A cocktail shaker.", "obj.cocktail_shaker")
            null -> chatPlayer(neutral, "Actually nothing thanks.")
        }
    }

    private suspend fun Dialogue.buy(request: String, ingredient: String) {
        chatPlayer(neutral, request)
        if (player.inv.isFull()) {
            mesbox("You don't have enough room in your inventory to buy that.")
            return
        }
        chatNpc(happy, "20 coins please.")
        if (!player.invTakeFee(INGREDIENT_PRICE)) {
            access.mes("You do not have enough money to buy that.")
            return
        }
        player.invAdd(player.inv, ingredient)
    }

    private fun Player.openBar() =
        shops.open(
            player = this,
            title = "Blurberry Bar",
            shopInv = "inv.blurberrybar",
            buyPercentage = BUY_PERCENTAGE,
            sellPercentage = SELL_PERCENTAGE,
            changePercentage = CHANGE_PERCENTAGE,
        )

    private enum class Topic {
        Barcrawl,
        Menu,
        Nothing,
        Ingredients,
    }

    private enum class Ingredient {
        Lemon,
        Orange,
        Shaker,
    }

    private companion object {
        const val INGREDIENT_PRICE = 20
        const val SELL_PERCENTAGE = 100.0
        const val BUY_PERCENTAGE = 25.0
        const val CHANGE_PERCENTAGE = 1.0
    }
}
