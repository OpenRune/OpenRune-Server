package org.rsmod.api.net.rsprot.player

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.net.rsprot.canSeeWorldEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.worldentity.WorldEntity
import org.rsmod.game.worldentity.WorldEntityList
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

class DeckJumpTest {
    private val collision = CollisionFlagMap()
    private val worldEntities = WorldEntityList()
    private val boat = boat(ownerOnly = true).also(worldEntities::add)

    @Test
    fun `a rejected jump from a deck keeps the player on the deck and on the boat`() {
        val player = deckPlayer()
        player.deckAwareTelejump(collision, worldEntities, CoordGrid(3300, 3300, 0))
        assertEquals(DECK_TILE, player.coords)
        assertSame(boat, player.worldEntity)
    }

    @Test
    fun `a jump that lands in the root world leaves the boat and hands it to cleanup`() {
        val player = deckPlayer()
        val dest = CoordGrid(3300, 3300, 0)
        collision.allocateIfAbsent(dest.x, dest.z, dest.level)
        player.deckAwareTelejump(collision, worldEntities, dest)
        assertEquals(dest, player.coords)
        assertNull(player.worldEntity)
        assertNull(player.deckEntity)
        assertEquals(listOf(boat), player.departedWorldEntities)
    }

    @Test
    fun `a jump from one deck to another joins the second boat and hands the first to cleanup`() {
        val second = boat(ownerOnly = false, southWest = SECOND_DECK).also(worldEntities::add)
        val player = deckPlayer()
        val dest = SECOND_DECK.translate(3, 5)
        collision.allocateIfAbsent(dest.x, dest.z, dest.level)
        player.deckAwareTelejump(collision, worldEntities, dest)
        assertEquals(dest, player.coords)
        assertSame(second, player.worldEntity)
        assertSame(second, player.deckEntity)
        assertEquals(listOf(boat), player.departedWorldEntities)
    }

    @Test
    fun `two jumps before content looks hand both boats to cleanup, oldest first`() {
        val second = boat(ownerOnly = false, southWest = SECOND_DECK).also(worldEntities::add)
        val player = deckPlayer()
        val onSecond = SECOND_DECK.translate(3, 5)
        val ashore = CoordGrid(3300, 3300, 0)
        collision.allocateIfAbsent(onSecond.x, onSecond.z, onSecond.level)
        collision.allocateIfAbsent(ashore.x, ashore.z, ashore.level)
        player.deckAwareTelejump(collision, worldEntities, onSecond)
        player.deckAwareTelejump(collision, worldEntities, ashore)
        assertNull(player.worldEntity)
        assertEquals(listOf(boat, second), player.departedWorldEntities)
    }

    @Test
    fun `jumping back onto a boat before content looks takes it out of cleanup`() {
        val player = deckPlayer()
        val ashore = CoordGrid(3300, 3300, 0)
        collision.allocateIfAbsent(ashore.x, ashore.z, ashore.level)
        player.deckAwareTelejump(collision, worldEntities, ashore)
        player.deckAwareTelejump(collision, worldEntities, DECK_TILE)
        assertSame(boat, player.worldEntity)
        assertTrue(player.departedWorldEntities.isEmpty())
    }

    @Test
    fun `a jump along the same deck stays on the boat with nothing to clean up`() {
        val player = deckPlayer()
        val dest = DECK_TILE.translate(1, 1)
        player.deckAwareTelejump(collision, worldEntities, dest)
        assertEquals(dest, player.coords)
        assertSame(boat, player.worldEntity)
        assertTrue(player.departedWorldEntities.isEmpty())
    }

    @Test
    fun `a jump from the root world onto a deck joins the boat`() {
        val player =
            Player().apply {
                val start = CoordGrid(3300, 3300, 0)
                collision.allocateIfAbsent(start.x, start.z, start.level)
                collision.allocateIfAbsent(DECK_TILE.x, DECK_TILE.z, DECK_TILE.level)
                coords = start
            }
        player.deckAwareTelejump(collision, worldEntities, DECK_TILE)
        assertEquals(DECK_TILE, player.coords)
        assertSame(boat, player.worldEntity)
    }

    @Test
    fun `a passenger who teleports off a private boat no longer sees it`() {
        val player = deckPlayer()
        assertTrue(canSeeWorldEntity(boat, playerIndex = 7, viewer = player))
        player.coords = CoordGrid(3222, 3218, 0)
        assertSame(boat, player.worldEntity)
        assertFalse(canSeeWorldEntity(boat, playerIndex = 7, viewer = player))
        assertTrue(canSeeWorldEntity(boat, playerIndex = boat.ownerSlot, viewer = null))
    }

    private fun deckPlayer(): Player =
        Player().apply {
            collision.allocateIfAbsent(DECK_TILE.x, DECK_TILE.z, DECK_TILE.level)
            coords = DECK_TILE
            worldEntity = boat
        }

    private fun boat(ownerOnly: Boolean, southWest: CoordGrid = CoordGrid(1000, 1000, 0)): WorldEntity =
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
            ownerOnly = ownerOnly,
        )

    private companion object {
        val DECK_TILE = CoordGrid(1003, 1005, 0)
        val SECOND_DECK = CoordGrid(1200, 1000, 0)
    }
}
