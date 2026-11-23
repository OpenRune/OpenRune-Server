package org.rsmod.content.minigames.tempoross

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants

class TemporossMathTest {
    @Test
    fun `solo meters use the captured values`() {
        assertEquals(2683, TemporossConstants.startingEnergy(1))
        assertEquals(2492, TemporossConstants.startingEssence(1))
    }

    @Test
    fun `meters scale per player down to the mass endpoints`() {
        assertEquals(72000, TemporossConstants.startingEnergy(40))
        assertEquals(68000, TemporossConstants.startingEssence(40))
        for (players in 2..40) {
            assertTrue(TemporossConstants.startingEnergy(players) >= TemporossConstants.startingEnergy(players - 1))
            assertTrue(TemporossConstants.startingEssence(players) >= TemporossConstants.startingEssence(players - 1))
        }
    }

    @Test
    fun `catch xp uses the wiki curve`() {
        assertEquals(4.5, TemporossConstants.catchXp(35))
        assertEquals(8.9, TemporossConstants.catchXp(70))
        assertEquals(10.0, TemporossConstants.catchXp(99))
        assertEquals(45.0, TemporossConstants.depositXp(35))
        assertEquals(100.0, TemporossConstants.depositXp(99))
        assertEquals(49.5, TemporossConstants.poolXp(35))
        assertEquals(110.0, TemporossConstants.poolXp(99))
    }

    @Test
    fun `permits require two thousand points and step every seven hundred`() {
        assertEquals(0, TemporossConstants.permitsFor(1_999, 0))
        assertEquals(1, TemporossConstants.permitsFor(2_000, 0))
        assertEquals(1, TemporossConstants.permitsFor(2_699, 699))
        assertEquals(2, TemporossConstants.permitsFor(2_699, 698))
        assertEquals(2, TemporossConstants.permitsFor(2_700, 0))
        assertEquals(9, TemporossConstants.permitsFor(8_000, 699))
        assertEquals(10, TemporossConstants.permitsFor(8_000, 399))
        assertEquals(21, TemporossConstants.permitsFor(16_000, 0))
        assertEquals(8_000, TemporossConstants.permitsFor(10_000_000, 0))
    }

    @Test
    fun `harpoon catch chance matches the wiki endpoints`() {
        assertEquals(200, TemporossHarpoons.catchChance(35, TemporossHarpoons.Tier.Standard))
        assertEquals(256, TemporossHarpoons.catchChance(99, TemporossHarpoons.Tier.Standard))
        assertEquals(256, TemporossHarpoons.catchChance(99, TemporossHarpoons.Tier.Dragon))
        assertEquals(256, TemporossHarpoons.catchChance(99, TemporossHarpoons.Tier.Crystal))
        assertTrue(
            TemporossHarpoons.catchChance(35, TemporossHarpoons.Tier.Crystal) >
                TemporossHarpoons.catchChance(35, TemporossHarpoons.Tier.Standard),
        )
    }

    @Test
    fun `cannon ammunition uses the captured damage`() {
        assertEquals(100, TemporossAmmo.Raw.damage)
        assertEquals(150, TemporossAmmo.Cooked.damage)
        assertEquals(100, TemporossAmmo.Crystal.damage)
    }

    @Test
    fun `points stop at the thirty two thousand cap`() {
        val game = TemporossEncounter(org.rsmod.api.instances.InstanceId(1))
        game.addPoints(1L, 30_000)
        assertEquals(30_000, game.pointsFor(1L))
        game.addPoints(1L, 5_000)
        assertEquals(32_000, game.pointsFor(1L))
    }

    @Test
    fun `hud boolean slot is sent as an int`() {
        val game = TemporossEncounter(org.rsmod.api.instances.InstanceId(1))
        game.instantHud = true
        val (types, args) = TemporossHud.arguments(game, 0)
        assertEquals(15, types.size)
        assertEquals('1', types[0])
        assertEquals(1, args[0])
        assertEquals(0, TemporossHud.arguments(game.apply { instantHud = false }, 0).second[0])
    }
}
