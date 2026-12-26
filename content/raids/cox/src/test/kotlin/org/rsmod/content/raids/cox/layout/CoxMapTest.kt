package org.rsmod.content.raids.cox.layout

import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class CoxMapTest {
    @Test
    fun `every layout builds a template with each zone set once`() {
        for (seed in 0 until 300) {
            for (pool in CoxLayoutPool.entries) {
                CoxMap(CoxLayouts.forPool(pool, false, Random(seed)), Random(seed))
            }
        }
        CoxMap(CoxLayouts.fullLayout(challenge = true), Random(1))
    }

    @Test
    fun `a room tile and its cache tile turn back into each other`() {
        val map = CoxMap(CoxLayouts.fullLayout(challenge = true), Random(2))
        for (room in map.rooms) {
            for (x in 0 until CoxMap.ROOM_TILES step 3) {
                for (z in 0 until CoxMap.ROOM_TILES step 5) {
                    val staticX = room.placed.sourceZoneX * 8 + x
                    val staticZ = room.type.zoneZ * 8 + z
                    val local = map.roomTile(room, staticX, staticZ)
                    assertSame(room, map.roomAt(local))
                    val back = map.staticTile(room, local)
                    assertEquals(staticX, back.x)
                    assertEquals(staticZ, back.z)
                }
            }
        }
    }

    @Test
    fun `the start room has a spawn and every floor's end leads somewhere`() {
        for (seed in 0 until 200) {
            val map = CoxMap(CoxLayouts.forPool(CoxLayoutPool.Large, false, Random(seed)), Random(seed))
            assertSame(map.rooms.first(), map.roomAt(map.startTile()))
            for (room in map.rooms) {
                if (room.type == CoxRoomType.FloorEndDownstairs) assertNotNull(room.bound)
                if (room.type == CoxRoomType.FloorStartUpstairs) assertNotNull(room.bound)
            }
            assertEquals(map.olmEntrance, map.rooms.last().bound)
        }
    }

    @Test
    fun `the raid's entry tile sits in a zone the start room copies`() {
        for (seed in 0 until 200) {
            for (pool in CoxLayoutPool.entries) {
                val map = CoxMap(CoxLayouts.forPool(pool, false, Random(seed)), Random(seed))
                val start = map.rooms.first()
                val entry = map.staticTile(start, map.startTile())
                val zones = CoxLayouts.ROOM_ZONES
                assertEquals(start.placed.type.level, entry.level)
                assert((entry.x shr 3) - start.placed.sourceZoneX in 0 until zones)
                assert((entry.z shr 3) - start.placed.sourceZoneZ in 0 until zones)
            }
        }
    }

    @Test
    fun `turning a footprint keeps it inside the room`() {
        for (rotation in 0..3) {
            val (x, z) = CoxMap.rotateRoomTile(0, 0, rotation, 3, 2)
            val wide = if (rotation % 2 == 0) 3 else 2
            val long = if (rotation % 2 == 0) 2 else 3
            assert(x in 0..CoxMap.ROOM_TILES - wide && z in 0..CoxMap.ROOM_TILES - long)
        }
    }
}
