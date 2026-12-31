package org.rsmod.api.stats.plugin.levelup

import dev.openrune.ServerCacheManager
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.stat.PlayerSkillXPTable

class TotalLevelMessageTest {
    @Test
    fun GameTestState.`the milestone follows the skill that reaches it, once`() =
        runGameTest(LevelUpScript::class) {
            setLevels(all = 26, attack = 25)
            val messages = levelUp("stat.attack", "stat.thieving")
            assertEquals(
                listOf("your Attack level", "your Thieving level", "total level of 625."),
                messages,
            )
        }

    @Test
    fun GameTestState.`later levels on the same cycle do not hide a milestone`() =
        runGameTest(LevelUpScript::class) {
            setLevels(all = 26, attack = 26)
            val messages = levelUp("stat.attack", "stat.thieving", "stat.mining")
            assertEquals(
                listOf(
                    "your Attack level",
                    "total level of 625.",
                    "your Thieving level",
                    "your Mining level",
                ),
                messages,
            )
        }

    @Test
    fun GameTestState.`the last level of all announces the highest total`() =
        runGameTest(LevelUpScript::class) {
            setLevels(all = 99, attack = 98)
            val messages = levelUp("stat.attack")
            assertEquals(
                listOf("possible Attack level", "highest possible total level of 2376."),
                messages,
            )
        }

    private fun GameTestScope.setLevels(all: Int, attack: Int) {
        player.setVarBit("varbit.option_level_up_message_disabled", 1)
        for (stat in ServerCacheManager.getStats().values) {
            player.setBaseLevel(stat, if (stat.gameval == "stat.attack") attack else all)
        }
    }

    private fun GameTestScope.levelUp(vararg stats: String): List<String> {
        for (stat in stats) {
            val level = player.statMap.getBaseLevel(stat).toInt()
            val gained = xpAt(level + 1) - xpAt(level)
            player.statAdvance(stat, gained.toDouble(), rate = 1.0, globalRate = 1.0)
        }
        return buildList {
            repeat(stats.size + 1) {
                advance()
                addAll(levelMessages())
            }
        }
    }

    private fun xpAt(level: Int): Int =
        PlayerSkillXPTable.getXPFromLevel(level)

    private fun GameTestScope.levelMessages(): List<String> =
        client.filterIsInstance<MessageGame>().mapNotNull { sent ->
            LEVEL.find(sent.message)?.value
        }

    private companion object {
        val LEVEL = Regex(
            "(highest possible )?total level of \\d+\\.|(your|possible) (Attack|Thieving|Mining) level"
        )
    }
}
