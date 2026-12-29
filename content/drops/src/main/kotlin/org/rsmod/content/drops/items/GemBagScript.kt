package org.rsmod.content.drops.items

import dev.openrune.ServerCacheManager
import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import dtx.rs.RSWeightedTable
import dtx.rs.rsWeightedTable
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpHeld1
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Every bag full of gems rolls [GEMS_PER_BAG] gems one at a time, so a bag's contents are a sample
 * of [gemBagTable] rather than a fixed list, and the onyx is a per-gem roll outside that table
 * because its rate is far below the table's resolution.
 */
class GemBagScript @Inject constructor(private val random: GameRandom) : PluginScript() {
    override fun ScriptContext.startup() {
        GEM_BAGS.forEach { bag -> onOpHeld1(bag) { openBag(bag, it.slot) } }
    }

    private fun ProtectedAccess.openBag(bag: String, slot: Int) {
        if (!inv[slot].isType(bag)) {
            return
        }

        val gems = rollGems(player)
        val result =
            player.invTransaction(inv) {
                val target = select(inv)
                delete(target, inv[slot]!!.id, count = 1, slot = slot)
                for ((gem, count) in gems) {
                    val type = checkNotNull(ServerCacheManager.getItem(gem))
                    add(target, type.id, count = count, cert = true)
                }
            }
        if (!result.success) {
            mes("You don't have enough inventory space to open that.")
        }
    }

    /** Not a [ProtectedAccess] extension, so `random` is this script's and not the access's. */
    private fun rollGems(player: Player): Map<String, Int> {
        val gems = HashMap<String, Int>(GEM_TYPES)
        repeat(GEMS_PER_BAG) {
            val gem = if (random.randomBoolean(ONYX_RATE)) ONYX else rollGem(player)
            gems[gem] = (gems[gem] ?: 0) + 1
        }
        return gems
    }

    private fun rollGem(player: Player): String =
        when (val rolled = gemBagTable.roll(player, ArgMap()).flatten()) {
            is RollResult.Single -> rolled.result.obj
            is RollResult.ListOf -> rolled.results.first().obj
            is RollResult.Nothing -> FALLBACK_GEM
        }

    private companion object {
        /** Every gem arrives noted, so the whole bag fits in at most [GEM_TYPES] free slots. */
        private const val GEMS_PER_BAG = 40
        private const val GEM_TYPES = 6
        private const val ONYX = "obj.uncut_onyx"
        private const val FALLBACK_GEM = "obj.uncut_sapphire"

        /** `1/100,000,000` per gem, not per bag. */
        private const val ONYX_RATE = 100_000_000

        private val GEM_BAGS =
            listOf("obj.reward_gem_bag", "obj.reward_gem_bag_guild", "obj.star_reward_gem_bag")
    }
}

/** Weights out of 200 per gem; the onyx is rolled separately, see [GemBagScript]. */
internal val gemBagTable: RSWeightedTable<Player, DropRollItem> = rsWeightedTable {
    name("Bag full of gems")
    100 weight DropRollItem("obj.uncut_sapphire", 1)
    69 weight DropRollItem("obj.uncut_emerald", 1)
    24 weight DropRollItem("obj.uncut_ruby", 1)
    6 weight DropRollItem("obj.uncut_diamond", 1)
    1 weight DropRollItem("obj.uncut_dragonstone", 1)
}
