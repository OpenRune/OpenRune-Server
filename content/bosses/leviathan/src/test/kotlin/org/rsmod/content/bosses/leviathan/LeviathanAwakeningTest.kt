package org.rsmod.content.bosses.leviathan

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
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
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
class LeviathanAwakeningTest {
    enum class Climb(val answer: Int?, val orbsSpent: Int, val awakened: Boolean?) {
        Accepted(answer = 1, orbsSpent = 1, awakened = true),
        Declined(answer = 2, orbsSpent = 0, awakened = false),
        OrbsGoneDuringPrompt(answer = 1, orbsSpent = 0, awakened = null),
        BossAlreadyThere(answer = null, orbsSpent = 0, awakened = null),
    }

    @OptIn(InternalApi::class)
    @ParameterizedTest
    @EnumSource(Climb::class)
    fun `one orb is spent to awaken the boss and none otherwise`(climb: Climb) {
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
        val events = EventBus()
        val collision = CollisionFlagMap().apply { allocateIfAbsent(START.x, START.z, START.level) }
        val manager = mockk<InstanceManager> { every { sessionForPlayer(player) } returns mockk() }
        val fights =
            mockk<LeviathanFights>(relaxed = true) {
                every { hasBoss(any()) } returns (climb == Climb.BossAlreadyThere)
            }
        val script = LeviathanInstance(BossInstanceRegistry(), fights)
        Guice.createInjector(
                Module { binder ->
                    binder.bind(InstanceManager::class.java).toInstance(manager)
                    binder.bind(MapClock::class.java).toInstance(MapClock(100))
                }
            )
            .injectMembers(script)
        val access =
            ProtectedAccessContextFactory.empty()
                .copy(getEventBus = { events }, getAlignment = { TextAlignment() }, getCollision = { collision })
        val climbIn =
            LeviathanInstance::class
                .java
                .getDeclaredMethod("climb", ProtectedAccess::class.java, Continuation::class.java)
                .apply { isAccessible = true }

        withInventoryTransactions(ScriptContext(events, CheatCommandMap(), EngineQueueCache())) {
            val coroutine =
                player.launch {
                    suspendCoroutineUninterceptedOrReturn<Unit> {
                        climbIn.invoke(script, ProtectedAccess(player, this, access), it)
                    }
                }
            assertEquals(climb.answer != null, coroutine.isAwaiting(ResumePauseButtonInput::class))
            if (climb == Climb.OrbsGoneDuringPrompt) {
                player.inv.set(0, null)
                player.inv.set(1, null)
            }
            val orbs = player.inv.count(ORB)
            climb.answer?.let { answer ->
                val choice = ResumePauseButtonInput("component.chatmenu:options", answer)
                repeat(2) { player.resumeActiveCoroutine(choice) }
            }
            player.currentMapClock++
            player.processedMapClock++
            player.advanceActiveCoroutine()

            assertEquals(climb.orbsSpent, orbs - player.inv.count(ORB))
            verify(exactly = if (climb.awakened == true) 1 else 0) {
                fights.beginEncounter(any(), player, any(), awakened = true)
            }
            verify(exactly = if (climb.awakened == false) 1 else 0) {
                fights.beginEncounter(any(), player, any(), awakened = false)
            }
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
        private val START = CoordGrid(2069, 6370, 0)
    }
}
