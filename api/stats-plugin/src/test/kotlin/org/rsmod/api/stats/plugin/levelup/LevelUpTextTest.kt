package org.rsmod.api.stats.plugin.levelup

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class LevelUpTextTest {
    @Test
    fun `dialogue matches the levelup_display lines`() {
        assertEquals(
            "Congratulations, you've just advanced a Woodcutting level.",
            LevelUpText.title("Woodcutting"),
        )
        assertEquals(
            "Your Woodcutting level is now 15.",
            LevelUpText.level("Your Woodcutting level is now", 15),
        )
    }

    @Test
    fun `vowel skills take an`() {
        assertEquals(
            "Congratulations, you've just advanced an Attack level.",
            LevelUpText.title("Attack"),
        )
        assertEquals(
            "Congratulations, you've just advanced an Agility level.",
            LevelUpText.title("Agility"),
        )
    }

    @Test
    fun `chat message names the new level`() {
        assertEquals(
            "Congratulations, you've just advanced your Crafting level. You are now level 96.",
            LevelUpText.message("Crafting", 96, maxed = false),
        )
    }

    @Test
    fun `multi level gains report only the final level`() {
        assertEquals(
            "Congratulations, you've just advanced your Prayer level. You are now level 43.",
            LevelUpText.message("Prayer", 43, maxed = false),
        )
    }

    @Test
    fun `max level has its own chat message`() {
        assertEquals(
            "Congratulations, you've reached the highest possible Strength level of 99.",
            LevelUpText.message("Strength", 99, maxed = true),
        )
    }

    @Test
    fun `every 25 total levels and the highest total are announced`() {
        assertNull(LevelUpText.totalLevel(previous = 1498, total = 1499, highest = 2376))
        assertEquals(
            "Congratulations, you've reached a total level of 1500.",
            LevelUpText.totalLevel(previous = 1499, total = 1500, highest = 2376),
        )
        assertEquals(
            "Congratulations, you've reached a total level of 50.",
            LevelUpText.totalLevel(previous = 41, total = 55, highest = 2376),
        )
        assertNull(LevelUpText.totalLevel(previous = 1500, total = 1501, highest = 2376))
        assertEquals(
            "Congratulations, you've reached the highest possible total level of 2376.",
            LevelUpText.totalLevel(previous = 2375, total = 2376, highest = 2376),
        )
    }
}
