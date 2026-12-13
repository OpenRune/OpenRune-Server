package org.rsmod.content.minigames.tempoross

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.droptable.ClueScrollDrops
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.random.GameRandom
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

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@OptIn(InternalApi::class)
class TemporossRewardsTransactionsTest {
    @Test
    fun `non-stackable reward is refused by a full inventory`() {
        val fixture = Fixture()
        fixture.fill(fixture.player.inv, "obj.bronze_dagger")
        val before = fixture.player.inv.objs.toList()

        val given =
            TemporossRewards.give(
                fixture.player,
                listOf(TemporossRewards.Reward("obj.dragon_harpoon")),
            ) { _, _ -> true }

        assertFalse(given)
        assertEquals(before, fixture.player.inv.objs.toList())
    }

    @Test
    fun `main and unique are rolled back together when only one fits`() {
        val fixture = Fixture()
        fixture.fill(fixture.player.inv, "obj.bronze_dagger")
        fixture.player.inv[27] = null
        val before = fixture.player.inv.objs.toList()

        val given =
            TemporossRewards.give(
                fixture.player,
                listOf(
                    TemporossRewards.Reward("obj.dragon_harpoon"),
                    TemporossRewards.Reward("obj.soaked_page", 5),
                ),
            ) { _, _ -> true }

        assertFalse(given)
        assertEquals(before, fixture.player.inv.objs.toList())
    }

    @Test
    fun `stackable reward merges into a full inventory`() {
        val fixture = Fixture()
        fixture.fill(fixture.player.inv, "obj.bronze_dagger")
        fixture.player.inv[0] = InvObj("obj.spirit_flakes", 5)

        val given =
            TemporossRewards.give(
                fixture.player,
                listOf(TemporossRewards.Reward("obj.spirit_flakes", 10)),
            ) { _, _ -> true }

        assertTrue(given)
        assertEquals(15, fixture.player.inv.count("obj.spirit_flakes"))
        assertEquals(27, fixture.player.inv.count("obj.bronze_dagger"))
    }

    @Test
    fun `casket stays when no reward fits`() {
        val fixture = Fixture()
        fixture.fill(fixture.player.inv, "obj.bronze_dagger")
        fixture.player.inv[0] = InvObj("obj.tempoross_reward_casket", 1)

        assertFalse(TemporossRewards.openCasket(fixture.player, fixture.random))
        assertEquals(1, fixture.player.inv.count("obj.tempoross_reward_casket"))
        assertEquals(27, fixture.player.inv.count("obj.bronze_dagger"))
    }

    @Test
    fun `casket opens and consumes exactly one`() {
        val fixture = Fixture()
        fixture.fill(fixture.player.inv, "obj.bronze_dagger")
        fixture.player.inv[0] = InvObj("obj.tempoross_reward_casket", 1)
        fixture.player.inv[1] = null
        val reward = fixture.cert("obj.rune_med_helm")

        assertTrue(TemporossRewards.openCasket(fixture.player, fixture.random))
        assertEquals(0, fixture.player.inv.count("obj.tempoross_reward_casket"))
        assertEquals(1, fixture.player.inv.count(reward))
    }

    @Test
    fun `casket can add a clue alongside the main reward`() {
        val fixture = Fixture()
        fixture.player.inv[0] = InvObj("obj.tempoross_reward_casket", 1)
        fixture.player.inv[1] = null
        every { fixture.random.of(19) } returns 0
        ClueScrollDrops.resolve = { _, tier -> tier.boxObj }
        val main = fixture.cert("obj.rune_med_helm")

        try {
            assertTrue(TemporossRewards.openCasket(fixture.player, fixture.random))
            assertEquals(0, fixture.player.inv.count("obj.tempoross_reward_casket"))
            assertEquals(1, fixture.player.inv.count(main))
            assertEquals(1, fixture.player.inv.count("obj.league_clue_box_easy"))
        } finally {
            ClueScrollDrops.resolve = { _, _ -> null }
        }
    }

    @Test
    fun `stack overflow leaves the casket untouched`() {
        val fixture = Fixture()
        fixture.fill(fixture.player.inv, "obj.bronze_dagger")
        val reward = fixture.cert("obj.rune_med_helm")
        fixture.player.inv[0] = InvObj("obj.tempoross_reward_casket", 1)
        fixture.player.inv[1] = InvObj(reward, Int.MAX_VALUE)

        assertFalse(TemporossRewards.openCasket(fixture.player, fixture.random))
        assertEquals(1, fixture.player.inv.count("obj.tempoross_reward_casket"))
        assertEquals(Int.MAX_VALUE, fixture.player.inv.count(reward))
    }

    private class Fixture {
        private val client = RecordingClient()
        val random = mockk<GameRandom>(relaxed = true)
        val player =
            Player().apply {
                this.client = this@Fixture.client
                uuid = 892L
                slotId = 1
                assignUid()
                coords = CoordGrid(3150, 2832, 0)
                currentMapClock = 100
                processedMapClock = 100
                inv = inventory("inv.inv", 28)
                worn = inventory("inv.worn", 14)
                invMap["inv.bank"] = inventory("inv.bank", 800)
            }

        init {
            every { random.of(any<Int>()) } returns 0
            every { random.of(19) } returns 1
            every { random.of(31) } returns 1
            every { random.of(47) } returns 1
            every { random.of(any<Int>(), any<Int>()) } returns 1
        }

        fun fill(inv: Inventory, name: String) {
            for (slot in inv.indices) {
                inv[slot] = InvObj(name, 1)
            }
        }

        fun cert(name: String): String {
            val cert =
                checkNotNull(
                    ServerCacheManager.getItem(name.asRSCM(RSCMType.OBJ))?.certlink,
                )
            return checkNotNull(ServerCacheManager.getItem(cert)).internalName
        }

        private fun inventory(name: String, size: Int) =
            Inventory(
                checkNotNull(ServerCacheManager.getInventory(name.asRSCM())),
                arrayOfNulls(size),
            )
    }

    private class RecordingClient : Client<Any, Any> {
        override fun write(message: Any) {}
        override fun close() {}
        override fun read(player: Player) {}
        override fun flush() {}
        override fun flushHighPriority() {}
        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private val restored = mutableListOf<() -> Unit>()

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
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
