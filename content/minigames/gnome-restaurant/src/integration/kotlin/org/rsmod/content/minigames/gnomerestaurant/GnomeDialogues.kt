package org.rsmod.content.minigames.gnomerestaurant

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.ui.UserInterface
import org.rsmod.map.CoordGrid

internal val RESTAURANT = CoordGrid(0, 38, 54, 18, 44)

private val DIALOGUES =
    listOf(
        "interface.chat_left" to "component.chat_left:continue",
        "interface.chat_right" to "component.chat_right:continue",
        "interface.chatmenu" to "component.chatmenu:options",
        "interface.objectbox" to "component.objectbox:universe",
        "interface.messagebox" to "component.messagebox:continue",
    )

internal fun GameTestScope.npc(type: String, at: CoordGrid = RESTAURANT.translateX(1)): Npc =
    spawnNpc(at, checkNotNull(ServerCacheManager.getNpc(type.asRSCM(RSCMType.NPC))))

internal fun GameTestScope.carried(obj: String): Int = player.inv.count(obj)

internal fun GameTestScope.idle(): Boolean = openDialogue() == null && !player.isAccessProtected

/** Clicks through the open dialogue, picking [choices] from its menus and then the first option. */
internal fun GameTestScope.converse(vararg choices: Int) {
    val picks = ArrayDeque(choices.toList())
    advance()
    repeat(200) {
        if (idle()) return
        click(picks)
        advance()
    }
    error("Stuck in ${openDialogue()}")
}

/** Clicks through the open dialogue until [done]. */
internal fun GameTestScope.converseUntil(done: () -> Boolean) {
    advance()
    repeat(200) {
        if (done()) return
        click(ArrayDeque())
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
