package org.rsmod.content.skills.hunter

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private enum class Request {
    Talisman,
    Amulet,
    Sigil,
    Leave,
}

private sealed interface Pick

private class Talisman(val obj: String, val name: String) : Pick

private enum class Page : Pick {
    Ninjas,
    Zombies,
    Gorillas,
}

class ZooknockScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.mm_zooknock_gs") { talk(it.npc) }
    }

    // UNVERIFIED: every expression in Zooknock's talk (guess; the wiki has the lines)
    private suspend fun ProtectedAccess.talk(npc: Npc) = startDialogue(npc) { requests() }

    private suspend fun Dialogue.requests() {
        chatNpc(neutral, "Good day, ${player.displayName}. What can I help you with?")
        while (answerRequest()) {
            chatNpc(neutral, "Is there anything else I can help you with, ${player.displayName}?")
        }
    }

    private suspend fun Dialogue.answerRequest(): Boolean {
        val request =
            choice4(
                "Monkey talisman.",
                Request.Talisman,
                "Monkeyspeak amulet.",
                Request.Amulet,
                "10th squad sigil.",
                Request.Sigil,
                "Just passing by.",
                Request.Leave,
            )
        return when (request) {
            Request.Talisman -> {
                chatPlayer(neutral, "I'd like a new monkey talisman...")
                chatNpc(
                    neutral,
                    "Not a problem, Awowogei has given us access to all the resources we need to create new " +
                        "talismans.",
                )
                chatNpc(quiz, "What type of talisman are you after then?")
                val talisman = pickTalisman()
                chatPlayer(neutral, "I'd like a ${talisman.name} talisman, please.")
                hand(talisman.obj, "Zooknock hands you the talisman.")
            }
            Request.Amulet -> {
                chatPlayer(neutral, "I'd like a monkeyspeak amulet...")
                hand("obj.mm_amulet_of_monkey_speak", "Zooknock hands you a new monkeyspeak amulet.")
            }
            Request.Sigil -> {
                chatPlayer(neutral, "I'd like a 10th squad sigil...")
                hand("obj.mm_sigil", "Zooknock hands you a new 10th squad sigil.")
            }
            Request.Leave -> {
                chatPlayer(neutral, "I was just passing by.")
                chatNpc(neutral, "Okay. Farewell, ${player.displayName}.")
                false
            }
        }
    }

    private suspend fun Dialogue.pickTalisman(): Talisman {
        var page = Page.Ninjas
        while (true) {
            when (val pick = pickFrom(page)) {
                is Talisman -> return pick
                is Page -> page = pick
            }
        }
    }

    private suspend fun Dialogue.pickFrom(page: Page): Pick =
        when (page) {
            Page.Ninjas ->
                choice4(
                    "Small ninja.",
                    Talisman("obj.mm_monkey_greegree_for_small_ninja_monkey", "small ninja"),
                    "Medium ninja.",
                    Talisman("obj.mm_monkey_greegree_for_medium_ninja_monkey", "medium ninja"),
                    "Large ninja.",
                    Talisman(MonkeyTrapScript.GREEGREE, "large ninja"),
                    "Next.",
                    Page.Zombies,
                )
            Page.Zombies ->
                choice4(
                    "Small zombie.",
                    Talisman("obj.mm_monkey_greegree_for_small_zombie_monkey", "small zombie"),
                    "Large zombie.",
                    Talisman("obj.mm_monkey_greegree_for_large_zombie_monkey", "large zombie"),
                    "Previous.",
                    Page.Ninjas,
                    "Next.",
                    Page.Gorillas,
                )
            Page.Gorillas ->
                choice4(
                    "Gorilla.",
                    Talisman("obj.mm_monkey_greegree_for_normal_gorilla", "gorilla"),
                    "Bearded gorilla.",
                    Talisman("obj.mm_monkey_greegree_for_bearded_gorilla", "bearded gorilla"),
                    "Karamjan monkey.",
                    Talisman("obj.mm_monkey_greegree_for_normal_monkey", "karamjan monkey"),
                    "Previous.",
                    Page.Zombies,
                )
        }

    private suspend fun Dialogue.hand(obj: String, line: String): Boolean {
        if (player.owns(obj)) {
            chatNpc(neutral, "You already have one of those, ${player.displayName}.")
            return false
        }
        if (access.invAdd(player.inv, obj).failure) {
            // UNVERIFIED: a full inventory is refused, and its wording (the line of other activities)
            player.mes("You don't have enough inventory space.")
            return false
        }
        objbox(obj, line)
        return true
    }

    // UNVERIFIED: one held in the hands counts too (guess; the wiki names the bank and the inventory)
    private fun Player.owns(obj: String): Boolean =
        obj in inv || obj in worn || obj in invMap.getOrPut("inv.bank")
}
