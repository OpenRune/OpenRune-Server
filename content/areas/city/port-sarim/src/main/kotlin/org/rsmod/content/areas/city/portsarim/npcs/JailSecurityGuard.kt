package org.rsmod.content.areas.city.portsarim.npcs

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class JailSecurityGuard : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.sos_guard") { startDialogue(it.npc) { securityGuard() } }
    }

    private suspend fun Dialogue.securityGuard() {
        chatNpc(quiz, "What brings you here?")
        while (true) {
            val topics = buildList {
                add("Who are you?" to Topic.Who)
                if (SECURITY_BOOK !in player.inv) {
                    add("If you're a security guard, let's talk about security." to Topic.Security)
                }
                add("I'll be off now." to Topic.Leave)
            }
            when (menu(topics)) {
                Topic.Who -> introduce()
                Topic.Security -> talkSecurity()
                Topic.Leave -> return chatPlayer(neutral, "I'll be off now.")
            }
        }
    }

    private suspend fun Dialogue.introduce() {
        chatPlayer(quiz, "Who are you?")
        chatNpc(
            neutral,
            "I'm a security guard. Long ago I used to wander the world, teaching people how to " +
                "protect themselves from security threats, and giving out books of advice.",
        )
        chatNpc(
            sad,
            "I've retired now. They tell me there's some flashy poser in a vampyre outfit doing " +
                "my old job now, and even giving out prizes to people he thinks are worthy!",
        )
    }

    private suspend fun Dialogue.talkSecurity() {
        chatPlayer(happy, "If you're a security guard, let's talk about security.")
        chatNpc(happy, "It's nice to meet someone who takes this stuff seriously!")
        chatNpc(
            neutral,
            "Never tell anyone your password, and next time you visit a bank, talk to a banker " +
                "and ask to check your PIN settings.",
        )
        if (access.invAdd(player.inv, SECURITY_BOOK).failure) {
            access.mes("You don't have enough inventory space.")
            return
        }
        chatNpc(happy, "Here's a security book for you.")
    }

    private enum class Topic {
        Who,
        Security,
        Leave,
    }

    private companion object {
        const val SECURITY_BOOK = "obj.sos_security_book"
    }
}
