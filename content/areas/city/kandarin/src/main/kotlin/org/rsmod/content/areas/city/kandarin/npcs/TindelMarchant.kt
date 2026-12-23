package org.rsmod.content.areas.city.kandarin.npcs

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.invConsume
import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TindelMarchant : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(TINDEL) { startDialogue(it.npc) { tindel() } }
        onOpNpc3(TINDEL) { startDialogue(it.npc) { identify() } }
        onOpNpcU(TINDEL) {
            if (it.objType.gameval == RUSTY_SWORD) {
                startDialogue(it.npc) { identify() }
            } else {
                mes("Nothing interesting happens.")
            }
        }
    }

    private suspend fun Dialogue.tindel() {
        chatNpc(happy, "Hello there! Welcome to my special antiques boutique.")
        while (true) {
            val topic =
                menu(
                    "What do you do here?" to Topic.Job,
                    "What's involved?" to Topic.Cost,
                    "What do I get from this?" to Topic.Reward,
                    "Ok, I'll give it a go!" to Topic.Identify,
                    "Ok, thanks." to Topic.Leave,
                )
            when (topic) {
                Topic.Job -> explainJob()
                Topic.Cost -> explainCost()
                Topic.Reward -> explainReward()
                Topic.Identify -> {
                    chatPlayer(happy, "Ok, I'll give it a go!")
                    return identify()
                }
                Topic.Leave -> return chatPlayer(neutral, "Ok, thanks.")
            }
        }
    }

    private suspend fun Dialogue.explainJob() {
        chatPlayer(quiz, "What do you do here?")
        chatNpc(
            happy,
            "I'm a specialist at identifying rare and antique weapons, specifically swords, but " +
                "I plan to branch out. If you have any old and rusty weapons that you want me to " +
                "check out, just show them to me, pay me $FEE Gold and",
        )
        chatNpc(happy, "I'll see if you have an antique on your hands.")
    }

    private suspend fun Dialogue.explainCost() {
        chatPlayer(quiz, "What's involved?")
        chatNpc(
            neutral,
            "Well, pay me $FEE Gold and I'll see if any rusty swords that you've found are " +
                "actually worth anything. If it's an antique item though, I reserve the right to " +
                "purchase it immediately for my own personal collection.",
        )
    }

    private suspend fun Dialogue.explainReward() {
        chatPlayer(quiz, "What do I get from this?")
        chatNpc(
            neutral,
            "If I can reclaim the sword with my own specialist skills, I'll return it to you in " +
                "peak condition. If it's an antique, I'll just give you what I think it's worth " +
                "and I generally pay quite well.",
        )
    }

    private suspend fun Dialogue.identify() {
        if (RUSTY_SWORD !in player.inv) {
            chatNpc(
                neutral,
                "Sorry my friend, but you don't seem to have any swords that need to be identified.",
            )
            return
        }
        if (player.inv.count(COINS) < FEE) {
            chatNpc(
                neutral,
                "Sorry my friend, but you don't seem to have enough money to cover my fee!",
            )
            return
        }
        doubleobjbox(RUSTY_SWORD, COINS, "You hand Tindel $FEE coins plus the rusty sword.")
        val find = roll()
        val offer = access.random.of(MIN_OFFER, MAX_OFFER)
        if (!settle(player, find, offer)) {
            return
        }
        access.publish(PlayerActivityEvent(player, "sword_identified"))
        when (find) {
            Find.Antique -> {
                chatNpc(
                    happy,
                    "Wow! The item you gave me was a very rare antique. It's of no real use " +
                        "as a weapon, but hey, it's worth some money!",
                )
                objbox(COINS, "Tindel gives you $offer coins.")
                chatNpc(happy, "That's a fair price for the item! I'll add it to my collection!")
            }
            Find.Junk ->
                chatNpc(
                    sad,
                    "Sorry my friend, but the item wasn't worth anything. I've disposed of it " +
                        "for you.",
                )
            is Find.Sword -> {
                chatNpc(happy, "There you go my friend, it turned out to be ${find.name}.")
                objbox(find.obj, "Tindel gives you ${find.name}.")
            }
        }
    }

    private fun Dialogue.roll(): Find {
        var roll = access.random.of(1, FINDS.sumOf { it.second })
        return FINDS.first { (_, weight) ->
                roll -= weight
                roll <= 0
            }
            .first
    }

    internal sealed interface Find {
        data object Antique : Find

        data object Junk : Find

        data class Sword(val obj: String, val name: String) : Find
    }

    private enum class Topic {
        Job,
        Cost,
        Reward,
        Identify,
        Leave,
    }

    internal companion object {
        const val TINDEL = "npc.tindel_marchant"
        const val RUSTY_SWORD = "obj.digsitesword"
        const val COINS = "obj.coins"
        const val FEE = 100
        const val MIN_OFFER = 1500
        const val MAX_OFFER = 1999

        fun settle(player: Player, find: Find, offer: Int): Boolean {
            val handedOver = mapOf(RUSTY_SWORD to 1, COINS to FEE)
            return when (find) {
                Find.Antique -> player.invExchange(handedOver, COINS, offer)
                Find.Junk -> {
                    val costs = handedOver.map { InvCost(it.key.asRSCM(RSCMType.OBJ), it.value) }
                    player.invConsume(player.inv, costs).success
                }
                is Find.Sword -> player.invExchange(handedOver, find.obj)
            }
        }

        val FINDS: List<Pair<Find, Int>> =
            listOf(
                Find.Sword("obj.iron_longsword", "a long sword") to 37,
                Find.Sword("obj.iron_sword", "an iron shortsword") to 20,
                Find.Sword("obj.bronze_sword", "a bronze shortsword") to 17,
                Find.Sword("obj.bronze_longsword", "a bronze long sword") to 7,
                Find.Sword("obj.steel_sword", "a steel shortsword") to 6,
                Find.Sword("obj.steel_longsword", "a steel long sword") to 4,
                Find.Sword("obj.black_sword", "a black shortsword") to 3,
                Find.Sword("obj.black_longsword", "a black longsword") to 2,
                Find.Sword("obj.mithril_sword", "a mithril shortsword") to 1,
                Find.Sword("obj.mithril_longsword", "a mithril long sword") to 1,
                Find.Antique to 1,
                Find.Junk to 1,
            )
    }
}
