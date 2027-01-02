package org.rsmod.content.drops.tables.monsters

import dev.openrune.ServerCacheManager
import dtx.core.ArgMap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.toDropList
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@ResourceLock("ServerCacheManager")
class SarachnisDropTableTest {
    private fun playerWithPages(moon: Int, sun: Int, temple: Int): Player =
        Player().apply {
            worn = invMap.getOrPut("inv.worn")
            inv = invMap.getOrPut("inv.inv")
            listOf(MOON to moon, SUN to sun, TEMPLE to temple)
                .filter { it.second > 0 }
                .forEachIndexed { slot, (page, count) -> inv.set(slot, InvObj(page, count))}
        }

    private fun loot(player: Player): List<DropRollItem> =
        sarachnisDropTable.roll(player, ArgMap()).toDropList().filter { it.condition(player) }

    @Test
    fun `every kill gives exactly one main drop`() {
        val player = playerWithPages(moon = 0, sun = 0, temple = 0)
        val kills =
            List(20_000) { loot(player).filter { it.obj !in TERTIARIES && it.clue == null } }

        assertEquals(1, kills.maxOf { it.size })
        // Only the gem drop table can come up empty, in about one kill in two hundred.
        val empty = kills.count { it.isEmpty() }
        assertTrue(empty < 180) { "$empty empty kills in 20000" }
        assertTrue(kills.flatten().any { it.obj == "obj.sarachnis_cudgel" })
    }

    @Test
    fun `a kill gives at most one page and it is the one owned least`() {
        for ((player, expected) in
            listOf(
                playerWithPages(moon = 2, sun = 1, temple = 3) to SUN,
                playerWithPages(moon = 1, sun = 2, temple = 2) to MOON,
                playerWithPages(moon = 3, sun = 2, temple = 0) to TEMPLE,
            )) {
            val pages = List(5_000) { loot(player).map { it.obj }.filter { it in PAGES } }

            assertEquals(1, pages.maxOf { it.size })
            assertEquals(setOf(expected), pages.flatten().toSet())
            assertTrue(pages.count { it.isNotEmpty() } in 850..1_150) {
                "${pages.count { it.isNotEmpty() }} pages in 5000 kills"
            }
        }
    }

    private companion object {
        const val MOON = "obj.hosdun_moon_page"
        const val SUN = "obj.hosdun_sun_page"
        const val TEMPLE = "obj.hosdun_temple_page"
        val PAGES = setOf(MOON, SUN, TEMPLE)
        val TERTIARIES =
            PAGES +
                setOf(
                    "obj.hosdun_egg_sac_full",
                    "obj.hosdun_grubby_key",
                    "obj.konar_key",
                    "obj.slayer_spider_silk",
                    "obj.jar_of_eyes",
                    "obj.sarachnispet",
                )

        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(243).close()
        }
    }
}
