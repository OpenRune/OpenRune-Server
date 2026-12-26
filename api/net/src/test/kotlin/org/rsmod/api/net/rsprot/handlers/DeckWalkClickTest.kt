package org.rsmod.api.net.rsprot.handlers

import dev.openrune.ServerCacheManager
import net.rsprot.protocol.game.incoming.misc.user.MoveGameClick
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.net.rsprot.player.deckAwareTelejump
import org.rsmod.api.realm.Realm
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.movement.RouteRequestCoord
import org.rsmod.game.worldentity.WorldEntity
import org.rsmod.game.worldentity.WorldEntityList
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

@ResourceLock("ServerCacheManager")
class DeckWalkClickTest {
    private val collision = CollisionFlagMap()
    private val worldEntities = WorldEntityList()
    private val handler = MoveGameClickHandler(Realm("test"), EventBus(), collision, worldEntities)
    private val first = boat(CoordGrid(1000, 1000, 0)).also(worldEntities::add)
    private val second = boat(CoordGrid(1200, 1000, 0)).also(worldEntities::add)

    @Test
    fun `after a jump from a deck to land a game view click walks`() {
        val player = onDeck(first)
        val land = CoordGrid(3300, 3300, 0)
        collision.allocateIfAbsent(land.x, land.z, land.level)
        player.deckAwareTelejump(collision, worldEntities, land)

        val target = land.translate(2, 0)
        handler.handle(player, MoveGameClick(target.x, target.z, 0))
        assertEquals(target, (player.routeRequest as RouteRequestCoord).destination)
    }

    @Test
    fun `after a jump from one deck to another a click on the second deck walks on it`() {
        val player = onDeck(first)
        val dest = second.deckSouthWest.translate(3, 5)
        collision.allocateIfAbsent(dest.x, dest.z, dest.level)
        player.deckAwareTelejump(collision, worldEntities, dest)

        val target = dest.translate(1, 0)
        handler.handle(player, MoveGameClick(target.x, target.z, 0))
        assertTrue(second.containsDeck(target))
        assertEquals(target, (player.routeRequest as RouteRequestCoord).destination)
    }

    @Test
    fun `a click off the deck while aboard steers instead of walking`() {
        val player = onDeck(first)
        handler.handle(player, MoveGameClick(3300, 3300, 0))
        assertNull(player.routeRequest)
    }

    private fun onDeck(entity: WorldEntity): Player =
        Player().apply {
            val tile = entity.deckSouthWest.translate(3, 5)
            collision.allocateIfAbsent(tile.x, tile.z, tile.level)
            coords = tile
            worldEntity = entity
        }

    private fun boat(southWest: CoordGrid): WorldEntity =
        WorldEntity(
            type = 0,
            ownerSlot = 1,
            deckSouthWest = southWest,
            zoneWidth = 1,
            zoneLength = 2,
            deckCentreX = 4 * 128,
            deckCentreZ = 8 * 128,
            templateZones = emptyMap(),
            fineX = 3200 * 128,
            fineZ = 3200 * 128,
            level = 0,
            angle = 0,
            ownerOnly = false,
        )

    companion object {
        @JvmStatic @BeforeAll fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}
