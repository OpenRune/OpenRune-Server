package org.rsmod.api.net.rsprot

import net.rsprot.protocol.game.outgoing.zone.header.UpdateZoneFullFollowsV2
import net.rsprot.protocol.game.outgoing.zone.payload.LocAnim
import net.rsprot.protocol.message.OutgoingGameMessage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.game.worldentity.DeckEvent
import org.rsmod.game.worldentity.DeckLoc
import org.rsmod.game.worldentity.WorldEntity
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

class DeckSyncTest {
    private val sent = ArrayList<OutgoingGameMessage>()
    private val sync = DeckSync(sent::add)

    @Test
    fun `building an uneven deck resets each mapped zone once, empty ones included`() {
        val deck = unevenDeck()
        deck.setDeckLoc(loc(id = 1, z = 4, level = 0))
        sync.built(deck)
        val resets = sent.filterIsInstance<UpdateZoneFullFollowsV2>().map { it.zone() }
        assertEquals(TEMPLATE.keys.sortedWith(ZONE_ORDER), resets)
    }

    @Test
    fun `a resync clears a zone the client still holds a loc on, even once it is empty`() {
        val deck = unevenDeck()
        sync.built(deck)
        deck.setDeckLoc(loc(id = 1, z = 20, level = 3))
        sync.update(deck)
        deck.removeDeckLoc(x = 3, z = 20, level = 3, layer = SHAPE_LAYER)
        repeat(300) { deck.setDeckLoc(loc(id = it + 2, z = 4, level = 0)) }
        sent.clear()
        sync.update(deck)
        val resets = sent.filterIsInstance<UpdateZoneFullFollowsV2>().map { it.zone() }
        assertTrue(ZoneKey(0, 2, 3) in resets) { resets.toString() }
        assertEquals(TEMPLATE.size + 1, resets.size)
    }

    @Test
    fun `a resync still sends the animations shown since the last flush`() {
        val deck = unevenDeck()
        sync.built(deck)
        repeat(300) { deck.setDeckLoc(loc(id = it + 1, z = 4, level = 0)) }
        deck.addDeckEvent(DeckEvent.LocAnim(loc(id = 300, z = 4, level = 0), seq = 7))
        sent.clear()
        sync.update(deck)
        assertEquals(1, sent.filterIsInstance<LocAnim>().size)
    }

    @Test
    fun `a flush that removes and re-adds an index builds the replacement and animates it next flush`() {
        val original = unevenDeck()
        flush(added = listOf(original))

        val replacement = unevenDeck()
        assertEquals(original.index, replacement.index)
        sent.clear()
        flush(removed = listOf(original.index), added = listOf(replacement))
        assertEquals(TEMPLATE.size, sent.filterIsInstance<UpdateZoneFullFollowsV2>().size)

        replacement.addDeckEvent(DeckEvent.LocAnim(loc(id = 1, z = 4, level = 0), seq = 9))
        sent.clear()
        flush(kept = listOf(replacement))
        assertEquals(1, sent.filterIsInstance<LocAnim>().size)
    }

    private fun flush(
        removed: List<Int> = emptyList(),
        added: List<WorldEntity> = emptyList(),
        kept: List<WorldEntity> = emptyList(),
    ) {
        val worlds = added.map { it to true } + kept.map { it to false }
        sync.flush(
            removed = removed,
            worlds = worlds,
            entityOf = { it.first },
            isAdded = { it.second },
            activate = {},
            rebuild = { _, _ -> },
            refresh = {},
        )
    }

    private fun UpdateZoneFullFollowsV2.zone(): ZoneKey = ZoneKey(zoneX / 8, zoneZ / 8, level)

    private fun loc(id: Int, z: Int, level: Int): DeckLoc =
        DeckLoc(id = id, x = 3, z = z, level = level, shape = 10, angle = 0)

    private fun unevenDeck(): WorldEntity =
        WorldEntity(
            type = 0,
            ownerSlot = 0,
            deckSouthWest = CoordGrid(1000, 1000, 0),
            zoneWidth = 1,
            zoneLength = 3,
            deckCentreX = 4 * 128,
            deckCentreZ = 12 * 128,
            templateZones = TEMPLATE,
            fineX = 3200 * 128,
            fineZ = 3200 * 128,
            level = 0,
            angle = 0,
        )

    private companion object {
        const val SHAPE_LAYER = 2

        val ZONE_ORDER: Comparator<ZoneKey> = compareBy({ it.level }, { it.x }, { it.z })

        /** A 1x3 deck mapped on all three zones of levels 0 and 1, and one zone of levels 2 and 3. */
        val TEMPLATE: Map<ZoneKey, ZoneKey> =
            listOf(
                    ZoneKey(0, 0, 0),
                    ZoneKey(0, 1, 0),
                    ZoneKey(0, 2, 0),
                    ZoneKey(0, 0, 1),
                    ZoneKey(0, 1, 1),
                    ZoneKey(0, 2, 1),
                    ZoneKey(0, 1, 2),
                    ZoneKey(0, 1, 3),
                )
                .associateWith { ZoneKey(400 + it.x, 400 + it.z, it.level) }
    }
}
