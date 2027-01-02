package org.rsmod.content.drops.items

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.random.GameRandom
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class GemBagScriptTest {
    @Test
    fun `every bag gives forty noted gems and consumes the bag`() {
        for (bag in BAGS) {
            val f = Fixture(bag)
            f.open(0)
            assertEquals(0, f.count(bag))
            assertEquals(GEMS_PER_BAG, f.notedGemTotal())
            assertEquals(0, f.unnotedGemTotal())
            assertEquals(f.notedGemTotal(), f.totals().values.sum())
        }
    }

    @Test
    fun `a bag of onyx still gives exactly forty gems`() {
        val f = Fixture(BAGS.first(), roll = 0)
        f.open(0)
        assertEquals(GEMS_PER_BAG, f.count(ocCert("obj.uncut_onyx")))
        assertEquals(GEMS_PER_BAG, f.notedGemTotal())
    }

    @Test
    fun `a full inventory rolls back the whole bag`() {
        val f = Fixture(BAGS.first())
        for (slot in 1 until 28) f.put(slot, FILLER)
        val before = f.totals()
        f.open(0)
        assertEquals(before, f.totals())
        assertEquals(1, f.count(BAGS.first()))
    }

    @Test
    fun `a stale same tick click cannot open the bag twice`() {
        val f = Fixture(BAGS.first())
        val stale = checkNotNull(f.player.inv[0])
        f.open(0)
        f.open(0, stale)
        assertEquals(0, f.count(BAGS.first()))
        assertEquals(GEMS_PER_BAG, f.notedGemTotal())
    }

    private class Fixture(vararg items: String, roll: Int = 1) {
        val player =
            Player().apply {
                inv = Inventory("inv.inv", 28)
                worn = Inventory("inv.worn", 14)
            }

        private val events = EventBus()
        private val launcher =
            ProtectedAccessLauncher(
                ProtectedAccessContextFactory(
                    random = mockk(),
                    eventBus = events,
                    npcList = mockk(),
                    playerList = mockk(),
                    collision = mockk(),
                    areaChecker = mockk(),
                    alignment = TextAlignment(),
                    locInteractions = mockk(),
                    npcInteractions = mockk(),
                    playerInteractions = mockk(),
                    heldInteractions = mockk(),
                    wornInteractions = mockk(),
                    musicPlayer = mockk(),
                    marketPrices = mockk(),
                    instantHitProcessor = mockk(),
                    teleportValidator = mockk(),
                    hitModifier = mockk(),
                )
            )

        init {
            items.forEachIndexed { slot, name -> put(slot, name) }
            val random =
                object : GameRandom {
                    override fun of(maxExclusive: Int): Int = roll

                    override fun of(minInclusive: Int, maxInclusive: Int): Int = roll

                    override fun randomDouble(): Double = 0.0
                }
            with(GemBagScript(random)) {
                ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        fun put(slot: Int, name: String, count: Int = 1) {
            player.inv.set(slot, InvObj(name, count))
        }

        fun totals(): Map<Int, Int> {
            val totals = mutableMapOf<Int, Int>()
            for (slot in player.inv.indices) {
                val obj = player.inv[slot] ?: continue
                totals.merge(obj.id, obj.count, Int::plus)
            }
            return totals
        }

        fun count(name: String): Int = totals()[name.asRSCM()] ?: 0

        fun notedGemTotal(): Int = GEMS.sumOf { count(ocCert(it)) }

        fun unnotedGemTotal(): Int = GEMS.sumOf { count(it) }

        fun open(slot: Int, stale: InvObj? = null) {
            val obj = stale ?: checkNotNull(player.inv[slot])
            val type = checkNotNull(ServerCacheManager.getItem(obj.id))
            assertTrue(
                launcher.launch(player) {
                    events.publish(this, HeldObjEvents.Op1(slot, obj, type, player.inv))
                }
            )
        }
    }

    private companion object {
        private const val GEMS_PER_BAG = 40
        private const val FILLER = "obj.bronze_sword"

        private val BAGS =
            listOf("obj.reward_gem_bag", "obj.reward_gem_bag_guild", "obj.star_reward_gem_bag")

        private val GEMS =
            listOf(
                "obj.uncut_sapphire",
                "obj.uncut_emerald",
                "obj.uncut_ruby",
                "obj.uncut_diamond",
                "obj.uncut_dragonstone",
                "obj.uncut_onyx",
            )

        /** The noted form the bag hands out; gems are given with `cert = true`. */
        fun ocCert(gem: String): String {
            val type = checkNotNull(ServerCacheManager.getItem(gem))
            val noted = checkNotNull(ServerCacheManager.getItem(type.certlink))
            return noted.internalName
        }

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision =
                Files.readAllLines(Path.of("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }
    }
}
