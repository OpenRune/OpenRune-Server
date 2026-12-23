package org.rsmod.content.drops

import dev.openrune.ServerCacheManager
import java.nio.file.Files
import java.nio.file.Path
import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

@ResourceLock("ServerCacheManager")
class FossilRollTest {
    @Test
    fun `every outcome of the roll has its share`() {
        val player = Player()
        assertEquals(EVERY_KIND + mapOf("obj.fossil_numulite" to 27 * 20), outcomes(player))

        VarPlayerIntMapSetter.set(player, "varbit.fossil_drop_rare_blocked", 1)
        assertEquals(
            EVERY_KIND - "obj.fossil_rare_unid" + mapOf("obj.fossil_numulite" to 27 * 20),
            outcomes(player),
        )

        VarPlayerIntMapSetter.set(player, "varbit.fossil_drop_rare_blocked", 0)
        VarPlayerIntMapSetter.set(player, "varbit.fossil_drop_blocked", 1)
        assertEquals(
            mapOf("obj.fossil_rare_unid" to 3, "obj.fossil_numulite" to 27 * 20),
            outcomes(player),
        )
    }

    private fun outcomes(player: Player): Map<String, Int> =
        (0 until 175)
            .flatMap { first -> (0 until 20).map { second -> listOf(first, second) } }
            .mapNotNull { rollFossil(player, chance = 3, numulites = 20, Scripted(it))?.obj }
            .groupingBy { it }
            .eachCount()

    private class Scripted(values: List<Int>) : Random() {
        private val left = ArrayDeque(values)

        override fun nextBits(bitCount: Int): Int = error("Only bounded rolls are scripted.")

        override fun nextInt(until: Int): Int = left.removeFirst().also { check(it < until) }
    }

    private companion object {
        val EVERY_KIND =
            mapOf(
                "obj.fossil_small_unid" to 30,
                "obj.fossil_medium_unid" to 15,
                "obj.fossil_large_unid" to 12,
                "obj.fossil_rare_unid" to 3,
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
