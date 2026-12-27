package org.rsmod.content.bosses.nex

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import jakarta.inject.Inject
import jakarta.inject.Provider
import jakarta.inject.Singleton
import java.util.IdentityHashMap
import kotlin.math.floor
import org.rsmod.api.config.constants
import org.rsmod.api.death.NpcDeathDropContext
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.dropRollable
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.mes
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.game.damage.DamageContributor
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

internal data class LootShare<K>(val key: K, val share: Double, val mvp: Boolean) {
    val bonus: Double
        get() = if (mvp) MVP_BONUS else 1.0

    fun splitCount(count: Int): Int = floor(count * share * bonus).toInt()

    val tableChance: Double
        get() = minOf(1.0, share * bonus)
}

internal object NexLootShares {
    fun <K> shares(damage: Map<K, Int>, present: Collection<K>): List<LootShare<K>> {
        val total = damage.values.sumOf { it.toLong() }
        if (total <= 0) return emptyList()
        val owed = present.filter { (damage[it] ?: 0).toDouble() / total >= MIN_SHARE }
        val mvp = owed.maxByOrNull { damage[it] ?: 0 } ?: return emptyList()
        return owed.map { LootShare(it, (damage[it] ?: 0).toDouble() / total, it == mvp) }
    }

    fun damageByUuid(contributors: List<DamageContributor>): Map<Long, Int> =
        contributors.filterIsInstance<DamageContributor.ByPlayer>().associate { it.uuid to it.damage }
}

private class LootPlan(val shares: List<LootShare<Player>>, val tableRollers: Set<Player>)

@Singleton
class NexLoot
@Inject
constructor(
    private val fight: NexFight,
    private val objRepo: ObjRepository,
    private val random: GameRandom,
    private val killHooks: Provider<Set<NpcDeathKillHook>>,
) : NpcDeathKillHook, NpcDeathDropHook {

    private val plans = IdentityHashMap<Npc, LootPlan>()

    override val priority: Int = -10

    override fun tryConsume(context: NpcDeathDropContext): Boolean = false

    override fun suppressesDropTable(context: NpcDeathKillContext): Boolean {
        if (!fight.isBoss(context.npc)) return false
        return context.hero !in planFor(context.npc).tableRollers
    }

    override fun onKill(context: NpcDeathKillContext) {
        val npc = context.npc
        if (!fight.isBoss(npc)) return
        val plan = planFor(npc)
        try {
            giveCommons(plan, context)
            val others = killHooks.get().filter { it !== this }.sortedByDescending { it.priority }
            for (share in plan.shares) {
                if (share.key === context.hero) continue
                val shared = context.copy(hero = share.key)
                for (hook in others) hook.onKill(shared)
            }
            plan.shares.firstOrNull { it.mvp }?.key?.mes(MVP_MESSAGE)
        } finally {
            plans.remove(npc)
        }
    }

    private fun planFor(npc: Npc): LootPlan =
        plans.getOrPut(npc) {
            val present = fight.playersAround(npc).filter { it.uuid != null }.associateBy { it.uuid!! }
            val damage = NexLootShares.damageByUuid(npc.damageContributions.entries())
            val shares =
                NexLootShares.shares(damage, present.keys).map {
                    LootShare(present.getValue(it.key), it.share, it.mvp)
                }
            val rollers = shares.filter { random.randomDouble() < it.tableChance }.map { it.key }
            LootPlan(shares, rollers.toSet())
        }

    private fun giveCommons(plan: LootPlan, context: NpcDeathKillContext) {
        val mvp = plan.shares.firstOrNull { it.mvp }?.key ?: return
        val lump = rollLump(mvp)
        for (share in plan.shares) {
            val player = share.key
            val duration = player.lootDropDuration ?: constants.lootdrop_duration
            for ((obj, count) in lump) {
                val amount = share.splitCount(count)
                if (amount < 1) continue
                val spawned = objRepo.add(obj, context.dropCoords, duration, player, amount)
                ClientScripts.lootTrackerAddLoot(
                    player,
                    context.npc.id,
                    context.lootTrackerEventId,
                    spawned.type,
                    spawned.count,
                )
            }
        }
    }

    private fun rollLump(mvp: Player): List<Pair<String, Int>> {
        val lump = mutableListOf<Pair<String, Int>>()
        repeat(COMMON_ROLLS) {
            for (drop in rolled(COMMONS.roll(mvp, ArgMap()).flatten())) {
                lump += drop.obj to drop.rollCount(random)
                for (bonus in drop.bonusDrops) lump += bonus.obj to bonus.rollCount(random)
            }
        }
        return lump
    }

    private fun rolled(result: RollResult<DropRollItem>): List<DropRollItem> =
        when (result) {
            is RollResult.Nothing -> emptyList()
            is RollResult.Single -> listOf(result.result)
            is RollResult.ListOf -> result.results
        }.filterNot { it.isNothing }
}

private const val COMMON_ROLLS = 2
private const val MIN_SHARE = 0.01
private const val MVP_BONUS = 1.1
private const val MVP_MESSAGE = "You were the MVP for this fight!"

private val COMMONS =
    rsPlayerWeightedTable(total = 12) {
        1 weight "obj.bloodrune" count 84..876
        1 weight "obj.deathrune" count 85..986
        1 weight "obj.soulrune" count 86..592
        1 weight "obj.dragon_bolts_unfeathered" count 12..283
        1 weight "obj.mcannonball" count 42..2252
        1 weight "obj.cert_air_orb" count 6..100
        1 weight "obj.cert_uncut_ruby" count 3..80
        1 weight "obj.cert_uncut_diamond" count 3..64
        1 weight "obj.cert_wine_of_zamorak" count 4..64
        1 weight
            dropRollable(
                DropRollItem(
                    "obj.shark",
                    10,
                    bonusDrops = listOf(DropRollItem("obj.4doseprayerrestore", 3)),
                )
            )
        1 weight
            dropRollable(
                DropRollItem(
                    "obj.4dosepotionofsaradomin",
                    1..10,
                    bonusDrops = listOf(DropRollItem("obj.4dose2restore", 1..5)),
                )
            )
        1 weight "obj.ecumenical_key_shard" count 6..39
    }
