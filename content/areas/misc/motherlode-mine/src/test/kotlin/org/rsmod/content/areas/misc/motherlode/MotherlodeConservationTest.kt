package org.rsmod.content.areas.misc.motherlode

import com.fasterxml.jackson.databind.ObjectMapper
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import io.mockk.every
import io.mockk.mockk
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.account.character.main.CharacterAccountApplier
import org.rsmod.api.account.character.main.CharacterAccountRepository
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.areas.misc.motherlode.PayDirtOre.Adamantite
import org.rsmod.content.areas.misc.motherlode.PayDirtOre.Coal
import org.rsmod.content.areas.misc.motherlode.PayDirtOre.Gold
import org.rsmod.content.areas.misc.motherlode.PayDirtOre.Nugget
import org.rsmod.content.areas.misc.motherlode.PayDirtOre.Runite
import org.rsmod.content.areas.misc.motherlode.circuit.MotherlodeWaterCircuit
import org.rsmod.content.areas.misc.motherlode.scripts.MotherlodeMachineScript
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@OptIn(InternalApi::class)
class MotherlodeConservationTest {
    @Test
    fun `two pending deposits each keep their own three nuggets`() {
        val f = Fixture()
        f.deposit(Nugget to 3, Coal to 25)
        f.deposit(Nugget to 3, Coal to 25)
        f.drain()
        f.assertSack(Nugget to 6, Coal to 50)
    }

    @Test
    fun `unequal pending deposits conserve every ore`() {
        val f = Fixture()
        f.deposit(Nugget to 2, Adamantite to 3, Coal to 7)
        f.deposit(Nugget to 3, Runite to 1, Coal to 24)
        f.drain()
        f.assertSack(Nugget to 5, Runite to 1, Adamantite to 3, Coal to 31)
    }

    @Test
    fun `over cap deposit drops only its excess and queue matches accepted ore`() {
        val f = Fixture()
        f.deposit(Nugget to 5, Coal to 23)
        f.circuit.tick()
        f.deposit(Nugget to 3, Coal to 25)
        repeat(12) { f.circuit.tick() }
        assertEquals(26, f.player.sackTotal)
        assertEquals(28, f.player.cleaningPayDirtTotal)
        f.circuit.tick()
        f.assertSack(Nugget to 6, Coal to 48)
        assertEquals(0, f.player.cleaningPayDirtTotal)
    }

    @Test
    fun `mixed held and fallback outcomes are capped per deposit`() {
        val f = Fixture()
        f.roll = 0.0
        f.deposit(Nugget to 2, Coal to 5, untracked = 21)
        f.roll = 1.0
        f.deposit(Nugget to 3, untracked = 25)
        f.drain()
        f.assertSack(Nugget to 6, Coal to 30)
    }

    @Test
    fun `sack capacity is retained for both sack sizes`() {
        for (larger in listOf(false, true)) {
            val f = Fixture()
            f.player.hasLargerSack = larger
            val capacity = f.player.sackCapacity
            f.player.setSackCount(Coal, 100)
            f.player.setSackCount(Gold, capacity - 108)
            f.deposit(Nugget to 3, Coal to 25)
            assertEquals(20, f.player.inv.count(MotherlodeMine.PAYDIRT))
            assertEquals(20, f.player.heldPayDirtCount(Coal))
            f.drain()
            assertEquals(capacity, f.player.sackTotal)
            assertEquals(3, f.player.sackCount(Nugget))
            assertEquals(0, f.player.cleaningPayDirtTotal)
        }
    }

    @Test
    fun `saved perm vars restore pending ore and drain exactly once`() {
        val f = Fixture()
        f.deposit(Nugget to 3, Coal to 25)
        f.deposit(Nugget to 3, Coal to 25)
        f.circuit.remove(f.player)

        val saved = repository.capture(f.player).varps

        val restored = Fixture()
        restored.player.vars.backing.putAll(saved)
        assertEquals(6, restored.player.vars[Nugget.cleaningVarbit])
        repeat(2) { restored.circuit.resume(restored.player) }
        restored.drain()
        restored.assertSack(Nugget to 6, Coal to 50)
        restored.circuit.resume(restored.player)
        restored.drain()
        restored.assertSack(Nugget to 6, Coal to 50)
    }

    private class Fixture {
        var roll = 0.0
        val events = EventBus()
        val player = Player().apply {
            client = mockk<Client<Any, Any>>(relaxed = true)
            uuid = 1L
            slotId = 1
            assignUid()
            coords = MotherlodeMine.LOWER_HOPPER
            inv = inventory("inv.inv", 28)
            worn = inventory("inv.worn", 14)
            statMap.setBaseLevel("stat.mining", 99)
            statMap.setCurrentLevel("stat.mining", 99)
            statMap.setXP("stat.mining", 13_034_431)
        }
        val circuit =
            MotherlodeWaterCircuit(
                mockk<LocRepository>(relaxed = true),
                mockk<NpcRepository>(relaxed = true),
                CollisionFlagMap().apply {
                    val start = MotherlodeMine.PAYDIRT_CHANNEL_START
                    val end = MotherlodeMine.PAYDIRT_CHANNEL_END
                    for (z in end.z..start.z) allocateIfAbsent(start.x, z, start.level)
                },
                MapClock(),
                XpModifiers(emptySet()),
            )
        private val random = mockk<GameRandom> { every { randomDouble() } answers { roll } }
        private val context =
            ProtectedAccessContextFactory.empty().copy(
                getEventBus = { events },
                getRandom = { random },
            )

        init {
            with(MotherlodeMachineScript(circuit)) {
                ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        fun deposit(vararg held: Pair<PayDirtOre, Int>, untracked: Int = 0) {
            for (slot in player.inv.indices) player.inv[slot] = null
            var slot = 0
            for ((ore, count) in held) {
                repeat(count) {
                    player.inv[slot++] = InvObj(MotherlodeMine.PAYDIRT, 1)
                    player.addHeldPayDirt(ore)
                }
            }
            repeat(untracked) { player.inv[slot++] = InvObj(MotherlodeMine.PAYDIRT, 1) }
            val type = checkNotNull(ServerCacheManager.getObject("loc.motherlode_hopper".asRSCM()))
            val loc = BoundLocInfo(player.coords, LocEntity(type.id, 10, 0), 0, 1, 1, 0)
            val access = ProtectedAccess(player, GameCoroutine("motherlode-test"), context)
            var outcome: Result<Unit>? = null
            val action: suspend () -> Unit = {
                assertTrue(events.publish(access, LocEvents.Op1(loc, loc, type)))
            }
            action.startCoroutine(
                object : Continuation<Unit> {
                    override val context = EmptyCoroutineContext

                    override fun resumeWith(result: Result<Unit>) {
                        outcome = result
                    }
                }
            )
            checkNotNull(outcome) { "Hopper deposit unexpectedly suspended" }.getOrThrow()
        }

        fun drain() = repeat(CLEANING_TICKS) { circuit.tick() }

        fun assertSack(vararg expected: Pair<PayDirtOre, Int>) {
            val want = expected.toMap()
            for (ore in PayDirtOre.entries) {
                assertEquals(want[ore] ?: 0, player.sackCount(ore), ore.name)
            }
        }

        private fun inventory(name: String, size: Int) =
            Inventory(checkNotNull(ServerCacheManager.getInventory(name.asRSCM())), arrayOfNulls(size))
    }

    companion object {
        private const val CLEANING_TICKS = 13
        private val repository = CharacterAccountRepository(ObjectMapper(), mockk<CharacterAccountApplier>())
        private val restoreGlobals = mutableListOf<() -> Unit>()

        @JvmStatic
        @BeforeAll
        fun setup() {
            ServerCacheManager.init(242).close()
            for ((owner, name) in
                listOf(
                    "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                    "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
                )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                restoreGlobals += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            restoreGlobals += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun teardown() {
            restoreGlobals.asReversed().forEach { it() }
            restoreGlobals.clear()
        }
    }
}
