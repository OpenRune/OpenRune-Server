package org.rsmod.content.drops.tables.monsters

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.InventoryServerType
import dtx.core.ArgMap
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.toDropList
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

@ResourceLock("ServerCacheManager")
class VorkathDropTableTest {
    private fun playerWithKills(kills: Int): Player =
        Player().also {
            it.vars.backing.put("varp.total_vorkath_kills".asRSCM(RSCMType.VARP), kills)
            it.worn = Inventory(InventoryServerType(size = 14), arrayOfNulls(14))
        }

    private fun loot(player: Player): List<DropRollItem> =
        vorkathDropTable.roll(player, ArgMap()).toDropList().filter { it.condition(player) }

    @Test
    fun `every kill rolls the main table twice`() {
        val player = playerWithKills(1)
        val rolled =
            List(5_000) {
                loot(player).count { it.obj !in GUARANTEED && it.obj !in TERTIARIES && it.clue == null }
            }
        assertEquals(2, rolled.max())
        // Only the rare drop table can come up empty, which costs about two kills in a hundred.
        assertTrue(rolled.count { it == 2 } > 4_700) { rolled.groupingBy { it }.eachCount().toString() }
    }

    @Test
    fun `the fiftieth kill always gives exactly one head`() {
        val player = playerWithKills(50)
        repeat(500) { assertEquals(1, loot(player).count { it.obj == HEAD }) }
    }

    @Test
    fun `other kills give a head about once in fifty`() {
        for (kills in listOf(49, 51)) {
            val player = playerWithKills(kills)
            val heads = (1..20_000).sumOf { loot(player).count { drop -> drop.obj == HEAD } }
            assertTrue(heads in 280..520) { "$heads heads in 20000 kills at $kills" }
        }
    }

    private companion object {
        const val HEAD = "obj.vorkath_head"
        val GUARANTEED = setOf("obj.dragonhide_blue", "obj.dragon_bones_superior")
        val TERTIARIES =
            setOf(
                HEAD,
                "obj.scaly_bluehide",
                "obj.konar_key",
                "obj.dragonbone_necklace",
                "obj.jar_of_decay",
                "obj.vorkathpet",
                "obj.dragonfire_visage",
                "obj.skeletal_visage",
            )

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
