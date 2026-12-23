package org.rsmod.content.areas.city.rellekka.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.shops.Shops
import org.rsmod.content.areas.city.falador.npcs.Makeover
import org.rsmod.content.areas.city.falador.npcs.MakeoverType
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Yrsa @Inject constructor(private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(YRSA) { startDialogue(it.npc) { yrsa(it.npc) } }
        onOpNpc3(YRSA) { openShop(it.npc) }
        onOpNpc4(YRSA) { openShoes() }
    }

    private fun ProtectedAccess.openShop(npc: Npc) {
        if (!isFremennik()) {
            mes("Only Fremenniks may buy clothes here.")
            return
        }
        shops.open(player, npc, "Yrsa's Accoutrements", "inv.viking_clothes_shop")
    }

    private fun ProtectedAccess.openShoes() {
        if (!isFremennik()) {
            mes("Only Fremenniks may change their shoes here.")
            return
        }
        with(Makeover) { showMakeover(MakeoverType.Shoes) }
    }

    private suspend fun Dialogue.yrsa(npc: Npc) {
        if (!access.isFremennik()) {
            chatPlayer(happy, "Hello!")
            chatNpc(sad, "I'm sorry outerlander, I cannot sell you any clothes. Our customs forbid it.")
            return
        }
        chatNpc(
            happy,
            "Hi. You wanted to buy some clothes? Or did you want to makeover your shoes?",
        )
        if (choice2("I'd like to buy some clothes", true, "I'd like to change my shoes", false)) {
            access.openShop(npc)
            return
        }
        chatNpc(
            happy,
            "It's free to change your shoes here. You can choose a colour as well as a style, " +
                "since I'm also stocking boots imported from the elven lands.",
        )
        chatNpc(happy, MakeoverType.Shoes.brochure)
        access.openShoes()
    }

    private fun ProtectedAccess.isFremennik(): Boolean =
        QuestRequirements.hasCompleted(player, "quest_fremenniktrials")

    private companion object {
        const val YRSA = "npc.viking_clothing_shopkeeper"
    }
}
