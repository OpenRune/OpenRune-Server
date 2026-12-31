package org.rsmod.content.drops.tables.thieving

import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val portRobertsFurStallDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Fur Stall (Port Roberts) (Thieving)",
    locs = locs("loc.port_roberts_market_stall_fur"),
    mainTable = rsPlayerWeightedTable(total = 8) {
        name("Fur Stall (Port Roberts) (Thieving)")
        7 weight "obj.fur" count 1
        1 weight "obj.grey_wolf_fur" count 1
    },
)

@field:RegisterDropTable
@JvmField
public val portRobertsFishStallDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Fish Stall (Port Roberts) (Thieving)",
    locs = locs("loc.port_roberts_market_stall_fish"),
    mainTable = rsPlayerWeightedTable(total = 256) {
        name("Fish Stall (Port Roberts) (Thieving)")
        170 weight "obj.raw_salmon" count 1
        62 weight "obj.raw_tuna" count 1
        12 weight "obj.raw_lobster" count 1
        7 weight "obj.raw_swordtip_squid" count 1
        4 weight "obj.raw_giant_krill" count 1
        1 weight "obj.raw_haddock" count 1
    },
)

@field:RegisterDropTable
@JvmField
public val portRobertsSilverStallDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Silver Stall (Port Roberts) (Thieving)",
    locs = locs("loc.port_roberts_market_stall_silver"),
    mainTable = rsPlayerWeightedTable(total = 10) {
        name("Silver Stall (Port Roberts) (Thieving)")
        6 weight "obj.silver_ore" count 1
        3 weight "obj.silver_bar" count 1
        1 weight "obj.tiara" count 1
    },
)

@field:RegisterDropTable
@JvmField
public val portRobertsGemStallDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Gem Stall (Port Roberts) (Thieving)",
    locs = locs("loc.port_roberts_market_stall_gems"),
    mainTable = rsPlayerWeightedTable(total = 384) {
        name("Gem Stall (Port Roberts) (Thieving)")
        210 weight "obj.uncut_sapphire" count 1
        105 weight "obj.sapphire" count 1
        34 weight "obj.uncut_emerald" count 1
        17 weight "obj.emerald" count 1
        10 weight "obj.uncut_ruby" count 1
        5 weight "obj.ruby" count 1
        2 weight "obj.uncut_diamond" count 1
        1 weight "obj.diamond" count 1
    },
)

@field:RegisterDropTable
@JvmField
public val portRobertsOreStallDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Ore Stall (Port Roberts) (Thieving)",
    locs = locs("loc.port_roberts_market_stall_ore"),
    mainTable = rsPlayerWeightedTable(total = 75) {
        name("Ore Stall (Port Roberts) (Thieving)")
        25 weight "obj.iron_ore" count 1
        15 weight "obj.coal" count 1
        10 weight "obj.silver_ore" count 1
        10 weight "obj.gold_ore" count 1
        10 weight "obj.mithril_ore" count 1
        4 weight "obj.adamantite_ore" count 1
        1 weight "obj.runite_ore" count 1
    },
)

@field:RegisterDropTable
@JvmField
public val portRobertsCannonballStallDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Cannonball Stall (Thieving)",
    locs = locs("loc.port_roberts_market_stall_cball"),
    mainTable = rsPlayerWeightedTable(total = 256) {
        name("Cannonball Stall (Thieving)")
        79 weight "obj.bronze_cannonball" count 1
        64 weight "obj.iron_cannonball" count 1
        56 weight "obj.mcannonball" count 1
        24 weight "obj.mithril_cannonball" count 1
        24 weight "obj.adamant_cannonball" count 1
        8 weight "obj.rune_cannonball" count 1
        1 weight "obj.dragon_cannonball" count 1
    },
)
