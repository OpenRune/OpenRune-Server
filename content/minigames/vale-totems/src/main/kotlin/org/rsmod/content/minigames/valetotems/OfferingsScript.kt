package org.rsmod.content.minigames.valetotems

import dev.openrune.ServerCacheManager
import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import dtx.core.singleRollable
import dtx.rs.RSWeightedTable
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.stat
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.table.ValeTotemsSitesRow
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Turning vale offerings into research points and loot, and handing ent seeds to an ent. */
class OfferingsScript @Inject constructor(private val loot: LootDelivery) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(OFFERINGS) { rummage(rolls = 1) }
        onOpHeld2(OFFERINGS) { rummage(rolls = 5) }
        onOpHeld3(OFFERINGS) { inspect() }
        val seed = checkNotNull(ServerCacheManager.getItem(ENT_SEED)) { "No obj $ENT_SEED" }
        for (site in ValeTotemsSitesRow.all()) {
            onOpNpcU(site.ent, seed) { handInSeed() }
        }
    }

    private fun ProtectedAccess.rummage(rolls: Int) {
        // UNVERIFIED: no recording of rummaging; animation, sound and these messages are guesses.
        if (inv.count(OFFERINGS) < rolls * OFFERINGS_PER_ROLL) {
            mes("You need at least ${rolls * OFFERINGS_PER_ROLL} offerings to do that.")
            return
        }
        if (inv.freeSpace() == 0) {
            mes("You don't have enough inventory space.")
            return
        }
        if (invDel(inv, OFFERINGS, rolls * OFFERINGS_PER_ROLL).failure) return
        player.researchPoints += rolls
        player.offeringsRummaged += rolls
        val drops = List(rolls) { roll(player) }.flatten()
        loot.give(player, LootSource.Obj(OFFERINGS), drops)
    }

    private fun roll(player: Player): List<DropRollItem> {
        val preRoll = UNIQUES.roll(player, ArgMap()).flatten()
        val unique = preRoll is RollResult.Single && !preRoll.result.isNothing
        return (if (unique) preRoll else MAIN.roll(player, ArgMap())).toDropList()
    }

    private fun ProtectedAccess.inspect() {
        // UNVERIFIED: wording.
        mes("You have ${player.researchPoints} Vale Research Points.")
    }

    private fun ProtectedAccess.handInSeed() {
        if (invDel(inv, ENT_SEED).failure) return
        // UNVERIFIED: the wiki lists these nests without rates, so this uses those of the
        // offerings. The clue nest it also lists is left out.
        loot.give(player, LootSource.Obj(ENT_SEED), NEST.roll(player, ArgMap()).toDropList())
    }

    private companion object {
        const val ENT_SEED = "obj.ent_seed"
        const val OFFERINGS_PER_ROLL = 100
        const val DOUBLE_NEST_LEVEL = 80

        // All rates are from the OSRS wiki. The clue nests it lists as "rare" have no known rate.
        private val UNIQUES =
            rsPlayerWeightedTable(total = 1000) {
                name("Vale offerings uniques")
                5 weight "obj.bowstring_spool" count 1
                3 weight "obj.fletching_knife" count 1
                2 weight "obj.greenman_mask" count 1
                990 weight nothing()
            }

        private val ROOTS =
            rsPlayerWeightedTable(total = 10) {
                name("Vale offerings roots")
                3 weight "obj.magic_roots" count 2..3
                3 weight "obj.yew_roots" count 3..4
                2 weight "obj.maple_roots" count 3..4
                2 weight "obj.willow_roots" count 3..4
            }

        private val NEST = nests(count = 1)
        private val TWO_NESTS = nests(count = 2)

        private val SEEDS_90 =
            rsPlayerWeightedTable(total = 414_582) {
                name("Vale offerings seeds (Fletching 90+)")
                103_420 weight "obj.willow_seed" count 1..2
                68_556 weight "obj.maple_seed" count 1..2
                68_471 weight "obj.papaya_tree_seed" count 1..2
                41_544 weight "obj.yew_seed" count 1..2
                40_942 weight "obj.palm_tree_seed" count 1..2
                27_786 weight "obj.limpwurt_seed" count 3..6
                20_912 weight "obj.acorn" count 3..6
                20_797 weight "obj.pineapple_tree_seed" count 1..2
                20_736 weight "obj.magic_tree_seed" count 1..2
                733 weight "obj.dragonfruit_tree_seed" count 1..2
                328 weight "obj.watermelon_seed" count 5..8
                318 weight "obj.apple_tree_seed" count 1..2
                39 weight "obj.cadavaberry_bush_seed" count 7..11
            }

        private val SEEDS_80 =
            rsPlayerWeightedTable(total = 343_894) {
                name("Vale offerings seeds (Fletching 80+)")
                81_764 weight "obj.willow_seed" count 1..2
                54_436 weight "obj.papaya_tree_seed" count 1..2
                54_087 weight "obj.maple_seed" count 1..2
                32_739 weight "obj.palm_tree_seed" count 1..2
                32_536 weight "obj.yew_seed" count 1..2
                24_525 weight "obj.limpwurt_seed" count 3..6
                18_007 weight "obj.pineapple_tree_seed" count 1..2
                17_949 weight "obj.acorn" count 3..6
                16_246 weight "obj.magic_tree_seed" count 1..2
                4268 weight "obj.cadavaberry_bush_seed" count 7..11
                3746 weight "obj.apple_tree_seed" count 1..2
                3034 weight "obj.watermelon_seed" count 5..8
                557 weight "obj.dragonfruit_tree_seed" count 1..2
            }

        private val SEEDS_65 =
            rsPlayerWeightedTable(total = 433_905) {
                name("Vale offerings seeds (Fletching 65+)")
                72_148 weight "obj.willow_seed" count 1..2
                50_564 weight "obj.papaya_tree_seed" count 1..2
                47_628 weight "obj.maple_seed" count 1..2
                41_411 weight "obj.limpwurt_seed" count 3..6
                37_383 weight "obj.cadavaberry_bush_seed" count 7..11
                30_304 weight "obj.apple_tree_seed" count 1..2
                29_219 weight "obj.acorn" count 3..6
                29_040 weight "obj.pineapple_tree_seed" count 1..2
                28_183 weight "obj.palm_tree_seed" count 1..2
                28_129 weight "obj.yew_seed" count 1..2
                25_261 weight "obj.watermelon_seed" count 5..8
                14_171 weight "obj.magic_tree_seed" count 1..2
                464 weight "obj.dragonfruit_tree_seed" count 1..2
            }

        private val SEEDS_50 =
            rsPlayerWeightedTable(total = 154_023) {
                name("Vale offerings seeds (Fletching 50+)")
                30_425 weight "obj.cadavaberry_bush_seed" count 7..11
                24_585 weight "obj.apple_tree_seed" count 1..2
                20_472 weight "obj.limpwurt_seed" count 3..6
                20_400 weight "obj.watermelon_seed" count 5..8
                13_764 weight "obj.acorn" count 3..6
                13_646 weight "obj.pineapple_tree_seed" count 1..2
                9324 weight "obj.willow_seed" count 1..2
                7993 weight "obj.papaya_tree_seed" count 1..2
                5497 weight "obj.maple_seed" count 1..2
                3142 weight "obj.palm_tree_seed" count 1..2
                3135 weight "obj.yew_seed" count 1..2
                1577 weight "obj.magic_tree_seed" count 1..2
                63 weight "obj.dragonfruit_tree_seed" count 1..2
            }

        private val SEEDS_1 =
            rsPlayerWeightedTable(total = 26_408) {
                name("Vale offerings seeds (Fletching 1+)")
                6637 weight "obj.cadavaberry_bush_seed" count 7..11
                5192 weight "obj.apple_tree_seed" count 1..2
                4289 weight "obj.watermelon_seed" count 5..8
                3963 weight "obj.limpwurt_seed" count 3..6
                2627 weight "obj.pineapple_tree_seed" count 1..2
                2619 weight "obj.acorn" count 3..6
                666 weight "obj.papaya_tree_seed" count 1..2
                367 weight "obj.willow_seed" count 1..2
                43 weight "obj.maple_seed" count 1..2
                5 weight "obj.palm_tree_seed" count 1..2
            }

        private val MAIN =
            rsPlayerWeightedTable(total = 399) {
                name("Vale offerings")
                80 weight "obj.dirty_arrowtips" count 26..32
                65 weight "obj.ent_branch" count 1
                50 weight "obj.flax_bale" count 5..6
                35 weight "obj.blessed_bone_shard" count 70..90
                25 weight "obj.forestry_currency" count 70..90
                15 weight "obj.feather" count 400..500
                24 weight ROOTS
                50 weight byFletching { if (it >= DOUBLE_NEST_LEVEL) TWO_NESTS else NEST }
                55 weight byFletching(::seeds)
            }

        private fun nests(count: Int) =
            rsPlayerWeightedTable(total = 100) {
                name("Vale offerings nest")
                65 weight "obj.bird_nest_seeds_jan2019" count count
                32 weight "obj.bird_nest_ring" count count
                1 weight "obj.bird_nest_egg_red" count count
                1 weight "obj.bird_nest_egg_green" count count
                1 weight "obj.bird_nest_egg_blue" count count
            }

        private fun seeds(fletching: Int) =
            when {
                fletching >= 90 -> SEEDS_90
                fletching >= 80 -> SEEDS_80
                fletching >= 65 -> SEEDS_65
                fletching >= 50 -> SEEDS_50
                else -> SEEDS_1
            }

        private fun byFletching(table: (Int) -> RSWeightedTable<Player, DropRollItem>) =
            singleRollable<Player, DropRollItem> {
                selectResult { player, args -> table(player.stat(FLETCHING)).roll(player, args) }
            }
    }
}
