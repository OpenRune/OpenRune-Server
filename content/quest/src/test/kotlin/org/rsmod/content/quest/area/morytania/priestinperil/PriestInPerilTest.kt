package org.rsmod.content.quest.area.morytania.priestinperil

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class PriestInPerilTest {
    @Test
    fun `mixed essence hand-ins take only unnoted essence up to the outstanding count`() {
        val f = Fixture(PriestInPeril.ESSENCE_START)
        for (i in 0..9) f.player.inv[i] = InvObj(RUNE, 1)
        for (i in 10..19) f.player.inv[i] = InvObj(PURE, 1)
        f.player.inv[20] = InvObj("obj.cert_blankrune", 500)
        assertEquals(20, f.script.takeEssence(f.access, Int.MAX_VALUE))
        assertEquals(30, f.stage)
        assertEquals(0, f.player.inv.count(RUNE) + f.player.inv.count(PURE))
        assertEquals(500, f.player.inv.count("obj.cert_blankrune"))
        for (i in 0..27) f.player.inv[i] = InvObj(PURE, 1)
        assertEquals(28, f.script.takeEssence(f.access, Int.MAX_VALUE))
        assertEquals(58, f.stage)
        for (i in 0..4) f.player.inv[i] = InvObj(RUNE, 1)
        assertEquals(2, f.script.takeEssence(f.access, Int.MAX_VALUE))
        assertEquals(3, f.player.inv.count(RUNE))
        assertEquals(PriestInPeril.COMPLETE - 1, f.stage)
        assertEquals(1, f.player.vars[PriestInPeril.ALL_ESSENCE_DELIVERED])
        assertEquals(0, f.script.essenceRemaining(f.player))
        val before = f.snapshot()
        assertEquals(0, f.script.takeEssence(f.access, Int.MAX_VALUE))
        assertEquals(before, f.snapshot())
    }

    @Test
    fun `single hand-ins move exactly one piece per use`() {
        val f = Fixture(PriestInPeril.ESSENCE_START)
        f.player.inv[0] = InvObj(RUNE, 1)
        f.player.inv[1] = InvObj(PURE, 1)
        assertEquals(1, f.script.takeEssence(f.access, 1))
        assertEquals(1, f.player.inv.count(RUNE) + f.player.inv.count(PURE))
        assertEquals(PriestInPeril.ESSENCE_START + 1, f.stage)
        assertEquals(1, f.script.takeEssence(f.access, 1))
        assertEquals(0, f.player.inv.count(RUNE) + f.player.inv.count(PURE))
        assertEquals(0, f.script.takeEssence(f.access, 1))
        assertEquals(PriestInPeril.ESSENCE_START + 2, f.stage)
    }

    @Test
    fun `notes banked essence and the wrong stage never move any item`() {
        val f = Fixture(PriestInPeril.ESSENCE_START)
        f.player.inv[0] = InvObj("obj.cert_blankrune", 50)
        f.player.inv[1] = InvObj("obj.cert_blankrune_high", 50)
        f.player.invMap.getOrPut("inv.bank")[0] = InvObj(RUNE, 50)
        val before = f.snapshot()
        assertEquals(0, f.script.takeEssence(f.access, Int.MAX_VALUE))
        assertEquals(before, f.snapshot())
        for (stage in 0 until PriestInPeril.ESSENCE_START) {
            val g = Fixture(stage)
            g.player.inv[0] = InvObj(RUNE, 1)
            val unchanged = g.snapshot()
            assertEquals(0, g.script.takeEssence(g.access, Int.MAX_VALUE))
            assertEquals(unchanged, g.snapshot())
        }
    }

    @Test
    fun `reward is granted exactly once and a full inventory keeps the delivered essence`() {
        val f = Fixture(PriestInPeril.ESSENCE_START)
        for (i in 0 until 28) f.player.inv[i] = InvObj(RUNE, 1)
        assertEquals(28, f.script.takeEssence(f.access, Int.MAX_VALUE))
        for (i in 0 until 28) f.player.inv[i] = InvObj(RUNE, 1)
        assertEquals(22, f.script.takeEssence(f.access, Int.MAX_VALUE))
        f.fill()
        val full = f.snapshot()
        assertFalse(f.script.quest.completeQuest(f.access))
        assertEquals(full, f.snapshot())
        f.player.inv[0] = null
        assertTrue(f.script.quest.completeQuest(f.access))
        assertEquals(PriestInPeril.COMPLETE, f.stage)
        assertEquals(1, f.player.inv.count(PriestInPeril.WOLFBANE))
        assertEquals(1406, f.player.statMap.getXP("stat.prayer"))
        assertTrue(f.script.quest.completeQuest(f.access))
        assertEquals(1, f.player.inv.count(PriestInPeril.WOLFBANE))
        assertEquals(1406, f.player.statMap.getXP("stat.prayer"))
    }

    @Test
    fun `the barrier needs the blessing after real completion`() {
        val f = Fixture(PriestInPeril.COMPLETE - 1)
        assertFalse(f.script.canPassBarrier(f.player))
        VarPlayerIntMapSetter.set(f.player, PriestInPeril.PROGRESS, PriestInPeril.COMPLETE)
        assertFalse(f.script.canPassBarrier(f.player))
        VarPlayerIntMapSetter.set(f.player, PriestInPeril.PROGRESS, PriestInPeril.BLESSED)
        assertTrue(f.script.canPassBarrier(f.player))
    }

    @Test
    fun `dying in the guardian chamber leaves the grave outside the trapdoor`() {
        val f = Fixture(PriestInPeril.DOG_REQUESTED)
        val travel = mockk<PriestInPerilTravel>()
        every { travel.isGuardianInstance(f.player) } returns true
        val hook = PriestInPerilDeathHook(travel)
        val handling = hook.handleDeath(f.death(pvp = false))
        assertNotNull(handling)
        assertEquals(PriestInPerilTravel.SURFACE_ENTRY, handling!!.grave?.coords)
        assertEquals(f.player, handling.dropReceiver)
        assertEquals(UntradeableHandling.DROP, handling.untradeableHandling)
        assertNull(hook.handleDeath(f.death(pvp = true)))
        every { travel.isGuardianInstance(f.player) } returns false
        assertNull(hook.handleDeath(f.death(pvp = false)))
    }

    private class Fixture(stage: Int) {
        val script = PriestInPeril()

        val player =
            Player().apply {
                client = SilentClient()
                uuid = 104L
                observerUUID = 104L
                slotId = 1
                assignUid()
                currentMapClock = 100
                processedMapClock = 100
                inv =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())),
                        arrayOfNulls(28),
                    )
                worn =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())),
                        arrayOfNulls(14),
                    )
            }

        val access =
            ProtectedAccess(
                player,
                GameCoroutine("priest-in-peril-test"),
                ProtectedAccessContextFactory.empty().copy(getEventBus = { EventBus() }),
            )

        init {
            VarPlayerIntMapSetter.set(player, PriestInPeril.PROGRESS, stage)
        }

        val stage
            get() = script.quest.getQuestStage(player)

        fun fill() {
            for (i in 0 until 28) player.inv[i] = InvObj("obj.black_bead", 1)
        }

        fun snapshot() =
            listOf(
                player.inv.objs.toList(),
                player.invMap.getOrPut("inv.bank").objs.toList(),
                stage,
                player.vars[PriestInPeril.ALL_ESSENCE_DELIVERED],
                player.vars["varp.qp"],
                player.statMap.getXP("stat.prayer"),
            )

        fun death(pvp: Boolean) =
            PlayerDeathContext(
                player = player,
                coords = CoordGrid(3405, 9900, 0),
                inWilderness = false,
                wildernessLevel = 0,
                inRevenantCaves = false,
                inInstance = true,
                isSkulled = false,
                hasProtectItem = false,
                recentPvpDamage = pvp,
                gamemode = 0,
                killer = null,
            )
    }

    private class SilentClient : Client<Any, Any> {
        override fun write(message: Any) {}

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private const val RUNE = "obj.blankrune"
        private const val PURE = "obj.blankrune_high"
        private val restored = mutableListOf<() -> Unit>()

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
            val oldPolicy = QuestRequirements.activePolicy()
            restored += { QuestRequirements.install(oldPolicy) }
            QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.RespectProgress))
            for ((owner, name) in
                listOf(
                    "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                    "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
                )) {
                val field =
                    Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                restored += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            restored += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}
