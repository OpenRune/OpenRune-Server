package org.rsmod.content.skills.farming

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.game.process.player.PlayerMovementProcessor
import org.rsmod.api.player.stat.baseFarmingLvl
import org.rsmod.api.player.stat.farmingLvl
import org.rsmod.api.registry.controller.ControllerRegistry
import org.rsmod.api.registry.loc.LocRegistry
import org.rsmod.api.registry.loc.LocRegistryNormal
import org.rsmod.api.registry.loc.LocRegistryRegion
import org.rsmod.api.registry.npc.NpcRegistry
import org.rsmod.api.registry.player.PlayerRegistry
import org.rsmod.api.registry.player.PlayerRegistryResult
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.registry.zone.ZonePlayerActivityBitSet
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.StepFactory
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.ControllerList
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.game.region.RegionListLarge
import org.rsmod.game.region.RegionListSmall
import org.rsmod.game.region.RegionListWorldEntity
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class FarmingGuildTest {
    @Test
    fun `entry uses current Farming rather than base level`() {
        val f = Fixture()
        val outside = CoordGrid(1248, 3722)
        val inside = CoordGrid(1248, 3723)
        f.player.statMap.setBaseLevel("stat.farming", 44)
        f.player.statMap.setCurrentLevel("stat.farming", 45)
        assertNull(FarmingGuild.deniedGate(outside, inside, f.player.farmingLvl))
        f.player.statMap.setBaseLevel("stat.farming", 45)
        f.player.statMap.setCurrentLevel("stat.farming", 44)
        assertEquals(45, FarmingGuild.deniedGate(outside, inside, f.player.farmingLvl)?.level)
        assertNull(FarmingGuild.deniedGate(inside, outside, f.player.farmingLvl))
    }

    @Test
    fun `tier levels come from the cache table`() {
        for ((from, to, required) in listOf(
            Triple(CoordGrid(1248, 3722), CoordGrid(1248, 3723), 45),
            Triple(CoordGrid(1246, 3729), CoordGrid(1244, 3729), 65),
            Triple(CoordGrid(1248, 3744), CoordGrid(1248, 3745), 85),
        )) {
            assertEquals(required, FarmingGuild.deniedGate(from, to, required - 1)?.level)
            assertNull(FarmingGuild.deniedGate(from, to, required))
        }
    }

    @Test
    fun `refusal lands on the gate tile, queues for T plus 1 with no route, and teleports back before Jane opens`() {
        for ((start, gateTile, back) in listOf(
            Triple(CoordGrid(1246, 3730), CoordGrid(1244, 3730), CoordGrid(1246, 3730)),
            Triple(CoordGrid(1245, 3729), CoordGrid(1243, 3729), CoordGrid(1245, 3729)),
            Triple(CoordGrid(1248, 3743), CoordGrid(1248, 3745), CoordGrid(1248, 3743)),
            Triple(CoordGrid(1249, 3743), CoordGrid(1249, 3745), CoordGrid(1249, 3743)),
        )) {
            val f = Fixture()
            f.player.statMap.setCurrentLevel("stat.farming", 64)
            f.tick(start, gateTile, MoveSpeed.Run)
            assertEquals(gateTile, f.player.coords)
            assertEquals(1, f.player.queueList.count(FarmingGuild.REFUSAL_QUEUE))
            assertTrue(f.player.routeDestination.isEmpty())
            assertNull(f.player.routeRequest)
            // The queue decrements once per cycle before publishing, so 1 runs it on T+1; refuse then delays 1 for the dialogue on T+2.
            assertEquals(1, f.player.queueList.iterator()!!.next().remainingCycles)
            val gate = FarmingGuild.deniedGate(start, gateTile, 64)!!
            assertEquals(back, gate.retreat(f.player.coords))
            f.tick()
            assertEquals(gateTile, f.player.coords)
            assertTrue(!f.player.pendingTeleport)
            PathingEntityCommon.teleport(f.player, f.collision, gate.retreat(f.player.coords))
            assertEquals(back, f.player.coords)
            assertTrue(f.player.pendingTeleport)
            assertTrue(!f.player.pendingTelejump)
            assertEquals(MoveSpeed.Walk, f.player.moveSpeed)
        }
    }

    @Test
    fun `no refusal when qualified, already inside, or only leaving`() {
        val qualified = Fixture()
        qualified.player.statMap.setCurrentLevel("stat.farming", 65)
        qualified.tick(CoordGrid(1246, 3730), CoordGrid(1244, 3730), MoveSpeed.Run)
        assertEquals(0, qualified.player.queueList.count(FarmingGuild.REFUSAL_QUEUE))

        val inside = Fixture()
        inside.player.statMap.setCurrentLevel("stat.farming", 64)
        inside.tick(CoordGrid(1243, 3730), CoordGrid(1242, 3730), MoveSpeed.Walk)
        inside.tick(CoordGrid(1242, 3730), CoordGrid(1244, 3730), MoveSpeed.Run)
        assertEquals(0, inside.player.queueList.count(FarmingGuild.REFUSAL_QUEUE))

        val teleported = Fixture()
        teleported.player.statMap.setCurrentLevel("stat.farming", 64)
        teleported.player.previousCoords = CoordGrid(1260, 3730)
        teleported.player.coords = CoordGrid(1244, 3730)
        teleported.hook.onPostTick(teleported.player)
        assertEquals(0, teleported.player.queueList.count(FarmingGuild.REFUSAL_QUEUE))
    }

    @Test
    fun `refusal queue is not duplicated while pending`() {
        val f = Fixture()
        f.player.statMap.setCurrentLevel("stat.farming", 64)
        f.tick(CoordGrid(1246, 3730), CoordGrid(1244, 3730), MoveSpeed.Run)
        f.player.previousCoords = CoordGrid(1246, 3730)
        f.hook.onPostTick(f.player)
        assertEquals(1, f.player.queueList.count(FarmingGuild.REFUSAL_QUEUE))
    }

    @Test
    fun `logout dispatcher relocates advanced ground and upper platforms without changing saved state`() {
        val collision = advancedCollision(withApproach = true)
        FarmingGuild.initializeWing(collision)
        val player = player()
        val events = EventBus()
        val registry = PlayerRegistry(PlayerList(), collision, ZonePlayerActivityBitSet(), events)
        guildLogoutEvents(collision, events, registry)
        player.slotId = 1
        player.uuid = 1L
        assertTrue(registry.add(player) is PlayerRegistryResult.Add.Success)
        fun place(to: CoordGrid) {
            val from = player.coords
            if (from != to) registry.change(player, ZoneKey.from(from), ZoneKey.from(to))
            player.coords = to
            player.lastProcessedZone = ZoneKey.from(to)
        }
        player.statMap.setBaseLevel("stat.farming", 85)
        player.statMap.setCurrentLevel("stat.farming", 64)
        for (outside in listOf(CoordGrid(1247, 3746), CoordGrid(1248, 3744), CoordGrid(1300, 3746))) {
            place(outside)
            assertTrue(events.publish(SessionStateEvent.Logout(player)))
            assertEquals(outside, player.coords)
        }
        for (level in 0..1) for (inside in listOf(CoordGrid(1249, 3746, level), CoordGrid(1247, 3747, level))) {
            place(inside)
            assertTrue(events.publish(SessionStateEvent.Logout(player)))
            assertEquals(FarmingGuild.CENTRAL_ARRIVAL, player.coords)
            assertEquals(85, player.baseFarmingLvl)
            assertEquals(64, player.farmingLvl)
            assertTrue(events.publish(SessionStateEvent.Logout(player)))
            assertEquals(FarmingGuild.CENTRAL_ARRIVAL, player.coords)
        }
    }

    @Test
    fun `advanced wing logout then registry removal leaves no stale collision or zone entry at departure`() {
        val collision = advancedCollision(withApproach = false)
        FarmingGuild.initializeWing(collision)
        val events = EventBus()
        val registry = PlayerRegistry(PlayerList(), collision, ZonePlayerActivityBitSet(), events)
        guildLogoutEvents(collision, events, registry)
        val central = FarmingGuild.CENTRAL_ARRIVAL
        for (departure in listOf(
            CoordGrid(1249, 3746, 0), CoordGrid(1249, 3746, 1), CoordGrid(1247, 3747, 0), CoordGrid(1247, 3747, 1),
        )) {
            val player = player()
            player.slotId = 1
            player.uuid = 1L
            player.statMap.setBaseLevel("stat.farming", 85)
            player.statMap.setCurrentLevel("stat.farming", 64)
            player.coords = departure
            player.addBlockWalkCollision(collision, departure)
            assertTrue(registry.add(player) is PlayerRegistryResult.Add.Success)
            registry.change(player, ZoneKey.NULL, ZoneKey.from(departure))
            player.lastProcessedZone = ZoneKey.from(departure)
            assertTrue(collision[departure.x, departure.z, departure.level] and CollisionFlag.BLOCK_NPCS != 0)

            // Same order as production: logout event (before the account save), then registry deletion.
            assertTrue(events.publish(SessionStateEvent.Logout(player)))
            assertEquals(central, player.coords)
            // Post-tick PlayerMapUpdateProcessor.changeZone replays change(lastProcessedZone, coords zone).
            val current = ZoneKey.from(player.coords)
            if (current != player.lastProcessedZone) {
                registry.change(player, player.lastProcessedZone, current)
            }
            assertTrue(registry.del(player) is PlayerRegistryResult.Delete.Success)

            assertEquals(0, collision[departure.x, departure.z, departure.level] and CollisionFlag.BLOCK_NPCS)
            assertEquals(0, collision[central.x, central.z, central.level] and CollisionFlag.BLOCK_NPCS)
            assertTrue(registry.findAll(ZoneKey.from(departure)).none())
            assertTrue(registry.findAll(ZoneKey.from(central)).none())
            assertNull(registry.playerList[1])
            assertEquals(85, player.baseFarmingLvl)
        }
        assertEquals(CollisionFlag.LOC, collision[1249, 3746, 0])
        assertEquals(0, collision[1247, 3747, 0])
    }

    private fun advancedCollision(withApproach: Boolean): CollisionFlagMap {
        val collision = CollisionFlagMap()
        for (x in 1240..1255) for (z in 3744..3751) collision[x, z, 0] = CollisionFlag.LOC
        for (x in 1248..1250) for (z in 3745..3747) collision[x, z, 0] = 0
        collision[1249, 3746, 0] = CollisionFlag.LOC
        collision[1247, 3747, 0] = 0
        if (withApproach) for (z in 3742..3744) collision[1248, z, 0] = 0
        collision.allocateIfAbsent(FarmingGuild.CENTRAL_ARRIVAL.x, FarmingGuild.CENTRAL_ARRIVAL.z, 0)
        return collision
    }

    private fun player(): Player =
        Player().apply {
            client = SilentClient()
            currentMapClock = 0
            processedMapClock = 0
            statMap.setCurrentLevel("stat.farming", 99)
        }

    private fun guildLogoutEvents(collision: CollisionFlagMap, events: EventBus, players: PlayerRegistry): EventBus {
        val clock = MapClock()
        val updates = ZoneUpdateMap()
        val zones = LocZoneStorage()
        val normal = LocRegistryNormal(updates, collision, zones)
        val regions = RegionRegistry(
            RegionListSmall(), RegionListLarge(), RegionListWorldEntity(), normal, collision, zones,
            NpcRegistry(NpcList(), collision, events), ControllerRegistry(clock, ControllerList()),
            ZonePlayerActivityBitSet(),
        )
        val locs = LocRepository(clock,
            LocRegistry(zones, normal, LocRegistryRegion(updates, collision, zones, regions)), regions)
        with(FarmingGuildGateScript(locs, collision, players)) {
            ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup()
        }
        return events
    }

    private class Fixture {
        val collision = CollisionFlagMap()
        val player = Player().apply {
            client = SilentClient()
            currentMapClock = 0
            processedMapClock = 0
            statMap.setCurrentLevel("stat.farming", 99)
        }
        val hook = FarmingGuildRefusalHook()
        private val movement = PlayerMovementProcessor(collision, RouteFactory(collision),
            StepFactory(collision), EventBus())

        init {
            for (x in 1232..1256 step 8) for (z in 3712..3752 step 8) {
                collision.allocateIfAbsent(x, z, 0)
            }
        }

        fun tick(from: CoordGrid? = null, to: CoordGrid? = null, speed: MoveSpeed = MoveSpeed.Walk) {
            player.previousCoords = player.coords
            if (from != null && to != null) {
                player.coords = from
                player.previousCoords = from
                player.moveSpeed = speed
                player.routeDestination.clear()
                player.routeDestination.add(to)
            }
            player.pendingStepCount = 0
            movement.process(player)
            hook.onPostTick(player)
            player.currentMapClock++
            player.processedMapClock = player.currentMapClock
        }
    }

    companion object {
        @JvmStatic @BeforeAll fun cache() {
            loadFarmingTestCache()
            FarmingGuild.loadGates()
        }
    }
}
