package org.rsmod.content.bosses.vardorvis

import com.google.inject.Guice
import com.google.inject.Module
import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.region.InstanceAreaResolver
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.region.Region
import org.rsmod.game.region.zone.RegionZoneCopy
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.api.invtx.set

@ResourceLock("ServerCacheManager")
class VardorvisInstanceTest {
    enum class Entry {
        OtherInstanceOwned,
        OrbAvailable,
        OrbRemovedDuringPrompt,
    }

    @OptIn(InternalApi::class)
    @ParameterizedTest
    @EnumSource(Entry::class)
    fun `orb is spent only to awaken an available boss`(entry: Entry) {
        ServerCacheManager.init(242).close()
        val client = mockk<Client<Any, Any>>(relaxed = true)
        val player = Player().apply {
            this.client = client
            uuid = 1L
            slotId = 1
            assignUid()
            coords = CoordGrid(1117, 3428, 0)
            currentMapClock = 100
            processedMapClock = 100
            inv = Inventory.create("inv.inv")
            worn = Inventory.create("inv.worn")
            inv.set(0, InvObj(ORB, 1))
            inv.set(1, InvObj(ORB, 1))
        }
        val before = player.inv.objs.toList()
        val clock = MapClock(100)
        val events = EventBus()
        val context = ScriptContext(events, CheatCommandMap(), EngineQueueCache())
        val region = Region(CoordGrid(10240, 64, 0), CoordGrid(10367, 191, 0), uid = 1, slot = 1)
        region.registerZone(RegionZoneCopy(ZoneKey.from(player.coords), 0, null), region.southWestZone)
        val regions = mockk<RegionRepository> {
            every { add(any()) } returns region
            every { protect(region) } returns Unit
        }
        val collision = CollisionFlagMap().apply {
            allocateIfAbsent(region.southWest.x, region.southWest.z, 0)
        }
        val manager = InstanceManager(
            regions, mockk(relaxed = true), mockk(), events, InstanceAreaResolver(), clock, collision,
        )
        val registry = BossInstanceRegistry()
        val script = VardorvisInstance(registry)
        Guice.createInjector(Module { binder ->
            binder.bind(InstanceManager::class.java).toInstance(manager)
            binder.bind(MapClock::class.java).toInstance(clock)
        }).injectMembers(script)
        with(script) { context.startup() }
        val spec = checkNotNull(registry.first())
        val (level, mx, mz, lx, lz) = spec.area.npcSpawns.single().coord
        val bossZone = ZoneKey.from(CoordGrid(level, mx, mz, lx, lz))
        region.registerZone(RegionZoneCopy(bossZone, 0, null), ZoneKey.from(region.southWest.translateX(8)))
        if (entry == Entry.OtherInstanceOwned) {
            val otherSpec = spec.copy(spawnOnFirstJoin = true)
            val created = manager.create(player, "other-boss", otherSpec, InstanceAccess.Private, clock.cycle)
            assertTrue(created is InstanceManager.Result.Created)
        }

        val accessContext = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events },
            getAlignment = { TextAlignment() },
            getCollision = { collision },
        )
        val enterInstance = VardorvisInstance::class.java.getDeclaredMethod(
            "enterInstance", ProtectedAccess::class.java, Continuation::class.java,
        ).apply { isAccessible = true }
        val pending = VardorvisInstance::class.java.getDeclaredField("pendingAwakened")
            .apply { isAccessible = true }.get(script) as Set<*>

        withInventoryTransactions(context) {
            val coroutine = player.launch {
                suspendCoroutineUninterceptedOrReturn<Unit> {
                    enterInstance.invoke(script, ProtectedAccess(player, this, accessContext), it)
                }
            }
            assertTrue(coroutine.isAwaiting(ResumePauseButtonInput::class))
            if (entry == Entry.OrbRemovedDuringPrompt) {
                player.inv.set(0, null)
                player.inv.set(1, null)
            }
            val yes = ResumePauseButtonInput("component.chatmenu:options", 1)
            repeat(2) { player.resumeActiveCoroutine(yes) }
            player.currentMapClock++
            player.processedMapClock++
            player.advanceActiveCoroutine()
            if (entry == Entry.OtherInstanceOwned) {
                verify {
                    client.write(match { it is MessageGame && it.message == "You already have an active instance." })
                }
                assertAll(
                    { assertEquals(before, player.inv.objs.toList()) },
                    { assertFalse(player in pending) },
                    { assertNull(manager.sessionForPlayer(player)) },
                )
            } else {
                val session = checkNotNull(manager.sessionForPlayer(player))
                val boss = manager.npcsForInstance(session.id).single()
                val awakened = entry == Entry.OrbAvailable
                assertAll(
                    { assertEquals(if (awakened) 1 else 0, player.inv.count(ORB)) },
                    { assertEquals(if (awakened) 1 else 0, boss.vars["varn.awakened_state"]) },
                    { assertEquals(boss.type.hitpoints * (if (awakened) 2 else 1), boss.hitpoints) },
                )
            }
        }
    }

    private fun withInventoryTransactions(context: ScriptContext, block: () -> Unit) {
        val fields = listOf(
            "InvTransactionsScriptKt" to "cachedInventoryTransactions",
            "VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
        ).map { (owner, name) ->
            val field = Class.forName("org.rsmod.api.invtx.$owner").getDeclaredField(name)
                .apply { isAccessible = true }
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
    }
}
