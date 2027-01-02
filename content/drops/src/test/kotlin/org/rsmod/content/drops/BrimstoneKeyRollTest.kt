package org.rsmod.content.drops

import dev.openrune.ServerCacheManager
import dtx.core.ArgMap
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.slayer.dialogue.SlayerMasters
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@ResourceLock("ServerCacheManager")
class BrimstoneKeyRollTest {
    @ParameterizedTest
    @CsvSource("npc.whisperer", "npc.whisperer_melee")
    fun `the Whisperer spawns without a level and rolls with the one she dies with`(died: String) {
        val whisperer = npc("npc.whisperer_spawn")
        assertEquals(0, whisperer.type.combatLevel)

        whisperer.transmog(type(died), Int.MAX_VALUE)

        assertEquals(50, brimstoneKeyOdds(whisperer, konarTaskBonus = false))
    }

    @ParameterizedTest
    @CsvSource(
        "npc.cerberus_sitting, npc.cerberus_attacking",
        "npc.duke_sucellus_asleep, npc.duke_sucellus_dead",
        "npc.muspah, npc.muspah_final",
        "npc.wyrm_dark, npc.wyrm_light",
    )
    fun `a form of the same level keeps its rate`(spawned: String, died: String) {
        val monster = npc(spawned)
        val before = brimstoneKeyOdds(monster, konarTaskBonus = false)

        monster.transmog(type(died), Int.MAX_VALUE)

        assertEquals(before, brimstoneKeyOdds(monster, konarTaskBonus = false))
    }

    @Test
    fun `the Whisperer drops keys on a task from Konar and none without one`() {
        val table = rsPlayerTertiaryTable { onBuilder { brimstoneKeyRoll() } }
        val whisperer = npc("npc.whisperer_spawn")
        whisperer.transmog(type("npc.whisperer"), Int.MAX_VALUE)
        val args =
            ArgMap().apply {
                this[KillRollContext.npc] = whisperer
                this[KillRollContext.areaChecker] = mockk<AreaChecker>()
            }
        val player = Player()
        fun keys() = (1..ROLLS).sumOf { table.roll(player, args).toDropList().size }
        assertEquals(0, keys())

        VarPlayerIntMapSetter.set(player, "varbit.slayer_master", SlayerMasters.TASK_KONAR)
        VarPlayerIntMapSetter.set(player, "varp.slayer_target", BOSS_TASK)
        VarPlayerIntMapSetter.set(player, "varbit.slayer_target_bossid", WHISPERER_BOSS)
        VarPlayerIntMapSetter.set(player, "varp.slayer_count", 1)

        assertTrue(keys() > 0)
    }

    private fun type(symbol: String) = checkNotNull(ServerCacheManager.getNpc(symbol)) { symbol }

    private fun npc(symbol: String) = Npc(type(symbol), CoordGrid(0))

    private companion object {
        /** At 1/50, this many rolls come up empty less than once in 10^17 runs. */
        private const val ROLLS = 2_000
        private const val BOSS_TASK = 98
        private const val WHISPERER_BOSS = 29

        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(242).close()
        }
    }
}
