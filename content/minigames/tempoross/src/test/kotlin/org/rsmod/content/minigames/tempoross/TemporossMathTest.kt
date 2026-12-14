package org.rsmod.content.minigames.tempoross

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.content.minigames.tempoross.scripts.markDesertRobesTask
import org.rsmod.content.minigames.tempoross.scripts.nextShantayWarningState
import org.rsmod.content.minigames.tempoross.scripts.packShantayWarning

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
    fun `guaranteed permits increase on the announced thresholds`() {
        assertEquals(0, TemporossConstants.guaranteedPermits(1_999))
        assertEquals(1, TemporossConstants.guaranteedPermits(2_000))
        assertEquals(1, TemporossConstants.guaranteedPermits(2_699))
        assertEquals(2, TemporossConstants.guaranteedPermits(2_700))
        assertEquals(3, TemporossConstants.guaranteedPermits(3_400))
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
    fun `storm rates match the captured two tick hud cadence`() {
        assertEquals(1, TemporossConstants.STORM_PER_TICK)
        assertEquals(20, TemporossConstants.ENRAGE_STORM_PER_TICK)
        assertEquals(11, TemporossConstants.ENRAGE_RETREAT_TICKS)
    }

    @Test
    fun `infernal and inactive crystal harpoons use the dragon rate`() {
        assertEquals(
            TemporossHarpoons.Tier.Dragon,
            TemporossHarpoons.tierFor(TemporossConstants.INFERNAL_HARPOON),
        )
        assertEquals(
            TemporossHarpoons.Tier.Dragon,
            TemporossHarpoons.tierFor(TemporossConstants.CRYSTAL_HARPOON_INACTIVE),
        )
        assertEquals(
            TemporossHarpoons.Tier.Crystal,
            TemporossHarpoons.tierFor(TemporossConstants.CRYSTAL_HARPOON),
        )
        assertEquals(
            TemporossHarpoons.Tier.Standard,
            TemporossHarpoons.tierFor(TemporossConstants.HARPOON),
        )
    }

    @Test
    fun `four fishing spots cover both sides of the boat`() {
        assertEquals(4, TemporossConstants.FISHING_SPOTS.size)
        assertEquals(
            2,
            TemporossConstants.FISHING_SPOTS.map { it.npc }.distinct().size,
        )
        assertEquals(1.2, TemporossConstants.CRYSTAL_DEPOSIT_XP_MULTIPLIER)
    }

    @Test
    fun `shantay warning toggle only unlocks after six sightings`() {
        assertNull(nextShantayWarningState(0))
        assertNull(nextShantayWarningState(5))
        assertEquals(7, nextShantayWarningState(6))
        assertEquals(6, nextShantayWarningState(7))
    }

    @Test
    fun `desert robes task sets only its own diary bit`() {
        assertEquals(1 shl 4, markDesertRobesTask(0))
        assertEquals((1 shl 4) or (1 shl 2), markDesertRobesTask(1 shl 2))
        assertEquals(1 shl 4, markDesertRobesTask(1 shl 4))
    }

    @Test
    fun `shantay warning packing clears the previous count`() {
        assertEquals(6 shl 28, packShantayWarning(7 shl 28, 6))
        assertEquals(0, packShantayWarning(6 shl 28, 0))
        assertEquals(7 shl 28, packShantayWarning(0, 7))
        assertEquals(0x02345678, packShantayWarning(0x12345678, 0))
    }

    @Test
    fun `hazard timings match the captures`() {
        assertEquals(43, TemporossConstants.ATTACK_INTERVAL_MIN_TICKS)
        assertEquals(55, TemporossConstants.ATTACK_INTERVAL_MAX_TICKS)
        assertEquals(52, TemporossConstants.ATTACK_FIRST_INTERVAL_MIN_TICKS)
        assertEquals(58, TemporossConstants.ATTACK_FIRST_INTERVAL_MAX_TICKS)
        assertEquals(13, TemporossConstants.WAVE_WARNING_TICKS)
        assertEquals(16, TemporossConstants.LIGHTNING_WARNING_TICKS)
        assertEquals(15, TemporossConstants.LIGHTNING_STRIKE_OFFSET)
        assertEquals(4, TemporossConstants.LIGHTNING_MIN_STRIKES)
        assertEquals(8, TemporossConstants.LIGHTNING_MAX_STRIKES)
        assertEquals(3, TemporossConstants.TETHER_RELEASE_TICKS)
        assertEquals(5, TemporossConstants.WAVE_PUSH_TILES)
        assertEquals(12, TemporossConstants.FIRE_SPREAD_TICKS)
        assertEquals(84, TemporossConstants.MAX_FIRE_TILES)
        assertEquals(50, TemporossConstants.SPIRIT_FLAKES_EXTRA_CHANCE)
        assertEquals(4, TemporossConstants.RADA_BLESSINGS.size)
    }

    @Test
    fun `normal world action intervals follow the wiki and captures`() {
        assertEquals(4, TemporossConstants.FISH_INTERVAL_TICKS)
        assertEquals(3, TemporossConstants.COOK_INTERVAL_TICKS)
        assertEquals(2, TemporossConstants.LOAD_INTERVAL_TICKS)
        assertEquals(4, TemporossConstants.POOL_INTERVAL_TICKS)
        assertEquals(77, TemporossConstants.ENERGY_REGEN_DIVISOR)
        assertEquals(35, TemporossConstants.energyRegenPerTick(2683))
    }

    @Test
    fun `tether sites follow the hud compass order`() {
        assertEquals(
            listOf(1, 2, 3, 4),
            TemporossConstants.ANCHORS.map { it.tetherValue },
        )
        assertTrue(TemporossConstants.ANCHORS[0].normal.endsWith("totem_north"))
        assertTrue(TemporossConstants.ANCHORS[1].normal.endsWith("mast_bottom_west"))
        assertTrue(TemporossConstants.ANCHORS[2].normal.endsWith("mast_bottom_east"))
        assertTrue(TemporossConstants.ANCHORS[3].normal.endsWith("totem_south"))
    }

    @Test
    fun `attack rotation follows the captured wave lightning wave torrent order`() {
        assertEquals(
            listOf(
                TemporossConstants.Attack.Wave,
                TemporossConstants.Attack.Lightning,
                TemporossConstants.Attack.Wave,
                TemporossConstants.Attack.Torrent,
                TemporossConstants.Attack.Wave,
                TemporossConstants.Attack.Lightning,
                TemporossConstants.Attack.Wave,
                TemporossConstants.Attack.Torrent,
            ),
            (0 until 8).map(TemporossConstants::attackForStep),
        )
    }

    @Test
    fun `torrent matches the captured cast and disable window`() {
        assertEquals(6, TemporossConstants.TORRENT_WARNING_TICKS)
        assertEquals(24, TemporossConstants.TORRENT_DISABLE_TICKS)
        assertEquals(8, TemporossConstants.TORRENT_STUN_TICKS)
        assertEquals(1, TemporossConstants.TORRENT_CANNONEER_STARS_DELAY)
        assertEquals(3054, TemporossConstants.CANNON_SOURCES[3].x)
        assertEquals(2847, TemporossConstants.CANNON_SOURCES[3].z)
        assertEquals(3047, TemporossConstants.TORRENT_SOURCE.x)
        assertEquals(2849, TemporossConstants.TORRENT_SOURCE.z)
        assertEquals(57, TemporossConstants.PROJECTILE_START_HEIGHT)
        assertEquals(90, TemporossConstants.PROJECTILE_END_HEIGHT)
    }

    @Test
    fun `fire sites cover every hud region`() {
        assertEquals(
            setOf(0, 1, 2, 3),
            TemporossConstants.FIRE_SITES.map { it.region }.toSet(),
        )
        assertEquals(15, TemporossConstants.anchorBreakChance(0))
        assertEquals(25, TemporossConstants.anchorBreakChance(350))
    }

    @Test
    fun `fishing spots close during the essence phase`() {
        val game = TemporossEncounter(org.rsmod.api.instances.InstanceId(1))
        for (phase in TemporossPhase.entries) {
            game.phase = phase
            assertEquals(
                phase == TemporossPhase.INTRO ||
                    phase == TemporossPhase.ENERGY ||
                    phase == TemporossPhase.ENRAGED,
                game.canFish(),
                "canFish for $phase",
            )
        }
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
