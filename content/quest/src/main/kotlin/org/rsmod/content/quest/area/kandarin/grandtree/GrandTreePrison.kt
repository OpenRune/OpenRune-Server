package org.rsmod.content.quest.area.kandarin.grandtree

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_CULPRIT_CAUGHT
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FOUND_JOURNAL
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FOUND_PLANS
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_FREED
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_GOT_ORDER
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_MET_CHARLIE
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_SEEKING_KEY
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

/** Charlie behind bars at the top of the tree, and the player's own short stay beside him. */
class GrandTreePrison
@Inject
constructor(
    private val tree: GrandTreeQuest,
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val collision: CollisionFlagMap,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onApNpc1("npc.grandtree_charlie") {
            if (isWithinApRange(it.npc, BARS_AP_RANGE)) {
                startDialogue(it.npc, faceFar = true) { charlie() }
            }
        }
        onPlayerQueue(RELEASE_QUEUE) { release() }
        onPlayerLogin { if (isJailed(player)) player.queue(RELEASE_QUEUE, RELEASE_TICKS) }
    }

    private fun isJailed(player: Player): Boolean =
        player.coords == CELL && tree.stage(player) == STAGE_FOUND_JOURNAL

    private suspend fun Dialogue.charlie() {
        when (tree.stage(player)) {
            STAGE_CULPRIT_CAUGHT -> interrogate()
            STAGE_MET_CHARLIE -> reminder()
            STAGE_FOUND_JOURNAL -> if (isJailed(player)) shareCell() else reminder()
            STAGE_FREED -> {
                chatPlayer(sad, "I can't figure this out Charlie!")
                chatNpc(
                    neutral,
                    "Go and see the foreman in the Karamja jungle, there's a shipyard there, you " +
                        "might find some clues. Don't forget the password is Ka-Lu-Min; if they " +
                        "realise that you're not working for Glough there'll be trouble!",
                )
            }
            STAGE_GOT_ORDER -> hintAtKey()
            // UNVERIFIED: Charlie repeats his hint until the key is used (guess).
            STAGE_SEEKING_KEY -> {
                chatNpc(neutral, KEY_HINT)
                chatPlayer(neutral, "Okay, I'll see what I can find.")
            }
            STAGE_FOUND_PLANS -> {
                chatPlayer(
                    happy,
                    "You were right! I searched Glough's chest and found some invasion plans!",
                )
                chatNpc(
                    happy,
                    "Go to the king and tell him! Finally you have proof. Surely King Narnode " +
                        "will believe you now and set me free!",
                )
                chatPlayer(neutral, "Hold tight Charlie!")
                chatNpc(sad, "I'm not going anywhere!")
            }
            else -> access.mes("The prisoner is in no mood to talk.")
        }
    }

    private suspend fun Dialogue.interrogate() {
        chatPlayer(neutral, "Tell me. Why would you want to kill the Grand Tree?")
        chatNpc(shocked, "What do you mean?!")
        chatPlayer(
            laugh,
            "Don't tell me, you just happened to be caught carrying Daconia rocks!",
        )
        chatNpc(sad, "All I know is that I did what I was asked.")
        chatPlayer(confused, "I don't understand.")
        chatNpc(
            neutral,
            "Glough paid me to go to this gnome on a hill. I gave the gnome a seal and he gave " +
                "me some rocks to give to Glough.",
        )
        chatNpc(
            sad,
            "I've been doing it for weeks, this time though Glough locked me up here! I just " +
                "don't understand it.",
        )
        chatPlayer(angry, "Sounds like Glough is hiding something!")
        tree.advance(access, STAGE_CULPRIT_CAUGHT, STAGE_MET_CHARLIE)
        chatNpc(
            neutral,
            "I don't know what he's up to. If you want to find out you'd better search his home.",
        )
        chatPlayer(neutral, "Okay. Thanks Charlie.")
        chatNpc(neutral, "Good luck!")
    }

    private suspend fun Dialogue.reminder() {
        chatPlayer(neutral, "Hello Charlie.")
        chatNpc(quiz, "Hello adventurer. Have you figured out what's going on?")
        chatPlayer(sad, "No idea.")
        chatNpc(
            neutral,
            "To get to the bottom of this you'll need to search Glough's home.",
        )
    }

    private suspend fun Dialogue.shareCell() {
        chatNpc(sad, "So they got you as well?")
        chatPlayer(angry, "It's Glough! He's trying to cover something up.")
        chatNpc(
            neutral,
            "I shouldn't tell you this adventurer. But if you want to get to the bottom of this " +
                "you should go and talk to the Karamja Shipyard foreman.",
        )
        chatPlayer(quiz, "Why?")
        chatNpc(
            neutral,
            "Glough sent me to Karamja to meet him. I delivered a large amount of gold. For " +
                "what? I don't know. He may be able to tell you what Glough's up to. That's if " +
                "you can get out of here. You'll find him",
        )
        chatNpc(
            neutral,
            "in the Karamja Shipyard, east of Shilo Village. Be careful! If he discovers you're " +
                "not working for Glough, there'll be trouble! The sea men use the password " +
                "Ka-Lu-Min.",
        )
        chatPlayer(happy, "Thanks Charlie!")
    }

    private suspend fun Dialogue.hintAtKey() {
        chatPlayer(quiz, "How are you doing Charlie?")
        chatNpc(neutral, "I've been better.")
        chatPlayer(angry, "Glough has some plan to rule Gielinor!")
        chatNpc(sad, "I wouldn't put it past him, the Gnome's crazy!")
        chatPlayer(neutral, "I need some proof to convince the King.")
        tree.advance(access, STAGE_GOT_ORDER, STAGE_SEEKING_KEY)
        chatNpc(neutral, KEY_HINT)
        chatPlayer(neutral, "Okay, I'll see what I can find.")
    }

    private suspend fun ProtectedAccess.release() {
        if (!isJailed(player)) return
        val king = Npc("npc.grandtree_narnode", KING_ARRIVAL)
        var freed = false
        try {
            npcRepo.add(king, KING_TICKS)
            king.noneMode()
            king.walk(CELL_DOOR)
            delay(KING_WALK_TICKS)
            startDialogue(king, faceFar = true) {
                chatNpc(
                    sad,
                    "Traveller please accept my apologies! Glough had no right to arrest you! I " +
                        "just think he's scared of humans. Let me get you out of there.",
                )
                leaveCell(king)
                chatPlayer(
                    neutral,
                    "I don't think you can trust Glough, your highness. He seems to have an " +
                        "unnatural hatred for humans.",
                )
                chatNpc(
                    neutral,
                    "I know he can be a bit extreme at times. But he's the best tree guardian I " +
                        "have, he has made the gnomes paranoid about humans though.",
                )
                tree.advance(access, STAGE_FOUND_JOURNAL, STAGE_FREED)
                chatNpc(
                    neutral,
                    "I'm afraid Glough has placed guards on the front gate to stop you escaping! " +
                        "Let my glider pilot fly you away until things calm down around here.",
                )
                chatPlayer(neutral, "Well, OK.")
                freed = true
                chatNpc(sad, "I'm sorry again Traveller!")
            }
        } finally {
            when {
                freed -> king.defaultMode()
                king.isSlotAssigned -> npcRepo.del(king, Int.MAX_VALUE)
            }
        }
    }

    private suspend fun Dialogue.leaveCell(king: Npc) {
        access.ifCloseChat()
        locRepo.add(
            CELL_DOOR,
            "loc.inactiveprisondoor",
            DOOR_OPEN_TICKS,
            LocAngle.North,
            LocShape.WallStraight,
        )
        access.soundSynth("synth.lockeddoor")
        delay(1)
        king.telejump(collision, KING_ASIDE)
        delay(1)
        access.forcedWalk(CELL_DOOR, 1)
    }

    companion object {
        const val RELEASE_QUEUE = "queue.grand_tree_release"
        const val RELEASE_TICKS = 3
        val CELL = CoordGrid(2464, 3496, 3)

        private const val KEY_HINT =
            "Hmm... you could be in luck! Before Glough had me locked up I heard him mention " +
                "that he'd left his chest key at his girlfriend's house. She lives just west of " +
                "the toad swamp."
        private const val BARS_AP_RANGE = 2
        private const val KING_TICKS = 500
        private const val KING_WALK_TICKS = 4

        // A timed loc is gone one tick before its duration is up.
        private const val DOOR_OPEN_TICKS = 7

        private val CELL_DOOR = CoordGrid(2465, 3496, 3)
        private val KING_ARRIVAL = CoordGrid(2467, 3495, 3)
        private val KING_ASIDE = CoordGrid(2465, 3495, 3)
    }
}
