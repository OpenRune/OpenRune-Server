package org.rsmod.content.drops.tables.thieving

import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val winterGardenHerbsDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Herbs, Winter Garden",
    locs = locs("loc.osman_herb_patch_winter"),
    mainTable = rsPlayerWeightedTable(total = 54) {
        name("Herbs, Winter Garden")
        16 weight "obj.guam_leaf" count 1
        14 weight "obj.marentill" count 1
        13 weight "obj.tarromin" count 1
        11 weight "obj.harralander" count 1
    },
)

@field:RegisterDropTable
@JvmField
public val springGardenHerbsDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Herbs, Spring Garden",
    locs = locs("loc.osman_herb_patch_spring"),
    mainTable = rsPlayerWeightedTable(total = 75) {
        name("Herbs, Spring Garden")
        16 weight "obj.guam_leaf" count 1
        14 weight "obj.marentill" count 1
        13 weight "obj.tarromin" count 1
        12 weight "obj.harralander" count 1
        11 weight "obj.irit_leaf" count 1
        9 weight "obj.avantoe" count 1
    },
)

@field:RegisterDropTable
@JvmField
public val autumnGardenHerbsDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Herbs, Autumn Garden",
    locs = locs("loc.osman_herb_patch_autumn"),
    mainTable = rsPlayerWeightedTable(total = 99) {
        name("Herbs, Autumn Garden")
        16 weight "obj.guam_leaf" count 1
        14 weight "obj.marentill" count 1
        13 weight "obj.tarromin" count 1
        12 weight "obj.harralander" count 1
        11 weight "obj.irit_leaf" count 1
        10 weight "obj.avantoe" count 1
        9 weight "obj.ranarr_weed" count 1
        8 weight "obj.kwuarm" count 1
        6 weight "obj.cadantine" count 1
    },
)

@field:RegisterDropTable
@JvmField
public val summerGardenHerbsDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Herbs, Summer Garden",
    locs = locs("loc.osman_herb_patch_summer"),
    mainTable = rsPlayerWeightedTable(total = 111) {
        name("Herbs, Summer Garden")
        16 weight "obj.guam_leaf" count 1
        14 weight "obj.marentill" count 1
        13 weight "obj.tarromin" count 1
        12 weight "obj.harralander" count 1
        11 weight "obj.irit_leaf" count 1
        10 weight "obj.avantoe" count 1
        9 weight "obj.ranarr_weed" count 1
        8 weight "obj.kwuarm" count 1
        7 weight "obj.cadantine" count 1
        6 weight "obj.lantadyme" count 1
        5 weight "obj.dwarf_weed" count 1
    },
)
