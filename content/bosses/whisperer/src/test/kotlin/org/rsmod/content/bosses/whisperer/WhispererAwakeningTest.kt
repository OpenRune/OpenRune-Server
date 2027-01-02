package org.rsmod.content.bosses.whisperer

import com.google.inject.Guice
import com.google.inject.Module
import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.api.invtx.set

@ResourceLock("ServerCacheManager")
class WhispererAwakeningTest {
    enum class Disturb(val answer: Int?, val orbsSpent: Int, val starts: Boolean) {
        Accepted(answer = 1, orbsSpent = 1, starts = true),
        Declined(answer = 2, orbsSpent = 0, starts = true),
        OrbsGoneDuringPrompt(answer = 1, orbsSpent = 0, starts = false),
        OrbFromAnEarlierKill(answer = null, orbsSpent = 0, starts = true),
    }

    @OptIn(InternalApi::class)
    @ParameterizedTest
    @EnumSource(Disturb::class)
    fun `one orb is spent to awaken the boss and none otherwise`(disturb: Disturb) {
        ServerCacheManager.init(242).close()
        val player =
            Player().apply {
                uuid = 1L
                slotId = 1
                assignUid()
                coords = START
                currentMapClock = 100
                processedMapClock = 100
                inv = Inventory.create("inv.inv")
                worn = Inventory.create("inv.worn")
                inv.set(0, InvObj(ORB, 1))
                inv.set(1, InvObj(ORB, 1))
            }
        val figure =
            Npc(ServerCacheManager.getNpc("npc.whisperer_spawn")!!, START.translate(-1, -3)).apply {
                slotId = 1
            }
        val events = EventBus()
        val collision = CollisionFlagMap().apply { allocateIfAbsent(START.x, START.z, START.level) }
        val manager = mockk<InstanceManager> { every { sessionForPlayer(player) } returns mockk() }
        val barrier =
            mockk<WhispererBarrier>(relaxed = true) {
                every { isFresh(any()) } returns (disturb != Disturb.OrbFromAnEarlierKill)
            }
        val script =
            WhispererInstance(
                BossInstanceRegistry(),
                mockk(relaxed = true),
                mockk(relaxed = true),
                barrier,
                mockk(relaxed = true),
                events,
            )
        Guice.createInjector(
                Module { binder ->
                    binder.bind(InstanceManager::class.java).toInstance(manager)
                    binder.bind(MapClock::class.java).toInstance(MapClock(100))
                }
            )
            .injectMembers(script)
        val access =
            ProtectedAccessContextFactory.empty()
                .copy(
                    getEventBus = { events },
                    getAlignment = { TextAlignment() },
                    getCollision = { collision },
                    getTeleportValidator = { PlayerTeleportValidator(emptySet()) },
                    getAreaChecker = { mockk(relaxed = true) },
                )
        val disturbFigure =
            WhispererInstance::class
                .java
                .getDeclaredMethod(
                    "disturb",
                    ProtectedAccess::class.java,
                    Npc::class.java,
                    Continuation::class.java,
                )
                .apply { isAccessible = true }

        withInventoryTransactions(ScriptContext(events, CheatCommandMap(), EngineQueueCache())) {
            val coroutine =
                player.launch {
                    suspendCoroutineUninterceptedOrReturn<Unit> {
                        val protectedAccess = ProtectedAccess(player, this, access)
                        disturbFigure.invoke(script, protectedAccess, figure, it)
                    }
                }
            val asked = coroutine.isAwaiting(ResumePauseButtonInput::class)
            assertEquals(disturb.answer != null, asked)
            if (disturb == Disturb.OrbsGoneDuringPrompt) {
                player.inv.set(0, null)
                player.inv.set(1, null)
            }
            val orbs = player.inv.count(ORB)
            disturb.answer?.let { answer ->
                val choice = ResumePauseButtonInput("component.chatmenu:options", answer)
                repeat(2) { player.resumeActiveCoroutine(choice) }
            }
            player.currentMapClock++
            player.processedMapClock++
            player.advanceActiveCoroutine()

            assertEquals(disturb.orbsSpent, orbs - player.inv.count(ORB))
            verify(exactly = if (disturb.starts) 1 else 0) { barrier.close(any()) }
        }
    }

    private fun withInventoryTransactions(context: ScriptContext, block: () -> Unit) {
        val fields =
            listOf(
                    "InvTransactionsScriptKt" to "cachedInventoryTransactions",
                    "VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
                )
                .map { (owner, name) ->
                    val field =
                        Class.forName("org.rsmod.api.invtx.$owner").getDeclaredField(name).apply {
                            isAccessible = true
                        }
                    field to field.get(null)
                }
        val storage = InvVirtualStorageHolder.instance
        try {
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) { context.startup() }
            block()
        } finally {
            fields.forEach { (field, previous) -> field.set(null, previous) }
            InvVirtualStorageHolder.instance = storage
        }
    }

    private companion object {
        private const val ORB = "obj.dt2_awakeners_orb"
        private val START = CoordGrid(2656, 6371, 0)
    }
}
