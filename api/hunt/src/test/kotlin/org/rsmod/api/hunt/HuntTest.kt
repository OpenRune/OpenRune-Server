package org.rsmod.api.hunt

import dev.openrune.types.hunt.HuntVis
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.registry.controller.ControllerRegistry
import org.rsmod.api.registry.loc.LocRegistry
import org.rsmod.api.registry.loc.LocRegistryNormal
import org.rsmod.api.registry.loc.LocRegistryRegion
import org.rsmod.api.registry.npc.NpcRegistry
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.player.PlayerRegistry
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.registry.zone.ZonePlayerActivityBitSet
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.route.RayCastValidator
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.entity.ControllerList
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.map.LocZoneStorage
import org.rsmod.game.region.RegionListLarge
import org.rsmod.game.region.RegionListSmall
import org.rsmod.game.region.RegionListWorldEntity
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.collision.CollisionFlagMap

internal class HuntTest {
    private val collision = CollisionFlagMap()
    private val events = EventBus()
    private val activity = ZonePlayerActivityBitSet()
    private val players = PlayerRegistry(PlayerList(), collision, activity, events)
    private val hunt = createHunt()

    @Test
    fun `player search at west edge keeps adjacent zones in order`() {
        val center = CoordGrid(0, 8, 0)
        val centerPlayer = playerAt(center)
        val southPlayer = playerAt(CoordGrid(0, 7, 0))
        playerAt(CoordGrid(0, 6, 0))

        assertEquals(listOf(centerPlayer, southPlayer), hunt.findPlayers(center, 1, HuntVis.Off).toList())
    }

    @Test
    fun `player search at south edge keeps edge zone`() {
        val center = CoordGrid(8, 0, 0)
        val eastPlayer = playerAt(center)
        val westPlayer = playerAt(CoordGrid(7, 0, 0))

        assertEquals(listOf(eastPlayer, westPlayer), hunt.findPlayers(center, 1, HuntVis.Off).toList())
    }

    @Test
    fun `player search keeps the last packed zone on its own plane`() {
        val center = CoordGrid(CoordGrid.MAP_WIDTH - 1, CoordGrid.MAP_LENGTH - 1, 3)
        val edgePlayer = playerAt(center)
        playerAt(center.copy(level = 2))

        assertEquals(listOf(edgePlayer), hunt.findPlayers(center, 1, HuntVis.Off).toList())
    }

    private fun playerAt(coords: CoordGrid): Player = Player().apply {
        this.coords = coords
        players.change(this, ZoneKey.NULL, ZoneKey.from(coords))
    }

    private fun createHunt(): Hunt {
        val npcs = NpcRegistry(NpcList(), collision, events)
        val updates = ZoneUpdateMap()
        val zones = LocZoneStorage()
        val normal = LocRegistryNormal(updates, collision, zones)
        val regions =
            RegionRegistry(
                RegionListSmall(), RegionListLarge(), RegionListWorldEntity(), normal,
                collision, zones, npcs, ControllerRegistry(MapClock(), ControllerList()), activity,
            )
        val locs = LocRegistry(zones, normal, LocRegistryRegion(updates, collision, zones, regions))
        return Hunt(RayCastValidator(collision), players, npcs, ObjRegistry(updates), locs)
    }
}
