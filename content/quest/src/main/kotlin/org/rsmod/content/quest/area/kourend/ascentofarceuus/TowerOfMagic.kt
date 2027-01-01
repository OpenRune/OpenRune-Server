package org.rsmod.content.quest.area.kourend.ascentofarceuus

import dev.openrune.ServerCacheManager
import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_FIND_LORD
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_SOULS_FREED
import org.rsmod.content.quest.area.kourend.ascentofarceuus.AscentOfArceuusQuest.Companion.STAGE_TOWER_OPEN
import org.rsmod.content.generic.locs.doors.swingDoubleThrough
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TowerOfMagic
@Inject
constructor(
    private val quest: AscentOfArceuusQuest,
    private val souls: TormentedSouls,
    private val locRepo: LocRepository,
    private val random: GameRandom,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(DOOR_LEFT) { useDoor(it.loc) }
        onOpLoc1(DOOR_RIGHT) { useDoor(it.loc) }
        onOpLoc1("loc.arcquest_stairs_lower_left") { climbUp() }
        onOpLoc1("loc.arcquest_stairs_lower_right") { climbUp() }
        onOpLoc1("loc.arcquest_stairs_upper_left") { climbDown() }
        onOpLoc1("loc.arcquest_stairs_upper_right") { climbDown() }
        onOpNpc1(GUARD) { startDialogue(it.npc) { guard() } }
        for (mage in MAGES) {
            onOpNpc1(mage) { startDialogue(it.npc) { mage() } }
        }
    }

    private suspend fun ProtectedAccess.useDoor(door: BoundLocInfo) {
        arriveDelay()
        val inside = coords.x < door.coords.x
        val fighting = souls.isFighting(player)
        when {
            // UNVERIFIED: that the door leads out of the fight.
            fighting && inside -> with(souls) { leaveFight(to = OUTSIDE) }
            fighting || inside || quest.hasReached(player, STAGE_SOULS_FREED) -> goThrough(door)
            quest.stage(player) < STAGE_FIND_LORD -> startDialogue { guard() }
            else -> {
                if (quest.stage(player) == STAGE_FIND_LORD) startDialogue { askForEntry() }
                if (confirmsEntry() && with(souls) { enterFight() }) stepIntoFight()
            }
        }
    }

    private suspend fun ProtectedAccess.stepIntoFight() {
        delay(1)
        souls.ambush(player)
        startDialogue { chatNpcSpecificNp("Tower Mage", CALLER, angry, CALL) }
        locRepo.findExact(coords, LocShape.WallStraight)?.let { door ->
            goThrough(BoundLocInfo(door, checkNotNull(ServerCacheManager.getObject(door.id))))
        }
        delay(1)
        startDialogue { chatNpcSpecific("Tower Mage", CALLER, angry, CALL) }
    }

    private suspend fun ProtectedAccess.goThrough(door: BoundLocInfo) {
        val clickedLeft = locRepo.findLoc(door.coords, DOOR_LEFT)
        val left = if (clickedLeft) door.coords else door.coords.translateZ(-1)
        swingDoubleThrough(
            locRepo,
            left = locRepo.findExact(left, LocShape.WallStraight),
            leftOpen = "loc.arcquest_tower_door_left_open",
            right = locRepo.findExact(left.translateZ(1), LocShape.WallStraight),
            rightOpen = "loc.arcquest_tower_door_right_open",
            clicked = door,
            sound = "synth.nicedoor_open",
        )
    }

    private suspend fun ProtectedAccess.confirmsEntry(): Boolean =
        choice2(
            "Yes.",
            true,
            "No.",
            false,
            title = "Are you sure you want to enter the Tower of Magic?",
        )

    private suspend fun ProtectedAccess.climbUp() {
        arriveDelay()
        when {
            !souls.isFighting(player) -> telejump(CoordGrid(UPSTAIRS_X, coords.z, 1))
            quest.stage(player) >= STAGE_SOULS_FREED ->
                with(souls) { leaveFight(to = BESIDE_ASTEROS) }
            else -> {
                mes("You should deal with the tormented souls before going upstairs.")
                startDialogue {
                    chatPlayer(neutral, "I should probably deal with these souls first.")
                }
            }
        }
    }

    private suspend fun ProtectedAccess.climbDown() {
        arriveDelay()
        telejump(CoordGrid(DOWNSTAIRS_X, coords.z, 0))
    }

    private suspend fun Dialogue.guard() {
        val stage = quest.stage(player)
        when {
            quest.hasReached(player, STAGE_SOULS_FREED) ->
                guardSays(
                    neutral,
                    "You have been granted permission to enter the Tower of Magic. Move along.",
                )
            stage < STAGE_FIND_LORD ->
                guardSays(
                    neutral,
                    "The Tower of Magic is off limits. Lord Arceuus does not wish his " +
                        "experiments to be disturbed.",
                )
            stage == STAGE_FIND_LORD -> askForEntry()
            // UNVERIFIED: what he says between granting the permission and the fight.
            else -> guardSays(neutral, "You'd better go in.")
        }
    }

    private suspend fun Dialogue.askForEntry() {
        chatPlayer(neutral, "I need to speak to Lord Arceuus.")
        guardSays(
            neutral,
            "We're currently facing an issue in the Tower of Magic. No one may enter until the " +
                "issue is resolved.",
        )
        chatPlayer(neutral, "But it's important, there's been a death in Arceuus.")
        quest.advance(player, STAGE_TOWER_OPEN)
        guardSays(
            quiz,
            "A death? This isn't good. The death you speak of may be connected to the issue we " +
                "are currently facing. You'd better go in.",
        )
    }

    private suspend fun Dialogue.guardSays(mood: MesAnimType, text: String) {
        if (npc != null) chatNpc(mood, text) else chatNpcSpecific("Tower Mage", GUARD, mood, text)
    }

    private suspend fun Dialogue.mage() {
        when (quest.stage(player)) {
            STAGE_TOWER_OPEN -> chatNpc(angry, CALL)
            STAGE_SOULS_FREED ->
                chatNpc(
                    neutral,
                    "Thank you for helping with those souls. You should head upstairs and speak " +
                        "with Asteros Arceuus. He might be able to fill you in on what's " +
                        "happening here.",
                )
            else -> chatNpc(neutral, random.pick(SMALL_TALK))
        }
    }

    private companion object {
        const val DOOR_LEFT = "loc.arcquest_tower_door_left"
        const val DOOR_RIGHT = "loc.arcquest_tower_door_right"
        const val GUARD = "npc.arceuus_towerguardian"
        const val CALLER = "npc.arcquest_towermage4"
        const val CALL = "Somebody deal with these souls!"
        const val UPSTAIRS_X = 1580
        const val DOWNSTAIRS_X = 1587

        val OUTSIDE = CoordGrid(1596, 3819)
        val BESIDE_ASTEROS = CoordGrid(1580, 3820, 1)
        val MAGES =
            listOf(
                "npc.arcquest_towermage1",
                "npc.arcquest_towermage2",
                "npc.arcquest_towermage3",
                "npc.arcquest_towermage4",
                "npc.arcquest_towermage5",
            )
        val SMALL_TALK =
            listOf(
                "I can't talk I'm afraid. I need to time this experiment.",
                "Please be careful near the apparatus.",
                "Hmmm... Maybe eye of newt will work...",
                "It's going to be interesting to see the results of this test.",
            )
    }
}
