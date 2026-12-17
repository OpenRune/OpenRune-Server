package org.rsmod.content.skills.woodcutting.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.ObjectServerType
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.api.enums.CanoeShapingAxeEnums.canoe_shaping_axe_anims
import org.rsmod.api.enums.CanoeShapingAxeEnums.canoe_shaping_axe_rates
import org.rsmod.api.enums.NamedEnums.canoe_station_axe_rates
import org.rsmod.api.player.righthand
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.woodcutting.configs.WoodcuttingParams
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.axeWoodcuttingAnim
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.hasBlockedCrystalAxe
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@ResourceLock("QuestRequirements")
class WoodcuttingToolTest {
    private val previousPolicy = QuestRequirements.activePolicy()

    @AfterEach
    fun restorePolicy() = QuestRequirements.install(previousPolicy)

    @ParameterizedTest
    @CsvSource(
        "obj.bronze_axe_2h, 1, obj.bronze_axe, seq.forestry_2h_axe_chopping_bronze",
        "obj.iron_axe_2h, 1, obj.iron_axe, seq.forestry_2h_axe_chopping_iron",
        "obj.steel_axe_2h, 6, obj.steel_axe, seq.forestry_2h_axe_chopping_steel",
        "obj.black_axe_2h, 11, obj.black_axe, seq.forestry_2h_axe_chopping_black",
        "obj.mithril_axe_2h, 21, obj.mithril_axe, seq.forestry_2h_axe_chopping_mithril",
        "obj.adamant_axe_2h, 31, obj.adamant_axe, seq.forestry_2h_axe_chopping_adamant",
        "obj.rune_axe_2h, 41, obj.rune_axe, seq.forestry_2h_axe_chopping_rune",
        "obj.dragon_axe_2h, 61, obj.dragon_axe, seq.forestry_2h_axe_chopping_dragon",
        "obj.3a_axe_2h, 61, obj.3a_axe, seq.forestry_2h_axe_chopping_3a",
        "obj.crystal_axe_2h, 71, obj.crystal_axe, seq.forestry_2h_axe_chopping_crystal",
        "obj.crystal_axe_2h_inactive, 71, obj.dragon_axe, seq.forestry_2h_axe_chopping_crystal_inactive",
        "obj.crystal_axe_inactive, 71, obj.dragon_axe, seq.human_woodcutting_crystal_axe",
        "obj.infernal_axe_empty, 61, obj.dragon_axe, seq.human_woodcutting_infernal_axe",
        "obj.trailblazer_axe_empty, 61, obj.dragon_axe, seq.human_woodcutting_trailblazer_axe",
        "obj.trailblazer_reloaded_axe, 61, obj.infernal_axe, seq.human_woodcutting_trailblazer_reloaded_axe",
        "obj.trailblazer_reloaded_axe_empty, 61, obj.dragon_axe, seq.human_woodcutting_trailblazer_reloaded_axe",
        "obj.infernal_axe, 61, obj.dragon_axe, seq.human_woodcutting_infernal_axe",
    )
    fun `carried and worn tools use gathering level and retain identity at equivalent rates`(
        name: String, level: Int, equivalent: String, animation: String,
    ) {
        val tool = InvObj(name)
        val ordinary = InvObj(equivalent)
        for (worn in listOf(false, true)) {
            val player = player(level - 1)
            if (worn) player.righthand = tool else player.inv[0] = tool
            assertNull(Woodcutting.findAxe(player, tree()))
            player.statMap.setCurrentLevel("stat.woodcutting", level.toByte())
            val chosen = checkNotNull(Woodcutting.findAxe(player, tree()))
            assertSame(tool, chosen)
            assertEquals(animation.asRSCM(), getInvObj(chosen).axeWoodcuttingAnim.id)
            assertSame(tool, Woodcutting.bestAxe(player, canoe_station_axe_rates))
        }
        for (tree in TREES_BY_RATE) {
            if (getInvObj(ordinary) !in tree.param(WoodcuttingParams.success_rates)) continue
            assertEquals(
                Woodcutting.cutSuccessRates(tree, ordinary),
                Woodcutting.cutSuccessRates(tree, tool),
                tree.internalName,
            )
        }
        for (rates in listOf(canoe_station_axe_rates, canoe_shaping_axe_rates)) {
            assertEquals(rates.getValue(getInvObj(ordinary)), rates.getValue(getInvObj(tool)))
        }
        canoe_shaping_axe_anims.getValue(getInvObj(tool))
    }

    @ParameterizedTest
    @ValueSource(strings = [
        "obj.crystal_axe", "obj.crystal_axe_inactive",
        "obj.crystal_axe_2h", "obj.crystal_axe_2h_inactive",
    ])
    fun `crystal tools require Song of the Elves and do not mask eligible tools`(name: String) {
        QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.RespectProgress))
        val player = player(71)
        player.righthand = InvObj(name)
        assertNull(Woodcutting.findAxe(player, tree()))
        assertTrue(player.hasBlockedCrystalAxe())
        player.inv[0] = InvObj("obj.rune_axe")
        assertSame(player.inv[0], Woodcutting.findAxe(player, tree()))
        assertSame(player.inv[0], Woodcutting.bestAxe(player, canoe_station_axe_rates))
        player.inv[1] = player.righthand
        player.righthand = null
        assertTrue(player.hasBlockedCrystalAxe())
        assertSame(player.inv[0], Woodcutting.findAxe(player, tree()))
    }

    @Test
    fun `felling wins an equal tier regardless of rations but never outranks a higher tier`() {
        val player = player(71)
        player.righthand = InvObj("obj.dragon_axe")
        player.inv[0] = InvObj("obj.3a_axe_2h")
        assertSame(player.inv[0], Woodcutting.findAxe(player, tree()))
        player.inv[1] = InvObj("obj.forestry_ration", 3)
        assertSame(player.inv[0], Woodcutting.findAxe(player, tree()))
        player.inv[0] = InvObj("obj.rune_axe_2h")
        assertSame(player.righthand, Woodcutting.findAxe(player, tree("loc.magictree")))
        player.inv[0] = InvObj("obj.crystal_axe_2h_inactive")
        assertSame(player.inv[0], Woodcutting.findAxe(player, tree()))
        player.righthand = InvObj("obj.crystal_axe", vars = 42)
        assertSame(player.righthand, Woodcutting.findAxe(player, tree("loc.oaktree")))
        player.inv[0] = InvObj("obj.crystal_axe_2h", vars = 7)
        assertSame(player.inv[0], Woodcutting.findAxe(player, tree()))
        player.righthand = InvObj("obj.crystal_axe_2h", vars = 15)
        assertSame(player.righthand, Woodcutting.findAxe(player, tree()))
        assertEquals(3, player.inv.count("obj.forestry_ration"))
    }

    @Test
    fun `restricted trees only consider axes in their rate table`() {
        val player = player(99)
        val gauntlet = tree("loc.gauntlet_tree")
        player.righthand = InvObj("obj.dragon_axe_2h")
        assertNull(Woodcutting.findAxe(player, gauntlet))
        player.inv[0] = InvObj("obj.gauntlet_axe")
        assertSame(player.inv[0], Woodcutting.findAxe(player, gauntlet))
        assertSame(player.righthand, Woodcutting.findAxe(player, tree()))
    }

    private fun tree(name: String = "loc.tree"): ObjectServerType =
        checkNotNull(ServerCacheManager.getObject(name.asRSCM()))

    private fun player(level: Int) = Player().apply {
        inv = Inventory.create("inv.inv")
        worn = Inventory.create("inv.worn")
        statMap.setCurrentLevel("stat.firemaking", 1)
        statMap.setCurrentLevel("stat.woodcutting", level.toByte())
    }

    companion object {
        private val TREES_BY_RATE by lazy {
            ServerCacheManager.getObjects().values
                .filter { it.isContentType("content.tree") }
                .distinctBy { it.param(WoodcuttingParams.success_rates).id }
        }

        @JvmStatic
        @BeforeAll
        fun cache() {
            val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision = Files.readAllLines(root.resolve("game.yml"))
                .first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}
