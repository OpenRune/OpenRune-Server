package org.rsmod.content.areas.wilderness

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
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
import org.rsmod.api.player.hook.ItemTeleportCaster
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.interact.LocInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.testing.capture.CaptureClient
import org.rsmod.content.travel.maptransports.LeverTeleport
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
import org.rsmod.game.seq.EntitySeq
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class WildernessLeverTest {
    private val client = CaptureClient()
    private val coroutine = GameCoroutine()
    private val player =
        Player(client = client).apply {
            coords = DESERTED_KEEP
            currentMapClock = 100
            processedMapClock = 100
            pendingSequence = EntitySeq.NULL
            activeCoroutine = coroutine
        }
    private val locRepo = mockk<LocRepository>(relaxed = true)
    private val worldRepo = mockk<WorldRepository>(relaxed = true)
    private var outcome: Result<Unit>? = null

    @Test
    fun `deserted keep lever plays the pull and cast before leaving the deep wilderness`() {
        pullDesertedKeepLever()
        assertEquals(DESERTED_KEEP.translateX(-1), player.pendingFaceSquare)
        assertEquals("seq.macro_lever_switch_down".asRSCM(RSCMType.SEQ), player.pendingSequence.id)
        verify(exactly = 0) { locRepo.change(any<BoundLocInfo>(), any<String>(), any()) }

        tick()
        verify(exactly = 1) { locRepo.change(any<BoundLocInfo>(), "loc.ikov_leverdown", any()) }

        tick()
        assertEquals("seq.human_castteleport".asRSCM(RSCMType.SEQ), player.pendingSequence.id)

        repeat(2) { tick() }
        assertEquals(DESERTED_KEEP, player.coords)
        assertEquals(listOf("You pull the lever..."), messages())

        tick()
        checkNotNull(outcome) { "Lever pull did not finish" }
        assertEquals(ARDOUGNE, player.coords)
        assertEquals(
            listOf("You pull the lever...", "... and teleport out of the Wilderness."),
            messages(),
        )
    }

    @Test
    fun `tele block stops the deserted keep lever before it is pulled`() {
        teleBlock()
        client.clearOutgoing()
        pullDesertedKeepLever()
        checkNotNull(outcome) { "Blocked lever pull unexpectedly suspended" }
        assertEquals(EntitySeq.NULL, player.pendingSequence)
        assertEquals(DESERTED_KEEP, player.coords)
        assertEquals(listOf(TELEBLOCK_DENIAL), messages())
    }

    @Test
    fun `tele block landing during the cast keeps the player at the lever`() {
        pullDesertedKeepLever()
        repeat(4) { tick() }
        teleBlock()
        tick()
        checkNotNull(outcome) { "Lever pull did not finish" }
        assertEquals(DESERTED_KEEP, player.coords)
        assertEquals(
            listOf("You pull the lever...", TELEBLOCK_DENIAL),
            messages(),
        )
    }

    @Test
    fun `mage arena lever animates in place and lands a tick sooner`() {
        player.coords = MAGE_ARENA_OUTSIDE
        pullMageArenaLever()
        repeat(3) { tick() }
        assertEquals(MAGE_ARENA_OUTSIDE, player.coords)

        tick()
        checkNotNull(outcome) { "Lever pull did not finish" }
        assertEquals(MAGE_ARENA_INSIDE, player.coords)
        assertEquals(
            listOf("You pull the lever...", "... and get teleported into the arena!"),
            messages(),
        )
        verify(exactly = 1) { worldRepo.locAnim(any<BoundLocInfo>(), "seq.pull_magearena_lever") }
        verify(exactly = 0) { locRepo.change(any<BoundLocInfo>(), any<String>(), any()) }
    }

    @Test
    fun `tele block stops the mage arena lever`() {
        player.coords = MAGE_ARENA_OUTSIDE
        teleBlock()
        client.clearOutgoing()
        pullMageArenaLever()
        checkNotNull(outcome) { "Blocked lever pull unexpectedly suspended" }
        assertEquals(MAGE_ARENA_OUTSIDE, player.coords)
        assertEquals(listOf(TELEBLOCK_DENIAL), messages())
    }

    private fun teleBlock() = VarPlayerIntMapSetter.set(player, "varbit.teleblock_cycles", 200)

    private fun messages(): List<String> = client.mapOf<MessageGame, String> { it.message }

    private fun tick() {
        player.currentMapClock++
        player.processedMapClock = player.currentMapClock
        player.pendingSequence = EntitySeq.NULL
        coroutine.advance()
        outcome?.getOrThrow()
    }

    private fun pullDesertedKeepLever() = pull("loc.wildoutlever", DESERTED_KEEP)

    private fun pullMageArenaLever() = pull("loc.magearena_lever_in", MAGE_ARENA_LEVER)

    private fun pull(loc: String, coords: CoordGrid) {
        val events = EventBus()
        val areas = mockk<AreaChecker> { every { inArea(any(), any()) } returns true }
        val validator = PlayerTeleportValidator(setOf(WildernessTeleportHook()))
        val levers = LeverTeleport(ItemTeleportCaster(validator, areas), locRepo, worldRepo)
        val script = MapTransportScript(MapTransportTable(), levers)
        with(script) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }

        val collision = CollisionFlagMap()
        for (destination in listOf(ARDOUGNE, MAGE_ARENA_INSIDE)) {
            collision.allocateIfAbsent(destination.x, destination.z, destination.level)
        }
        val context =
            ProtectedAccessContextFactory.empty()
                .copy(
                    getEventBus = { events },
                    getCollision = { collision },
                    getAreaChecker = { areas },
                    getTeleportValidator = { validator },
                )

        val lever = BoundLocInfo(coords, LocEntity(loc.asRSCM(RSCMType.LOC), 4, 0), 0, 1, 1, 0)
        val interactions = LocInteractions(mockk(), events)
        val trigger = checkNotNull(interactions.opTrigger(player, lever, InteractionOp.Op1))
        val access = ProtectedAccess(player, coroutine, context)
        val pull: suspend () -> Unit = { assertTrue(events.publish(access, trigger)) }
        pull.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
        outcome?.getOrThrow()
    }

    companion object {
        private const val TELEBLOCK_DENIAL =
            "A teleport block has been cast on you. It should wear off in 1 minute."
        private val DESERTED_KEEP = CoordGrid(3153, 3923, 0)
        private val ARDOUGNE = CoordGrid(2562, 3311, 0)
        private val MAGE_ARENA_LEVER = CoordGrid(3104, 3956, 0)
        private val MAGE_ARENA_OUTSIDE = CoordGrid(3105, 3956, 0)
        private val MAGE_ARENA_INSIDE = CoordGrid(3105, 3951, 0)

        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(242).close()
        }
    }
}
