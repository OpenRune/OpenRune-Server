package org.rsmod.content.areas.city.kandarin.npcs

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.other.diaries.perks.DiaryDailies
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Bert : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.handsand_bert_1op") { startDialogue(it.npc) { bert() } }
        onOpNpc1("npc.handsand_bert_2ops") { startDialogue(it.npc) { bert() } }
        onOpNpc3("npc.handsand_bert_2ops") { startDialogue(it.npc) { deliverSand() } }
    }

    private suspend fun Dialogue.bert() {
        chatNpc(happy, "'Ello there ${player.displayName}!")
        if (!QuestRequirements.hasCompleted(player, "quest_handinthesand")) {
            return
        }
        if (choice2("Can you deliver my sand to my bank, please?", true, "Goodbye.", false)) {
            chatPlayer(quiz, "Can you deliver my sand to my bank, please?")
            deliverSand()
        } else {
            chatPlayer(neutral, "Goodbye.")
        }
    }

    private suspend fun Dialogue.deliverSand() {
        if (DiaryDailies.used(player, CLAIMED) != 0) {
            chatNpc(
                neutral,
                "Yep, I dropped it off a while ago. Mebbe come back tomorrow fer some more.",
            )
            return
        }
        if (access.invAdd(access.bank, SAND, BUCKETS).failure) {
            chatNpc(
                sad,
                "Eeee, ye've go' no free space in yon bank ${player.displayName}. Make some room " +
                    "'tween the fishes 'n boots fore ye come back ta me.",
            )
            return
        }
        DiaryDailies.use(player, CLAIMED)
        access.publish(PlayerActivityEvent(player, "bert_sand"))
        chatNpc(happy, "Aye, give me a minute cause I be rushed off me feet!")
        objbox(SAND, "Bert delivers the sand to your bank.")
    }

    private companion object {
        const val SAND = "obj.bucket_sand"
        const val BUCKETS = 84
        const val CLAIMED = "varbit.yanille_sand_claimed"
    }
}
