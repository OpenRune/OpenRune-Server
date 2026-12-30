package org.rsmod.content.drops

import dev.openrune.types.SlayerTaskKey
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.area.checker.isInWildernessSlayerCave
import org.rsmod.api.config.SlayerTaskCredit
import org.rsmod.api.config.refs.BaseParams
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.NpcKillExtraDrops
import org.rsmod.api.random.GameRandom
import org.rsmod.content.slayer.core.SlayerTaskManager
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

private const val LARRANS_KEY = "obj.slayer_wilderness_key"
private const val ENCHANTMENT = "obj.slayer_enchantment"
private const val BOSS_ENCHANTMENT_RATE = 30

/** Larran's keys and slayer's enchantments from kills that count towards Krystilia's task. */
@Singleton
public class WildernessSlayerDrops
@Inject
constructor(private val areaChecker: AreaChecker, private val random: GameRandom) : NpcKillExtraDrops {
    override fun drops(player: Player, npc: Npc): List<DropRollItem> {
        if (!player.isTaskKill(npc)) {
            return emptyList()
        }
        val type = npc.visType
        val superior = type.hasParam(BaseParams.slayer_superior_form)
        val keyRate =
            keyRate(
                combatLevel = type.combatLevel,
                slayerMonster = (type.paramOrNull(BaseParams.slayer_level) ?: 0) >= 2,
                slayerCave = npc.coords.isInWildernessSlayerCave(),
            )
        val enchantmentRate =
            if (SlayerTaskCredit.keys(type).any(SlayerTaskKey::isBoss)) {
                BOSS_ENCHANTMENT_RATE
            } else {
                enchantmentRate(type.hitpoints)
            }
        return buildList {
            if (superior || random.of(keyRate) == 0) {
                add(DropRollItem(LARRANS_KEY, 1))
            }
            if (random.of(enchantmentRate) == 0) {
                add(DropRollItem(ENCHANTMENT, 1))
            }
        }
    }

    private fun Player.isTaskKill(npc: Npc): Boolean =
        vars["varp.slayer_count"] > 0 &&
            SlayerTaskManager.isOnWildernessSlayerTask(this) &&
            SlayerTaskManager.countsAsTaskKill(npc, SlayerTaskCredit.taskKey(this)) &&
            SlayerTaskManager.countsKillTowardTask(this, npc, areaChecker)

    internal companion object {
        fun keyRate(combatLevel: Int, slayerMonster: Boolean, slayerCave: Boolean): Int {
            val level = combatLevel.coerceAtMost(350)
            var rate =
                if (level <= 80) {
                    100 + 3 * (80 - level) * (80 - level) / 10
                } else {
                    Math.floorDiv(99 * 269 - 49 * (level - 81), 269)
                }
            if (slayerMonster) rate = rate * 10 / 12
            if (slayerCave) rate = rate * 100 / 115
            return rate
        }

        fun enchantmentRate(hitpoints: Int): Int = 320 - hitpoints.coerceAtMost(300) * 8 / 10
    }
}
