package org.rsmod.content.bosses.yama

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class YamaThrone @Inject internal constructor(private val fights: YamaFights) : PluginScript() {

    override fun ScriptContext.startup() {
        onOpNpc1(THRONE) { talk(it.npc) }
        onOpNpc3(THRONE) { challenge(it.npc) }
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) {
        var fight = false
        startDialogue(npc) {
            fight =
                when (player.yamaContract) {
                    CONTRACT_NONE -> firstMeeting()
                    CONTRACT_OFFERED -> afterBackingOut()
                    else -> afterwards()
                }
        }
        if (fight) fights.challenge(player, npc)
    }

    private suspend fun ProtectedAccess.challenge(npc: Npc) {
        if (player.yamaContract == CONTRACT_SIGNED) {
            fights.challenge(player, npc)
            return
        }
        startDialogue(npc) { challengeUnsigned() }
    }

    private suspend fun Dialogue.firstMeeting(): Boolean {
        val name = player.displayName
        chatNpc(
            neutral,
            "Ah... $name, welcome. I would offer you some water, but we don't get much of it down here.",
        )
        chatPlayer(neutral, "Thanks...")
        chatNpc(neutral, "I take it you have questions.")
        val pick =
            choice3(
                "You know why I'm here. Stop messing around.", 1,
                "I take it you have answers.", 2,
                "Yes, a few of them actually.", 3,
            )
        when (pick) {
            1 -> {
                chatNpc(
                    neutral,
                    "I do, but it is important that it is you who is asking for information, not " +
                        "me that is offering it.",
                )
                chatPlayer(neutral, "Okay... How are you still communicating with your followers?")
            }
            2 -> {
                chatPlayer(neutral, "I take it you have answers.")
                chatNpc(neutral, "I do, but I rarely share them umprompted.")
                chatPlayer(neutral, "Okay, how are you still communicating with your followers?")
            }
            else ->
                chatPlayer(
                    neutral,
                    "Yes, a few of them actually. How are you still communicating with your followers?",
                )
        }
        chatNpc(neutral, "Why, through my voice, of course.")
        chatPlayer(angry, "You know what I mean. How are you still communicating with your voice?")
        chatNpc(neutral, "The same way I always have.")
        chatPlayer(
            confused,
            "But the dark nullifier... I thought it was supposed to sever your connection.",
        )
        chatNpc(
            neutral,
            "Hmm... Yes, if anything could have done so, it would have been the power of the Dark " +
                "Altar.",
        )
        chatNpc(
            neutral,
            "However, when your opponents have only one angle of approach, it makes them so " +
                "predictable.",
        )
        chatPlayer(shocked, "You knew we would try to use it?")
        chatNpc(
            happy,
            "Yes. When I heard you would be hand delivering me a connection to the Dark Altar... " +
                "Why, I was overjoyed.",
        )
        chatPlayer(confused, "But... I remember planting it! The plan went off without a hitch!")
        chatNpc(neutral, "I do not doubt that you remember it that way.")
        chatPlayer(angry, "What did you do?!")
        chatNpc(
            neutral,
            "A simple transfiguration of the mind. My disciples granted you a memory of success. " +
                "A fitting payment for your gratious service.",
        )
        if (QuestRequirements.hasCompleted(player, ICTHLARINS_LITTLE_HELPER)) {
            chatPlayer(
                angry,
                "You modified my memory?! That's only the second time someone has done that to " +
                    "me, and I wasn't very happy about it then either!",
            )
        } else {
            chatPlayer(angry, "You modified my memory?!")
        }
        chatNpc(
            neutral,
            "Yes. And I have now answered five of your questions. I believe my generosity has " +
                "been both demonstrated and exhausted.",
        )
        chatPlayer(
            angry,
            "You call that gloating generosity? If you didn't want something from me, I wouldn't " +
                "still be down here. Get to the point.",
        )
        chatNpc(
            neutral,
            "Hmm... Perhaps you are more astute than I thought. Very well, there is something " +
                "that I want.",
        )
        chatPlayer(angry, "Well you won't be getting it from me!")
        chatNpc(
            neutral,
            "I am Yama. Every mortal desires something of mine. Ancient armaments? Hidden " +
                "knowledge? Or perhaps a taste of revenge...",
        )
        chatNpc(neutral, "These things could be yours.")
        chatNpc(
            neutral,
            "Face me in combat. If you win, you take it all. Armaments, knowledge, revenge.",
        )
        chatPlayer(quiz, "And if I lose?")
        chatNpc(neutral, "I take your soul. For all of eternity.")
        chatPlayer(neutral, "No thanks.")
        chatNpc(neutral, "I see. Perhaps we could lower the stakes then.")
        chatNpc(
            neutral,
            "I will face you in an inhibited form. I'll even allow you to bring an ally, provided " +
                "they have entered the same contract.",
        )
        chatNpc(
            neutral,
            "If you win, I will give you a chance to gain some of my treasures, and of course, you " +
                "will have sampled your revenge.",
        )
        chatPlayer(quiz, "And if I lose?")
        chatNpc(
            neutral,
            "When you take your final rest, I shall take your soul for a year. A drop in the " +
                "ocean compared to eternity.",
        )
        chatPlayer(quiz, "How can I know you'll keep your word?")
        chatNpc(
            neutral,
            "The same way I will know you shall keep yours. A binding contract. As luck would " +
                "have it, I had one of my scribes draft one up for just such an occasion.",
        )
        chatPlayer(neutral, "...Okay.")
        signContract()
        return false
    }

    private suspend fun Dialogue.afterBackingOut(): Boolean {
        chatNpc(
            neutral,
            "You are back. Excellent. I have little time for cowards. If you are ready, I will " +
                "retrieve the contract.",
        )
        signContract()
        return false
    }

    private suspend fun Dialogue.challengeUnsigned() {
        chatNpc(
            neutral,
            "Ah... Yes, let us not get bogged down in the minutiae. Before we start, a quick " +
                "contract. Nothing but a formality.",
        )
        signContract()
    }

    private suspend fun Dialogue.signContract() {
        chatNpc(neutral, "Sign right here.")
        if (player.yamaContract == CONTRACT_NONE) player.yamaContract = CONTRACT_OFFERED
        val sign = choice2("Yes.", true, "No.", false, title = "Sign the contract?")
        if (sign) {
            val sure = choice2("Yes.", true, "No.", false, title = CONFIRM_TITLE)
            if (sure) {
                player.yamaContract = CONTRACT_SIGNED
                chatNpc(
                    happy,
                    "Excellent... Challenge me when you are ready, ${player.displayName}. I very " +
                        "much look forward to it.",
                )
                return
            }
        }
        chatPlayer(worried, "I'm not sure I want to...")
        chatNpc(
            neutral,
            "Of course. There is no rush. Leave, with your tail tucked between your legs. If you " +
                "grow a spine and wish to fulfil your revenge, I will be waiting.",
        )
    }

    private suspend fun Dialogue.afterwards(): Boolean {
        chatNpc(neutral, "Welcome, ${player.displayName}. Have you come to challenge me?")
        val fight = choice2("Yes. Let's do this.", true, "No, I'd rather not.", false)
        if (fight) {
            chatPlayer(neutral, "Yes. Let's do this.")
            return true
        }
        chatPlayer(neutral, "No, I'd rather not.")
        chatNpc(neutral, "I see. Perhaps you are just here to waste my time then? Return when you are not.")
        return false
    }

    internal companion object {
        const val THRONE = "npc.yama_throne"
        private const val ICTHLARINS_LITTLE_HELPER = "quest_icthlarinslittlehelper"
        private const val CONFIRM_TITLE =
            "<col=ff0000>Are you sure?</col> A contract with Yama cannot be backed out of."

        private const val CONTRACT_NONE = 0
        private const val CONTRACT_OFFERED = 1
        private const val CONTRACT_SIGNED = 2
    }
}

private var Player.yamaContract by intVarp("varp.yama_contract")
