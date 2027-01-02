package org.rsmod.content.areas.misc.ver_sinhaza

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.registry.npc.NpcRegistry
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.content.other.pets.PetFollowers
import org.rsmod.content.other.pets.dogs.DogCare
import org.rsmod.content.other.pets.dogs.Dogs
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.NpcList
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
class MysteriousStrangerExchangeTest {
    @Test
    fun `full inventory cannot sell a follower without a rune stack`() {
        val f = Fixture()
        f.followers.spawn(f.player, f.dog.form)
        val follower = checkNotNull(f.followers.follower(f.player))

        assertFalse(f.sell())

        assertSame(follower, f.followers.follower(f.player))
        assertEquals(INV_SIZE, f.player.inv.count(FILLER))
        assertEquals(0, f.player.inv.count(BLOOD_RUNE))
    }

    @Test
    fun `full inventory pays into an existing stack and dismisses the follower once`() {
        val f = Fixture()
        f.followers.spawn(f.player, f.dog.form)
        f.player.inv.set(0, InvObj(BLOOD_RUNE, 7))

        assertTrue(f.sell())
        assertFalse(f.sell())

        assertEquals(0, f.registry.count())
        assertNull(f.followers.follower(f.player))
        assertEquals(107, f.player.inv.count(BLOOD_RUNE))
        assertEquals(INV_SIZE - 1, f.player.inv.count(FILLER))
    }

    @Test
    fun `carried dog is exchanged for runes in the slot it frees`() {
        val f = Fixture()
        f.player.inv.set(4, InvObj(f.dog.obj, 1))

        assertTrue(f.sell())
        assertFalse(f.sell())

        assertEquals(InvObj(BLOOD_RUNE, 100), f.player.inv[4])
        assertEquals(100, f.player.inv.count(BLOOD_RUNE))
        assertEquals(0, f.player.inv.count(f.dog.obj))
        assertEquals(INV_SIZE - 1, f.player.inv.count(FILLER))
    }

    @Test
    fun `rune stack overflow rolls back the carried dog exchange`() {
        val f = Fixture()
        f.player.inv.set(0, InvObj(BLOOD_RUNE, Int.MAX_VALUE - 1))
        f.player.inv.set(4, InvObj(f.dog.obj, 1))

        assertFalse(f.sell())

        assertEquals(InvObj(f.dog.obj, 1), f.player.inv[4])
        assertEquals(Int.MAX_VALUE - 1, f.player.inv.count(BLOOD_RUNE))
        assertEquals(INV_SIZE - 2, f.player.inv.count(FILLER))
    }

    @OptIn(InternalApi::class)
    private class Fixture {
        private val npcs = NpcList()
        private val collision = CollisionFlagMap()
        val registry = NpcRegistry(npcs, collision, EventBus())
        private val clock = MapClock(100)
        val followers = PetFollowers(NpcRepository(clock, registry, npcs), npcs, clock, collision)
        private val stranger = MysteriousStranger(DogCare(followers), followers)
        val dog = checkNotNull(Dogs.forObj("obj.labrador_yellow_object".asRSCM()))
        val player = Player().apply {
            uuid = 600L
            slotId = 1
            assignUid()
            coords = CoordGrid(3650, 3228, 0)
            inv = Inventory(inventoryType("inv.inv"), Array(INV_SIZE) { InvObj(FILLER, 1) })
            worn = Inventory(inventoryType("inv.worn"), arrayOfNulls(14))
        }

        fun sell(): Boolean = stranger.exchangeDog(player, dog, 100)
    }

    companion object {
        private const val INV_SIZE = 28
        private const val BLOOD_RUNE = "obj.bloodrune"
        private const val FILLER = "obj.bronze_dagger"
        private val restored = mutableListOf<() -> Unit>()

        private fun inventoryType(name: String) =
            checkNotNull(ServerCacheManager.getInventory(name))

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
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
