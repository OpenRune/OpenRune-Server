package org.rsmod.content.travel.canoe.scripts

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.stat.woodcuttingLvl
import org.rsmod.api.player.worn.WornUnequipOp
import org.rsmod.api.player.worn.WornUnequipResult
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CanoeGuides @Inject constructor(private val unequipOp: WornUnequipOp) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.canoeing_hari") { startDialogue(it.npc) { hari() } }
        onOpNpc1("npc.canoeing_sigurd") { startDialogue(it.npc) { sigurd() } }
        onOpNpc1("npc.canoeing_marten") { startDialogue(it.npc) { marten() } }
        onOpNpc3("npc.canoeing_hari") { startDialogue(it.npc) { storeAxe() } }
        // UNVERIFIED: only Hari's Store-axe was recorded; the others are given the same lines.
        onOpNpc3("npc.canoeing_sigurd") { startDialogue(it.npc) { storeAxe() } }
        onOpNpc3("npc.canoeing_marten") { startDialogue(it.npc) { storeAxe() } }
        onOpNpc3("npc.canoeing_bill") { startDialogue(it.npc) { storeAxe() } }
        onOpNpc3("npc.canoeing_tarquin") { startDialogue(it.npc) { storeAxe() } }
    }

    private suspend fun Dialogue.hari() {
        chatPlayer(neutral, "Hello there.")
        chatNpc(neutral, "Hello.")
        when (guideMenu("Can you teach me about Canoeing?")) {
            Topic.Who -> hariIntroduction()
            Topic.Canoes -> hariLesson()
            Topic.Axe -> askToHoldAxe()
        }
    }

    private suspend fun Dialogue.hariIntroduction() {
        chatPlayer(neutral, "Who are you?")
        chatNpc(neutral, "My name is Hari.")
        chatPlayer(quiz, "And what are you doing here Hari?")
        chatNpc(neutral, "Like most people who come to Edgeville, I am here to seek adventure in the Wilderness.")
        chatNpc(neutral, "I found a secret underground river that will take me quite a long way north.")
        chatPlayer(quiz, "Underground river?  Where does it come out?")
        chatNpc(neutral, "It comes out in a pond located deep in the Wilderness.")
        chatNpc(neutral, "I had to find a very special type of canoe to get me up the river though, would you like to know more?")
        if (choice2("Yes", true, "No", false)) {
            hariLesson()
        } else {
            chatPlayer(neutral, "No thanks, not right now.")
        }
    }

    private suspend fun Dialogue.hariLesson() {
        chatPlayer(quiz, "Could you teach me about canoes?")
        chatNpc(neutral, "It's really quite simple to make. Just walk down to that tree on the bank and chop it down.")
        chatNpc(neutral, "When you have done that you can shape the log further with your axe to make a canoe.")
        if (!canMakeWaka()) {
            return
        }
        chatNpc(happy, "Your skills rival mine friend. You will certainly be able to build a Waka.")
        chatPlayer(quiz, "A Waka? What's that?")
        chatNpc(happy, "A Waka is an invention of my people, it's an incredible strong and fast canoe and will carry you safely to any destination on the river.")
        chatPlayer(quiz, "Any destination?")
        chatNpc(happy, "Yes, you can take a waka north through the underground portion of this river.")
        chatNpc(sad, "It will bring you out at a pond in the heart of the Wilderness. Be careful up there, many have lost more than their lives in that dark and twisted place.")
    }

    private suspend fun Dialogue.sigurd() {
        chatPlayer(neutral, "Hello there.")
        chatNpc(drunk, "Ha Ha! Hello!")
        when (guideMenu("Can you teach me about Canoeing?")) {
            Topic.Who -> sigurdIntroduction()
            Topic.Canoes -> sigurdLesson()
            Topic.Axe -> askToHoldAxe()
        }
    }

    private suspend fun Dialogue.sigurdIntroduction() {
        chatPlayer(neutral, "Who are you?")
        chatNpc(drunk, "I'm Sigurd the Great and Brainy.")
        chatPlayer(quiz, "Why do they call you the Great and Brainy?")
        chatNpc(drunk, "Because I invented the Log Canoe!")
        chatPlayer(quiz, "Log Canoe?")
        chatNpc(drunk, "Yeash! Me and my cousins were having a great party by the river when we decided to have a game of 'Smack The Tree'")
        chatPlayer(confused, "Smack the Tree?")
        chatNpc(drunk, "It's a game were you take it in turnsh shmacking a tree. First one to uproot the tree winsh!")
        chatNpc(drunk, "Anyway, I won the game with a flying tackle. The tree came loose and down the river bank I went, still holding the tree.")
        chatNpc(drunk, "I woke up a few hours later and found myself several miles down river. And thatsh how I invented the log canoe!")
        chatPlayer(laugh, "So you invented the 'Log Canoe' by falling into a river hugging a tree?")
        chatNpc(angry, "Well I refined the design from the original you know!")
        chatNpc(drunk, "I cut all the branches off to make it more comfortable. I could tell you how to if you like?")
        if (choice2("Yes", true, "No", false)) {
            sigurdLesson()
        } else {
            chatPlayer(neutral, "No thanks, not right now.")
        }
    }

    private suspend fun Dialogue.sigurdLesson() {
        chatPlayer(quiz, "Could you teach me about canoes?")
        chatNpc(drunk, "It's really quite simple. Just walk down to that tree on the bank and chop it down.")
        chatNpc(drunk, "Then take your axe to it and shape it how you like!")
        if (!canMakeWaka()) {
            return
        }
        chatNpc(drunk, "You look like you know your way around a tree, you can make a Waka canoe.")
        chatPlayer(quiz, "What's a Waka?")
        chatNpc(drunk, "I've only ever seen Hari using them. People say he's found a way to canoe the river underground and into the Wilderness")
        chatNpc(drunk, "Hari hangs around up near Edgeville")
        chatNpc(happy, "He's a nice bloke.")
    }

    private suspend fun Dialogue.marten() {
        chatPlayer(neutral, "Hello there.")
        chatNpc(angry, "Aye? Who's that, what do you want?")
        when (guideMenu("Can you teach me about canoes?")) {
            Topic.Who -> martenIntroduction()
            Topic.Canoes -> martenLesson()
            Topic.Axe -> askToHoldAxe()
        }
    }

    private suspend fun Dialogue.martenIntroduction() {
        chatPlayer(neutral, "Who are you?")
        chatNpc(angry, "Marten.")
        chatPlayer(quiz, "Oh, straight to the point.")
        chatNpc(angry, "I got betta' things to do than waste my time talkin' to you.")
        chatPlayer(angry, "You're rather rude aren't you?")
        chatNpc(angry, "Fine, wanna know more 'bout canoes?")
        if (choice2("Yes", true, "No", false)) {
            martenLesson()
        } else {
            chatPlayer(neutral, "No thanks, not from you at least.")
            chatNpc(angry, "Then get out of here and stop botherin' me.")
        }
    }

    private suspend fun Dialogue.martenLesson() {
        chatPlayer(quiz, "Could you teach me about canoes?")
        chatNpc(angry, "It's not 'ard mate, you just gotta chop that tree o'er there down.")
        chatNpc(angry, "Then cut it down into a canoe. So simple a gobbo could do it.")
        if (!canMakeWaka()) {
            return
        }
        chatNpc(shocked, "Well bless me axe, you're almost as good a woodchopper as meself! You'll have no issue craftin' the best of the best, the waka canoe.")
        chatNpc(happy, "One of those beauties can take you up further in the Wilderness. Beautiful place that.")
        chatPlayer(happy, "Great, thank you.")
    }

    private suspend fun Dialogue.guideMenu(askAboutCanoes: String): Topic =
        choice3(
            "Who are you?", Topic.Who,
            askAboutCanoes, Topic.Canoes,
            "Can you hold onto my axe?", Topic.Axe,
        )

    // UNVERIFIED: the lessons were only recorded with a level that allows a waka, so below it they
    // stop after the lines every level shares.
    private fun Dialogue.canMakeWaka(): Boolean {
        val waka = checkNotNull(ServerCacheManager.getObject(Canoe.Waka.loc))
        return player.woodcuttingLvl >= access.lcParam(waka, params.levelrequire)
    }

    private suspend fun Dialogue.storeAxe() {
        when {
            !player.canoeAxe.isEmpty() -> returnAxe()
            takeAxe() -> chatNpc(happy, "I'll hold onto that axe for you.")
            else -> refuseWithoutAxe()
        }
    }

    private suspend fun Dialogue.askToHoldAxe() {
        if (!player.canoeAxe.isEmpty()) {
            chatNpc(neutral, "I already have you're axe, would you like it back?")
            if (choice2("Yes.", true, "No.", false)) {
                chatPlayer(neutral, "Yes, I would like my axe back.")
                returnAxe()
            } else {
                chatPlayer(neutral, "No, hold onto it for me.")
            }
            return
        }
        chatPlayer(quiz, "Can you hold onto my axe?")
        if (takeAxe()) {
            chatNpc(happy, "I sure can, you can even use the axe to make a canoe while I hold onto it for you.")
        } else {
            refuseWithoutAxe()
        }
    }

    private suspend fun Dialogue.refuseWithoutAxe() {
        chatNpc(sad, "You do not have an axe which you have the Woodcutting level to use, so I can't hold onto it for you.")
    }

    private suspend fun Dialogue.returnAxe() {
        val returned =
            access.invMoveFromSlot(from = player.canoeAxe, into = player.inv, fromSlot = 0).success
        if (returned) {
            chatNpc(happy, "Here's your axe.")
        } else {
            chatNpc(neutral, "You don't have any space to get your axe back.")
            mesbox("You need 1 free space to retrieve your axe.")
        }
    }

    private fun Dialogue.takeAxe(): Boolean {
        val axe = player.findAxe(player.worn, player.inv) ?: return false
        if (axe.inv === player.worn) {
            val result = unequipOp.unequip(player, axe.slot, player.worn, into = player.canoeAxe)
            return result is WornUnequipResult.Success
        }
        return access
            .invMoveFromSlot(from = player.inv, into = player.canoeAxe, fromSlot = axe.slot)
            .success
    }

    private enum class Topic {
        Who,
        Canoes,
        Axe,
    }
}
