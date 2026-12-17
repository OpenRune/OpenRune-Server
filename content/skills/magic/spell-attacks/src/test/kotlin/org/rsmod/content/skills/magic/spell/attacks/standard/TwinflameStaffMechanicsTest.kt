package org.rsmod.content.skills.magic.spell.attacks.standard

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.combat.commons.magic.ElementalSpellTier
import org.rsmod.api.combat.commons.magic.MagicSpellChecks

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class TwinflameStaffMechanicsTest {
    @Test
    fun `elemental spells map to their tier and element`() {
        for (name in STRIKES) {
            assertEquals(ElementalSpellTier.Strike, MagicSpellChecks.elementalTier(item(name)))
        }
        for (name in BOLTS) {
            assertEquals(ElementalSpellTier.Bolt, MagicSpellChecks.elementalTier(item(name)))
        }
        for (name in BLASTS) {
            assertEquals(ElementalSpellTier.Blast, MagicSpellChecks.elementalTier(item(name)))
        }
        for (name in WAVES) {
            assertEquals(ElementalSpellTier.Wave, MagicSpellChecks.elementalTier(item(name)))
        }
        for (name in SURGES) {
            assertEquals(ElementalSpellTier.Surge, MagicSpellChecks.elementalTier(item(name)))
        }
        assertEquals(WIND, MagicSpellChecks.elementalElement(item("obj.01_wind_strike")))
        assertEquals(WATER, MagicSpellChecks.elementalElement(item("obj.23_water_bolt")))
        assertEquals(EARTH, MagicSpellChecks.elementalElement(item("obj.53_earth_blast")))
        assertEquals(FIRE, MagicSpellChecks.elementalElement(item("obj.75_fire_wave")))
        assertNull(MagicSpellChecks.elementalTier(item("obj.20_bind")))
        assertNull(MagicSpellChecks.elementalElement(item("obj.20_bind")))
    }

    @Test
    fun `echo spells are bolts blasts and waves only`() {
        for (name in BOLTS + BLASTS + WAVES) {
            assertTrue(MagicSpellChecks.isEchoSpell(item(name)), name)
        }
        for (name in STRIKES + SURGES + listOf("obj.20_bind")) {
            assertFalse(MagicSpellChecks.isEchoSpell(item(name)), name)
        }
    }

    @Test
    fun `echo damage is forty percent of the first hit rounded down`() {
        assertEquals(0, TwinflameStaffMechanics.echoDamage(0))
        assertEquals(0, TwinflameStaffMechanics.echoDamage(2))
        assertEquals(2, TwinflameStaffMechanics.echoDamage(5))
        assertEquals(4, TwinflameStaffMechanics.echoDamage(10))
        assertEquals(6, TwinflameStaffMechanics.echoDamage(17))
        assertEquals(19, TwinflameStaffMechanics.echoDamage(49))
        assertEquals(20, TwinflameStaffMechanics.echoDamage(50))
    }

    @Test
    fun `smart cast selects the same tier spell matching the target weakness`() {
        assertEquals(
            "obj.65_water_wave",
            TwinflameStaffMechanics.smartCastSpellName(item("obj.75_fire_wave"), 50, WATER),
        )
        assertEquals(
            "obj.75_fire_wave",
            TwinflameStaffMechanics.smartCastSpellName(item("obj.65_water_wave"), 50, FIRE),
        )
        assertEquals(
            "obj.17_wind_bolt",
            TwinflameStaffMechanics.smartCastSpellName(item("obj.29_earth_bolt"), 25, WIND),
        )
        assertEquals(
            "obj.09_earth_strike",
            TwinflameStaffMechanics.smartCastSpellName(item("obj.05_water_strike"), 10, EARTH),
        )
        assertEquals(
            "obj.59_fire_blast",
            TwinflameStaffMechanics.smartCastSpellName(item("obj.41_wind_blast"), 35, FIRE),
        )
    }

    @Test
    fun `smart cast ignores matching elements surges and targets without weakness`() {
        assertNull(
            TwinflameStaffMechanics.smartCastSpellName(item("obj.75_fire_wave"), 50, FIRE)
        )
        assertNull(
            TwinflameStaffMechanics.smartCastSpellName(item("obj.95_fire_surge"), 50, WATER)
        )
        assertNull(
            TwinflameStaffMechanics.smartCastSpellName(item("obj.75_fire_wave"), 0, WATER)
        )
        assertNull(
            TwinflameStaffMechanics.smartCastSpellName(item("obj.75_fire_wave"), 50, 4)
        )
        assertNull(
            TwinflameStaffMechanics.smartCastSpellName(item("obj.20_bind"), 50, WATER)
        )
    }

    private fun item(name: String): ItemServerType =
        checkNotNull(ServerCacheManager.getItem(name.asRSCM(RSCMType.OBJ)))

    private companion object {
        const val WIND = 0
        const val WATER = 1
        const val EARTH = 2
        const val FIRE = 3
        val STRIKES =
            listOf(
                "obj.01_wind_strike",
                "obj.05_water_strike",
                "obj.09_earth_strike",
                "obj.13_fire_strike",
            )
        val BOLTS =
            listOf(
                "obj.17_wind_bolt",
                "obj.23_water_bolt",
                "obj.29_earth_bolt",
                "obj.35_fire_bolt",
            )
        val BLASTS =
            listOf(
                "obj.41_wind_blast",
                "obj.47_water_blast",
                "obj.53_earth_blast",
                "obj.59_fire_blast",
            )
        val WAVES =
            listOf(
                "obj.62_wind_wave",
                "obj.65_water_wave",
                "obj.70_earth_wave",
                "obj.75_fire_wave",
            )
        val SURGES =
            listOf(
                "obj.81_wind_surge",
                "obj.85_water_surge",
                "obj.90_earth_surge",
                "obj.95_fire_surge",
            )

        @JvmStatic
        @BeforeAll
        fun cache() {
            val root =
                generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                    .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision =
                Files.readAllLines(root.resolve("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
