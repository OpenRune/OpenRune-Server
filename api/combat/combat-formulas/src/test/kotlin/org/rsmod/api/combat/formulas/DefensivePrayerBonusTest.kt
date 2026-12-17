package org.rsmod.api.combat.formulas

import dev.openrune.ServerCacheManager
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.combat.formulas.accuracy.AccuracyOperations
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class DefensivePrayerBonusTest {
    @Test
    fun `deadeye requires both eagle eye and its unlock for the defence bonus`() {
        assertBonus(1.0)
        assertBonus(1.0, "varbit.prayer_eagleeye")
        assertBonus(1.0, "varbit.prayer_deadeye_unlocked")
        assertBonus(1.0, "varbit.prayer_hawkeye", "varbit.prayer_deadeye_unlocked")
        assertBonus(1.05, "varbit.prayer_eagleeye", "varbit.prayer_deadeye_unlocked")
    }

    @Test
    fun `mystic vigour requires both mystic might and its unlock for the defence bonus`() {
        assertBonus(1.0, "varbit.prayer_mysticmight")
        assertBonus(1.0, "varbit.prayer_mystic_vigour_unlocked")
        assertBonus(1.05, "varbit.prayer_mysticmight", "varbit.prayer_mystic_vigour_unlocked")
    }

    @Test
    fun `upgraded prayer defence adds to defensive prayers`() {
        assertBonus(
            1.2,
            "varbit.prayer_steelskin",
            "varbit.prayer_eagleeye",
            "varbit.prayer_deadeye_unlocked",
        )
        assertBonus(
            1.2,
            "varbit.prayer_steelskin",
            "varbit.prayer_mysticmight",
            "varbit.prayer_mystic_vigour_unlocked",
        )
        assertBonus(
            1.3,
            "varbit.prayer_piety",
            "varbit.prayer_eagleeye",
            "varbit.prayer_deadeye_unlocked",
        )
    }

    @Test
    fun `base defensive prayers keep their existing bonus`() {
        assertBonus(1.05, "varbit.prayer_thickskin")
        assertBonus(1.1, "varbit.prayer_rockskin")
        assertBonus(1.15, "varbit.prayer_steelskin")
        assertBonus(1.2, "varbit.prayer_chivalry")
        assertBonus(1.25, "varbit.prayer_piety")
        assertBonus(1.25, "varbit.prayer_rigour")
        assertBonus(1.25, "varbit.prayer_augury")
    }

    private fun assertBonus(expected: Double, vararg activeVarbits: String) {
        val player = Player()
        activeVarbits.forEach { VarPlayerIntMapSetter.set(player, it, 1) }
        assertEquals(expected, AccuracyOperations.defensivePrayerBonus(player.vars), 0.0001)
    }

    companion object {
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
