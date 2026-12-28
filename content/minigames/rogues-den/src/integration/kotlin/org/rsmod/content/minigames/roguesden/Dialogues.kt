package org.rsmod.content.minigames.roguesden

import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc

private const val MAX_PAGES = 40
private const val CHOICE = "interface.chatmenu"

private val CONTINUE_BUTTONS =
    mapOf(
        "interface.chat_left" to "component.chat_left:continue",
        "interface.chat_right" to "component.chat_right:continue",
        "interface.messagebox" to "component.messagebox:continue",
        CHOICE to "component.chatmenu:options",
    )

internal fun GameTestScope.talkTo(name: String) {
    val npc = Npc(name, player.coords.translateZ(1))
    player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(npc))) }
}

/** Clicks through the dialogue, picking [choices] whenever it asks. */
internal fun GameTestScope.finishDialogue(vararg choices: Int) {
    val picks = choices.iterator()
    repeat(MAX_PAGES) {
        if (player.activeCoroutine == null) {
            player.ifClose(eventBus)
            return
        }
        if (player.isDelayed) {
            advance()
            return@repeat
        }
        val page = CONTINUE_BUTTONS.keys.first(player.ui::containsModal)
        val pick = if (page == CHOICE) picks.nextInt() else -1
        player.resumeActiveCoroutine(ResumePauseButtonInput(CONTINUE_BUTTONS.getValue(page), pick))
    }
    error("The dialogue did not end.")
}
