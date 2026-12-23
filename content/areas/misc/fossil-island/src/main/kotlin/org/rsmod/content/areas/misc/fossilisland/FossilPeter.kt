package org.rsmod.content.areas.misc.fossilisland

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.fossilsBlocked by boolVarBit("varbit.fossil_drop_blocked")
private var Player.rareFossilsBlocked by boolVarBit("varbit.fossil_drop_rare_blocked")

/** Peter rewards the to-do list of the Museum Camp and can keep fossils from dropping. */
class FossilPeter : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.fossil_panner") { talk(it.npc) }
        onOpNpc3("npc.fossil_panner") { toggleDrops(it.npc) }
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) =
        startDialogue(npc) {
            if (choice2("Talk about the island camp.", true, "Talk about fossils.", false)) {
                talkAboutCamp()
            } else {
                talkAboutFossils()
            }
        }

    private suspend fun Dialogue.talkAboutCamp() {
        chatPlayer(quiz, "What can I do around here?")
        val finished =
            IslandTaskSection.entries.firstOrNull {
                it.isComplete(player) && player.vars[it.rewardedVarbit] == 0
            }
        if (finished == null) {
            pointAtNoticeBoard()
        } else {
            reward(finished)
        }
    }

    private suspend fun Dialogue.pointAtNoticeBoard() {
        try {
            mesboxNp(" ")
            delay(1)
            access.camMoveTo(CAMERA, 500, 232, 100)
            access.camLookAt(NOTICE_BOARD, 100, 232, 100)
            chatNpc(
                happy,
                "There's a list pinned up on the camp notice board, near the toilet. Have a look " +
                    "there for useful things you could do. I've got some rewards if you do them all!",
            )
        } finally {
            access.camReset()
        }
        chatPlayer(neutral, "I see. Thank you.")
    }

    /** UNVERIFIED: the talk is the wiki's, shortened; it knows of no lines for the other sections. */
    private suspend fun Dialogue.reward(section: IslandTaskSection) {
        if (section == IslandTaskSection.MuseumCamp) {
            chatNpc(happy, "I see you've finished building the camp for us.")
            chatPlayer(happy, "All in a day's work!")
        }
        if (!access.giveReward(section)) {
            access.mes("You don't have enough inventory space.")
            return
        }
        objbox(section.reward, "Peter hands you 5 unidentified fossils.")
        chatPlayer(happy, "Thanks!")
    }

    internal fun ProtectedAccess.giveReward(section: IslandTaskSection): Boolean {
        if (vars[section.rewardedVarbit] != 0 || invAdd(inv, section.reward, REWARD).failure) {
            return false
        }
        vars[section.rewardedVarbit] = 1
        return true
    }

    private suspend fun Dialogue.talkAboutFossils() {
        chatPlayer(quiz, "Can I talk to you for a moment about the fossils I find on this island?")
        chatNpc(neutral, "Sure, would you like to talk about?<br>Normal or rare fossils?")
        val rare =
            choice2(
                "Let's talk about rare ones.",
                true,
                "Let's talk about normal ones.",
                false,
                title = "Ask about rare or normal fossils?",
            )
        if (rare) {
            chatPlayer(neutral, "Let's talk about rare fossils, if that's okay.")
            if (player.rareFossilsBlocked) allowRare() else blockRare()
        } else {
            chatPlayer(neutral, "Let's talk about normal fossils, if that's okay.")
            if (player.fossilsBlocked) allowNormal() else blockNormal()
        }
    }

    private suspend fun Dialogue.blockRare() {
        chatNpc(happy, "Oh definitely! Did you find a new type of fossil?!")
        chatPlayer(
            neutral,
            "Not quite...<br>I'd like you to stop rare fossils showing up on the island.",
        )
        chatNpc(sad, "Oh..., I can do that for you, if you really want me to.")
        if (!isSure("Actually, I've changed my mind.")) {
            chatPlayer(neutral, "Actually, I've changed my mind, I'll keep collecting them.")
            chatNpc(
                happy,
                "Oh wonderful! Rare fossils are so hard to find, I'd hate for you to miss out on one.",
            )
            return
        }
        chatPlayer(neutral, "Yes I'm sure.")
        player.rareFossilsBlocked = true
        chatNpc(
            sad,
            "So be it, I'll spread the word, rare fossils won't drop for you anymore.<br>Come back " +
                "to me if you change your mind.",
        )
    }

    private suspend fun Dialogue.allowRare() {
        chatNpc(
            neutral,
            "So you've changed your mind then? I knew you would, who can resists the hidden " +
                "knowledge found in rare fossils?",
        )
        chatPlayer(neutral, "Yes I know, can you just do it for me.")
        chatNpc(quiz, "If that's what you really want.")
        if (!isSure("Nevermind")) {
            chatPlayer(neutral, "Eh, nevermind.")
            chatNpc(neutral, "Fine, just let me know if you actually change your mind.")
            return
        }
        chatPlayer(neutral, "Yes I'm sure.")
        player.rareFossilsBlocked = false
        chatNpc(
            happy,
            "Of course you are! I'll get the word out and you'll start to see rare fossils drop " +
                "again.",
        )
    }

    private suspend fun Dialogue.blockNormal() {
        chatNpc(happy, "Of course, I'm always up for an exciting discussion about fossils.")
        chatPlayer(
            neutral,
            "Is it possible that you could stop normal fossils being given to me on the island.",
        )
        chatNpc(quiz, "...<br>Why would you want that?")
        chatPlayer(
            neutral,
            "I've found every fossil I want and well, I'm just not interested in them anymore.",
        )
        chatNpc(sad, "Oh...<br>I guess can see what I can do,<br>Only if you're sure of course.")
        if (!isSure("Actually, I've changed my mind.")) {
            chatPlayer(neutral, "Actually, I've changed my mind, I'll keep collecting them.")
            chatNpc(
                happy,
                "Really?! That's fantastic! Fossils are so much fun, you'd be missing out!",
            )
            return
        }
        chatPlayer(neutral, "Yes I'm sure.")
        player.fossilsBlocked = true
        chatNpc(
            sad,
            "Fine... I'll spread the word, you won't see fossils dropped on the island anymore..." +
                "<br>Come back to me if you change your mind.",
        )
    }

    private suspend fun Dialogue.allowNormal() {
        chatNpc(
            sad,
            "Oh yes... I remember, you asked me to stop fossils dropping for you on the island.",
        )
        chatPlayer(neutral, "Yes, well, I need you to let them drop again.")
        chatNpc(quiz, "Really?<br>Are you sure?")
        if (!isSure("Nevermind")) {
            chatPlayer(neutral, "Eh, nevermind.")
            chatNpc(sad, "Okay... let me know if you actually change your mind.")
            return
        }
        chatPlayer(neutral, "Yes I'm sure.")
        player.fossilsBlocked = false
        chatNpc(
            happy,
            "Of course you are! I'll get the word out and you'll start to see fossils drop again.",
        )
    }

    private suspend fun Dialogue.isSure(no: String): Boolean =
        choice2("Yes I'm sure.", true, no, false)

    private suspend fun ProtectedAccess.toggleDrops(npc: Npc) =
        startDialogue(npc) {
            val rare =
                choice2(
                    "Rare.",
                    true,
                    "Normal.",
                    false,
                    title = "Toggle rare or normal fossils?",
                )
            if (rare) {
                player.rareFossilsBlocked = !player.rareFossilsBlocked
                if (player.rareFossilsBlocked) {
                    chatNpc(
                        sad,
                        "That has been done, rare fossils won't drop for you anymore.<br>Come back " +
                            "to me if you change your mind.",
                    )
                } else {
                    chatNpc(
                        happy,
                        "Excellent, you'll start to see rare fossils showing up on the island again.",
                    )
                }
                return@startDialogue
            }
            player.fossilsBlocked = !player.fossilsBlocked
            if (player.fossilsBlocked) {
                chatNpc(
                    sad,
                    "Fine, regular fossils won't drop for you anymore.<br>Come back to me if you " +
                        "change your mind.",
                )
            } else {
                chatNpc(happy, "Great! You'll start to see fossils showing up on the island again.")
            }
        }

    private companion object {
        const val REWARD = 5
        val CAMERA = CoordGrid(3720, 3811, 0)
        val NOTICE_BOARD = CoordGrid(3723, 3815, 0)
    }
}
