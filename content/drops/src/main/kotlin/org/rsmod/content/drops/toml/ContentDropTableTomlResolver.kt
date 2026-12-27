package org.rsmod.content.drops.toml

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dtx.rs.RSPrerollTableBuilder
import dtx.rs.RSTable
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.PendingDropItemConfig
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.droptable.toml.TomlDropHooks
import org.rsmod.content.drops.brimstoneKeyRoll
import org.rsmod.content.drops.fossilRoll
import org.rsmod.content.drops.hasWildernessClueBoost
import org.rsmod.content.drops.shouldDropBrimstoneKey
import org.rsmod.content.drops.shouldDropLootingBag
import org.rsmod.content.drops.standsIn
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.content.drops.tables.shared.doubleRollHerbDropTable
import org.rsmod.content.drops.tables.shared.doubleRollRareSeedDropTable
import org.rsmod.content.quest.manager.QuestRequirement
import org.rsmod.content.quest.manager.QuestRequirementResolver
import org.rsmod.game.entity.Player

@Singleton
public class ContentDropTableTomlResolver
@Inject
constructor(
    private val areaChecker: AreaChecker,
    private val questRequirements: QuestRequirementResolver,
) : DropTableTomlResolver {
    override fun sharedTable(name: String): RSTable<Player, DropRollItem> {
        val table =
            SHARED_TABLES[name]
                ?: error(
                    "Unknown shared drop table '$name'. " +
                        "Expected one of: ${SHARED_TABLES.keys.sorted().joinToString()}",
                )
        return table
    }

    override fun applyBrimstoneKeyRoll(
        builder: RSPrerollTableBuilder<Player, DropRollItem>,
        konarTaskBonus: Boolean,
    ) {
        builder.brimstoneKeyRoll(konarTaskBonus = konarTaskBonus)
    }

    override fun applyFossilRoll(
        builder: RSPrerollTableBuilder<Player, DropRollItem>,
        chance: Int,
        numulites: Int,
    ) {
        builder.fossilRoll(chance, numulites)
    }

    override fun applyHooks(config: PendingDropItemConfig, hooks: TomlDropHooks) {
        if (hooks.shouldDropLootingBag) {
            config.condition = andCondition(config.condition) { player -> player.shouldDropLootingBag() }
        } else if (hooks.quest != null) {
            val quest = hooks.quest!!
            "dbrow.$quest".asRSCM(RSCMType.DBROW)
            val questCondition: (Player) -> Boolean =
                when (hooks.questMode?.lowercase()) {
                    "completed" -> { player ->
                        questRequirements.satisfies(player, quest, QuestRequirement.Completed)
                    }
                    "not_completed" -> { player ->
                        questRequirements.satisfies(player, quest, QuestRequirement.NotCompleted)
                    }
                    "during", null -> { player ->
                        questRequirements.satisfies(player, quest, QuestRequirement.InProgress)
                    }
                    else ->
                        error(
                            "Invalid quest_mode '${hooks.questMode}' for quest '$quest'. " +
                                "Use 'during', 'completed', or 'not_completed'.",
                        )
                }
            config.condition = andCondition(config.condition, questCondition)
        }
        hooks.wildernessClueBoost?.let { boosted ->
            config.condition =
                andCondition(config.condition) { player -> player.hasWildernessClueBoost(areaChecker) == boosted }
        }
        hooks.area?.let { area -> config.killCondition = standsIn(area) }
        if (hooks.shouldDropBrimstoneKey) {
            config.killCondition = { player, npc, areaChecker ->
                player.shouldDropBrimstoneKey(npc, areaChecker)
            }
        }
    }

    private fun andCondition(
        existing: (Player) -> Boolean,
        next: (Player) -> Boolean,
    ): (Player) -> Boolean = { player -> existing(player) && next(player) }

    private companion object {
        private val SHARED_TABLES: Map<String, RSTable<Player, DropRollItem>> =
            mapOf(
                "herb" to SharedDropTables.herb,
                "doubleHerb" to doubleRollHerbDropTable,
                "usefulHerb" to SharedDropTables.usefulHerb,
                "combatHerb" to SharedDropTables.combatHerb,
                "gem" to SharedDropTables.gem,
                "seed" to SharedDropTables.seed,
                "rareSeed" to SharedDropTables.rareSeed,
                "doubleRareSeed" to doubleRollRareSeedDropTable,
                "uncommonSeed" to SharedDropTables.uncommonSeed,
                "treeHerbSeed" to SharedDropTables.treeHerbSeed,
                "allotmentSeed" to SharedDropTables.allotmentSeed,
                "talisman" to SharedDropTables.talisman,
                "megaRare" to SharedDropTables.megaRare,
                "rareDrop" to SharedDropTables.rareDrop,
            )
    }
}
