package org.rsmod.content.interfaces.emotes

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.enums.SkillCapeEnums.skill_cape_anims
import org.rsmod.api.enums.SkillCapeEnums.skill_cape_spots
import org.rsmod.api.testing.GameTestState

class EmotesConfigTest {
    @Test
    fun GameTestState.`ensure all stats have required skillcape emotes`() {
        val stats = ServerCacheManager.getStats().values.filter { !it.unreleased }
        for (stat in stats) {
            assertTrue(stat in skill_cape_anims) {
                "Seq for skill cape emote is missing: stat=$stat"
            }
            assertTrue(stat in skill_cape_spots) {
                "Spotanim for skill cape emote is missing: stat=$stat"
            }
        }
    }
}
