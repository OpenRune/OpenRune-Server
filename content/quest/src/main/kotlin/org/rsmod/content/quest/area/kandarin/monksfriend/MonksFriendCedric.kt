package org.rsmod.content.quest.area.kandarin.monksfriend

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.monksfriend.MonksFriendItems.JUG_WATER
import org.rsmod.content.quest.area.kandarin.monksfriend.MonksFriendQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kandarin.monksfriend.MonksFriendQuest.Companion.STAGE_FIND_CEDRIC
import org.rsmod.content.quest.area.kandarin.monksfriend.MonksFriendQuest.Companion.STAGE_NEED_CART_HELP
import org.rsmod.content.quest.area.kandarin.monksfriend.MonksFriendQuest.Companion.STAGE_NEED_WATER
import org.rsmod.content.quest.area.kandarin.monksfriend.MonksFriendQuest.Companion.STAGE_NEED_WOOD
import org.rsmod.content.quest.area.kandarin.monksfriend.MonksFriendQuest.Companion.STAGE_RETURN_OMAD
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MonksFriendCedric @Inject constructor(private val quest: MonksFriendQuest) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.brother_cedric") { startDialogue(it.npc) { cedric() } }
    }

    private suspend fun Dialogue.cedric() {
        when (quest.stage(player)) {
            STAGE_FIND_CEDRIC -> firstMeeting()
            STAGE_NEED_WATER -> needWater()
            STAGE_NEED_CART_HELP -> offerCartHelp()
            STAGE_NEED_WOOD -> needWood()
            STAGE_RETURN_OMAD -> almostDone()
            STAGE_COMPLETE -> afterQuest()
            else -> tooDrunk()
        }
    }

    private suspend fun Dialogue.tooDrunk() {
        chatPlayer(neutral, "Hello.")
        chatNpc(drunk, "Honey, money, woman and wine!")
        chatPlayer(quiz, "Are you ok?")
        chatNpc(drunk, "Yesshh...hic up...beautiful!")
        chatPlayer(neutral, "Take care old monk.")
        chatNpc(drunk, "La..di..da..hic..up!")
        mesbox("The old monk has had too much to drink.")
    }

    private suspend fun Dialogue.firstMeeting() {
        chatPlayer(quiz, "Brother Cedric are you okay?")
        chatNpc(drunk, "Yeesshhh, I'm very, very drunk..hic..up..")
        chatPlayer(neutral, "Brother Omad needs the wine for the party.")
        chatNpc(drunk, "Oh dear, oh dear, I knew I had to do something!")
        chatNpc(
            drunk,
            "Pleashhh, find me a jug of water. Once I'm sober I'll 'elp you take the wine back.",
        )
        quest.setStage(access, STAGE_NEED_WATER)
    }

    private suspend fun Dialogue.needWater() {
        chatPlayer(quiz, "Are you okay?")
        chatNpc(drunk, "Hic up! Oh my head! I need a jug of water.")
        if (!MonksFriendItems.hasWater(player)) {
            chatPlayer(neutral, "I'll see if I can get some.")
            chatNpc(drunk, "Thanks! *hic*")
            return
        }
        chatPlayer(happy, "Cedric! Here, drink! I have some water.")
        chatNpc(drunk, "Good stuff, my head's spinning!")
        objbox(JUG_WATER, "You hand the monk a jug of water.")
        if (!MonksFriendItems.giveWater(player)) {
            return
        }
        quest.setStage(access, STAGE_NEED_CART_HELP)
        chatNpc(happy, "Aah! That's better!")
        offerCartHelp()
    }

    private suspend fun Dialogue.offerCartHelp() {
        chatNpc(neutral, "Now I just need to fix this cart and we can go party.")
        chatNpc(quiz, "Could you help?")
        if (!choice2("Yes, I'd be happy to!", true, "No, I've helped enough monks today!", false)) {
            chatPlayer(bored, "No, I've helped enough monks today!")
            chatNpc(drunk, "In that case I'd better drink more wine! It helps me think.")
            return
        }
        chatPlayer(happy, "Yes, I'd be happy to!")
        chatNpc(happy, "Excellent, I just need some wood. Some plain logs, or maybe a basic plank.")
        chatPlayer(neutral, "OK, I'll see what I can find.")
        quest.setStage(access, STAGE_NEED_WOOD)
    }

    private suspend fun Dialogue.needWood() {
        chatNpc(quiz, "Did you manage to get some wood?")
        val wood = MonksFriendItems.wood(player)
        if (wood == null) {
            chatPlayer(sad, "Not yet, I'm afraid.")
            return
        }
        val shown =
            if (wood == MonksFriendItems.LOGS) {
                "You show Cedric some logs."
            } else {
                "You show Cedric a wooden plank."
            }
        objbox(wood, shown)
        chatPlayer(happy, "Here you go!")
        if (!MonksFriendItems.takeWood(player)) {
            return
        }
        quest.setStage(access, STAGE_RETURN_OMAD)
        chatNpc(
            happy,
            "Well done! Now I'll fix this cart. You head back to Brother Omad and tell him " +
                "I'll be there soon.",
        )
        chatPlayer(happy, "Ok! I'll see you later!")
    }

    private suspend fun Dialogue.almostDone() {
        chatPlayer(happy, "Hello Cedric.")
        chatNpc(happy, "Hi, I'm almost done here. Could you tell Omad that I'll be back soon?")
    }

    private suspend fun Dialogue.afterQuest() {
        chatNpc(
            happy,
            "Brother Omad sends you his thanks! He won't be in a fit state to thank you in " +
                "person.",
        )
    }
}
