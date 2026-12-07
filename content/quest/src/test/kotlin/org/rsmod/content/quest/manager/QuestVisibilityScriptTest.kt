package org.rsmod.content.quest.manager

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.api.table.QuestRow
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@Isolated
class QuestVisibilityScriptTest {
    @Test
    fun `login totals count implemented quests regardless of script registration order`() {
        val originalKeys = Quest.all().map { it.key }.toSet()
        try {
            if (Quest.get("quest_cooksassistant") == null) {
                Quest.register(
                    "quest_cooksassistant",
                    "varp.cookquest",
                    ItemRewardDisplay("obj.cake"),
                    rewards {},
                )
            }
            val expectedPoints = Quest.all().sumOf { it.questPoints }
            val expectedCount = Quest.all().count { QuestRow.getRow(it.rowID).type != 1 }
            assertTrue(expectedPoints > 0)
            assertTrue(expectedCount < QuestRow.all().size)

            for (visibilityFirst in listOf(false, true)) {
                val events = EventBus()
                val context = ScriptContext(events, CheatCommandMap(), EngineQueueCache())
                val scripts = listOf(QuestEvents(), QuestVisibilityScript())
                for (script in if (visibilityFirst) scripts.reversed() else scripts) {
                    with(script) { context.startup() }
                }
                val player = Player()
                events.publish(SessionStateEvent.Login(player))
                assertEquals(expectedPoints, player.vars["varbit.qp_max"], "visibilityFirst=$visibilityFirst")
                assertEquals(expectedCount, player.vars["varbit.quests_total_count"], "visibilityFirst=$visibilityFirst")
            }
        } finally {
            (Quest.all() as MutableCollection<Quest>).removeAll { it.key !in originalKeys }
        }
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}
