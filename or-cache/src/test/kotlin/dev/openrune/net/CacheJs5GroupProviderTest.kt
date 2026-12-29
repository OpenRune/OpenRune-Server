package dev.openrune.net

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class CacheJs5GroupProviderTest {
    @Test
    fun `groups above 65535 keep their own index key`() {
        val keys =
            listOf(0 to 0, 0 to 65_535, 0 to 65_536, 1 to 0, 255 to 0xFFFFFF).map {
                (archive, group) ->
                CacheJs5GroupProvider.bitpack(archive, group)
            }
        assertEquals(keys.size, keys.toSet().size)
        assertNotEquals(
            CacheJs5GroupProvider.bitpack(1, 0),
            CacheJs5GroupProvider.bitpack(0, 65_536),
        )
    }

    @Test
    fun `groups beyond 24 bits and archives beyond 8 bits are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            CacheJs5GroupProvider.bitpack(0, 0x1000000)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CacheJs5GroupProvider.bitpack(256, 0)
        }
    }
}
