package org.rsmod.content.areas.city.kandarin.npcs

import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.shops.Shops
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HarrysFishingShop @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(HARRY) { startDialogue(it.npc) { harry(it.npc) } }
        onOpNpc3(HARRY) { openShop(it.npc) }
        onOpLoc1(AQUARIUM) { fish() }
        onOpLocU(AQUARIUM) { useOnAquarium(it.objType) }
    }

    private fun ProtectedAccess.openShop(npc: Npc) {
        shops.open(player, npc, "Harry's Fishing Shop.", "inv.fishingshop2")
    }

    private suspend fun Dialogue.harry(npc: Npc) {
        chatNpc(
            happy,
            "Welcome, you can buy fishing equipment at my store. We'll also give you a good " +
                "price for any fish that you catch.",
        )
        val hasBowl = BOWL_OF_WATER in player.inv || BOWL_WITH_SEAWEED in player.inv
        val topics = buildList {
            add("Let's see what you've got then." to Topic.Shop)
            if (hasBowl) {
                add("Can I get a fish for this bowl?" to Topic.Fish)
                add("Do you have any fishfood?" to Topic.Food)
            }
            add("Sorry, I'm not interested." to Topic.Leave)
        }
        when (menu(topics)) {
            Topic.Shop -> access.openShop(npc)
            Topic.Fish -> fishForBowl()
            Topic.Food -> fishfood()
            Topic.Leave -> chatPlayer(neutral, "Sorry, I'm not interested.")
        }
    }

    private suspend fun Dialogue.fishForBowl() {
        chatPlayer(quiz, "Can I get a fish for this bowl?")
        if (BOWL_WITH_SEAWEED !in player.inv) {
            chatNpc(neutral, "Sorry, you need to put some seaweed into the bowl first.")
            chatPlayer(quiz, "Seaweed?")
            chatNpc(
                happy,
                "Yes, the fish seem to like it. Come and see me when you have put some in the bowl.",
            )
            return
        }
        chatNpc(happy, "Yes you can!")
        chatNpc(
            happy,
            "I can see that you have a nicely filled fishbowl there to use, and you can catch a " +
                "fish from my aquarium if you want.",
        )
        chatNpc(
            happy,
            "You will need a special net to do this though, and I sell them for $NET_PRICE gold.",
        )
        if (!choice2("I'll take it!", true, "No thanks, later maybe.", false)) {
            chatPlayer(neutral, "No thanks, later maybe.")
            return
        }
        chatPlayer(happy, "I'll take it!")
        if (player.inv.count("obj.coins") < NET_PRICE) {
            chatNpc(
                neutral,
                "Well, I'll be happy to give you the net once you have the cash, but not before!",
            )
            return
        }
        if (!player.invExchange(mapOf("obj.coins" to NET_PRICE), TINY_NET)) {
            access.mes("You don't have enough inventory space.")
            return
        }
        chatNpc(happy, "Here you go!")
    }

    private suspend fun Dialogue.fishfood() {
        chatPlayer(quiz, "Do you have any fishfood?")
        chatNpc(
            sad,
            "Sorry, I'm all out. I used up the last of it feeding the fish in the aquarium.",
        )
        chatNpc(
            neutral,
            "I have some empty boxes though, they have the ingredients written on the back. I'm " +
                "sure if you pick up a pestle and mortar you will be able to make your own.",
        )
        if (access.invAdd(player.inv, EMPTY_BOX).failure) {
            access.mes("You don't have enough inventory space.")
            return
        }
        chatNpc(happy, "Here. I can hardly charge you for an empty box.")
    }

    private suspend fun ProtectedAccess.useOnAquarium(used: ItemServerType) {
        if (used.gameval == TINY_NET || used.gameval == BOWL_WITH_SEAWEED) {
            fish()
        } else {
            mes("Nothing interesting happens.")
        }
    }

    private suspend fun ProtectedAccess.fish() {
        arriveDelay()
        if (TINY_NET !in player.inv) {
            mes("You need a tiny net to catch these fish.")
            return
        }
        if (BOWL_WITH_SEAWEED !in player.inv) {
            mes("You need a fishbowl filled with water and seaweed to put a fish in.")
            return
        }
        anim("seq.human_smallnet")
        delay(FISHING_TICKS)
        resetAnim()
        if (player.invExchange(mapOf(BOWL_WITH_SEAWEED to 1), FISH[random.of(0, FISH.lastIndex)])) {
            mes("You catch a tiny fish and put it in your fishbowl.")
        }
    }

    private enum class Topic {
        Shop,
        Fish,
        Food,
        Leave,
    }

    private companion object {
        const val HARRY = "npc.harry"
        const val AQUARIUM = "loc.aquarium"
        const val BOWL_OF_WATER = "obj.fishbowl_water"
        const val BOWL_WITH_SEAWEED = "obj.fishbowl_water_weed"
        const val TINY_NET = "obj.tiny_net"
        const val EMPTY_BOX = "obj.empty_fishfood_box"
        const val NET_PRICE = 10
        const val FISHING_TICKS = 3
        val FISH = listOf("obj.fishbowl_bluefish", "obj.fishbowl_greenfish", "obj.fishbowl_spinefish")
    }
}
