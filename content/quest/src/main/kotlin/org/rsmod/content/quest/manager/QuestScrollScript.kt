package org.rsmod.content.quest.manager

import jakarta.inject.Inject
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.ifCloseChat
import org.rsmod.api.player.ui.ifCloseSub
import org.rsmod.api.player.vars.boolVarp
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private typealias ScrollContinuation = suspend ProtectedAccess.() -> Unit

private val SCROLL_CONTINUATION = AttributeKey<ScrollContinuation>(temp = true)

private const val SCROLL_CONTINUE_QUEUE = "queue.quest_scroll_continue"

internal var Player.questScrollClosesFade by boolVarp("varp.quest_scroll_closes_fade")

/**
 * Runs [block] once the player closes the open quest scroll with its close button. Closing it any
 * other way (Escape, walking off) drops [block].
 */
fun ProtectedAccess.afterQuestScroll(block: ScrollContinuation) {
    player.attr[SCROLL_CONTINUATION] = block
}

class QuestScrollScript @Inject constructor(private val eventBus: EventBus) : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerSoftTimer(QUEST_DIALOGUE_CLOSE_TIMER) {
            player.clearSoftTimer(QUEST_DIALOGUE_CLOSE_TIMER)
            player.ifCloseChat(eventBus)
        }
        onPlayerSoftTimer(QUEST_SCROLL_CLOSE_TIMER) {
            player.clearSoftTimer(QUEST_SCROLL_CLOSE_TIMER)
            player.ifCloseSub("interface.questscroll", eventBus)
        }
        onIfModalButton("component.questscroll:close_button") { closeScroll() }
        onIfModalButton("component.quest_rating:close") { closeRating() }
        onIfClose("interface.questscroll") {
            player.attr.remove(SCROLL_CONTINUATION)
            if (player.questScrollClosesFade) {
                player.questScrollClosesFade = false
                Cinematic.closeFadeOverlay(player, eventBus)
            }
        }
        onPlayerQueueWithArgs<ScrollContinuation>(SCROLL_CONTINUE_QUEUE) { it.args(this) }
    }

    private fun ProtectedAccess.closeScroll() {
        val continuation = player.attr[SCROLL_CONTINUATION]
        player.attr.remove(SCROLL_CONTINUATION)
        ifCloseSub("interface.questscroll")
        // The client sends close_modal with this click, and the engine handles it after the
        // button, so the continuation runs from a queue that the modal close leaves alone.
        if (continuation != null) {
            queue(SCROLL_CONTINUE_QUEUE, 1, continuation)
        }
    }

    private fun ProtectedAccess.closeRating() {
        val continuation = player.attr[SCROLL_CONTINUATION]
        player.attr.remove(SCROLL_CONTINUATION)
        ifCloseSub("interface.questscroll")
        ifCloseSub("interface.quest_rating")
        if (continuation != null) {
            queue(SCROLL_CONTINUE_QUEUE, 1, continuation)
        }
    }
}
