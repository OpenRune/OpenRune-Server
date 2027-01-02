package org.rsmod.content.drops

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import dtx.core.ArgMap
import dtx.rs.RSWeightedTable
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.sqrt
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.config.SlayerTaskCredit
import org.rsmod.api.config.constants
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.NpcKillExtraDrops
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.random.GameRandom
import org.rsmod.api.table.slayer.SlayerTaskRow
import org.rsmod.content.drops.tables.shared.maledictusArtefactDropTable
import org.rsmod.content.drops.tables.shared.revenantArtefactDropTable
import org.rsmod.content.drops.tables.shared.revenantBlightedDropTable
import org.rsmod.content.drops.tables.shared.revenantCommonDropTable
import org.rsmod.content.drops.tables.shared.revenantSkulledArtefactDropTable
import org.rsmod.content.drops.tables.shared.revenantUniqueDropTable
import org.rsmod.content.slayer.core.SlayerTaskManager
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

private const val CHAMPION_SCROLL_RATE = 5000
private const val BLIGHTED_WEIGHT = 100

/**
 * All revenants share one set of drops and the combat level decides the odds: one roll picks between
 * an artefact, the common table and coins, with uniques, blighted supplies and the looting bag rolled
 * on their own.
 */
@Singleton
public class RevenantDrops
@Inject
constructor(private val areaChecker: AreaChecker, private val random: GameRandom) : NpcKillExtraDrops {
    private val revenantTask = SlayerTaskRow.getRow("dbrow.slayer_target_revenants").id

    override fun drops(player: Player, npc: Npc): List<DropRollItem> {
        val type = npc.visType
        if (type.id == MALEDICTUS) {
            val dragon = checkNotNull(ServerCacheManager.getNpc(DRAGON))
            return player.roll(maledictusArtefactDropTable) +
                killDrops(player, npc, dragon) +
                killDrops(player, npc, dragon)
        }
        return if (type.id in REVENANTS) killDrops(player, npc, type) else emptyList()
    }

    private fun killDrops(player: Player, npc: Npc, type: NpcServerType): List<DropRollItem> {
        val level = type.combatLevel
        val levelRoot = sqrt(level.toDouble()).toInt()
        val odds = RevenantOdds(level)
        val skulled = player.isSkulled()
        return buildList {
            add(DropRollItem(ETHER, 2 * random.of(1, levelRoot + 1)))
            addAll(player.mainDrop(odds, levelRoot, skulled, player.isRevenantTaskKill(npc)))
            if (random.of(250 - level) < BLIGHTED_WEIGHT) {
                addAll(player.roll(revenantBlightedDropTable))
            }
            if (random.of(lootingBagRate(level)) == 0) {
                add(DropRollItem("obj.looting_bag", 1, condition = Player::shouldDropLootingBag))
            }
            CHAMPION_SCROLLS[type.id]?.let { scroll ->
                if (random.of(CHAMPION_SCROLL_RATE) == 0) {
                    add(DropRollItem(scroll, 1))
                }
            }
        }
    }

    private fun Player.mainDrop(
        odds: RevenantOdds,
        levelRoot: Int,
        skulled: Boolean,
        onTask: Boolean,
    ): List<DropRollItem> {
        if (random.of(odds.uniqueDenominator(skulled, onTask)) < odds.uniqueNumerator(skulled, onTask)) {
            return roll(revenantUniqueDropTable)
        }
        val roll = random.of(odds.artefactRate)
        return when {
            roll == 0 -> roll(if (skulled) revenantSkulledArtefactDropTable else revenantArtefactDropTable)
            roll < odds.commonRolls -> roll(revenantCommonDropTable)
            else -> listOf(DropRollItem("obj.coins", 1..1 + 25 * levelRoot))
        }
    }

    private fun Player.roll(table: RSWeightedTable<Player, DropRollItem>): List<DropRollItem> =
        table.roll(this, ArgMap()).toDropList()

    private fun Player.isSkulled(): Boolean =
        skullIcon != null && skullIcon != constants.skullicon_highrisk_world

    private fun Player.isRevenantTaskKill(npc: Npc): Boolean {
        val key = SlayerTaskCredit.taskKey(this)
        return vars["varp.slayer_count"] > 0 &&
            key == revenantTask &&
            SlayerTaskManager.countsAsTaskKill(npc, key) &&
            SlayerTaskManager.countsKillTowardTask(this, npc, areaChecker)
    }
}

internal class RevenantOdds(level: Int) {
    val artefactRate: Int = 2200 / sqrt(level.toDouble()).toInt()
    val commonRolls: Int = minOf(artefactRate, 15 + (level + 60) * (level + 60) / 200)

    // 1 in 26.667 artefact-sized rolls, 14.667 when skulled, and five times that on a revenant task.
    fun uniqueNumerator(skulled: Boolean, onTask: Boolean): Int = if (skulled && onTask) 15 else 3

    fun uniqueDenominator(skulled: Boolean, onTask: Boolean): Int =
        artefactRate *
            when {
                skulled -> 44
                onTask -> 16
                else -> 80
            }
}

private fun lootingBagRate(level: Int): Int =
    when {
        level < 10 -> 15
        level > 50 -> 3
        else -> 150 / level
    }

private const val ETHER = "obj.wild_cave_shard"

private val MALEDICTUS = "npc.wild_cave_superior".asRSCM(RSCMType.NPC)
private val DRAGON = "npc.wild_cave_dragon".asRSCM(RSCMType.NPC)

private val REVENANTS =
    listOf(
        "npc.wild_cave_imp",
        "npc.wild_cave_goblin",
        "npc.wild_cave_hobgoblin",
        "npc.wild_cave_pyrefiend",
        "npc.wild_cave_cyclops",
        "npc.wild_cave_hellhound",
        "npc.wild_cave_demon",
        "npc.wild_cave_ork",
        "npc.wild_cave_darkbeast",
        "npc.wild_cave_knight",
        "npc.wild_cave_dragon",
    ).map { it.asRSCM(RSCMType.NPC) }.toSet()

private val CHAMPION_SCROLLS =
    mapOf(
        "npc.wild_cave_imp".asRSCM(RSCMType.NPC) to "obj.champions_challenge_imp",
        "npc.wild_cave_goblin".asRSCM(RSCMType.NPC) to "obj.champions_challenge_goblin",
        "npc.wild_cave_hobgoblin".asRSCM(RSCMType.NPC) to "obj.champions_challenge_hobgoblin",
    )
