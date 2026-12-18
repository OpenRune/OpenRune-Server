package org.rsmod.content.generic.items.nests

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.enums.BirdNestEnums.bird_nest_egg_rewards
import org.rsmod.api.enums.BirdNestEnums.bird_nest_reward_names
import org.rsmod.api.enums.BirdNestEnums.bird_nest_ring_rewards
import org.rsmod.api.enums.BirdNestEnums.bird_nest_seed_rewards
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.api.table.WysonNestRewardsRow
import org.rsmod.api.utils.format.addArticle
import org.rsmod.game.inv.InvObj
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BirdNestSearchScript @Inject constructor(private val random: GameRandom) : PluginScript() {
    private lateinit var eggs: Map<ItemServerType, ItemServerType>
    private lateinit var weighted: Map<ItemServerType, Map<ItemServerType, Int>>
    private lateinit var wysonRewards: List<WysonNestRewardsRow>
    private lateinit var searchable: Set<ItemServerType>
    private lateinit var searchableIds: Set<Int>
    private var emptyNestId: Int = -1
    private lateinit var wysonSeedNest: ItemServerType

    private data class Reward(val item: ItemServerType, val count: Int)

    private fun item(name: String) = checkNotNull(ServerCacheManager.getItem(name.asRSCM()))

    override fun ScriptContext.startup() {
        eggs = bird_nest_egg_rewards.filterValuesNotNull().backing
        weighted =
            mapOf(
                item("obj.bird_nest_seeds_jan2019") to
                    bird_nest_seed_rewards.filterValuesNotNull().backing,
                item("obj.bird_nest_ring") to
                    bird_nest_ring_rewards.filterValuesNotNull().backing,
            )
        wysonSeedNest = item("obj.bird_nest_decentseeds_jan2019")
        wysonRewards = WysonNestRewardsRow.all()
        require(wysonRewards.isNotEmpty()) { "Missing Wyson nest reward table" }
        require(wysonRewards.all { it.weight > 0 && it.count > 0 }) {
            "Invalid Wyson nest reward row"
        }
        searchable = (eggs.keys + weighted.keys + wysonSeedNest).toSet()
        searchableIds = searchable.map { it.id }.toSet()
        emptyNestId = item("obj.bird_nest_empty").id
        searchable.forEach { nest -> onOpHeld1(nest) { search(it.slot, it.obj) } }
        onPlayerQueue("queue.bird_nest_search") { searchNext() }
    }

    private fun ProtectedAccess.search(slot: Int, expected: InvObj) {
        if (inv[slot] != expected) return
        val nest = getInvObj(expected)
        val reward = rewardFor(nest) ?: return
        val result =
            player.invTransaction(inv) {
                val target = select(inv)
                delete(target, expected.id, 1, slot)
                add(target, emptyNestId, 1, slot = slot)
                add(target, reward.item.id, reward.count)
            }
        if (!result.success) {
            mes("You don't have enough inventory space.")
            return
        }
        spam("You take ${noun(reward.item)} out of the bird's nest.")
        if (inv.indices.any { inv[it]?.id in searchableIds }) {
            weakQueue("queue.bird_nest_search", SEARCH_INTERVAL)
        }
    }

    private fun ProtectedAccess.searchNext() {
        val slot = inv.indices.firstOrNull { inv[it]?.id in searchableIds } ?: return
        search(slot, checkNotNull(inv[slot]))
    }

    private fun rewardFor(nest: ItemServerType): Reward? {
        eggs[nest]?.let {
            return Reward(it, 1)
        }
        if (nest == wysonSeedNest) {
            var roll = random.of(wysonRewards.sumOf { it.weight })
            val entry =
                wysonRewards.first {
                    roll -= it.weight
                    roll < 0
                }
            return Reward(entry.obj, entry.count)
        }
        val weights = weighted[nest] ?: return null
        var roll = random.of(weights.values.sum())
        val item =
            weights.entries.first {
                roll -= it.value
                roll < 0
            }.key
        return Reward(item, 1)
    }

    // UNVERIFIED: ring and egg search wording (guess), so the item noun is used until captured.
    private fun noun(item: ItemServerType): String =
        bird_nest_reward_names[item]?.takeIf { it.isNotEmpty() }
            ?: if (" - " in item.examine) {
                item.examine.substringBefore(" - ").replaceFirstChar { it.lowercaseChar() }
            } else item.name.lowercase().addArticle()

    private companion object {
        // UNVERIFIED: auto-queue delay and slot order (guess); mirrors ItemPackScript.
        private const val SEARCH_INTERVAL = 2
    }
}
