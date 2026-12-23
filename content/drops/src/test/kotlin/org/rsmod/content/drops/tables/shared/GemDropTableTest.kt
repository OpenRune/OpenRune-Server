package org.rsmod.content.drops.tables.shared

import dev.openrune.ServerCacheManager
import dev.openrune.cache.MAPS
import dev.openrune.map.area.MapAreaDecoder
import dev.openrune.map.area.MapAreaDefinitions
import dev.openrune.map.util.InlineByteBuf
import dtx.core.ArgMap
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.area.AreaIndex
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.map.square.MapSquareKey

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@ResourceLock("QuestRequirements")
class GemDropTableTest {
    private val previous = QuestRequirements.activePolicy()

    @AfterEach
    fun restorePolicy() {
        QuestRequirements.install(previous)
    }

    @Test
    fun `unfinished Legends replaces the mega-rare slot without changing the pool`() {
        QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.RespectProgress))
        for (wealth in listOf(false, true)) {
            for (level in 0..3) {
                for ((coords, talisman) in listOf(
                    CoordGrid(3200, 3200, level) to "obj.nature_talisman",
                    CoordGrid(1650, 10050, level) to "obj.nature_talisman",
                    CoordGrid(3064, 9572, level) to "obj.chaos_talisman",
                    CoordGrid(1920, 9500, level) to "obj.chaos_talisman",
                    CoordGrid(3903, 9600, level) to "obj.chaos_talisman",
                    CoordGrid(3200, 9474, level) to "obj.chaos_talisman",
                    CoordGrid(1919, 9500, level) to "obj.nature_talisman",
                    CoordGrid(3904, 9600, level) to "obj.nature_talisman",
                    CoordGrid(3200, 9473, level) to "obj.nature_talisman",
                )) {
                    check(MapSquareKey.from(coords).id in LOADED_SQUARES) { "No playable map at $coords" }
                    val player = player(wealth, coords)
                    val npcCoords = if (talisman == "obj.chaos_talisman") {
                        CoordGrid(3200, 3200)
                    } else {
                        CoordGrid(3200, 9600)
                    }
                    val args = killArgs(npcCoords)
                    val entries = gemDropTable.selectEntries(player, args)
                    assertEquals(if (wealth) 65 else 128, entries.last().rangeEnd)
                    val replacement = entries.last().roll(player, args).toDropList().single()
                    assertEquals(talisman, replacement.obj, "Player at $coords")
                    assertEquals(1..1, replacement.count)
                    val talismanWeight = entries.sumOf { entry ->
                        val drops = entry.roll(player, args).toDropList()
                        if (drops.singleOrNull()?.obj == talisman) entry.weight.toInt() else 0
                    }
                    assertEquals(4, talismanWeight)
                }
            }
        }
    }

    @Test
    fun `assumed and virtual Legends completion keep access to mega-rare loot`() {
        for (policy in listOf(
            QuestRequirementPolicy(QuestRequirementMode.AssumeCompleted),
            QuestRequirementPolicy(QuestRequirementMode.VirtualCompletions, setOf("quest_legends")),
        )) {
            QuestRequirements.install(policy)
            val player = player(false)
            val args = killArgs(CoordGrid(3200, 9600))
            val entries = gemDropTable.selectEntries(player, args)
            assertEquals(128, entries.last().rangeEnd)
            val drop = entries.last().roll(player, args).toDropList().single()
            assertTrue(drop.isNothing || drop.obj in setOf("obj.rune_spear", "obj.dragonshield_a", "obj.dragon_spear"))
        }
    }

    private fun player(wealth: Boolean, coords: CoordGrid = CoordGrid(3200, 3200)): Player = mockk<Player>(relaxed = true).also {
        every { it.coords } returns coords
        every { "obj.ring_of_wealth" in it.worn } returns wealth
        every { "obj.ring_of_wealth_i" in it.worn } returns false
    }

    private fun killArgs(npcCoords: CoordGrid): ArgMap = ArgMap().apply {
        this[KillRollContext.npc] = mockk<Npc>().also {
            every { it.coords } returns npcCoords
        }
        this[KillRollContext.areaChecker] = AREA_CHECKER
    }

    private companion object {
        lateinit var AREA_CHECKER: AreaChecker
        lateinit var LOADED_SQUARES: Set<Int>

        @JvmStatic
        @BeforeAll
        fun cache() {
            val revision = Files.readAllLines(Path.of("game.yml"))
                .first { it.startsWith("revision:") }
                .substringAfter(':').trim().substringBefore('.').toInt()
            val index = AreaIndex()
            val cache = ServerCacheManager.init(revision)
            try {
                LOADED_SQUARES = cache.archives(MAPS).filter { square ->
                    square <= 25286 && cache.data(MAPS, square, 0) != null && cache.data(MAPS, square, 1) != null
                }.toSet()
                for (square in LOADED_SQUARES) {
                    val bytes = cache.data(MAPS, square, 7) ?: continue
                    val key = MapSquareKey(square shr 8, square and 0xFF)
                    MapAreaDefinitions.putAreas(index, key, MapAreaDecoder.decode(InlineByteBuf(bytes)))
                }
            } finally {
                cache.close()
            }
            AREA_CHECKER = AreaChecker(mockk<RegionRegistry>(), index)
        }
    }
}
