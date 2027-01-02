package org.rsmod.content.minigames.gauntlet

import dtx.core.ArgMap
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.analytics.MinigameTracker
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.instances.timer.formatInstanceKillTime
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal var Player.gauntletRewardAvailable by boolVarBit("varbit.gauntlet_reward_available")
internal var Player.gauntletRewardTier by intVarp("varp.gauntlet_reward_tier")
internal var Player.gauntletPoints by intVarp("varp.gauntlet_points")
private var Player.gauntletCompletions by intVarp("varp.total_completed_gauntlet")
private var Player.gauntletCorruptedCompletions by intVarp("varp.total_completed_gauntlet_hm")
private var Player.gauntletBestTime by intVarp("varp.gauntlet_best_time")
private var Player.gauntletCorruptedBestTime by intVarp("varp.gauntlet_best_time_hm")

internal object GauntletPoints {
    const val WEAK_KILL = 2
    const val STRONG_KILL = 5
    const val DEMI_KILL = 10
    private val TIER = Regex("_t([123])(_hm)?$")

    fun forCraft(product: String): Int {
        if (product.contains("combo_food")) return 2
        return when (TIER.find(product)?.groupValues?.get(1)?.toInt()) {
            1 -> 2
            2 -> 5
            3 -> 10
            else -> 0
        }
    }
}

internal fun Player.addGauntletPoints(points: Int) {
    if (points > 0) gauntletPoints += points
}

@Singleton
class GauntletRewards
@Inject
constructor(
    private val registry: DropTableRegistry,
    private val loot: LootDelivery,
) {
    fun complete(player: Player, run: GauntletRun, completionTick: Int) {
        if (run.completed) return
        run.completed = true
        reportTime(player, run, completionTick)
        val corrupted = run.mode.corrupted
        val previousCount =
            if (corrupted) player.gauntletCorruptedCompletions else player.gauntletCompletions
        val count = previousCount + 1
        val name = if (corrupted) "Corrupted Gauntlet" else "Gauntlet"
        player.mes("Your $name completion count is: <col=ff0000>$count</col>.")
        if (corrupted) player.gauntletCorruptedCompletions = count else player.gauntletCompletions = count
        MinigameTracker.completed(
            player,
            "gauntlet",
            if (corrupted) "corrupted" else "normal",
            completionTick - run.startedAt,
        )
        store(player, if (corrupted) RewardTier.CORRUPTED else RewardTier.NORMAL)
    }

    private fun reportTime(player: Player, run: GauntletRun, completionTick: Int) {
        val total = completionTick - run.startedAt
        val prep = run.bossStartedAt - run.startedAt
        val fight = completionTick - run.bossStartedAt
        val corrupted = run.mode.corrupted
        val previousBest = if (corrupted) player.gauntletCorruptedBestTime else player.gauntletBestTime
        val improved = previousBest == 0 || total < previousBest
        if (improved) {
            if (corrupted) player.gauntletCorruptedBestTime = total else player.gauntletBestTime = total
        }

        val precise = player.vars["varbit.option_precise_timing"] != 0
        fun format(ticks: Int) = formatInstanceKillTime(ticks, precise)
        // UNVERIFIED: Corrupted prefix and repeat personal best text (video frames).
        val prefix = if (corrupted) "Corrupted challenge duration" else "Challenge duration"
        val best = if (improved) " (new personal best)" else ". Personal best: ${format(previousBest)}"
        player.mes("$prefix: <col=ff0000>${format(total)}</col>$best.")
        player.mes(
            "Preparation time: <col=ff0000>${format(prep)}</col>. " +
                "Hunllef kill time: <col=ff0000>${format(fight)}</col>."
        )
    }

    fun isFirstNormalCompletion(player: Player, run: GauntletRun): Boolean =
        run.completed && !run.mode.corrupted && player.gauntletCompletions == 1

    fun settleByPoints(player: Player, run: GauntletRun) {
        if (run.completed) return
        val tier = GauntletRewardTables.tierForPoints(player.gauntletPoints)
        if (tier != RewardTier.NONE) store(player, tier)
    }

    suspend fun ProtectedAccess.claim(chest: String) {
        if (!player.gauntletRewardAvailable) {
            mes("Looks pretty empty to me.")
            return
        }
        if (inv.isFull()) {
            mes("You need a free inventory space for whatever you may find in the chest.")
            return
        }
        mes("You open the chest.")
        anim("seq.human_openchest")
        soundSynth("synth.locked")
        delay(1)
        val tier = RewardTier.entries.getOrElse(player.gauntletRewardTier) { RewardTier.NONE }
        player.gauntletRewardAvailable = false
        player.gauntletRewardTier = 0
        mes("You find some treasure in the chest!")
        val table = tier.tableKey?.let(registry::forLoc) ?: return
        val drops = table.roll(player, ArgMap()).toDropList()
        for (item in loot.give(player, LootSource.Loc(chest), drops)) {
            if (item.item == SHARD) mes("<col=ef1020>Untradeable drop: ${item.count} x Crystal shard</col>")
        }
    }

    private fun store(player: Player, tier: RewardTier) {
        player.gauntletRewardTier = tier.ordinal
        player.gauntletRewardAvailable = true
    }

    private companion object {
        const val SHARD = "obj.prif_crystal_shard"
    }
}

class GauntletChest @Inject internal constructor(private val rewards: GauntletRewards) :
    PluginScript() {
    override fun ScriptContext.startup() {
        for (chest in CHESTS) {
            onOpLoc1(chest) { with(rewards) { claim(chest) } }
        }
    }

    private companion object {
        val CHESTS =
            listOf(
                "loc.gauntlet_chest",
                "loc.gauntlet_chest_hm",
                "loc.gauntlet_chest_closed",
                "loc.gauntlet_chest_closed_hm",
            )
    }
}
