package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerShopEvents
import org.rsmod.api.player.ironman.isAnyIronman
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.shops.Shops
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MartinThwaitScript
@Inject
constructor(private val shops: Shops, private val objRepo: ObjRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(MARTIN) { startDialogue(it.npc) { talk() } }
        onOpNpc3(MARTIN) { startDialogue(it.npc) { trade() } }
        onEvent<PlayerShopEvents.Bought> { giveHood(player, item.internalName, count) }
    }

    private suspend fun Dialogue.talk() {
        chatNpc(
            neutral,
            "You know it's sometimes funny how things work out, I lose some gold but find an " +
                "item, or I lose an item and find some gold... no-one ever knows what's gone " +
                "where ya know.",
        )
        val topic =
            choice3(FOUND, Topic.Trade, ABOUT_CAPE, Topic.Cape, GOODBYE, Topic.Goodbye)
        when (topic) {
            Topic.Trade -> {
                chatPlayer(quiz, FOUND)
                trade()
            }
            Topic.Cape -> aboutCape()
            Topic.Goodbye -> chatPlayer(neutral, GOODBYE)
        }
    }

    private suspend fun Dialogue.aboutCape() {
        chatPlayer(quiz, ABOUT_CAPE)
        chatNpc(
            happy,
            "Certainly! Skillcapes are a symbol of achievement. Only people who have mastered a " +
                "skill and reached level 99 can get their hands on them and gain the benefits " +
                "they carry.",
        )
        chatNpc(
            happy,
            "The Cape of Thieving provides a nice boost to your chances of pickpocketing when " +
                "worn. Is there anything else I can help you with?",
        )
        if (choice2("Have you found anything recently?", true, "No thank you.", false)) {
            chatPlayer(quiz, "Have you found anything recently?")
            trade()
        } else {
            chatPlayer(neutral, "No thank you.")
        }
    }

    private suspend fun Dialogue.trade() {
        val thieving = player.statBase(THIEVING)
        when {
            thieving < LEVEL -> chatNpc(neutral, refusal("Thieving"))
            thieving < MASTERY && player.statBase(AGILITY) < LEVEL ->
                chatNpc(neutral, refusal("Agility"))
            else ->
                shops.open(
                    player = player,
                    title = "Martin Thwait's Lost and Found.",
                    shopInv = player.stock(),
                    buyPercentage = BUY_PERCENTAGE,
                    sellPercentage = SELL_PERCENTAGE,
                    changePercentage = CHANGE_PERCENTAGE,
                )
        }
    }

    private fun refusal(skill: String): String =
        "Sorry, mate. Train up your $skill skill to at least $LEVEL and I might be able to help " +
            "you out."

    private fun Player.stock(): String =
        when {
            statBase(THIEVING) >= MASTERY && masteredSkills() > 1 -> TRIMMED_CAPE_STOCK
            statBase(THIEVING) >= MASTERY -> CAPE_STOCK
            isAnyIronman -> "inv.roguesden_shop_iron"
            else -> "inv.roguesden_shop"
        }

    private fun Player.masteredSkills(): Int =
        ServerCacheManager.getStats().keys.count { id ->
            statBase(RSCM.getReverseMapping(RSCMType.STAT, id)) >= MASTERY
        }

    /** The hood comes free with the cape. */
    private fun giveHood(player: Player, bought: String, count: Int) {
        if (bought in CAPES) {
            player.invAddOrDrop(objRepo, "obj.skillcape_thieving_hood", count)
        }
    }

    private enum class Topic {
        Trade,
        Cape,
        Goodbye,
    }

    private companion object {
        const val MARTIN = "npc.roguesden_trader"
        const val CAPE_STOCK = "inv.roguesden_shop_skillcape"
        const val TRIMMED_CAPE_STOCK = "inv.roguesden_shop_skillcape_trimmed"
        const val FOUND = "Yeah I know what you mean, found anything recently?"
        const val ABOUT_CAPE = "Can you tell me about your cape?"
        const val GOODBYE = "Okay... I'll be going now."
        const val LEVEL = 50
        const val MASTERY = 99
        const val SELL_PERCENTAGE = 100.0
        const val BUY_PERCENTAGE = 60.0
        const val CHANGE_PERCENTAGE = 2.0
        val CAPES = setOf("obj.skillcape_thieving", "obj.skillcape_thieving_trimmed")
    }
}
