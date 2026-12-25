package org.rsmod.content.bosses.cerberus

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.config.SlayerTaskCredit
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class KeyMaster @Inject constructor(private val lair: CerberusLair) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(KEY_MASTER) { startDialogue(it.npc) { warn(it.npc) } }
        onOpNpc3(KEY_MASTER) { startDialogue(it.npc) { listen(it.npc) } }
    }

    private suspend fun Dialogue.warn(npc: Npc) {
        chatNpc(quiz, "Who goes there? This is no place for a human. You need to leave.")
        when (choice3("Why?", 1, LISTEN, 2, "Okay, I'll leave.", 3)) {
            1 -> {
                chatPlayer(quiz, "Why?")
                chatNpc(angry, "The voices! The voices in my head!")
                when (choice2("Uh-oh! Tell me about those voices.", 1, LISTEN, 2)) {
                    1 -> voices(npc)
                    2 -> listen(npc)
                }
            }
            2 -> listen(npc)
            3 -> chatPlayer(neutral, "Okay, I'll leave.")
        }
    }

    private suspend fun Dialogue.listen(npc: Npc) {
        chatPlayer(quiz, LISTEN)
        val report =
            CerberusRoom.entries.joinToString("<br>") { room ->
                when (val count = lair.visitors(room)) {
                    0 -> "No adventurers are in the ${room.caveName} cave."
                    1 -> "One adventurer is in the ${room.caveName} cave."
                    else -> "$count adventurers are in the ${room.caveName} cave."
                }
            }
        access.chatNpc(npc, neutral, report, title = "Keeper of Keys")
    }

    // UNVERIFIED: where this older story joins the current dialogue, and its expressions.
    private suspend fun Dialogue.voices(npc: Npc) {
        chatPlayer(worried, "You're starting to scare me man...")
        chatNpc(
            angry,
            "I am no man! They changed me and cursed me to remain here...",
        )
        while (true) {
            when (
                choice4(
                    "What do you mean they changed you?", 1,
                    "What was the curse?", 2,
                    LISTEN, 3,
                    "Goodbye.", 4,
                )
            ) {
                1 -> changed()
                2 -> curse()
                3 -> return listen(npc)
                4 -> return chatPlayer(neutral, "Goodbye.")
            }
        }
    }

    private suspend fun Dialogue.changed() {
        chatPlayer(quiz, "What do you mean they changed you?")
        chatNpc(
            sad,
            "I was once a free man, powerful and wealthy. I owned several apothecaries across " +
                "Kourend and sold the tastiest potions in the land.",
        )
        chatPlayer(quiz, "What happened?")
        chatNpc(
            sad,
            "One of my greatest inventions, it was going so well. I spent days finding the right " +
                "herbs, I travelled across all of Kourend to find the most exotic weeds. Once I had " +
                "gathered them all, I put them in a potion and mixed in the final ingredient.",
        )
        chatPlayer(neutral, "Kourend? Interesting...")
        chatNpc(
            neutral,
            "Yes, yes... The potion tasted delicious but it was missing a tiny something so I added " +
                "Magic roots to the potion. It started to pulsate and glow! I took a sip and I felt " +
                "like a million gold! A few seconds later my eye sight began to blur, my brain was " +
                "throbbing. I fell and hit my head on my worktop, then it all went black.",
        )
        chatPlayer(quiz, "Ouch! But, you still haven't said who changed you?")
        chatNpc(angry, "Will you let me finish?")
        chatNpc(
            sad,
            "I woke up screaming in pain. Blue foam streaming out of my mouth, my eye sight worse " +
                "than before, the only things I could make out were 3 tall figures with green banners " +
                "- they were of the Arceuus Elders. They muttered to each other in Archaic Language " +
                "after trying to get up several times. I lost hope and stared at the sky. I had given " +
                "up when the tallest of the figures bent over and brought his face right to mine and " +
                "spoke very softly 'We can save you, but it will come at a cost'.",
        )
        chatPlayer(quiz, "So they saved you?")
        chatNpc(
            angry,
            "Yes of course they saved me but look at the cost! I have horns coming out of my head " +
                "and I'm still blind and stuck here... forever alone.",
        )
    }

    private suspend fun Dialogue.curse() {
        chatPlayer(quiz, "What was the curse?")
        chatNpc(
            sad,
            "I have been charged to stay here to prevent the Monstrosity from escaping. Those gates " +
                "and the winches that operate them are the only thing that stops it breaking free.",
        )
        chatPlayer(quiz, "What monstrosity? What's behind those gates?")
        chatNpc(neutral, "You really do not want to know. Leave this place human.")
        chatPlayer(
            neutral,
            "Hey now, I'm no wimp. What's to stop me from just turning the winch to open the gate " +
                "and going in?",
        )
        chatNpc(
            angry,
            "Me. And of course your quick demise at the mercy of Cerberus, guardian of the river of " +
                "souls.",
        )
        chatPlayer(neutral, "But I can do it!")
        chatNpc(
            neutral,
            "You are obviously passionate at trying. But only those with great skill at slaying " +
                "these types of beast may enter.",
        )
        if (isOnTask()) {
            chatPlayer(
                neutral,
                "I have been charged by the slayer masters to eliminate this type of threat.",
            )
            chatNpc(
                neutral,
                "Then you may pass... may your soul not end up consumed and forever condemned to the-",
            )
        }
        chatNpc(angry, "THE VOICES! AAAHHHHH! Leave this place human!")
    }

    private fun Dialogue.isOnTask(): Boolean {
        val cerberus = ServerCacheManager.getNpc(Cerberus.ATTACKING_NPC) ?: return false
        return SlayerTaskCredit.counts(cerberus, SlayerTaskCredit.taskKey(player))
    }

    private companion object {
        private const val KEY_MASTER = "npc.keeper_of_keys"
        private const val LISTEN = "Can you hear many other people around here?"
    }
}
