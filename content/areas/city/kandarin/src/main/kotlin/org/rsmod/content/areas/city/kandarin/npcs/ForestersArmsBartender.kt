package org.rsmod.content.areas.city.kandarin.npcs

import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ForestersArmsBartender : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.foresters_bartender") { startDialogue(it.npc) { bartender() } }
    }

    private suspend fun Dialogue.bartender() {
        chatNpc(happy, "Good morning, what would you like?")
        val order =
            choice3(
                "What do you have?",
                Order.Menu,
                "Beer please.",
                Order.Beer,
                "I don't really want anything thanks.",
                Order.Nothing,
            )
        serve(if (order == Order.Menu) readMenu() else order)
    }

    private suspend fun Dialogue.readMenu(): Order {
        chatPlayer(quiz, "What do you have?")
        chatNpc(
            happy,
            "Well we have beer, or if you want some food, we have our home made stew and meat pies.",
        )
        return choice4(
            "Beer please.",
            Order.Beer,
            "I'll try the meat pie.",
            Order.Pie,
            "Could I have some stew please?",
            Order.Stew,
            "I don't really want anything thanks.",
            Order.Nothing,
        )
    }

    private suspend fun Dialogue.serve(order: Order) {
        when (order) {
            Order.Beer -> {
                chatPlayer(happy, "Beer please.")
                chatNpc(happy, "One beer coming up. Ok, that'll be two coins.")
                sell("obj.beer", 2, "You buy a pint of beer.")
            }
            Order.Pie -> {
                chatPlayer(happy, "I'll try the meat pie.")
                chatNpc(happy, "Ok, that'll be 16 coins.")
                sell("obj.meat_pie", 16, "You buy a nice hot meat pie.")
            }
            Order.Stew -> {
                chatPlayer(happy, "Could I have some stew please?")
                chatNpc(happy, "A bowl of stew, that'll be 20 coins please.")
                sell("obj.stew", 20, "You buy a bowl of home made stew.")
            }
            Order.Menu,
            Order.Nothing -> chatPlayer(neutral, "I don't really want anything thanks.")
        }
    }

    private suspend fun Dialogue.sell(obj: String, price: Int, message: String) {
        if (player.inv.count("obj.coins") < price) {
            chatPlayer(sad, "Oh dear. I don't seem to have enough money.")
            return
        }
        val sold = player.invExchange(mapOf("obj.coins" to price), obj)
        access.mes(if (sold) message else "You don't have enough inventory space.")
    }

    private enum class Order {
        Menu,
        Beer,
        Pie,
        Stew,
        Nothing,
    }
}
