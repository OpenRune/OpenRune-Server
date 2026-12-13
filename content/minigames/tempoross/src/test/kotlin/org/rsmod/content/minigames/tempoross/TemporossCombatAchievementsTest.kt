package org.rsmod.content.minigames.tempoross

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TemporossCombatAchievementsTest {
    @Test
    fun `completes every task from a perfect solo win`() {
        val stats =
            TemporossFightStats(
                repairs = 1,
                douses = 5,
                cannonsLoaded = 0b1111,
                permits = 10,
            )

        val completed =
            TemporossCombatAchievements.completed(
                stats = stats,
                killsAfterWin = 10,
                solo = true,
                anglerOutfit = true,
            )

        assertEquals(TemporossCombatAchievement.entries.toSet(), completed)
    }

    @Test
    fun `lone angler rejects fire wave and torrent hits`() {
        for (stats in
            listOf(
                TemporossFightStats(hitByFire = true),
                TemporossFightStats(hitByWave = true),
                TemporossFightStats(hitByTorrent = true),
            )) {
            val completed =
                TemporossCombatAchievements.completed(
                    stats = stats,
                    killsAfterWin = 1,
                    solo = true,
                    anglerOutfit = false,
                )
            assertFalse(TemporossCombatAchievement.TheLoneAngler in completed)
        }
    }

    @Test
    fun `novice and champion track the kill count`() {
        val four =
            TemporossCombatAchievements.completed(
                TemporossFightStats(),
                killsAfterWin = 4,
                solo = false,
                anglerOutfit = false,
            )
        assertFalse(TemporossCombatAchievement.TemporossNovice in four)

        val five =
            TemporossCombatAchievements.completed(
                TemporossFightStats(),
                killsAfterWin = 5,
                solo = false,
                anglerOutfit = false,
            )
        assertTrue(TemporossCombatAchievement.TemporossNovice in five)
        assertFalse(TemporossCombatAchievement.TemporossChampion in five)

        val ten =
            TemporossCombatAchievements.completed(
                TemporossFightStats(),
                killsAfterWin = 10,
                solo = false,
                anglerOutfit = false,
            )
        assertTrue(TemporossCombatAchievement.TemporossChampion in ten)
    }

    @Test
    fun `fire in the hole needs all four cannons`() {
        val three =
            TemporossCombatAchievements.completed(
                TemporossFightStats(cannonsLoaded = 0b0111),
                killsAfterWin = 1,
                solo = false,
                anglerOutfit = false,
            )
        assertFalse(TemporossCombatAchievement.FireInTheHole in three)

        val four =
            TemporossCombatAchievements.completed(
                TemporossFightStats(cannonsLoaded = 0b1111),
                killsAfterWin = 1,
                solo = false,
                anglerOutfit = false,
            )
        assertTrue(TemporossCombatAchievement.FireInTheHole in four)
    }

    @Test
    fun `task mask is the union of the completed bits`() {
        val tasks =
            setOf(
                TemporossCombatAchievement.CalmBeforeTheStorm,
                TemporossCombatAchievement.WhyCook,
            )
        val mask = TemporossCombatAchievements.mask(tasks)
        val expected =
            (1 shl TemporossCombatAchievement.CalmBeforeTheStorm.ordinal) or
                (1 shl TemporossCombatAchievement.WhyCook.ordinal)
        assertEquals(expected, mask)
    }
}
