package org.rsmod.content.minigames.tempoross

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import java.util.Locale
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.table.TemporossCasketRewardsRow
import org.rsmod.api.table.TemporossFishBandsRow
import org.rsmod.api.table.TemporossRewardMainRow
import org.rsmod.api.table.TemporossRewardUniquesRow
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.interfaces.collectionlog.collectionTransmit
import org.rsmod.content.drops.ClueScrollTier
import org.rsmod.content.drops.clueScrollTransformObj
import org.rsmod.content.drops.easyClueDropDenominator
import org.rsmod.content.drops.hardClueDropDenominator
import org.rsmod.content.drops.mediumClueDropDenominator
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.game.entity.Player

object TemporossRewards {
    data class Reward(
        val obj: String,
        val count: Int = 1,
        val noted: Boolean = false,
        val unique: Boolean = false,
        val pet: Boolean = false,
    )

    private val uniqueRows: List<TemporossRewardUniquesRow> by lazy {
        TemporossRewardUniquesRow.all().sortedBy { it.rollOrder }
    }

    private val mainRows: List<TemporossRewardMainRow> by lazy {
        TemporossRewardMainRow.all().sortedBy { it.rollOrder }
    }

    private val fishRows: List<TemporossFishBandsRow> by lazy {
        TemporossFishBandsRow.all().sortedBy { it.level * 100 + it.rollOrder }
    }

    private val casketRows: List<TemporossCasketRewardsRow> by lazy {
        TemporossCasketRewardsRow.all().sortedBy { it.rollOrder }
    }

    fun roll(
        level: Int,
        random: GameRandom,
        owns: (String) -> Boolean,
    ): List<Reward> {
        val unique = rollUnique(random)?.let { uniqueReward(it, random, owns) }
        val main = rollMain(level, random)
        return if (unique != null) listOf(main, unique) else listOf(main)
    }

    private fun rollMain(level: Int, random: GameRandom): Reward {
        val main = weighted(mainRows, random) { it.weight }
            ?: error("Tempoross reward main table is empty")
        if (main.fish) {
            val fish = rollFish(level, random)
            return Reward(fish.reward.internalName, fish.amount, noted = true)
        }
        return Reward(
            obj = main.reward.internalName,
            count = random.of(main.minimum, main.maximum),
            noted = main.noted,
            unique = false,
        )
    }

    private fun uniqueReward(
        row: TemporossRewardUniquesRow,
        random: GameRandom,
        owns: (String) -> Boolean,
    ): Reward {
        val obj = row.reward.internalName
        if (row.duplicatePages > 0 && owns(obj)) {
            return Reward(TemporossConstants.SOAKED_PAGE, row.duplicatePages, unique = true)
        }
        return Reward(
            obj = obj,
            count = random.of(row.minimum, row.maximum),
            unique = true,
            pet = row.pet,
        )
    }

    fun rollCasket(random: GameRandom): Reward {
        val row = weighted(casketRows, random) { it.weight }
            ?: error("Tempoross casket table is empty")
        return Reward(
            obj = row.reward.internalName,
            count = random.of(row.minimum, row.maximum),
            noted = row.noted,
        )
    }

    fun give(
        player: Player,
        rewards: List<Reward>,
        petRewards: (Player, String) -> Boolean,
    ): Boolean {
        val items = rewards.filterNot { it.pet }
        if (items.isNotEmpty()) {
            val result =
                player.invTransaction(player.inv) {
                    val inventory = select(player.inv)
                    for (reward in items) {
                        add(
                            inventory,
                            reward.obj.asRSCM(RSCMType.OBJ),
                            reward.count,
                            cert = reward.noted,
                        )
                    }
                }
            if (!result.success) {
                return false
            }
        }
        for (reward in rewards) {
            sendLootMessage(player, reward)
            if (reward.pet) {
                petRewards(player, reward.obj)
                VarPlayerIntMapSetter.set(player, TemporossConstants.VARBIT_PET_INSURANCE, 1)
            } else if (reward.unique) {
                player.soundSynth(TemporossConstants.UNIQUE_REWARD_SOUND)
            }
            CollectionLog.grant(player, reward.obj, reward.count)
        }
        return true
    }

    fun openCasket(player: Player, random: GameRandom): Boolean {
        if (!player.inv.contains(TemporossConstants.REWARD_CASKET)) {
            return false
        }
        val rewards = mutableListOf(rollCasket(random))
        rewards += rollClues(player, random)
        if (rewards.any { !canAccept(player, it) }) {
            return false
        }
        val result =
            player.invTransaction(player.inv) {
                val inventory = select(player.inv)
                delete(
                    inventory,
                    TemporossConstants.REWARD_CASKET.asRSCM(RSCMType.OBJ),
                    1,
                )
                for (reward in rewards) {
                    add(
                        inventory,
                        reward.obj.asRSCM(RSCMType.OBJ),
                        reward.count,
                        cert = reward.noted,
                    )
                }
            }
        if (!result.success) {
            return false
        }
        player.soundSynth(TemporossConstants.REWARD_CASKET_SOUND)
        for (reward in rewards) {
            CollectionLog.grant(player, reward.obj, reward.count)
        }
        return true
    }

    private fun rollClues(player: Player, random: GameRandom): List<Reward> {
        val clues = mutableListOf<Reward>()
        for (clue in CLUE_TIERS) {
            val denominator =
                when (clue.tier) {
                    ClueScrollTier.Easy -> player.easyClueDropDenominator(clue.baseDenominator)
                    ClueScrollTier.Medium -> player.mediumClueDropDenominator(clue.baseDenominator)
                    ClueScrollTier.Hard -> player.hardClueDropDenominator(clue.baseDenominator)
                    else -> continue
                }
            if (random.of(denominator) != 0) {
                continue
            }
            val obj = player.clueScrollTransformObj(clue.scrollObj) ?: clue.scrollObj
            clues += Reward(obj)
        }
        return clues
    }

    fun hasNet(player: Player): Boolean =
        player.inv.contains(TemporossConstants.SMALL_NET) ||
            player.inv.contains(TemporossConstants.BIG_NET)

    fun owns(player: Player, obj: String): Boolean {
        val variants =
            if (obj == TemporossConstants.FISH_BARREL) {
                TemporossConstants.FISH_BARREL_VARIANTS
            } else {
                listOf(obj)
            }
        val collection = player.collectionTransmit
        val inventories =
            sequenceOf(player.inv, player.worn) +
                player.invMap.values.asSequence().filter { it !== collection }
        return inventories.any { inventory ->
            variants.any { inventory.count(it) > 0 }
        }
    }

    fun giveNet(player: Player): Boolean {
        if (player.inv.contains(TemporossConstants.SMALL_NET)) {
            player.mes("You already have a small fishing net.")
            return false
        }
        if (player.invAdd(player.inv, TemporossConstants.SMALL_NET, 1).failure) {
            player.mes("You need room for a fishing net.")
            return false
        }
        player.soundSynth("synth.pick2")
        return true
    }

    private fun rollFish(
        level: Int,
        random: GameRandom,
    ): FishReward {
        val bands = fishRows.groupBy { it.level }
        val band = bands.keys.sorted().lastOrNull { level >= it } ?: bands.keys.min()
        val row = weighted(bands.getValue(band), random) { it.weight }
            ?: error("Tempoross fish band $band is empty")
        return FishReward(row.reward, random.of(row.minimum, row.maximum))
    }

    private fun sendLootMessage(player: Player, reward: Reward) {
        val name = ServerCacheManager.getItem(reward.obj.asRSCM(RSCMType.OBJ))?.name ?: reward.obj
        val text =
            if (reward.count > 1) {
                "${String.format(Locale.ROOT, "%,d", reward.count)} x $name"
            } else {
                name
            }
        if (reward.unique || reward.obj == TemporossConstants.SOAKED_PAGE) {
            player.mes("You found some loot: <col=ef1020>$text</col>")
        } else {
            player.spam("You found some loot: $text")
        }
    }

    private fun canAccept(player: Player, reward: Reward): Boolean {
        val obj =
            if (reward.noted) {
                ServerCacheManager.getItem(reward.obj.asRSCM(RSCMType.OBJ))?.certlink ?: 0
            } else {
                reward.obj.asRSCM(RSCMType.OBJ)
            }
        val type = ServerCacheManager.getItem(obj) ?: return false
        if (!player.inv.isFull()) {
            return true
        }
        return type.isStackable && player.inv.count(type.internalName) > 0
    }

    private fun rollUnique(random: GameRandom): TemporossRewardUniquesRow? {
        var roll = random.of(8_000)
        for (row in uniqueRows) {
            if (roll < row.weight) {
                return row
            }
            roll -= row.weight
        }
        return null
    }

    private fun <T> weighted(
        entries: List<T>,
        random: GameRandom,
        weight: (T) -> Int,
    ): T? {
        if (entries.isEmpty()) {
            return null
        }
        var roll = random.of(entries.sumOf(weight))
        for (entry in entries) {
            val value = weight(entry)
            if (roll < value) {
                return entry
            }
            roll -= value
        }
        return entries.last()
    }

    private data class ClueTier(
        val tier: ClueScrollTier,
        val baseDenominator: Int,
        val scrollObj: String,
    )

    private val CLUE_TIERS =
        listOf(
            ClueTier(ClueScrollTier.Easy, 20, "obj.trail_clue_easy_simple001"),
            ClueTier(ClueScrollTier.Medium, 33, "obj.trail_medium_emote_exp1"),
            ClueTier(ClueScrollTier.Hard, 50, "obj.trail_clue_hard_map001"),
        )

    private data class FishReward(
        val reward: dev.openrune.types.ItemServerType,
        val amount: Int,
    )
}
