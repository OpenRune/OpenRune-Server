package org.rsmod.content.drops

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.sqrt
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.config.SlayerTaskCredit
import org.rsmod.api.config.constants
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.NpcKillExtraDrops
import org.rsmod.api.random.GameRandom
import org.rsmod.api.table.slayer.SlayerTaskRow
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
    private val revenantTask by lazy {
        SlayerTaskRow.all().first { it.nameLowercase == "revenants" }.id
    }

    override fun drops(player: Player, npc: Npc): List<DropRollItem> {
        val type = npc.visType
        if (type.id !in REVENANTS) {
            return emptyList()
        }
        val level = type.combatLevel
        val levelRoot = sqrt(level.toDouble()).toInt()
        val odds = RevenantOdds(level)
        val skulled = player.isSkulled()
        return buildList {
            add(DropRollItem(ETHER, 2 * random.of(1, levelRoot + 1)))
            mainDrop(odds, levelRoot, skulled, player.isRevenantTaskKill(npc))?.let(::add)
            if (random.of(250 - level) < BLIGHTED_WEIGHT) {
                BLIGHTED.pick()?.let(::add)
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

    private fun mainDrop(
        odds: RevenantOdds,
        levelRoot: Int,
        skulled: Boolean,
        onTask: Boolean,
    ): DropRollItem? {
        if (random.of(odds.uniqueDenominator(skulled, onTask)) < odds.uniqueNumerator(skulled, onTask)) {
            return UNIQUES.pick()
        }
        val roll = random.of(odds.artefactRate)
        return when {
            roll == 0 -> if (skulled) SKULLED_ARTEFACTS.pick() else ARTEFACTS.pick()
            roll < odds.commonRolls -> COMMON.pick()
            else -> DropRollItem("obj.coins", 1..1 + 25 * levelRoot)
        }
    }

    private fun LootPool.pick(): DropRollItem? {
        var roll = random.of(total)
        return loot
            .firstOrNull { entry ->
                roll -= entry.weight
                roll < 0
            }
            ?.let { DropRollItem(it.obj, it.count) }
    }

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

private class Loot(val weight: Int, val obj: String, val count: IntRange = 1..1)

private class LootPool(val total: Int, vararg val loot: Loot)

private const val ETHER = "obj.wild_cave_shard"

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

private val UNIQUES =
    LootPool(
        5,
        Loot(2, "obj.wild_cave_amulet"),
        Loot(1, "obj.wild_cave_bow_uncharged"),
        Loot(1, "obj.wild_cave_sceptre_uncharged"),
        Loot(1, "obj.wild_cave_chainmace_uncharged"),
    )

// UNVERIFIED: the wiki accounts for 39 of 40 rolls here and 21 of 22 below; the last one gives nothing.
private val ARTEFACTS =
    LootPool(
        40,
        Loot(13, "obj.dragon_med_helm"),
        Loot(6, "obj.wild_cave_artifact_500"),
        Loot(4, "obj.wild_cave_artifact_1000"),
        Loot(2, "obj.wild_cave_artifact_2000"),
        Loot(3, "obj.wild_cave_obelisk_crystal"),
        Loot(1, "obj.wild_cave_artifact_4000"),
        Loot(1, "obj.wild_cave_artifact_8000"),
        Loot(1, "obj.wild_cave_artifact_16000"),
        Loot(4, "obj.yew_seed", 2..6),
        Loot(4, "obj.magic_tree_seed", 2..6),
    )

private val SKULLED_ARTEFACTS =
    LootPool(
        22,
        Loot(1, "obj.wild_cave_artifact_500"),
        Loot(4, "obj.wild_cave_artifact_1000"),
        Loot(2, "obj.wild_cave_artifact_2000"),
        Loot(3, "obj.wild_cave_obelisk_crystal"),
        Loot(1, "obj.wild_cave_artifact_4000"),
        Loot(1, "obj.wild_cave_artifact_8000"),
        Loot(1, "obj.wild_cave_artifact_16000"),
        Loot(4, "obj.yew_seed", 2..6),
        Loot(4, "obj.magic_tree_seed", 2..6),
    )

private val COMMON =
    LootPool(
        198,
        Loot(30, "obj.wild_cave_bracelet_uncharged"),
        Loot(10, "obj.battlestaff", 4..4),
        Loot(4, "obj.rune_full_helm", 2..2),
        Loot(4, "obj.rune_platebody", 2..2),
        Loot(4, "obj.rune_platelegs", 2..2),
        Loot(4, "obj.rune_kiteshield", 2..2),
        Loot(4, "obj.rune_warhammer", 2..2),
        Loot(1, "obj.dragon_platelegs", 1..2),
        Loot(1, "obj.dragon_plateskirt", 1..2),
        Loot(2, "obj.dragon_dagger", 2..2),
        Loot(2, "obj.dragon_longsword", 2..2),
        Loot(6, "obj.xbows_bolt_tips_dragonstone", 20..40),
        Loot(6, "obj.xbows_bolt_tips_onyx", 3..6),
        Loot(10, "obj.lawrune", 20..45),
        Loot(10, "obj.deathrune", 30..60),
        Loot(10, "obj.bloodrune", 50..100),
        Loot(12, "obj.cert_coal", 30..60),
        Loot(12, "obj.adamantite_bar", 4..6),
        Loot(8, "obj.runite_ore", 2..4),
        Loot(6, "obj.runite_bar", 2..3),
        Loot(8, "obj.dragonhide_black", 4..4),
        Loot(6, "obj.cert_plank_mahogany", 8..16),
        Loot(8, "obj.cert_yew_logs", 20..40),
        Loot(4, "obj.cert_magic_logs", 8..16),
        Loot(2, "obj.uncut_dragonstone", 2..5),
        Loot(8, "obj.blighted_mantaray", 10..15),
        Loot(6, "obj.blighted_4dose2restore", 1..3),
        Loot(10, "obj.teleportscroll_revenants", 1..5),
    )

private val BLIGHTED =
    LootPool(
        BLIGHTED_WEIGHT,
        Loot(10, "obj.blighted_sack_icebarrage", 1..10),
        Loot(20, "obj.blighted_sack_entangle", 1..10),
        Loot(10, "obj.blighted_sack_teleblock", 1..10),
        Loot(10, "obj.blighted_sack_vengeance", 1..10),
        Loot(15, "obj.blighted_mantaray", 1..2),
        Loot(15, "obj.blighted_anglerfish", 1..2),
        Loot(10, "obj.blighted_karambwan", 1..2),
        Loot(5, "obj.blighted_4dose2restore"),
        Loot(5, "obj.teleportscroll_revenants"),
    )
