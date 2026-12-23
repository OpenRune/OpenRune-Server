package org.rsmod.content.slayer.dialogue

import kotlin.coroutines.cancellation.CancellationException
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.content.slayer.core.AssignmentRoll
import org.rsmod.content.slayer.core.SlayerCapePerk
import org.rsmod.content.slayer.core.SlayerTaskManager
import org.rsmod.content.slayer.dialogue.GenericDialogue.slayerTip
import org.rsmod.content.slayer.dialogue.SlayerBossDialogue.offerBossTaskAssignment

object SlayerAssignmentDialogue {

    private const val VARP_LAST_MASTER = "varp.slayer_last_master"
    private const val VARP_LAST_AREA = "varp.slayer_last_area"
    private const val KONAR_MASTER_ID = 8

    private fun ProtectedAccess.slayerCount(): Int = vars["varp.slayer_count"]

    suspend fun Dialogue.assignNewTask(masterNpcId: String) {
        assignNewTask(masterNpcId) { taskName, count ->
            defaultAssignedDialogue(taskName, count)
        }
    }

    suspend fun Dialogue.assignNewTask(
        masterNpcId: String,
        onAssigned: suspend Dialogue.(taskName: String, count: Int) -> Unit,
    ) {
        val capeOffer = SlayerTaskManager.rollCapePerkOffer(access, masterNpcId)
        if (capeOffer != null) {
            offerCapePerk(masterNpcId, capeOffer.taskName, onAssigned)
            return
        }
        assignRandomTask(masterNpcId, onAssigned)
    }

    private suspend fun Dialogue.offerCapePerk(
        masterNpcId: String,
        previousTaskName: String,
        onAssigned: suspend Dialogue.(taskName: String, count: Int) -> Unit,
    ) {
        val locationSuffix =
            if (access.vars[VARP_LAST_MASTER] == KONAR_MASTER_ID && access.vars[VARP_LAST_AREA] != 0) {
                " at the same location"
            } else {
                ""
            }
        val capeMessage =
            if (masterNpcId == "npc.slayer_master_8") {
                val area =
                    if (access.vars[VARP_LAST_AREA] != 0) {
                        KonarSlayerDialogueHelpers.findArea(access.vars[VARP_LAST_AREA])
                            ?.let { " in ${KonarSlayerDialogueHelpers.areaShortName(it)}" }
                            .orEmpty()
                    } else {
                        ""
                    }
                "You're wearing a Slayer cape. Would you like me to assign you the same task as last time ($previousTaskName)$area?"
            } else {
                "You're wearing a Slayer cape. Would you like me to assign you the same task as last time ($previousTaskName)$locationSuffix?"
            }
        chatNpc(neutral, capeMessage)
        when (
            choice2(
                "Yes please.",
                1,
                "No thanks, I'd like a new task.",
                2,
            )
        ) {
            1 -> {
                chatPlayer(neutral, "Yes please.")
                when (SlayerTaskManager.assignPreviousTask(access, masterNpcId)) {
                    SlayerTaskManager.AssignPreviousResult.Success -> {
                        val task = SlayerTaskManager.getCurrentSlayerTask(access)
                        if (task != null) {
                            finishAssignment(task.nameUppercase, access.slayerCount(), onAssigned)
                        }
                    }
                    SlayerTaskManager.AssignPreviousResult.BlockedPrevious -> {
                        val task = SlayerTaskManager.getCurrentSlayerTask(access)
                        if (task != null) {
                            finishAssignment(task.nameUppercase, access.slayerCount(), onAssigned)
                        }
                    }
                    SlayerTaskManager.AssignPreviousResult.Failed -> assignRandomTask(masterNpcId, onAssigned)
                }
            }
            2 -> {
                chatPlayer(neutral, "No thanks, I'd like a new task.")
                assignRandomTask(masterNpcId, onAssigned)
            }
        }
    }

    private suspend fun Dialogue.assignRandomTask(
        masterNpcId: String,
        onAssigned: suspend Dialogue.(taskName: String, count: Int) -> Unit,
    ) {
        if (SlayerTaskManager.hasPendingMortimerChoice(access)) {
            chatNpc(
                neutral,
                "Hmm... It appears as though Mortimer has provided you with a task choice, you must go to them in order to pick.",
            )
            return
        }
        val master =
            SlayerTaskManager.findMasterByNpc(masterNpcId) ?: run {
                chatNpc(neutral, "I can't assign you a task right now.")
                return
            }
        val bypassCombat = SlayerCapePerk.hasSlayerCape(access)

        when (val roll = SlayerTaskManager.rollAssignment(access, master, bypassCombatCheck = bypassCombat)) {
            null -> {
                chatNpc(neutral, SlayerTaskManager.assignmentUnavailableMessage(access, master))
                return
            }
            is AssignmentRoll.Boss -> {
                if (offerBossTaskAssignment(masterNpcId, roll.boss, onAssigned)) {
                    return
                }
                when (
                    val fallback =
                        SlayerTaskManager.rollAssignment(
                            protected = access,
                            master = master,
                            skipBossTasks = true,
                            bypassCombatCheck = bypassCombat,
                        )
                ) {
                    is AssignmentRoll.Regular -> {
                        SlayerTaskManager.applyRegularAssignment(
                            access,
                            master,
                            fallback.masterTask,
                            fallback.amount,
                        )
                        val name = fallback.masterTask.task.nameUppercase
                        finishAssignment(name, fallback.amount, onAssigned)
                    }
                    else -> {
                        chatNpc(neutral, SlayerTaskManager.assignmentUnavailableMessage(access, master))
                        return
                    }
                }
            }
            is AssignmentRoll.Regular -> {
                SlayerTaskManager.applyRegularAssignment(
                    access,
                    master,
                    roll.masterTask,
                    roll.amount,
                )
                finishAssignment(roll.masterTask.task.nameUppercase, roll.amount, onAssigned)
            }
        }
    }

    private suspend fun Dialogue.finishAssignment(
        taskName: String,
        count: Int,
        onAssigned: suspend Dialogue.(taskName: String, count: Int) -> Unit,
    ) {
        if (SlayerTaskManager.canTakeJadChallenge(access.player) && offerJadChallenge()) {
            onAssigned("TzTok-Jad", 1)
            return
        }
        onAssigned(taskName, count)
    }

    // UNVERIFIED: the wording of the live offer.
    suspend fun Dialogue.offerJadChallenge(): Boolean {
        SlayerTaskManager.closeJadOffer(access.player)
        val accepted =
            try {
                chatNpc(quiz, "You can take on TzTok-Jad instead of the TzHaar, if you're up to it.")
                choice2("I'll take on TzTok-Jad.", true, "I'll stick with the TzHaar.", false)
            } catch (e: CancellationException) {
                SlayerTaskManager.openJadOffer(access.player, access.mapClock)
                throw e
            }
        if (accepted) SlayerTaskManager.acceptJadChallenge(access.player)
        return accepted
    }

    private suspend fun Dialogue.defaultAssignedDialogue(taskName: String, count: Int) {
        chatNpc(neutral, "Excellent, you're doing great. Your new task is to kill $count $taskName.")
        when (choice2("Got any tips for me?", 1, "Okay, great!", 2)) {
            1 -> {
                chatPlayer(quiz, "Got any tips for me?")
                slayerTip()
            }
            2 -> {
                chatPlayer(happy, "Okay, great!")
                chatNpc(neutral, "Good luck! Don't forget to come back when you need a new assignment.")
            }
        }
    }
}
