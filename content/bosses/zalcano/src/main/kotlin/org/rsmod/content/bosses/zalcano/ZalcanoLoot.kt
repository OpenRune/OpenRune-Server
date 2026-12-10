package org.rsmod.content.bosses.zalcano

import dtx.core.ArgMap
import dtx.core.with
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.death.NpcDeathDropContext
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.events.LootItem
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.random.GameRandom
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.module.PluginModule

class ZalcanoModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcDeathDropHook>(ZalcanoDropHook::class.java)
        addSetBinding<NpcDeathKillHook>(ZalcanoKillHook::class.java)
    }
}

class ZalcanoDropHook @Inject constructor(private val areaChecker: AreaChecker) : NpcDeathDropHook {
    override fun tryConsume(context: NpcDeathDropContext): Boolean {
        if (!context.remains || !areaChecker.inArea(ZALCANO_AREA, context.dropCoords)) {
            return false
        }
        return context.dropType.internalName == "obj.infernal_ashes" ||
            context.dropType.internalName == "obj.bones"
    }

    override fun suppressesDropTable(context: NpcDeathKillContext): Boolean =
        context.npc.isZalcanoNpc() ||
            context.npc.type.internalName == "npc.zalcano_golem"

    private companion object {
        private const val ZALCANO_AREA = "area.zalcano_prison"
    }
}

class ZalcanoKillHook @Inject constructor(private val loot: ZalcanoLoot) : NpcDeathKillHook {
    override fun onKill(context: NpcDeathKillContext) {
        when {
            context.npc.isZalcanoNpc() -> loot.onKill(context)
            context.npc.type.internalName == "npc.zalcano_golem" ->
                loot.onGolemKilled(context.npc)
        }
    }
}

private fun Npc.isZalcanoNpc(): Boolean =
    type.internalName == "npc.zalcano" || type.internalName == "npc.zalcano_weak"

@Singleton
class ZalcanoLoot
@Inject
constructor(
    private val manager: ZalcanoManager,
    private val random: GameRandom,
    private val loot: LootDelivery,
    private val dropTables: DropTableRegistry,
    private val areaChecker: AreaChecker,
    private val xpMods: XpModifiers,
) {
    fun onKill(context: NpcDeathKillContext) {
        val npc = context.npc
        manager.onBossDelete(npc)
        val coords = context.dropCoords.translate(npc.size / 2, npc.size / 2)
        val eventId = context.lootTrackerEventId
        val contributors = manager.contributions().filter { it.shieldDamage >= MIN_SHIELD_DAMAGE }
        if (contributors.isEmpty()) {
            return
        }
        val mvp = contributors.maxByOrNull { it.damage } ?: return
        val eligibleForUnique = contributors.filter { it.damage >= UNIQUE_DAMAGE_THRESHOLD }
        val args =
            ArgMap(KillRollContext.npc with npc, KillRollContext.areaChecker with areaChecker)
        val table = dropTables.forNpc(npc, areaChecker)
        for (contribution in contributors) {
            val player = contribution.player
            val isMvp = contribution === mvp
            val points = contribution.points.coerceAtMost(MAX_POINTS)
            val items = mutableListOf<LootItem>()
            if (player.vars[REWARD_MODE_VARBIT] == REWARD_MODE_EXPERIENCE) {
                val xp = (contribution.points + contribution.tertiaryPoints * 5).toDouble()
                player.statAdvance("stat.mining", xp * xpMods.get(player, "stat.mining"))
            } else if (table != null) {
                val drops = table.roll(player, args)?.toDropList().orEmpty()
                for (drop in drops) {
                    if (drop.isNothing) {
                        continue
                    }
                    val rolled =
                        if (drop.count.first == drop.count.last) {
                            drop.count.first
                        } else {
                            random.of(drop.count.first, drop.count.last)
                        }
                    val count =
                        scaledMainDropCount(
                            rolled = rolled,
                            points = points,
                            isMvp = isMvp,
                            maxPoints = MAX_POINTS,
                        )
                    items += LootItem(drop.obj, count, null)
                }
            }

            val shards =
                crystalShardCount(
                    isMvp = isMvp,
                    damage = contribution.damage,
                    uniqueThreshold = UNIQUE_DAMAGE_THRESHOLD,
                )
            if (isMvp) {
                items += LootItem(INFERNAL_ASHES, 1, null)
            }
            items += LootItem(CRYSTAL_SHARD, shards, null)
            deliver(player, npc, coords, eventId, items)
            player.zalcanoKills += 1
            player.mes(
                "Your Zalcano kill count is: <col=ff0000>${player.zalcanoKills}</col>.",
            )
        }

        for (contribution in eligibleForUnique) {
            val items = mutableListOf<LootItem>()
            if (random.of(PET_RATE) == 0) {
                items += LootItem(SMOLCANO, 1, null)
            }
            val tertiary = contribution.tertiaryPoints.coerceAtMost(MAX_POINTS)
            val chance =
                SHARD_CHANCE_MIN +
                    (SHARD_CHANCE_MAX - SHARD_CHANCE_MIN) * (tertiary / MAX_POINTS.toDouble())
            if (random.randomDouble() < chance) {
                items += LootItem(ZALCANO_SHARD, 1, null)
            }
            deliver(contribution.player, npc, coords, eventId, items)
        }

        if (eligibleForUnique.isNotEmpty() && random.of(TOOL_SEED_RATE) == 0) {
            val recipient = weightedPick(eligibleForUnique)
            val obj = if (random.of(ONYX_RATE_IN_SEED_TABLE) == 0) UNCUT_ONYX else TOOL_SEED
            deliver(recipient.player, npc, coords, eventId, listOf(LootItem(obj, 1, null)))
        }

        manager.clearContributions()
    }

    fun onGolemKilled(npc: Npc) {
        manager.onGolemKilled(npc)
    }

    fun debugDrop(player: Player, obj: String, count: Int) {
        loot.give(
            player = player,
            source = LootSource.Obj(obj),
            items = mutableListOf(LootItem(obj, count, null)),
            coords = player.coords,
        )
    }

    private fun weightedPick(
        contributors: List<ZalcanoManager.Contribution>,
    ): ZalcanoManager.Contribution {
        val total = contributors.sumOf { it.tertiaryPoints }
        var roll = random.of(total)
        for (contribution in contributors) {
            roll -= contribution.tertiaryPoints
            if (roll < 0) {
                return contribution
            }
        }
        return contributors.last()
    }

    private fun deliver(
        player: Player,
        npc: Npc,
        coords: CoordGrid,
        eventId: Int,
        items: List<LootItem>,
    ) {
        if (items.isEmpty()) {
            return
        }
        loot.give(
            player = player,
            source = LootSource.Npc(npc),
            items = items.toMutableList(),
            coords = coords,
            lootTrackerEventId = eventId,
        )
    }

    private companion object {
        private const val MIN_SHIELD_DAMAGE = 5
        private const val UNIQUE_DAMAGE_THRESHOLD = 31
        private const val MAX_POINTS = 1000
        private const val PET_RATE = 2250
        private const val TOOL_SEED_RATE = 200
        private const val ONYX_RATE_IN_SEED_TABLE = 40
        private const val SHARD_CHANCE_MIN = 1.0 / 1500.0
        private const val SHARD_CHANCE_MAX = 1.0 / 750.0
        private const val CRYSTAL_SHARD = "obj.prif_crystal_shard"
        private const val INFERNAL_ASHES = "obj.infernal_ashes"
        private const val ZALCANO_SHARD = "obj.zalcano_pickaxe_kit"
        private const val TOOL_SEED = "obj.prif_tool_seed"
        private const val UNCUT_ONYX = "obj.uncut_onyx"
        private const val SMOLCANO = "obj.zalcanopet"
        private const val REWARD_MODE_VARBIT = "varbit.zalcano_loot_customization"
        private const val REWARD_MODE_EXPERIENCE = 1
    }
}

internal fun scaledMainDropCount(
    rolled: Int,
    points: Int,
    isMvp: Boolean,
    maxPoints: Int,
): Int {
    val scaled = (rolled * (points.coerceAtMost(maxPoints) / maxPoints.toDouble())).toInt()
    val count = scaled.coerceAtLeast(1)
    return if (isMvp) (count * 11 + 9) / 10 else count
}

internal fun crystalShardCount(isMvp: Boolean, damage: Int, uniqueThreshold: Int): Int =
    when {
        isMvp -> 3
        damage >= uniqueThreshold -> 2
        else -> 1
    }

private var Player.zalcanoKills by intVarp("varp.total_zalcano_kills")
