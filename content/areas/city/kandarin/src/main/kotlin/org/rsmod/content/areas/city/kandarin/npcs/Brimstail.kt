package org.rsmod.content.areas.city.kandarin.npcs

import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.runecrafting.essence.teleportToRuneEssenceMine
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Brimstail : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.gnome_brimstail_1op") { startDialogue(it.npc) { brimstail(teleports = false) } }
        onOpNpc1("npc.gnome_brimstail_2op") { startDialogue(it.npc) { brimstail(teleports = true) } }
        onOpNpc3("npc.gnome_brimstail_2op") { teleportToRuneEssenceMine(it.npc) }
        onOpLoc3("loc.eyeglo_singing_bowl") { singSaw() }
        onOpLocU("loc.eyeglo_singing_bowl", SAW_SEED) { singSaw() }
    }

    private suspend fun Dialogue.brimstail(teleports: Boolean) {
        chatNpc(happy, "Hello adventurer, what can I do for you?")
        val chatting =
            !teleports ||
                choice2(
                    "Hello, just wanted a chat.",
                    true,
                    "Can you teleport me to the Rune Essence Mine?",
                    false,
                )
        if (chatting) {
            chatPlayer(happy, "Hello, just wanted a chat.")
            chatNpc(happy, "It's always a pleasure to catch up with another mage!")
            returnSawSeed()
            return
        }
        chatPlayer(quiz, "Can you teleport me to the Rune Essence?")
        chatNpc(happy, "Okay. Hold onto your hat!")
        teleportToRuneEssenceMine()
    }

    private suspend fun Dialogue.returnSawSeed() {
        val owned = listOf(SAW_SEED, SAW).any { it in player.inv || it in access.bank }
        if (owned || !QuestRequirements.hasCompleted(player, "quest_eyesofglouphrie")) {
            return
        }
        chatNpc(
            quiz,
            "Oh, by the way, I found this odd thing lying around, does it belong to you?",
        )
        chatPlayer(happy, "Oh, yes - I was wondering where that had gone...")
        if (access.invAdd(player.inv, SAW_SEED).failure) {
            access.mes("You don't have enough inventory space.")
            return
        }
        objbox(SAW_SEED, "Brimstail gives you a small crystal seed.")
        chatNpc(neutral, "You should look after your things more carefully you know...")
    }

    private suspend fun ProtectedAccess.singSaw() {
        arriveDelay()
        if (SAW_SEED !in inv) {
            mes("You have no crystal seed that you know how to sing into shape.")
            return
        }
        anim("seq.eyeglo_singing_bowl_human")
        delay(SING_TICKS)
        if (player.invExchange(mapOf(SAW_SEED to 1), SAW)) {
            mes("The small seed grows into a crystal saw.")
            publish(PlayerActivityEvent(player, "crystal_saw"))
        }
    }

    private companion object {
        const val SAW_SEED = "obj.crystal_seed_old_small"
        const val SAW = "obj.eyeglo_crystal_saw"
        const val SING_TICKS = 4
    }
}
