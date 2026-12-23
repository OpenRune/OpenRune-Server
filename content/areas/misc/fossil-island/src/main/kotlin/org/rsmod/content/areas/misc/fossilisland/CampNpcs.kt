package org.rsmod.content.areas.misc.fossilisland

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** John in the Museum Camp and Irene at the mycelium pool. */
class CampNpcs : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.fossil_john") { talkToJohn(it.npc) }
        onOpNpc1("npc.fossil_john_camp") { listenToJohn(it.npc) }
        onOpNpc1("npc.fossil_chemist") { talkToIrene(it.npc) }
    }

    private suspend fun ProtectedAccess.listenToJohn(npc: Npc) =
        startDialogue(npc) {
            chatNpcNoAnim("ZzzzZzzZZzzZZzz.")
            chatPlayer(happy, "He's sleeping peacefully. Loudly, but peacefully.")
        }

    private suspend fun ProtectedAccess.talkToJohn(npc: Npc) =
        startDialogue(npc) {
            chatNpc(happy, "Hello there!")
            while (true) {
                when (
                    choice3(
                        "Who are you?",
                        1,
                        "What is going on here?",
                        2,
                        "What should I do?",
                        3,
                    )
                ) {
                    1 -> johnHimself()
                    2 -> johnCamp()
                    3 -> johnAdvice()
                }
            }
        }

    private suspend fun Dialogue.johnHimself() {
        chatNpc(
            happy,
            "I'm John, I specialise in archaeology and there's some very interesting ruins in " +
                "this area.",
        )
        chatPlayer(quiz, "Is that like fossils and stuff?")
        chatNpc(
            sad,
            "Oh my word no. Archaeology is the study of sentient races history through study of " +
                "artefacts and ruins.",
        )
        chatPlayer(quiz, "Weren't fossils sentient?")
        chatNpc(confused, "Well... we have no proof to suggest such.")
    }

    private suspend fun Dialogue.johnCamp() {
        chatNpc(happy, "This is our base camp for exploration of this wonderful island.")
        chatPlayer(quiz, "Anything I can do to help?")
        chatNpc(
            happy,
            "No, no. You've already helped admirably. Our lives are much more comfortable thank you.",
        )
    }

    private suspend fun Dialogue.johnAdvice() {
        chatNpc(happy, "Explore! There's so much here we don't understand.")
        chatPlayer(quiz, "But where?")
        chatNpc(
            neutral,
            "I've heard there's a pretty spectacular structure up near the mountain, but I haven't " +
                "gone there yet.",
        )
    }

    private suspend fun ProtectedAccess.talkToIrene(npc: Npc) =
        startDialogue(npc) {
            chatPlayer(neutral, "Hello.")
            while (choice2("Who are you?", true, "What's this pool for?", false)) {
                chatNpc(happy, "Hello, my name is Irene. I'm a chemist.")
            }
            chatNpc(
                sad,
                "We're not entirely sure. I'm here to study it to find out just that.",
            )
            chatPlayer(quiz, "Have you tried....")
            while (true) {
                when (
                    choice3(
                        "Drinking it?",
                        1,
                        "Sampling it?",
                        2,
                        "Putting random things in it?",
                        3,
                        title = "Have you tried...",
                    )
                ) {
                    1 -> irenesMother()
                    2 -> irenesSamples()
                    3 -> irenesAccident()
                }
            }
        }

    private suspend fun Dialogue.irenesMother() {
        chatNpc(sad, "Well, someone drank it... that didn't turn out so well.")
        chatPlayer(shocked, "What happened? Who was it? Are they ok?")
        chatNpc(
            sad,
            "Well, she's still alive at the moment. It was my mum, Marie. She's a better chemist " +
                "than me, but she likes to do things practically. This time it didn't work out so " +
                "well for her. Lucky I was on hand to help.",
        )
        chatPlayer(sad, "I hope she recovers soon.")
        chatNpc(sad, "Me too.")
    }

    private suspend fun Dialogue.irenesSamples() {
        chatNpc(
            sad,
            "Ahh yes. Taking samples. We've tried all the methods we can think of, but it seems " +
                "to, well, change somehow.",
        )
        chatPlayer(quiz, "What changes?")
        chatNpc(
            neutral,
            "The substance. It's almost like taking a finger off a human and assuming it will stay " +
                "alive I guess. The sample sort of... goes inert once we take the sample from the " +
                "main body of the pool.",
        )
        chatPlayer(neutral, "How awkward.")
    }

    private suspend fun Dialogue.irenesAccident() {
        chatNpc(
            happy,
            "Yes, we've had a bit of progress there. We've tried adding in a lot of things with " +
                "varying results. The accident was the best though.",
        )
        mesbox("Irene looks embarrassed.")
        chatPlayer(quiz, "What happened?")
        chatNpc(
            sad,
            "Well, I slipped and dropped a fossilised leg bone from something in the pool. It... " +
                "well it kind of ate it away.",
        )
        chatPlayer(quiz, "Was there anything left?")
        chatNpc(
            neutral,
            "Oh yes, it was quite interesting. It's as if it restored some of the biological " +
                "content of the bone and stripped all the mineralisation of fosilisation away. The " +
                "bone was, rather floppy though. Like when you remove all the calcium and " +
                "phosphate from it.",
        )
        chatPlayer(quiz, "Have you tried putting calcium in the pool?")
        chatNpc(
            shocked,
            "Calcium and phosphate are highly reactive - you'd never find just those in any " +
                "quantity! You could maybe find some within minerals around this island that could " +
                "work.",
        )
    }
}
