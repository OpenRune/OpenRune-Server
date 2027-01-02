package org.rsmod.content.quest.area.kandarin.grandtree

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.ITEM_ZOOM
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.JOURNAL
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.KEY
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.PLANS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreePrison.Companion.CELL
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreePrison.Companion.RELEASE_QUEUE
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreePrison.Companion.RELEASE_TICKS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_DEMON_DEAD
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FOUND_JOURNAL
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FOUND_PLANS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FREED
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_GOT_ORDER
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_MET_CHARLIE
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_SEEKING_KEY
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_TOLD_GLOUGH
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_TRANSLATED
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Glough in his tree house, and the cupboard and chest that give him away. */
class GrandTreeGlough
@Inject
constructor(
    private val tree: GrandTreeQuest,
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.grandtree_glough_visible") { talk(it.npc) }
        onOpLoc1(CUPBOARD_CLOSED) { openCupboard(it.loc) }
        onOpLoc2(CUPBOARD_OPEN) { searchCupboard() }
        onOpLoc3(CUPBOARD_OPEN) { closeCupboard(it.loc) }
        // UNVERIFIED: the locked chest's message (guess).
        onOpLoc1(CHEST_CLOSED) { mes("The chest is locked.") }
        onOpLocU(CHEST_CLOSED, KEY) { openChest(it.loc) }
    }

    private suspend fun ProtectedAccess.talk(glough: Npc) {
        if (tree.stage(player) == STAGE_FOUND_JOURNAL) {
            confront(glough)
        } else {
            startDialogue(glough) { glough() }
        }
    }

    private suspend fun Dialogue.glough() {
        val stage = tree.stage(player)
        when {
            stage < STAGE_TRANSLATED -> snubStranger()
            stage == STAGE_TRANSLATED -> hearOfTheft()
            // UNVERIFIED: what Glough says between his two big scenes (guess).
            stage < STAGE_FOUND_JOURNAL ->
                chatNpc(angry, "Your type can't be trusted! I'll take care of this! Go back to " +
                    "the King.")
            stage == STAGE_FREED ->
                chatNpc(angry, "You're a fool human! You have no idea what's going on.")
            stage == STAGE_GOT_ORDER -> threaten()
            stage < STAGE_DEMON_DEAD -> missTheKey()
            else -> {
                chatPlayer(quiz, "Hello?")
                chatNpc(angry, "I warn you now, human: stay out of my affairs!")
                chatPlayer(angry, "I've stopped you before, Glough, and I'll stop you again!")
            }
        }
    }

    private suspend fun Dialogue.snubStranger() {
        chatPlayer(happy, "Hello there!")
        chatNpc(angry, "You shouldn't be here human!")
        chatPlayer(quiz, "What do you mean?")
        chatNpc(angry, "The Gnome Stronghold is for gnomes alone!")
        chatPlayer(shocked, "Surely not!")
        chatNpc(angry, "We don't need your sort round here!")
        mesbox("He doesn't seem very nice!")
    }

    private suspend fun Dialogue.hearOfTheft() {
        chatPlayer(neutral, "Hello.")
        mesbox("The gnome is munching on a worm hole.")
        chatNpc(angry, "Can I help human? Can't you see I'm eating?!")
        mesbox("The gnome continues to eat.")
        chatPlayer(
            sad,
            "The King asked me to inform you that the Daconia rocks have been taken!",
        )
        chatNpc(shocked, "Surely not!")
        chatPlayer(
            neutral,
            "Apparently a human took them from Hazelmere. Hazelmere believed him; he had the " +
                "King's seal!",
        )
        chatNpc(angry, "I should've known! The humans are going to invade!")
        chatPlayer(shocked, "Never!")
        tree.advance(access, STAGE_TRANSLATED, STAGE_TOLD_GLOUGH)
        chatNpc(
            angry,
            "Your type can't be trusted! I'll take care of this! Go back to the King.",
        )
    }

    private suspend fun Dialogue.threaten() {
        chatPlayer(angry, "I know what you're up to Glough!")
        chatNpc(angry, "You have no idea human!")
        chatPlayer(
            angry,
            "You may be able to make a fleet but the tree gnomes will never follow you into " +
                "battle against humans.",
        )
        chatNpc(
            angry,
            "So, you know more than I thought! The gnomes fear humanity more than any other " +
                "race. I just need to give them a push in the right direction. There's nothing " +
                "you can do traveller! Leave before it's too late!",
        )
        chatPlayer(angry, "King Narnode won't allow it!")
        chatNpc(
            angry,
            "The King's a fool and a coward! He'll bow to me! You'll soon be back in that cage!",
        )
    }

    private suspend fun Dialogue.missTheKey() {
        chatPlayer(angry, "I'm going to stop you, Glough!")
        chatNpc(angry, "You're becoming quite annoying traveller!")
        mesbox("Glough is searching his pockets.")
        chatNpc(confused, "Where are that darn key?")
        chatNpc(angry, "Leave human, before I have you put in the cage!")
    }

    private suspend fun ProtectedAccess.confront(glough: Npc) {
        var guard: Npc? = null
        try {
            startDialogue(glough) {
                chatPlayer(
                    angry,
                    "Glough! I don't know what you're up to but I know you paid Charlie to get " +
                        "those rocks!",
                )
                chatNpc(angry, "You're a fool human! You have no idea what's going on.")
                chatPlayer(
                    angry,
                    "I know the Grand Tree's dying! And I think you're part of the reason.",
                )
                chatNpc(angry, "How dare you accuse me! I'm the head tree guardian!")
                chatNpc(angry, "Guards! Guards!")
            }
            ifCloseChat()
            val summoned = Npc(GUARD, GUARD_ARRIVAL)
            guard = summoned
            npcRepo.add(summoned, GUARD_TICKS)
            summoned.noneMode()
            summoned.playerFaceClose(player)
            delay(GUARD_WALK_TICKS)
            startDialogue(summoned, faceFar = true) { chatNpc(angry, "Come with me!") }
            ifCloseChat()
            delay(ARREST_TICKS)
            playerWalk(BESIDE_LADDER)
            delay(3)
            faceSquare(LADDER)
            delay(1)
            anim("seq.human_reachforladder")
            delay(1)
            if (tree.stage(player) != STAGE_FOUND_JOURNAL) return
            telejump(CELL)
            queue(RELEASE_QUEUE, RELEASE_TICKS)
        } finally {
            guard?.let { if (it.isSlotAssigned) npcRepo.del(it, Int.MAX_VALUE) }
        }
    }

    private suspend fun ProtectedAccess.openCupboard(cupboard: BoundLocInfo) {
        anim("seq.human_opencupboard")
        soundSynth("synth.cupboard_close")
        delay(1)
        locRepo.change(cupboard, CUPBOARD_OPEN, CUPBOARD_TICKS)
    }

    private suspend fun ProtectedAccess.closeCupboard(cupboard: BoundLocInfo) {
        anim("seq.human_closecupboard")
        soundSynth("synth.cupboard_close")
        delay(1)
        locRepo.change(cupboard, CUPBOARD_CLOSED, CUPBOARD_TICKS)
    }

    private suspend fun ProtectedAccess.searchCupboard() {
        delay(1)
        if (tree.stage(player) < STAGE_MET_CHARLIE || GrandTreeItems.owns(player, JOURNAL)) {
            // UNVERIFIED: the message of a fruitless search (guess).
            mes("You search the cupboard but find nothing of interest.")
            return
        }
        if (!GrandTreeItems.give(player, JOURNAL)) {
            mes(NO_ROOM)
            return
        }
        tree.advance(this, STAGE_MET_CHARLIE, STAGE_FOUND_JOURNAL)
        objbox(JOURNAL, ITEM_ZOOM, "You've found Glough's Journal!")
    }

    private suspend fun ProtectedAccess.openChest(chest: BoundLocInfo) {
        val stage = tree.stage(player)
        val needsPlans =
            stage == STAGE_SEEKING_KEY ||
                stage == STAGE_FOUND_PLANS && !GrandTreeItems.owns(player, PLANS)
        anim("seq.human_openchest")
        soundSynth("synth.cupboard_open")
        delay(1)
        locRepo.change(chest, CHEST_OPEN, CHEST_TICKS)
        if (!needsPlans) {
            // UNVERIFIED: an emptied chest's message (guess).
            mes("The chest is empty.")
            return
        }
        if (!GrandTreeItems.give(player, PLANS)) {
            mes(NO_ROOM)
            return
        }
        tree.advance(this, STAGE_SEEKING_KEY, STAGE_FOUND_PLANS)
        objbox(PLANS, ITEM_ZOOM, "You have found a scroll!")
    }

    companion object {
        // UNVERIFIED: a search with no free slot is refused (guess).
        const val NO_ROOM = "You don't have enough inventory space."

        private const val GUARD = "npc.grandtree_spawnedguard"
        private const val CUPBOARD_CLOSED = "loc.grandtree_cupboardclosed"
        private const val CUPBOARD_OPEN = "loc.grandtree_cupboardopen"
        private const val CHEST_CLOSED = "loc.grandtree_chestclosed"
        private const val CHEST_OPEN = "loc.grandtree_chestopen"

        private const val GUARD_TICKS = 200
        private const val GUARD_WALK_TICKS = 4
        private const val ARREST_TICKS = 5
        private const val CUPBOARD_TICKS = 100

        // A timed loc is gone one tick before its duration is up.
        private const val CHEST_TICKS = 5

        private val GUARD_ARRIVAL = CoordGrid(2477, 3462, 1)
        private val BESIDE_LADDER = CoordGrid(2477, 3463, 1)
        private val LADDER = CoordGrid(2475, 3463, 1)
    }
}
