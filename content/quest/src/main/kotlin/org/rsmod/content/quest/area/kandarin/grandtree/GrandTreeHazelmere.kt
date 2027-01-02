package org.rsmod.content.quest.area.kandarin.grandtree

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.BARK
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.ITEM_ZOOM
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.SCROLL
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_BARK_GIVEN
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_STARTED
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GrandTreeHazelmere
@Inject
constructor(private val tree: GrandTreeQuest, private val objRepo: ObjRepository) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.grandtree_hazelmere") { startDialogue(it.npc) { hazelmere() } }
    }

    private suspend fun Dialogue.hazelmere() {
        val stage = tree.stage(player)
        val needsScroll = stage == STAGE_BARK_GIVEN && !GrandTreeItems.owns(player, SCROLL)
        when {
            stage == STAGE_BARK_GIVEN && !(needsScroll && BARK in player.inv) -> {
                chatNpc(neutral, "Blah, blah...Daconia...blah, blah.")
                mesbox(
                    "You still can't understand Hazelmere. The mage wrote it down for you on a " +
                        "scroll."
                )
            }
            else -> {
                mesbox("The mage starts to speak but all you hear is:")
                chatNpc(happy, "Blah. Blah, blah, blah, blah...blah!")
                if ((stage == STAGE_STARTED || needsScroll) && BARK in player.inv) examineBark()
            }
        }
    }

    private suspend fun Dialogue.examineBark() {
        objbox(BARK, ITEM_ZOOM, "You give the bark sample to Hazelmere.")
        val stage = tree.stage(player)
        if (stage != STAGE_STARTED && stage != STAGE_BARK_GIVEN) return
        if (!GrandTreeItems.take(player, BARK)) return
        tree.advance(access, STAGE_STARTED, STAGE_BARK_GIVEN)
        mesbox("The mage carefully examines the sample.")
        chatNpc(neutral, "Blah, blah...Daconia...blah, blah.")
        chatPlayer(neutral, "Can you write this down and I'll try and translate it?")
        chatNpc(quiz, "Blah, blah?")
        mesbox("You make a writing motion. The mage scribbles something down on a scroll.")
        access.invAddOrDrop(objRepo, SCROLL)
        objbox(SCROLL, ITEM_ZOOM, "Hazelmere has given you the scroll.")
    }
}
