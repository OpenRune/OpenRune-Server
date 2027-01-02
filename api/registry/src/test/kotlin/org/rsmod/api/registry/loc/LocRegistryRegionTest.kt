package org.rsmod.api.registry.loc

import dev.openrune.types.ObjectServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.api.registry.controller.ControllerRegistry
import org.rsmod.api.registry.npc.NpcRegistry
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.registry.region.RegionRegistryResult
import org.rsmod.api.registry.zone.ZonePlayerActivityBitSet
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.registry.zone.ZoneUpdateTransformer
import org.rsmod.api.testing.factory.TestCacheTypes
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.entity.ControllerList
import org.rsmod.game.entity.NpcList
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.loc.LocZoneKey
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.region.RegionListLarge
import org.rsmod.game.region.RegionListSmall
import org.rsmod.game.region.RegionListWorldEntity
import org.rsmod.game.region.zone.RegionZoneCopy
import org.rsmod.map.zone.ZoneGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.loc.LocLayerConstants

class LocRegistryRegionTest {
    @ParameterizedTest
    @ValueSource(ints = [0, 1, 2, 3])
    fun `a map loc can be deleted and put back in a rotated zone`(rotation: Int) {
        val world = RotatedZone(rotation)
        val mapLoc = world.locs().single()

        assertTrue(world.registry.del(mapLoc).isSuccess())
        assertEquals(emptyList<LocInfo>(), world.locs())

        world.registry.add(mapLoc)
        assertEquals(listOf(mapLoc), world.locs())
        assertEquals(0, world.storage.spawnedLocCount())
        assertEquals(ZoneUpdateTransformer.toLocAddChangeProt(mapLoc), world.lastUpdate())
    }

    @ParameterizedTest
    @ValueSource(ints = [0, 1, 2, 3])
    fun `deleting a replacement reveals the map loc in a rotated zone`(rotation: Int) {
        val world = RotatedZone(rotation)
        val mapLoc = world.locs().single()
        val replacement = mapLoc.copy(entity = mapLoc.entity.copy(id = REPLACEMENT.id))

        world.registry.add(replacement)
        assertEquals(listOf(replacement), world.locs())

        assertTrue(world.registry.del(replacement).isSuccess())
        assertEquals(listOf(mapLoc), world.locs())
        assertEquals(ZoneUpdateTransformer.toLocAddChangeProt(mapLoc), world.lastUpdate())
    }

    private class RotatedZone(rotation: Int) {
        val storage = LocZoneStorage()
        private val updates = ZoneUpdateMap()
        private val collision = CollisionFlagMap()
        private val normal = LocRegistryNormal(updates, collision, storage)
        private val regions =
            RegionRegistry(
                RegionListSmall(),
                RegionListLarge(),
                RegionListWorldEntity(),
                normal,
                collision,
                storage,
                NpcRegistry(NpcList(), collision, EventBus()),
                ControllerRegistry(MapClock(), ControllerList()),
                ZonePlayerActivityBitSet(),
            )
        private val zone: ZoneKey
        val registry = LocRegistryRegion(updates, collision, storage, regions)

        init {
            val shape = LocShape.CentrepieceStraight.id
            val key = LocZoneKey(ZoneGrid(3, 7, 0), LocLayerConstants.of(shape))
            storage.mapLocs[TEMPLATE, key] = LocEntity(MARKER.id, shape, angle = 0)
            val region = (regions.registerSmall() as RegionRegistryResult.Add.CreateSmall).region
            zone = ZoneKey.from(region.southWest)
            regions.registerZone(region, zone, RegionZoneCopy(TEMPLATE, rotation, flag = null))
        }

        fun locs(): List<LocInfo> = registry.findAll(zone).toList()

        fun lastUpdate() = updates.updatedZones[zone.packed].last()
    }

    private companion object {
        val TEMPLATE = ZoneKey(400, 400, 0)
        val MARKER = twoByOne()
        val REPLACEMENT = twoByOne()

        private fun twoByOne(): ObjectServerType {
            val id = TestCacheTypes.objects.nextId()
            return ObjectServerType(id = id, width = 2, length = 1).also {
                TestCacheTypes.objects.register(id, it)
            }
        }
    }
}
