package org.rsmod.content.drops.tables.salvage

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.Rollable
import dtx.core.RollableHooks
import dtx.core.Single
import dtx.impl.chain.ChainEnd
import dtx.impl.chain.ChainRollableHooksBuilder
import dtx.impl.chain.ChainRollableImpl
import dtx.rs.RSChainedTableBuilder
import dtx.rs.RSDropTable
import dtx.rs.objs
import dtx.rs.rsChainedTable
import org.rsmod.api.droptable.ClueScrollDrops
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.droptable.toDropList
import org.rsmod.content.drops.hasObjInInventoryOrBank
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

/*
 * What sorting each salvage gives (OSRS Wiki, by salvage). A salvage's clue or uniques are rolled one
 * after another and the first hit is the find; with none, its table is rolled. Clue rates include the
 * combat achievements' 5%.
 */

private val SAILORS_AMULETS = listOf("obj.sailors_amulet_empty", "obj.sailors_amulet", "obj.placeholder_sailors_amulet")

@field:RegisterDropTable
@JvmField
public val smallSalvageDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Small salvage",
    objs = objs("obj.sailing_small_shipwreck_salvage"),
    mainTable = rsChainedTable<Player, DropRollItem> {
        1 outOf 750 rolls DropRollItem("obj.sailing_boat_bottle_empty", 1)
        sailorsAmulet(2000)
        1 outOf 3000 rolls DropRollItem("obj.salvaging_rare_rusty_locket", 1)
        1 outOf 1 rolls rsPlayerWeightedTable(total = 1721) {
            name("Small salvage")
            200 weight "obj.bronze_bar" count 1
            200 weight "obj.nails_bronze" count 1..5
            200 weight "obj.logs" count 1
            100 weight "obj.nails_iron" count 1..5
            100 weight "obj.woodplank" count 1
            100 weight "obj.oak_logs" count 1
            100 weight "obj.sawmill_coupon" count 1
            50 weight "obj.iron_bar" count 1
            50 weight "obj.plank_oak" count 1
            50 weight "obj.sawmill_coupon_oak" count 1
            1 weight "obj.steel_bar" count 1
            100 weight "obj.airrune" count 1..10
            100 weight "obj.waterrune" count 1..10
            100 weight "obj.bronze_cannonball" count 2..7
            50 weight "obj.iron_cannonball" count 2..7
            20 weight "obj.steel_arrow" count 1..5
            100 weight "obj.coins" count 1..200
            100 weight "obj.bones" count 1
        }
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 300 chance clue(ClueTier.Beginner)
    },
)

private val fishySalvageFinds =
    rsChainedTable<Player, DropRollItem> {
        1 outOf 750 rolls DropRollItem("obj.sailing_boat_bottle_empty", 1)
        sailorsAmulet(1500)
        1 outOf 3000 rolls DropRollItem("obj.salvaging_rare_mouldy_block", 1)
        1 outOf 1 rolls rsPlayerWeightedTable(total = 467) {
            name("Fishy salvage")
            40 weight "obj.oak_logs" count 1
            20 weight "obj.plank_oak" count 1
            20 weight "obj.sawmill_coupon_oak" count 1
            20 weight "obj.logs" count 1
            20 weight "obj.iron_bar" count 1
            20 weight "obj.nails_iron" count 1..5
            10 weight "obj.nails" count 1..5
            10 weight "obj.woodplank" count 1
            1 weight "obj.steel_bar" count 1
            40 weight "obj.feather" count 15..200
            40 weight "obj.fishing_bait" count 20..100
            40 weight "obj.raw_lobster" count 1
            40 weight "obj.raw_mackerel" count 1
            40 weight "obj.raw_swordfish" count 1
            2 weight "obj.fishing_rod" count 1
            2 weight "obj.harpoon" count 1
            2 weight "obj.lobster_pot" count 1
            40 weight "obj.seaweed" count 1
            40 weight "obj.bronze_cannonball" count 2..7
            20 weight "obj.iron_cannonball" count 1..5
        }
    }

@field:RegisterDropTable
@JvmField
public val fishySalvageDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Fishy salvage",
    objs = objs("obj.sailing_fisherman_shipwreck_salvage"),
    mainTable = rsChainedTable<Player, DropRollItem> {
        1 outOf 285 rolls ClueOrFinds(ClueTier.Easy, fishySalvageFinds)
        1 outOf 1 rolls fishySalvageFinds
    },
)

@field:RegisterDropTable
@JvmField
public val barracudaSalvageDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Barracuda salvage",
    objs = objs("obj.sailing_barracuda_shipwreck_salvage"),
    mainTable = rsChainedTable<Player, DropRollItem> {
        1 outOf 500 rolls DropRollItem("obj.sailing_boat_bottle_empty", 1)
        1 outOf 3000 rolls DropRollItem("obj.salvaging_rare_dull_knife", 1)
        sailorsAmulet(1000)
        1 outOf 1 rolls rsPlayerWeightedTable(total = 28401) {
            name("Barracuda salvage")
            500 weight "obj.flax_seed" count 1..3
            125 weight "obj.hemp_seed" count 1..3
            5000 weight "obj.swamppaste" count 1..10
            5000 weight "obj.oak_logs" count 1
            3750 weight "obj.teak_logs" count 1
            2500 weight "obj.nails" count 1..5
            2500 weight "obj.boat_repair_kit_teak" count 1
            1250 weight "obj.rope" count 1
            1250 weight "obj.plank_oak" count 1
            500 weight "obj.copper_ore" count 1
            250 weight "obj.plank_teak" count 1
            25 weight "obj.lead_ore" count 1
            500 weight "obj.raw_swordfish" count 1
            250 weight "obj.raw_shark" count 1
            1 weight "obj.raw_marlin" count 1
            2500 weight "obj.brew_red_rum" count 1
            1250 weight "obj.banana" count 1
            1250 weight "obj.mcannonball" count 2..7
        }
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 285 chance clue(ClueTier.Medium)
    },
)

@field:RegisterDropTable
@JvmField
public val largeSalvageDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Large salvage",
    objs = objs("obj.sailing_large_shipwreck_salvage"),
    mainTable = rsChainedTable<Player, DropRollItem> {
        sailorsAmulet(500)
        1 outOf 1000 rolls DropRollItem("obj.sailing_facility_bottle_empty", 1)
        1 outOf 3000 rolls DropRollItem("obj.salvaging_rare_broken_compass", 1)
        1 outOf 1 rolls rsPlayerWeightedTable(total = 2218) {
            name("Large salvage")
            200 weight "obj.nails" count 1..5
            200 weight "obj.teak_logs" count 1
            50 weight "obj.plank_oak" count 1
            30 weight "obj.nails_mithril" count 1..5
            10 weight "obj.coral_elkhorn_frag" count 1..5
            10 weight "obj.hemp_seed" count 1..5
            5 weight "obj.cotton_seed" count 1..5
            2 weight "obj.coral_pillar_frag" count 1..5
            1 weight "obj.camphor_seed" count 1
            300 weight "obj.gold_ring" count 1
            300 weight "obj.sapphire_ring" count 1
            300 weight "obj.emerald_ring" count 1
            200 weight "obj.diamond_ring" count 1
            200 weight "obj.smalloysterpearls" count 1
            200 weight "obj.bigoysterpearls" count 1
            100 weight "obj.casket" count 1
            50 weight "obj.giant_seaweed" count 1
            50 weight "obj.mithril_cannonball" count 2..5
            10 weight "obj.adamant_cannonball" count 1..7
        }
    },
)

@field:RegisterDropTable
@JvmField
public val plunderedSalvageDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Plundered salvage",
    objs = objs("obj.sailing_pirate_shipwreck_salvage"),
    mainTable = rsChainedTable<Player, DropRollItem> {
        sailorsAmulet(450)
        1 outOf 3000 rolls DropRollItem("obj.salvaging_rare_rusty_coin", 1)
        1 outOf 3000 rolls DropRollItem("obj.dragon_cannonball", 2..3)
        1 outOf 900 rolls DropRollItem("obj.sailing_facility_bottle_empty", 1)
        1 outOf 1 rolls rsPlayerWeightedTable(total = 1036) {
            name("Plundered salvage")
            100 weight "obj.brew_red_rum" count 1
            50 weight "obj.mithril_cannonball" count 2..5
            25 weight "obj.adamant_cannonball" count 2..5
            25 weight "obj.boat_repair_kit_mahogany" count 1
            10 weight "obj.rune_cannonball" count 2..4
            100 weight "obj.mithril_scimitar" count 1
            1 weight "obj.rune_scimitar" count 1
            100 weight "obj.bigoysterpearls" count 1
            200 weight "obj.gold_ring" count 1
            100 weight "obj.sapphire_ring" count 1
            100 weight "obj.jewl_emerald_bracelet" count 1
            75 weight "obj.jewl_ruby_bracelet" count 1
            50 weight "obj.emerald_ring" count 1
            50 weight "obj.casket" count 1
            25 weight "obj.jewl_diamond_bracelet" count 1
            25 weight "obj.diamond_ring" count 1
        }
    },
)

private val martialSalvageFinds =
    rsChainedTable<Player, DropRollItem> {
        sailorsAmulet(400)
        1 outOf 700 rolls DropRollItem("obj.sailing_facility_bottle_empty", 1)
        1 outOf 3000 rolls DropRollItem("obj.salvaging_rare_broken_sextant", 1)
        1 outOf 3000 rolls DropRollItem("obj.dragon_cannonball", 2..3)
        1 outOf 24000 rolls DropRollItem("obj.sailing_paint_salvors", 1)
        1 outOf 1 rolls rsPlayerWeightedTable(total = 2440) {
            name("Martial salvage")
            300 weight "obj.mithril_longsword" count 1
            200 weight "obj.adamant_longsword" count 1
            100 weight "obj.adamant_2h_sword" count 1
            100 weight "obj.dragonhide_body" count 1
            10 weight "obj.rune_longsword" count 1
            300 weight "obj.adamant_arrowheads" count 1..5
            300 weight "obj.mithril_dart_tip" count 1..5
            200 weight "obj.adamant_dart_tip" count 1..3
            200 weight "obj.adamant_arrow" count 1..3
            100 weight "obj.xbows_crossbow_bolts_adamantite_unfeathered" count 1..3
            100 weight "obj.rune_arrow" count 1..3
            100 weight "obj.adamant_cannonball" count 2..5
            50 weight "obj.rune_cannonball" count 2..4
            10 weight "obj.coral_umbral_frag" count 1
            10 weight "obj.camphor_seed" count 1
            1 weight "obj.ironwood_seed" count 1
            100 weight "obj.mahogany_logs" count 1
            6 weight "obj.camphor_logs" count 1
            3 weight "obj.ironwood_logs" count 1
            200 weight "obj.amulet_of_power" count 1
            50 weight "obj.nails_adamant" count 1..3
        }
    }

@field:RegisterDropTable
@JvmField
public val martialSalvageDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Martial salvage",
    objs = objs("obj.sailing_mercenary_shipwreck_salvage"),
    mainTable = rsChainedTable<Player, DropRollItem> {
        1 outOf 475 rolls ClueOrFinds(ClueTier.Hard, martialSalvageFinds)
        1 outOf 1 rolls martialSalvageFinds
    },
)

@field:RegisterDropTable
@JvmField
public val fremennikSalvageDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Fremennik salvage",
    objs = objs("obj.sailing_fremennik_shipwreck_salvage"),
    mainTable = rsChainedTable<Player, DropRollItem> {
        sailorsAmulet(350)
        1 outOf 500 rolls DropRollItem("obj.sailing_facility_bottle_empty", 1)
        1 outOf 3000 rolls DropRollItem("obj.salvaging_rare_smashed_mirror", 1)
        1 outOf 1 rolls rsPlayerWeightedTable(total = 2670) {
            name("Fremennik salvage")
            400 weight "obj.raw_salmon" count 1
            400 weight "obj.raw_tuna" count 1
            400 weight "obj.raw_lobster" count 1
            400 weight "obj.raw_monkfish" count 1
            8 weight "obj.viking_helmet_range" count 1
            8 weight "obj.viking_helmet_crush" count 1
            8 weight "obj.viking_helmet_magic" count 1
            8 weight "obj.viking_helmet_slash" count 1
            8 weight "obj.viking_helmet" count 1
            300 weight "obj.mithril_ore" count 1
            200 weight "obj.arctic_pine_log" count 1
            100 weight "obj.nails_adamant" count 1..3
            50 weight "obj.nails_rune" count 1..3
            50 weight "obj.plank_mahogany" count 1
            6 weight "obj.ironwood_logs" count 1
            3 weight "obj.rosewood_logs" count 1
            10 weight "obj.cotton_seed" count 1..3
            5 weight "obj.coral_umbral_frag" count 1
            5 weight "obj.ironwood_seed" count 1
            1 weight "obj.rosewood_seed" count 1
            200 weight "obj.astralrune" count 1..3
            50 weight "obj.arceuus_corpse_troll_initial" count 1
            50 weight "obj.rune_cannonball" count 2..5
        }
    },
)

@field:RegisterDropTable
@JvmField
public val opulentSalvageDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Opulent salvage",
    objs = objs("obj.sailing_merchant_shipwreck_salvage"),
    mainTable = rsChainedTable<Player, DropRollItem> {
        sailorsAmulet(300)
        1 outOf 300 rolls DropRollItem("obj.sailing_facility_bottle_empty", 1)
        1 outOf 2000 rolls DropRollItem("obj.nails_dragon", 1..3)
        1 outOf 3000 rolls DropRollItem("obj.salvaging_rare_mouldy_doll", 1)
        1 outOf 20000 rolls DropRollItem("obj.dragon_cannon_barrel", 1)
        1 outOf 1 rolls rsPlayerWeightedTable(total = 424) {
            name("Opulent salvage")
            3 weight "obj.rune_cannonball" count 2..5
            30 weight "obj.brut_fish_cuts" count 1..10
            10 weight "obj.boat_repair_kit_ironwood" count 1
            1 weight "obj.dragon_cannonball" count 2..5
            30 weight "obj.uncut_opal" count 1
            30 weight "obj.uncut_jade" count 1
            30 weight "obj.uncut_red_topaz" count 1
            30 weight "obj.silver_ore" count 1
            30 weight "obj.silver_bar" count 1
            30 weight "obj.tiara" count 1
            30 weight "obj.jug_wine" count 1
            30 weight "obj.spicespot" count 1
            30 weight "obj.grey_wolf_fur" count 1
            30 weight "obj.silk" count 1
            20 weight "obj.coins" count 1000..5000
            20 weight "obj.platinum" count 1..5
            10 weight SharedDropTables.rareSeed
            10 weight SharedDropTables.usefulHerb
            10 weight SharedDropTables.combatHerb
            10 weight GemOrCoin
        }
    },
)

/** A sailors' amulet, only rolled while the player owns none. */
private fun RSChainedTableBuilder<Player, DropRollItem>.sailorsAmulet(oneIn: Int) {
    val hooks =
        ChainRollableHooksBuilder<Player, DropRollItem>().skipLink { player ->
            SAILORS_AMULETS.any { it in player.worn || player.hasObjInInventoryOrBank(it) }
        }
    addEntry(ChainRollableImpl(1, oneIn, ChainEnd(), Single(DropRollItem(SAILORS_AMULETS.first(), 1)), hooks.build()))
}

/** A clue in place of the salvage's [finds], which are rolled after all if the player can't be given one. */
private class ClueOrFinds(private val tier: ClueTier, private val finds: Rollable<Player, DropRollItem>) :
    Rollable<Player, DropRollItem>, RollableHooks<Player, DropRollItem> by RollableHooks.Default() {
    override fun selectResult(target: Player, otherArgs: ArgMap): RollResult<DropRollItem> {
        val clue = ClueScrollDrops.resolve(target, tier) ?: return finds.roll(target, otherArgs)
        return RollResult.Single(DropRollItem(clue, 1))
    }
}

/** The gem table, with a coin for its blank. */
private object GemOrCoin : Rollable<Player, DropRollItem>, RollableHooks<Player, DropRollItem> by RollableHooks.Default() {
    override fun selectResult(target: Player, otherArgs: ArgMap): RollResult<DropRollItem> {
        val gem = SharedDropTables.gem.roll(target, otherArgs).toDropList().firstOrNull { !it.isNothing && it.condition(target) }
        return RollResult.Single(gem ?: DropRollItem("obj.coins", 1))
    }
}
