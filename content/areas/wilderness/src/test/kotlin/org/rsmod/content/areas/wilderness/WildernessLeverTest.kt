package org.rsmod.content.areas.wilderness

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.interact.LocInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.capture.CaptureClient
import org.rsmod.content.travel.maptransports.MapTransportScript
import org.rsmod.content.travel.maptransports.MapTransportTable
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class WildernessLeverTest {
    private val client = CaptureClient()
    private val player =
        Player(client = client).apply {
            coords = DESERTED_KEEP
            currentMapClock = 100
        }

    @Test
    fun `deserted keep lever leaves the deep wilderness with both messages`() {
        pullDesertedKeepLever()
        assertEquals(ARDOUGNE, player.coords)
        assertEquals(
            listOf("You pull the lever...", "... and teleport out of the Wilderness."),
            messages(),
        )
    }

    @Test
    fun `tele block stops the deserted keep lever without lever messages`() {
        VarPlayerIntMapSetter.set(player, "varbit.teleblock_cycles", 100)
        client.clearOutgoing()
        pullDesertedKeepLever()
        assertEquals(DESERTED_KEEP, player.coords)
        assertEquals(listOf("A teleport block has been cast on you."), messages())
    }

    private fun messages(): List<String> = client.mapOf<MessageGame, String> { it.message }

    private fun pullDesertedKeepLever() {
        val events = EventBus()
        val script = MapTransportScript(MapTransportTable())
        with(script) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }

        val collision = CollisionFlagMap()
        collision.allocateIfAbsent(ARDOUGNE.x, ARDOUGNE.z, ARDOUGNE.level)
        val areas = mockk<AreaChecker> { every { inArea(any(), any()) } returns true }
        val validator = PlayerTeleportValidator(setOf(WildernessTeleportHook()))
        val context =
            ProtectedAccessContextFactory.empty()
                .copy(
                    getEventBus = { events },
                    getCollision = { collision },
                    getAreaChecker = { areas },
                    getTeleportValidator = { validator },
                )

        val id = "loc.wildoutlever".asRSCM(RSCMType.LOC)
        val lever = BoundLocInfo(DESERTED_KEEP, LocEntity(id, 4, 0), 0, 1, 1, 0)
        val interactions = LocInteractions(mockk(), events)
        val trigger = checkNotNull(interactions.opTrigger(player, lever, InteractionOp.Op1))
        val access = ProtectedAccess(player, GameCoroutine(), context)
        var outcome: Result<Unit>? = null
        val pull: suspend () -> Unit = { assertTrue(events.publish(access, trigger)) }
        pull.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
        checkNotNull(outcome) { "Lever pull unexpectedly suspended" }.getOrThrow()
    }

    companion object {
        private val DESERTED_KEEP = CoordGrid(3153, 3923, 0)
        private val ARDOUGNE = CoordGrid(2562, 3311, 0)

        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(242).close()
        }
    }
}
