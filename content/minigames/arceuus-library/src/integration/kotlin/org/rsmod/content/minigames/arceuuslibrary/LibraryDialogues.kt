package org.rsmod.content.minigames.arceuuslibrary

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.ui.UserInterface

private val DIALOGUES =
    listOf(
        "interface.chat_left" to "component.chat_left:continue",
        "interface.chat_right" to "component.chat_right:continue",
        "interface.chatmenu" to "component.chatmenu:options",
        "interface.objectbox" to "component.objectbox:universe",
    )

/** Clicks through the open dialogue, picking [choices] from its menus and then the first option. */
internal fun GameTestScope.converse(vararg choices: Int) {
    val picks = ArrayDeque(choices.toList())
    advance()
    repeat(50) {
        if (openDialogue() == null && !player.isAccessProtected) return
        click(picks)
        advance()
    }
    error("Stuck in ${openDialogue()}")
}

/** Closes the chat and resumes with its button, as the packet handler does. */
private fun GameTestScope.click(picks: ArrayDeque<Int>) {
    val (chat, button) = openDialogue() ?: return
    val sub = if (chat == "interface.chatmenu") picks.removeFirstOrNull() ?: 1 else -1
    val modal = player.ui.modals.getComponent(UserInterface(chat.asRSCM(RSCMType.INTERFACE)))
    player.ui.queueClose(checkNotNull(modal))
    player.resumeActiveCoroutine(ResumePauseButtonInput(button, sub))
}

private fun GameTestScope.openDialogue(): Pair<String, String>? =
    DIALOGUES.firstOrNull { (chat, _) -> player.ui.containsModal(chat) }
