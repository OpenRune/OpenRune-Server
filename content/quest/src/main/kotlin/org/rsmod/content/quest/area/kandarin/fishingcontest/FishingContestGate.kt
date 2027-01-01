package org.rsmod.content.quest.area.kandarin.fishingcontest

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestBonzo.Companion.BONZO
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestItems.PASS
import org.rsmod.content.quest.area.kandarin.fishingcontest.FishingContestQuest.Companion.ITEM_ZOOM
import org.rsmod.content.quest.manager.menu
import org.rsmod.content.generic.locs.doors.doorCrossing
import org.rsmod.game.entity.NpcList
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FishingContestGate
@Inject
constructor(
    private val contest: FishingContestQuest,
    private val locRepo: LocRepository,
    private val npcList: NpcList,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.fishinggateclosedl") { useGate(it.loc) }
        onOpLoc1("loc.fishinggateclosedr") { useGate(it.loc) }
        onOpNpc1(MORRIS) { startDialogue(it.npc) { talk() } }
    }

    private suspend fun ProtectedAccess.useGate(gate: BoundLocInfo) {
        val entering = coords.x > gate.coords.x
        if (entering) {
            var allowed = false
            startDialogue(checkNotNull(npcList.firstOrNull { it.isType(MORRIS) }), faceFar = true) {
                chatNpc(neutral, "Competition pass please.")
                allowed = showPass()
            }
            if (!allowed) return
        } else if (contest.inContest(player) && !confirmQuitting()) {
            return
        }
        ifCloseChat()
        delay(1)
        walkThrough(gate)
    }

    private suspend fun ProtectedAccess.confirmQuitting(): Boolean {
        val bonzo = npcList.firstOrNull { it.isType(BONZO) } ?: return true
        var quitting = false
        startDialogue(bonzo, faceFar = true) {
            chatNpc(quiz, "So you're calling it quits here for now?")
            quitting =
                menu(
                    "Yes I'll compete again another day." to true,
                    "Actually I'll go back and catch some more." to false,
                )
            if (quitting) {
                chatPlayer(neutral, "Yes I'll compete again another day.")
                chatNpc(happy, "Ok, I'll see you again.")
                // UNVERIFIED: quitting forfeits the fee but leaves the garlic in the pipe (guess).
                contest.leaveContest(access)
            } else {
                chatPlayer(happy, "Actually I'll go back and catch some more.")
                chatNpc(happy, "Good luck!")
            }
        }
        return quitting
    }

    private suspend fun ProtectedAccess.walkThrough(gate: BoundLocInfo) {
        val (near, far) = doorCrossing(coords, gate.coords, gate.shape, gate.angle)
        if (coords != near) forcedWalk(near, 1)
        locRepo.add(LEFT_TILE, INVISIBLE_WALL, OPEN_TICKS, LocAngle.East, LocShape.WallStraight)
        locRepo.add(RIGHT_TILE, INVISIBLE_WALL, OPEN_TICKS, LocAngle.East, LocShape.WallStraight)
        locRepo.add(LEFT_OPEN_TILE, LEFT_OPEN, OPEN_TICKS, LocAngle.North, LocShape.WallStraight)
        locRepo.add(RIGHT_OPEN_TILE, RIGHT_OPEN, OPEN_TICKS, LocAngle.North, LocShape.WallStraight)
        soundSynth("synth.gate_open")
        forcedWalk(far, 1)
    }

    private suspend fun Dialogue.talk() {
        chatPlayer(quiz, "What are you sitting around here for?")
        chatNpc(
            neutral,
            "I'm making sure only those with a competition pass enter the fishing contest.",
        )
        if (PASS in player.inv) {
            chatPlayer(happy, "I have one here.")
            showPass()
        }
    }

    private suspend fun Dialogue.showPass(): Boolean {
        if (PASS in player.inv) {
            objbox(PASS, ITEM_ZOOM, "You show Morris your pass.")
            chatNpc(happy, "Move on through. Talk to Bonzo to enter the competition.")
            return true
        }
        // TODO(content): the raw whitefish option Land of the Goblins adds here.
        val question =
            menu("I don't have one of them." to false, "What do I need that for?" to true)
        if (question) {
            chatPlayer(quiz, "What do I need that for?")
            chatNpc(
                neutral,
                "This is the entrance to the Hemenster fishing competition. It's a high class " +
                    "competition. Invitation only.",
            )
        } else {
            chatPlayer(sad, "I don't have one of them.")
            chatNpc(neutral, "Oh well. I can't let you past then.")
        }
        return false
    }

    private companion object {
        const val MORRIS = "npc.morris"
        const val LEFT_OPEN = "loc.inacfishinggateclosedl"
        const val RIGHT_OPEN = "loc.inacfishinggateclosedr"
        const val INVISIBLE_WALL = "loc.inviswall"
        const val OPEN_TICKS = 3

        val LEFT_TILE = CoordGrid(2642, 3442, 0)
        val RIGHT_TILE = CoordGrid(2642, 3441, 0)
        val LEFT_OPEN_TILE = CoordGrid(2643, 3442, 0)
        val RIGHT_OPEN_TILE = CoordGrid(2644, 3442, 0)
    }
}
