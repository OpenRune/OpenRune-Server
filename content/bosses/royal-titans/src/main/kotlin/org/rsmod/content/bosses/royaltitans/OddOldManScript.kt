package org.rsmod.content.bosses.royaltitans

import dev.openrune.ServerCacheManager
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.boolVarp
import org.rsmod.api.script.onOpNpcU
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.giantsoulIntroSeen by boolVarp("varp.royal_titans_giantsoul_intro")

class OddOldManScript : PluginScript() {
    private val exchange =
        GiantsoulAmuletExchange(
            unchargedName = GiantsoulAmuletRefs.UNCHARGED,
            chargedName = GiantsoulAmuletRefs.CHARGED,
            notedBonesName = GiantsoulAmuletRefs.NOTED_BIG_BONES,
        )

    override fun ScriptContext.startup() {
        for (npc in ODD_OLD_MAN_TYPES) {
            onOpNpcU(npc) { event ->
                val item = event.objType.internalName
                if (item != GiantsoulAmuletRefs.UNCHARGED && item != GiantsoulAmuletRefs.CHARGED) {
                    mes("Nothing interesting happens.")
                    return@onOpNpcU
                }
                startDialogue(event.npc) { exchangeAmulets() }
            }
        }
    }

    private suspend fun Dialogue.exchangeAmulets() {
        if (!player.giantsoulIntroSeen) {
            if (isRagAndBoneMan3Complete(player)) {
                introAfterQuest()
            } else {
                introBeforeQuest()
            }
            player.giantsoulIntroSeen = true
        }
        val inv = access.inv
        val owned = exchange.count(inv)
        if (owned <= 0) {
            return
        }
        if (owned == 1) {
            val itemName = singleAmuletName(inv)
            val confirmed =
                choice2(
                    "Yes",
                    true,
                    "No",
                    false,
                    title = "Exchange your $itemName for 30 big bones?",
                )
            if (!confirmed) {
                chatPlayer(neutral, "No thank you. maybe another time.")
                return
            }
            if (exchange.exchange(inv, 1)) {
                chatNpc(
                    neutral,
                    "Here's 30 big bones, come back if you find another amulet.",
                )
            }
            return
        }
        val requested =
            access
                .countDialog("How many amulets would you like to exchange?")
                .coerceIn(0, owned)
        if (requested <= 0) {
            return
        }
        if (exchange.exchange(inv, requested)) {
            chatNpc(
                neutral,
                "Here's ${requested * 30} big bones, come back if you find another amulet.",
            )
        }
    }

    private suspend fun Dialogue.introBeforeQuest() {
        chatPlayer(neutral, "Hello.")
        chatNpc(neutral, "Hello?")
        sack("Mumblemumble")
        chatPlayer(neutral, "I found this amulet. Do you know what it is?")
        chatNpc(
            neutral,
            "It doesn't look like anything I've seen in the past, I don't think I'll have a " +
                "use for it.",
        )
        sack("Ahem!")
        chatNpc(
            neutral,
            "Although actually, thinking about it, I can take it off your hands if you'd like?",
        )
        chatPlayer(
            neutral,
            "For free? I've helped the museum enough, do you have anything I could exchange it for?",
        )
        sack("Mumble")
        chatNpc(
            neutral,
            "I could give you 30 big bones per amulet, I've built up quite a collection recently.",
        )
    }

    private suspend fun Dialogue.introAfterQuest() {
        chatPlayer(neutral, "Hello.")
        chatNpc(neutral, "Hello?")
        chatPlayer(neutral, "I found this amulet. Do you know what it is?")
        chatNpc(
            neutral,
            "It doesn't look like anything I've seen in the past. I'm not sure if I'll have a " +
                "use for it... but I suppose I can take it off your hands if you'd like?",
        )
        chatPlayer(neutral, "For free? Do you have anything I could exchange it for?")
        chatNpc(
            neutral,
            "I could give you 30 big bones per amulet. It seems I've somehow built up quite a " +
                "collection of them.",
        )
    }

    private suspend fun Dialogue.sack(text: String) {
        chatNpcSpecific("Sack", ODD_OLD_MAN_VIS, shifty, text)
    }

    private fun isRagAndBoneMan3Complete(player: Player): Boolean =
        player.vars["varbit.rag_quest_3"] != 0

    private fun singleAmuletName(inv: Inventory): String {
        for (obj in inv) {
            if (obj == null) {
                continue
            }
            val name = ServerCacheManager.getItem(obj.id)?.name ?: continue
            if (name == UNCHARGED_NAME || name == CHARGED_NAME) {
                return name
            }
        }
        return UNCHARGED_NAME
    }

    private companion object {
        private const val UNCHARGED_NAME = "Giantsoul amulet (uncharged)"
        private const val CHARGED_NAME = "Giantsoul amulet"
        private const val ODD_OLD_MAN_VIS = "npc.rag_odd_old_man_vis"
        private val ODD_OLD_MAN_TYPES =
            listOf(
                "npc.rag_odd_old_man",
                "npc.rag_odd_old_man_vis",
                "npc.rag_odd_old_man_nosack",
                "npc.rag_odd_old_man_nosack_vis",
            )
    }
}
