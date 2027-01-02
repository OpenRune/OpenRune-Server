package org.rsmod.content.drops.tables

import dev.openrune.ServerCacheManager
import dtx.core.ArgMap
import dtx.rs.RSDropTable
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.content.quest.manager.QuestRequirementResolver
import org.rsmod.game.entity.Player

@ResourceLock("ServerCacheManager")
class RareDropReplacesMainTest {
    private val player =
        Player().apply {
            worn = invMap.getOrPut("inv.worn")
            inv = invMap.getOrPut("inv.inv")
        }

    @Test
    fun `turoth`() =
        assertReplacesMain(
            tables.forNpc("npc.slayer_turoth_baby"),
            rate = 1.0 / 500 + 1.0 / 512 + 1.0 / 129,
            "obj.leafbladed_sword",
            "obj.mystic_robe_bottom_light",
            "obj.necklace_of_fangs",
        )

    @Test
    fun `malevolent mage`() =
        assertReplacesMain(
            tables.forNpc("npc.superior_infernal_mage"),
            rate = 2.0 / 512 + 1.0 / 1000,
            "obj.mystic_boots_dark",
            "obj.mystic_hat_dark",
            "obj.lava_battlestaff",
        )

    @Test
    fun `mad angel`() =
        assertReplacesMain(
            tables.forNpc("npc.mad_angel"),
            rate = 1.0 / 25 + 1.0 / 127 + 1.0 / 1000,
            "obj.teleportscroll_ardeaglais",
            "obj.hallowfell",
            "obj.jar_of_light",
        )

    @Test
    fun `brimstone chest`() =
        assertReplacesMain(
            tables.forLoc("loc.brimstone_konar_chest_closed"),
            rate = 1.0 / 100,
            "obj.broken_dragon_hasta",
            "obj.mystic_hat_dusk",
            "obj.mystic_robe_top_dusk",
            "obj.mystic_robe_bottom_dusk",
            "obj.mystic_gloves_dusk",
            "obj.mystic_boots_dusk",
        )

    @Test
    fun `larran's big chest`() =
        assertReplacesMain(
            tables.forLoc("loc.slayer_larran_chest_big_closed"),
            rate = 3.0 / 256,
            "obj.dagonhai_hat",
            "obj.dagonhai_robe_top",
            "obj.dagonhai_robe_bottom",
        )

    private fun assertReplacesMain(
        table: RSDropTable<Player, DropRollItem>?,
        rate: Double,
        vararg rares: String,
    ) {
        val rolls =
            List(ROLLS) {
                checkNotNull(table).roll(player, ArgMap()).toDropList().filter {
                    it.condition(player) && it.clue == null && it.obj !in GUARANTEED
                }
            }
        val withRare = rolls.filter { roll -> roll.any { it.obj in rares } }

        for (roll in withRare) assertEquals(1, roll.size) { "${roll.map { it.obj }}" }
        assertEquals(rares.toSet(), withRare.flatten().map { it.obj }.toSet())
        val actual = withRare.size.toDouble() / ROLLS
        assertTrue(actual in rate * 0.75..rate * 1.25) { "expected $rate, got $actual" }
    }

    private companion object {
        const val ROLLS = 100_000
        val GUARANTEED = setOf("obj.granite_dust", "obj.sunstone_crystal")

        lateinit var tables: DropTableRegistry

        @JvmStatic
        @BeforeAll
        fun loadTables() {
            ServerCacheManager.init(243).close()
            val quests = QuestRequirementResolver(ServerConfig("test", 0, 243, "test", 1))
            tables =
                DropTableRegistry(ContentDropTableTomlResolver(mockk<AreaChecker>(), quests))
        }
    }
}
