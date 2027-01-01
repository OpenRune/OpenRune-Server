package org.rsmod.routefinder.collision

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CollisionFlagMapTest {
    @Test
    fun `writes to a copy reach neither its source nor another copy`() {
        val writes =
            mapOf<String, CollisionFlagMap.() -> Unit>(
                "set" to { set(X, Z, 0, 4) },
                "add" to { add(X, Z, 0, 4) },
                "remove" to { remove(X, Z, 0, 1) },
                "allocateIfAbsent" to { allocateIfAbsent(X, Z, 0)[0] = 4 },
            )
        val expected = mapOf("set" to 4, "add" to 7, "remove" to 2, "allocateIfAbsent" to 4)

        for ((name, write) in writes) {
            val source = CollisionFlagMap()
            source[X, Z, 0] = 3
            source[X + 1, Z, 0] = 8
            val written = CollisionFlagMap().apply { copyFrom(source) }
            val untouched = CollisionFlagMap().apply { copyFrom(source) }

            written.write()
            written.add(X, Z, 0, 16)

            assertEquals(expected.getValue(name) or 16, written[X, Z, 0], name)
            assertEquals(8, written[X + 1, Z, 0], name)
            assertEquals(3, source[X, Z, 0], name)
            assertEquals(3, untouched[X, Z, 0], name)
        }
    }

    private companion object {
        private const val X = 3200
        private const val Z = 3200
    }
}
