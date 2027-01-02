package org.rsmod.content.quest.area.kandarin.grandtree

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.ITEM_ZOOM
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.KEY
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.PLANS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FOUND_PLANS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_SEEKING_KEY
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GrandTreeAnita
@Inject
constructor(private val tree: GrandTreeQuest, private val objRepo: ObjRepository) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.gt_anita") { startDialogue(it.npc) { anita() } }
        onOpNpc1("npc.mm2_anita_postquest") { startDialogue(it.npc) { anita() } }
    }

    private suspend fun Dialogue.anita() {
        val stage = tree.stage(player)
        val needsChest =
            stage == STAGE_SEEKING_KEY ||
                stage == STAGE_FOUND_PLANS && !GrandTreeItems.owns(player, PLANS)
        when {
            !needsChest -> mesbox("Anita is busy cleaning.")
            GrandTreeItems.owns(player, KEY) -> {
                chatNpc(quiz, "Have you taken that key to Glough yet?")
                chatPlayer(shifty, "No, I'm still carrying it around.")
                chatNpc(neutral, "Oh. Please take it to Glough!")
            }
            else -> offerKey()
        }
    }

    private suspend fun Dialogue.offerKey() {
        chatPlayer(neutral, "Hello there.")
        chatNpc(happy, "Oh hello, I've seen you with the King.")
        chatPlayer(neutral, "Yes, I'm helping him with a problem.")
        chatNpc(quiz, "You must know my boyfriend Glough then?")
        chatPlayer(shifty, "Indeed!")
        chatNpc(quiz, "Could you do me a favour?")
        val helping = menu("I suppose so." to true, "No, I'm busy." to false)
        if (!helping) {
            chatPlayer(neutral, "No, I'm busy.")
            return
        }
        chatPlayer(shifty, "I suppose so.")
        chatNpc(happy, "Please give this key to Glough, he left it here last night.")
        if (!GrandTreeItems.owns(player, KEY)) access.invAddOrDrop(objRepo, KEY)
        objbox(KEY, ITEM_ZOOM, "Anita gives you a key.")
        chatNpc(neutral, "Thanks a lot.")
        chatPlayer(shifty, "No... thank you!")
    }
}
