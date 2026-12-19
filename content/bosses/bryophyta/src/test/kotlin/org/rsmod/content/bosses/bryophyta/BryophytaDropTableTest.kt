package org.rsmod.content.bosses.bryophyta

import dev.openrune.ServerCacheManager
import dev.openrune.types.InvStackType
import dev.openrune.types.InventoryServerType
import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkObject
import java.nio.file.Files
import java.nio.file.Path
import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class BryophytaDropTableTest {
    @Test
    fun `eligible members kills always roll the quest bone`() {
        val player = player(members = true)
        withQuest(true) {
            repeat(SEEDS) { seed ->
                val drops = rollBryophytaDrops(player, random = Random(seed))
                assertTrue(drops.any { it.obj == QUEST_BONE })
            }
        }
    }

    @Test
    fun `ineligible members kills never roll the quest bone`() {
        val player = player(members = true)
        withQuest(false) {
            repeat(SEEDS) { seed ->
                val drops = rollBryophytaDrops(player, random = Random(seed))
                assertFalse(drops.any { it.obj == QUEST_BONE })
            }
        }
    }

    @Test
    fun `free players never roll the quest bone`() {
        val player = player(members = false)
        withQuest(true) {
            repeat(SEEDS) { seed ->
                val drops = rollBryophytaDrops(player, random = Random(seed))
                assertFalse(drops.any { it.obj == QUEST_BONE })
            }
        }
    }

    private fun player(members: Boolean): Player =
        Player().apply {
            this.members = members
            worn =
                Inventory(
                    InventoryServerType(size = 14, stack = InvStackType.Normal),
                    arrayOfNulls(14),
                )
        }

    private fun withQuest(active: Boolean, block: () -> Unit) {
        mockkObject(QuestRequirements)
        try {
            every { QuestRequirements.isOnQuest(any<Player>(), QUEST_KEY) } returns active
            block()
        } finally {
            unmockkObject(QuestRequirements)
        }
    }

    companion object {
        private const val QUEST_BONE = "obj.rag_moss_giant_bone"
        private const val QUEST_KEY = "quest_ragandboneman2"
        private const val SEEDS = 25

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
