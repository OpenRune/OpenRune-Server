package org.rsmod.content.events.randomevents

import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape

/** Answers the open dialogue box, taking [option] of a choice. False when there is none. */
internal fun GameTestScope.answerDialogue(option: Int = 1): Boolean {
    val (button, sub) =
        when {
            player.ui.containsModal("interface.chatmenu") -> "component.chatmenu:options" to option
            player.ui.containsModal("interface.chat_left") -> "component.chat_left:continue" to -1
            player.ui.containsModal("interface.chat_right") ->
                "component.chat_right:continue" to -1
            player.ui.containsModal("interface.messagebox") ->
                "component.messagebox:continue" to -1
            player.ui.containsModal("interface.objectbox") -> "component.objectbox:universe" to -1
            else -> return false
        }
    val coroutine = player.activeCoroutine?.takeIf { it.isSuspended } ?: return false
    coroutine.resumeWith(ResumePauseButtonInput(button, sub))
    return true
}

/** Answers every dialogue box that follows, with the first option of each choice. */
internal fun GameTestScope.finishDialogue(max: Int = 30) {
    repeat(max) {
        if (!answerDialogue()) {
            val chatOnly =
                player.ui.modals.backing.size == 1 && CHAT_MODALS.any { player.ui.containsModal(it) }
            if (chatOnly && player.activeCoroutine == null) player.ifClose()
            return
        }
        advance(ticks = 1)
    }
}

/** The test world has no map locs, and Prison Pete looks for the three doors when he starts. */
internal fun GameTestScope.placePrisonDoors() {
    val doors =
        listOf("loc.prisonpete_door_1", "loc.prisonpete_door_2", "loc.prisonpete_door_3")
    for ((index, tile) in PrisonPeteRandomEvent.DOOR_TILES.withIndex()) {
        placeMapLoc(tile, doors[index], LocShape.CentrepieceStraight, LocAngle.West)
    }
}

private val CHAT_MODALS =
    listOf(
        "interface.chatmenu",
        "interface.chat_left",
        "interface.chat_right",
        "interface.messagebox",
        "interface.objectbox",
    )
