package org.rsmod.content.skills.smithing.smelting

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.smithing.SmithingBarsRow
import org.rsmod.content.skills.smithing.util.SmithingBonuses
import org.rsmod.content.skills.smithing.util.SmithingUtils
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class SmithingSmeltXpTest {
    @Test
    fun `five bronze bars keep their tenths at 1x`() {
        val player = player()
        repeat(5) { player.smelt("obj.bronze_bar") }
        assertEquals(310, player.statMap.getFineXP("stat.smithing"))
    }

    @Test
    fun `five bronze bars keep their tenths at 150x`() {
        val player = player().apply { xpRate = 150.0 }
        repeat(5) { player.smelt("obj.bronze_bar") }
        assertEquals(46_500, player.statMap.getFineXP("stat.smithing"))
    }

    @Test
    fun `goldsmith gauntlets give the fractional alternate xp`() {
        val player = player()
        player.worn[9] = InvObj("obj.gauntlets_of_goldsmithing", 1)
        repeat(5) { player.smelt("obj.gold_bar") }
        assertEquals(2_810, player.statMap.getFineXP("stat.smithing"))
    }

    @Test
    fun `iced smiths gloves do not replace a catalyst`() {
        val player = player()
        player.worn[9] = InvObj("obj.smithing_uniform_gloves_ice", 1)
        val bar = SmithingBarsRow.all().single { it.output.internalName == "obj.mithril_bar" }

        assertEquals(4, SmithingBonuses.effectiveCoalAmount(player.inv, bar))
        assertEquals(30.0, SmithingSmeltXp.resolve(player, player.inv, bar, false, XpModifiers(emptySet())))

        player.inv[0] = InvObj("obj.smithing_catalyst", 1)
        assertEquals(2, SmithingBonuses.effectiveCoalAmount(player.inv, bar))
        assertEquals(60.0, SmithingSmeltXp.resolve(player, player.inv, bar, false, XpModifiers(emptySet())))
        assertTrue(SmithingBonuses.shouldConsumeSmithingCatalyst(player.inv, bar, true))
    }

    @Test
    fun `full uniform with iced gloves always speeds up anvil smithing`() {
        val player = player()
        player.worn[4] = InvObj("obj.smithing_uniform_torso", 1)
        player.worn[7] = InvObj("obj.smithing_uniform_legs", 1)
        player.worn[9] = InvObj("obj.smithing_uniform_gloves_ice", 1)
        player.worn[10] = InvObj("obj.smithing_uniform_boots", 1)

        assertEquals(4, SmithingUtils.anvilActionDelay(player))
    }

    private fun Player.smelt(bar: String) {
        val row = SmithingBarsRow.all().single { it.output.internalName == bar }
        val xp = SmithingSmeltXp.resolve(this, inv, row, false, XpModifiers(emptySet()))
        statAdvance("stat.smithing", xp)
    }

    private fun player(): Player =
        Player().apply {
            inv = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())), arrayOfNulls(28))
            worn = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())), arrayOfNulls(14))
        }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}
