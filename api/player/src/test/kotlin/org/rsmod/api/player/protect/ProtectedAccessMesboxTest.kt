package org.rsmod.api.player.protect

import dev.openrune.ServerCacheManager
import dev.openrune.types.aconverted.interf.IfSubType
import java.util.concurrent.CancellationException
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import net.rsprot.protocol.game.outgoing.interfaces.IfCloseSub
import net.rsprot.protocol.game.outgoing.interfaces.IfOpenSub
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.ui.closeSubs
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.player.ui.ifCloseChat
import org.rsmod.api.player.ui.ifOpenSub
import org.rsmod.api.testing.capture.CaptureClient
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.ui.Component

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ProtectedAccessMesboxTest {
    private val client = CaptureClient()
    private val events = EventBus()
    private val coroutine = GameCoroutine("mesbox-test")
    private val player = Player(client = client).apply { activeCoroutine = coroutine }
    private val context = ProtectedAccessContextFactory.empty()
        .copy(getEventBus = { events }, getAlignment = { TextAlignment() })
    private val reset = RunClientScript(1508, listOf("0"))
    private val target get() = Component(ServerCacheManager.fromComponent(CHAT_MODAL).packed)
    private val close get() = IfCloseSub(target.parent, target.child)

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `continue resets chat state once before actual close`(explicit: Boolean) {
        openMessagebox { if (explicit) player.ifCloseChat(events) }

        continueMessagebox()

        assertEquals(listOf(reset, close), client.outgoingMessages)
    }

    @Test
    fun `continue resets chat state before the next page replaces the messagebox`() {
        openMessagebox { player.ifOpenSub("interface.chat_left", CHAT_MODAL, IfSubType.Modal, events) }

        continueMessagebox()

        assertEquals(reset, client.outgoingMessages[0])
        assertEquals(client.single<IfOpenSub>(), client.outgoingMessages[1])
        assertEquals(0, client.countOf<IfCloseSub>())
    }

    @Test
    fun `interruption closes the messagebox before resetting chat state`() {
        openMessagebox { error("Interrupted dialogue continued") }

        player.ifClose(events)

        assertEquals(listOf(close, reset), client.outgoingMessages.filter { it is IfCloseSub || it is RunClientScript })
    }

    private fun openMessagebox(after: () -> Unit = {}) {
        val dialogue: suspend () -> Unit = {
            ProtectedAccess(player, coroutine, context).mesbox("A message.")
            after()
        }
        dialogue.startCoroutine(Continuation(EmptyCoroutineContext) {
            if (it.exceptionOrNull() !is CancellationException) it.getOrThrow()
        })
        client.clearOutgoing()
    }

    private fun continueMessagebox() {
        player.ui.queueClose(target)
        coroutine.resumeWith(ResumePauseButtonInput("component.messagebox:continue", -1))
        if (target.packed in player.ui.closeQueue) player.closeSubs(target, events)
    }

    companion object {
        private const val CHAT_MODAL = "component.chatbox:chatmodal"

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}
