package org.rsmod.content.areas.wilderness

import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.config.constants
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.hook.GroundItemDropResolver
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.player.ui.ifOpenMain
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.EntityLifecycleProcess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.server.config.GameplayConfig
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.content.interfaces.bank.bankAppend
import org.rsmod.content.interfaces.bank.bankCapacity
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isType
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.type.cert
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class LootKeysTest {
    private val prices = mockk<MarketPrices>().also { every { it[any()] } returns 100 }
    private val clock = MapClock(100)
    private val objs = ObjRepository(clock, ObjRegistry(ZoneUpdateMap()))
    private val keys = LootKeys(prices)
    private val drops = LootKeyDrops(keys, objs)
    private val killer = player(10)
    private val victim = player(11)
    private val first = LOOT_TABS.first()

    @Test
    fun `unlock charges exactly once and only with the full fee in inventory`() {
        killer.inv[0] = InvObj(COINS, 999_999)
        assertFalse(killer.unlockKeys())
        assertEquals(999_999, killer.inv.physicalCount(COINS))
        assertFalse(killer.keysEnabled)
        killer.inv[0] = InvObj(COINS, 2_000_000)
        assertTrue(killer.unlockKeys())
        assertFalse(killer.unlockKeys())
        assertTrue(killer.keysEnabled)
        assertEquals(1_000_000, killer.inv.physicalCount(COINS))
    }

    @Test
    fun `only a Wilderness player kill counts for Skully even without loot or an unlock`() {
        drops.distribute(victim, killer, TILE, emptyList())
        assertEquals(0, killer.vars["varbit.wildy_has_player_kill"])
        VarPlayerIntMapSetter.set(victim, "varbit.inside_wilderness", 1)
        drops.distribute(victim, victim, TILE, emptyList())
        assertEquals(0, victim.vars["varbit.wildy_has_player_kill"])

        die(victim, killer)
        assertEquals(1, killer.vars["varbit.wildy_has_player_kill"])
        assertEquals(0, victim.vars["varbit.wildy_has_player_kill"])
        assertFalse(killer.keysUnlocked)
        assertTrue(killer.inv.isEmpty())
    }

    @Test
    fun `death keeps protected gear, drops bones and filters stacks at the threshold`() {
        enable(killer)
        killer.dropSupplies = true
        killer.dropValuables = true
        killer.valuableThreshold = 500
        victim.inv[0] = InvObj(GEAR)
        victim.inv[1] = InvObj("obj.lobster")
        victim.inv[2] = InvObj(COINS, 500)
        victim.inv[3] = InvObj("obj.feather", 4)
        die(victim, killer, protect = true)
        assertEquals(InvObj(GEAR), victim.inv[0])
        assertEquals(1, victim.inv.occupiedSpace())
        assertTrue(killer.inv[0].isType(first.key))
        assertEquals(4, killer.invMap.getValue(first.inventory).physicalCount("obj.feather"))
        val ground = objs.findAll(TILE).associate { it.type to it.count }
        assertEquals(mapOf(InvObj(COINS).id to 500, InvObj("obj.lobster").id to 1, InvObj("obj.bones").id to 1), ground)
        assertFalse(killer.bankAppend(killer.inv, 0))
        assertTrue(first.heldBy(killer))
    }

    @Test
    fun `no key without loot or when disabled and sixth kill stays on ground`() {
        enable(killer)
        killer.keysEnabled = false
        val item = listOf(InvObj(COINS, 5))
        assertEquals(item, drops.distribute(victim, killer, TILE, item))
        killer.keysEnabled = true
        drops.distribute(victim, killer, TILE, emptyList())
        assertTrue(killer.inv.isEmpty())
        repeat(5) { give(killer, InvObj(COINS, it + 1)) }
        assertEquals(item, drops.distribute(victim, killer, TILE, item))
        assertEquals(5, killer.inv.occupiedSpace())
        assertEquals(15L, LOOT_TABS.sumOf { keys.value(killer.invMap.getValue(it.inventory)) })
    }

    @Test
    fun `full inventory makes a private key and only one pickup can commit`() {
        for (slot in killer.inv.indices) killer.inv[slot] = InvObj(GEAR)
        give(killer, InvObj(COINS, 123))
        val key = objs.findAll(TILE).single()
        assertTrue(key.neverBecomesPublic)
        assertFalse(key.isVisibleTo(victim))
        drops.take(victim, key)
        drops.take(killer, key)
        assertTrue(victim.inv.isEmpty())
        assertEquals(key, objs.findAll(TILE).single())
        killer.inv[0] = null
        killer.inv[1] = null
        drops.take(killer, key)
        drops.take(killer, key)
        assertTrue(objs.findAll(TILE).none())
        assertEquals(27, killer.inv.occupiedSpace())
        assertEquals(123, killer.invMap.getValue(first.inventory).physicalCount(COINS))
    }

    @Test
    fun `a session being saved cannot receive a key or remove its ground key`() {
        for (slot in killer.inv.indices) killer.inv[slot] = InvObj(GEAR)
        give(killer, InvObj(COINS, 123))
        val key = objs.findAll(TILE).single()
        killer.inv[0] = null
        killer.loggingOut = true
        VarPlayerIntMapSetter.set(victim, "varbit.inside_wilderness", 1)
        val loot = listOf(InvObj(COINS, 500))
        assertEquals(loot, drops.distribute(victim, killer, TILE, loot))
        drops.take(killer, key)
        assertEquals(key, objs.findAll(TILE).single())
        assertFalse(first.heldBy(killer))
        assertFalse(first.inventory in killer.invMap)
        assertFalse(killer.hasWildernessKill)
    }

    @Test
    fun `both trade screens put loot at the death tile even when the killer has room`() {
        val events = EventBus()
        val deathTile = TILE.translateX(1)
        for (screen in listOf("interface.trademain", "interface.tradeconfirm")) {
            val trader = player(16)
            enable(trader)
            trader.ifOpenMain(screen, events)
            val loot = listOf(InvObj(COINS, 250))
            assertTrue(drops.distribute(victim, trader, deathTile, loot).isEmpty())
            assertTrue(trader.inv.isEmpty())
            val key = objs.findAll(deathTile).single()
            assertTrue(key.neverBecomesPublic)
            assertFalse(key.isVisibleTo(victim))
            trader.ifClose(events)
            drops.take(trader, key)
            assertEquals(loot, trader.invMap.getValue(first.inventory).filterNotNull { true })
            assertTrue(objs.findAll(deathTile).none())
        }
    }

    @Test
    fun `only a skulled player shows key count and partial withdrawal preserves the icon`() {
        val hook = WildernessLootKeySkullHook()
        give(killer, InvObj(COINS, 5))
        hook.onInvUpdated(killer, killer.inv)
        assertEquals(null, killer.skullIcon)
        killer.applySkull()
        assertEquals(constants.skullicon_loot_key_1, killer.skullIcon)
        give(killer, InvObj(GEAR))
        killer.applySkull(SkullSource.FORINTHRY_SURGE, constants.skullicon_forinthry_surge)
        assertEquals(constants.skullicon_forinthry_surge_keys_2, killer.skullIcon)
        assertTrue(keys.open(killer, first))
        assertTrue(keys.withdraw(killer, bank = false, slot = 0, count = 1))
        hook.onInvUpdated(killer, killer.inv)
        assertEquals(constants.skullicon_forinthry_surge_keys_2, killer.skullIcon)
        assertTrue(keys.withdraw(killer, bank = false))
        hook.onInvUpdated(killer, killer.inv)
        assertEquals(constants.skullicon_forinthry_surge_keys_1, killer.skullIcon)
        killer.clearSkull()
        assertEquals(null, killer.skullIcon)
    }

    @Test
    fun `a private ground key expires at tick 200 and cannot be picked up afterwards`() {
        val lifecycle = EntityLifecycleProcess(
            npcRepo = mockk(relaxed = true),
            locRepo = mockk(relaxed = true),
            objRepo = objs,
            conRepo = mockk(relaxed = true),
        )
        for (slot in killer.inv.indices) killer.inv[slot] = InvObj(GEAR)
        give(killer, InvObj(COINS, 123))
        val key = objs.findAll(TILE).single()
        repeat(199) {
            clock.tick()
            lifecycle.process()
        }
        assertEquals(key, objs.findAll(TILE).single())
        assertTrue(key.isVisibleTo(killer))
        assertFalse(key.isVisibleTo(victim))

        clock.tick()
        lifecycle.process()
        assertTrue(objs.findAll(TILE).none())
        killer.inv[0] = null
        drops.take(killer, key)
        assertFalse(first.heldBy(killer))
        assertFalse(first.inventory in killer.invMap)
    }

    @Test
    fun `protected keys pass to a killer without the unlock but vanish on PvM death`() {
        give(victim, InvObj(COINS, 321))
        die(victim, killer, protect = true)
        assertTrue(victim.inv.isEmpty())
        assertTrue(victim.invMap.getValue(first.inventory).isEmpty())
        assertTrue(first.heldBy(killer))
        assertEquals(321, killer.invMap.getValue(first.inventory).physicalCount(COINS))
        die(killer, null, protect = true)
        assertTrue(killer.inv.isEmpty())
        assertTrue(killer.invMap.getValue(first.inventory).isEmpty())
        assertTrue(objs.findAll(TILE).all { it.type == InvObj("obj.bones").id })
    }

    @Test
    fun `dying killer gets neither the victim's keys nor a new key`() {
        enable(killer)
        killer.statMap.setCurrentLevel("stat.hitpoints", 0)
        give(victim, InvObj(COINS, 123))
        victim.inv[1] = InvObj(GEAR)
        die(victim, killer)
        assertTrue(killer.inv.isEmpty())
        assertTrue(victim.invMap.getValue(first.inventory).isEmpty())
        assertTrue(objs.findAll(TILE).any { it.type == InvObj(GEAR).id })
    }

    @Test
    fun `a recently respawned killer receives neither new nor inherited keys`() {
        enable(killer)
        die(killer, null)
        killer.currentMapClock++
        give(victim, InvObj(COINS, 20))
        victim.inv[1] = InvObj(GEAR)
        die(victim, killer)
        assertTrue(killer.inv.isEmpty())
        assertTrue(victim.invMap.getValue(first.inventory).isEmpty())
        assertEquals(1, objs.findAll(TILE).count { it.type == InvObj(GEAR).id })
        killer.currentMapClock += 30
        give(killer, InvObj(COINS, 10))
        assertEquals(10, killer.invMap.getValue(first.inventory).physicalCount(COINS))
    }

    @Test
    fun `new loot takes priority over inherited keys and transfers cannot overwrite a held key`() {
        give(killer, InvObj(COINS, 500))
        repeat(5) { give(victim, InvObj(COINS, 10 + it)) }
        victim.inv[5] = InvObj(COINS, 100)
        die(victim, killer)
        assertEquals(5, killer.inv.occupiedSpace())
        assertEquals(
            listOf(500, 100, 10, 11, 12),
            LOOT_TABS.map { killer.invMap.getValue(it.inventory).physicalCount(COINS) },
        )
        assertTrue(victim.inv.isEmpty())
        assertTrue(LOOT_TABS.all { victim.invMap.getValue(it.inventory).isEmpty() })
    }

    @Test
    fun `converted coins and duplicate gear are accounted for and totals can exceed max int`() {
        enable(killer)
        victim.inv[0] = InvObj("obj.tzhaar_cape_fire")
        victim.inv[1] = InvObj(COINS, Int.MAX_VALUE - 100)
        victim.inv[2] = InvObj(GEAR)
        victim.inv[3] = InvObj(GEAR)
        die(victim, killer, level = 30)
        assertTrue(keys.open(killer, first))
        val contents = killer.invMap.getValue(first.inventory)
        assertEquals(Int.MAX_VALUE, contents.physicalCount(COINS))
        assertEquals(2, contents.physicalCount(GEAR))
        assertEquals(0L, killer.lootClaimed)
        assertTrue(keys.destroyLoot(killer, slot = 1, count = 1))
        assertTrue(first.heldBy(killer))
        assertTrue(keys.withdraw(killer, bank = true))
        assertFalse(first.heldBy(killer))
        assertEquals(Int.MAX_VALUE.toLong() + 200, killer.lootClaimed)
        val bank = killer.invMap.getValue("inv.bank")
        assertEquals(Int.MAX_VALUE, bank.physicalCount(COINS))
        assertEquals(1, bank.physicalCount(GEAR))
        assertEquals(100L, killer.lootDestroyed)
    }

    @Test
    fun `coin conversion above the key stack limit drops only the excess`() {
        enable(killer)
        victim.inv[0] = InvObj(COINS, Int.MAX_VALUE - 20)
        victim.inv[1] = InvObj("obj.tzhaar_cape_fire")
        die(victim, killer, level = 30)
        val coins = objs.findAll(TILE).single { it.type == InvObj(COINS).id }
        assertEquals(80, coins.count)
        assertTrue(coins.isVisibleTo(killer))
        assertFalse(coins.isVisibleTo(victim))
        assertTrue(keys.open(killer, first))
        assertTrue(keys.withdraw(killer, bank = false))
        assertEquals(Int.MAX_VALUE, killer.inv.physicalCount(COINS))
    }

    @Test
    fun `items with individual state cannot be merged or stripped of their state`() {
        val charged = InvObj("obj.wild_cave_sceptre_charged", vars = 17)
        give(killer, charged, charged)
        keys.open(killer, first)
        assertFalse(keys.withdraw(killer, bank = true))
        killer.lootNotes = true
        assertFalse(keys.withdraw(killer, bank = false))
        killer.lootNotes = false
        assertTrue(keys.withdraw(killer, bank = false))
        assertEquals(listOf(charged, charged), killer.inv.filterNotNull { true })
        assertTrue(killer.invMap.getValue(first.inventory).isEmpty())
    }

    @Test
    fun `switching between partially looted keys leaves both at risk and counts each only once`() {
        val second = LOOT_TABS[1]
        give(killer, InvObj(COINS, 50))
        assertTrue(keys.open(killer, first))
        give(killer, InvObj(COINS, 40))
        assertTrue(keys.withdraw(killer, bank = false, slot = 0, count = 10))
        assertTrue(keys.open(killer, second))
        assertTrue(keys.destroyLoot(killer, slot = 0, count = 5))
        assertTrue(keys.open(killer, first))
        assertTrue(first.heldBy(killer))
        assertTrue(second.heldBy(killer))
        assertEquals(40L, keys.value(killer.invMap.getValue(first.inventory)))
        assertEquals(35L, keys.value(killer.invMap.getValue(second.inventory)))
        assertEquals(0, killer.keysClaimed)
        assertEquals(15L, killer.lootClaimed)
        assertTrue(keys.withdraw(killer, bank = false))
        assertFalse(keys.withdraw(killer, bank = false))
        assertEquals(50, killer.inv.physicalCount(COINS))
        assertFalse(first.heldBy(killer))
        assertTrue(second.heldBy(killer))
        assertEquals(1, killer.keysClaimed)
        assertTrue(keys.open(killer, second))
        assertTrue(keys.destroyLoot(killer))
        assertFalse(keys.destroyLoot(killer))
        assertFalse(second.heldBy(killer))
        assertEquals(2, killer.keysClaimed)
        assertEquals(40L, killer.lootDestroyed)
        assertEquals(90L, killer.lootClaimed)
    }

    @Test
    fun `death transfers only what remains in a partially looted key`() {
        give(victim, InvObj(COINS, 20))
        assertTrue(keys.open(victim, first))
        assertTrue(keys.withdraw(victim, bank = true, slot = 0, count = 5))
        die(victim, killer)
        assertEquals(5, victim.invMap.getValue("inv.bank").physicalCount(COINS))
        assertEquals(5L, victim.lootClaimed)
        assertEquals(0, victim.keysClaimed)
        assertFalse(first.heldBy(victim))
        assertTrue(victim.invMap.getValue(first.inventory).isEmpty())
        assertTrue(keys.open(killer, first))
        assertTrue(keys.withdraw(killer, bank = false))
        assertEquals(15, killer.inv.physicalCount(COINS))
        assertEquals(15L, killer.lootClaimed)
    }

    @Test
    fun `a missing key blocks stale withdrawal and destruction even if the tab still has loot`() {
        give(killer, InvObj(COINS, 500))
        assertTrue(keys.open(killer, first))
        killer.inv[0] = null
        assertFalse(keys.withdraw(killer, bank = true))
        assertFalse(keys.withdraw(killer, bank = false))
        assertFalse(keys.destroyLoot(killer))
        assertEquals(500, killer.invMap.getValue(first.inventory).physicalCount(COINS))
        assertEquals(0L, killer.lootClaimed)
        assertEquals(0, killer.keysClaimed)
    }

    @Test
    fun `only the last withdrawal can use the key slot in a full inventory`() {
        give(killer, InvObj(COINS, 20))
        assertTrue(keys.open(killer, first))
        for (slot in 1 until killer.inv.size) killer.inv[slot] = InvObj(GEAR)
        assertFalse(keys.withdraw(killer, bank = false, slot = 0, count = 1))
        assertTrue(first.heldBy(killer))
        assertEquals(0L, killer.lootClaimed)
        assertTrue(keys.withdraw(killer, bank = false, slot = 0, count = 20))
        assertEquals(InvObj(COINS, 20), killer.inv[0])
        assertEquals(1, killer.keysClaimed)
    }

    @Test
    fun `bank stack overflow rolls back the final key deletion and can be retried`() {
        give(killer, InvObj(COINS, 10))
        assertTrue(keys.open(killer, first))
        val bank = killer.invMap.getOrPut("inv.bank")
        bank[0] = InvObj(COINS, Int.MAX_VALUE - 5)
        assertFalse(keys.withdraw(killer, bank = true))
        assertTrue(first.heldBy(killer))
        assertEquals(10, killer.invMap.getValue(first.inventory).physicalCount(COINS))
        assertEquals(Int.MAX_VALUE - 5, bank.physicalCount(COINS))
        assertEquals(0, killer.keysClaimed)
        assertEquals(0L, killer.lootClaimed)
        assertTrue(keys.withdraw(killer, bank = false, slot = 0, count = 5))
        assertTrue(keys.withdraw(killer, bank = true))
        assertFalse(first.heldBy(killer))
        assertEquals(Int.MAX_VALUE, bank.physicalCount(COINS))
        assertEquals(5, killer.inv.physicalCount(COINS))
        assertEquals(1, killer.keysClaimed)
        assertEquals(10L, killer.lootClaimed)
    }

    @Test
    fun `withdraw all rolls back when the last item cannot fit or a stack overflows`() {
        give(killer, InvObj(GEAR), InvObj(COINS, 20))
        assertTrue(keys.open(killer, first))
        val contents = killer.invMap.getValue(first.inventory)
        for (slot in 1 until killer.inv.size) killer.inv[slot] = InvObj("obj.lobster")
        assertFalse(keys.withdraw(killer, bank = false))
        assertTrue(first.heldBy(killer))
        assertEquals(2, contents.occupiedSpace())
        killer.inv[1] = InvObj(COINS, Int.MAX_VALUE - 10)
        assertFalse(keys.withdraw(killer, bank = false))
        assertEquals(Int.MAX_VALUE - 10, killer.inv.physicalCount(COINS))
        assertTrue(first.heldBy(killer))
        assertEquals(20, contents.physicalCount(COINS))
        assertEquals(0L, killer.lootClaimed)
        assertTrue(keys.withdraw(killer, bank = false, slot = 1, count = 10))
        assertEquals(Int.MAX_VALUE, killer.inv.physicalCount(COINS))
        assertEquals(10, contents.physicalCount(COINS))
    }

    @Test
    fun `bank bulk and partial transfers respect capacity and unnote items`() {
        give(killer, InvObj(cert(GEAR), 3), InvObj(COINS, 2))
        keys.open(killer, first)
        val contents = killer.invMap.getValue(first.inventory)
        val bank = killer.invMap.getOrPut("inv.bank")
        killer.bankCapacity = 1
        assertFalse(keys.withdraw(killer, bank = true))
        assertTrue(bank.isEmpty())
        assertEquals(2, contents.occupiedSpace())
        assertTrue(first.heldBy(killer))
        assertTrue(keys.withdraw(killer, bank = true, slot = 0, count = 2))
        assertEquals(2, bank.physicalCount(GEAR))
        assertTrue(first.heldBy(killer))
        killer.bankCapacity = 2
        assertTrue(keys.withdraw(killer, bank = true))
        assertEquals(3, bank.physicalCount(GEAR))
        assertEquals(2, bank.physicalCount(COINS))
        assertTrue(contents.isEmpty())
        assertFalse(first.heldBy(killer))
        assertFalse(keys.withdraw(killer, bank = true))
    }

    @Test
    fun `Ironman preview preserves key and cannot bypass the withdrawal restriction`() {
        killer.gamemode = PlayerGamemode.IRONMAN
        give(killer, InvObj(COINS, Int.MAX_VALUE))
        assertTrue(keys.open(killer, first))
        assertTrue(first.heldBy(killer))
        assertFalse(keys.withdraw(killer, bank = false))
        assertFalse(keys.withdraw(killer, bank = true))
        assertFalse(keys.destroyKey(killer, first, 0, dangerous = true))
        killer.inv[0] = null
        assertFalse(keys.destroyKey(killer, first, 0, dangerous = false))
        assertEquals(0, killer.keysClaimed)
        killer.inv[0] = InvObj(first.key)
        assertTrue(keys.destroyKey(killer, first, 0, dangerous = false))
        assertFalse(keys.destroyKey(killer, first, 0, dangerous = false))
        assertEquals(Int.MAX_VALUE.toLong(), killer.lootDestroyed)
        assertTrue(killer.invMap.getValue(first.inventory).isEmpty())
    }

    private fun player(id: Long) = Player().apply {
        uuid = id
        observerUUID = id
        currentMapClock = 100
        coords = TILE
        inv = Inventory.create("inv.inv")
        worn = Inventory.create("inv.worn")
        statMap.setCurrentLevel("stat.hitpoints", 99)
        bankCapacity = 800
    }

    private fun enable(player: Player) {
        player.keysUnlocked = true
        player.keysEnabled = true
    }

    private fun give(player: Player, vararg loot: InvObj) {
        enable(player)
        assertTrue(drops.distribute(player(12), player, TILE, loot.toList()).isEmpty())
    }

    private fun die(dead: Player, receiver: Player?, protect: Boolean = false, level: Int = 10) {
        val context = PlayerDeathContext(
            player = dead, coords = TILE, inWilderness = true, wildernessLevel = level,
            inRevenantCaves = false, inInstance = false, isSkulled = true,
            hasProtectItem = protect, recentPvpDamage = receiver != null,
            gamemode = dead.gamemode, killer = receiver,
        )
        val config = mockk<ServerConfig>()
        every { config.gameplay } returns GameplayConfig()
        val death = PlayerDeathDrops(
            MapClock(100), objs, prices, GroundItemDropResolver(emptySet()), emptySet(), config,
            setOf(drops),
        )
        val handling = checkNotNull(WildernessDeathHook().handleDeath(context))
        death.applyDrops(dead, death.selectDrops(dead, context, handling), handling, TILE)
        death.spawnRemains(TILE, handling)
    }

    private companion object {
        const val COINS = "obj.coins"
        const val GEAR = "obj.rune_platebody"
        val TILE = CoordGrid(3100, 3600, 0)

        @JvmStatic
        @BeforeAll
        @OptIn(InternalApi::class)
        fun cache() {
            ServerCacheManager.init(243).close()
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }
    }
}
