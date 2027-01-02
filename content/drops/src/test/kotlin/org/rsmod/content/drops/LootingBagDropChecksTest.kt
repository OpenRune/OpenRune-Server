package org.rsmod.content.drops

import dev.openrune.ServerCacheManager
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@ResourceLock("ServerCacheManager")
class LootingBagDropChecksTest {
    @Test
    fun `either bag form in any checked container prevents another bag drop`() {
        for (bag in listOf("obj.looting_bag", "obj.looting_bag_open")) {
            for (container in listOf("inv.inv", "inv.bank", "inv.worn")) {
                val player = wildernessPlayer()
                player.invMap.getOrPut(container).set(0, InvObj(bag, 1))

                assertFalse(player.shouldDropLootingBag(), "$bag in $container")
            }
        }
    }

    @Test
    fun `a bagless player can receive a bag only in the wilderness`() {
        val player = wildernessPlayer()
        assertTrue(player.shouldDropLootingBag())

        player.coords = CoordGrid(3222, 3218)
        assertFalse(player.shouldDropLootingBag())
    }

    private fun wildernessPlayer(): Player =
        Player().apply {
            coords = CoordGrid(3100, 3600)
            inv = invMap.getOrPut("inv.inv")
            worn = invMap.getOrPut("inv.worn")
        }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision =
                Files.readAllLines(Path.of("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
