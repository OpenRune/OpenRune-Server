package org.rsmod.content.drops.tables.thieving

import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.rsPlayerPrerollTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val morUlRekGemStallDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Shop counter (gems) (Thieving)",
    locs = locs("loc.tzhaar_shopcounter_gem"),
    preRoll =
        rsPlayerPrerollTable {
            1 outOf 75_000 weight "obj.uncut_onyx" count 1
            1 outOf 150_000 weight "obj.onyx" count 1
        },
    mainTable = rsPlayerWeightedTable(total = 3000) {
        name("Shop counter (gems) (Thieving)")
        1000 weight "obj.uncut_sapphire" count 1
        600 weight "obj.uncut_emerald" count 1
        500 weight "obj.sapphire" count 1
        300 weight "obj.uncut_ruby" count 1
        300 weight "obj.emerald" count 1
        150 weight "obj.ruby" count 1
        98 weight "obj.uncut_diamond" count 1
        49 weight "obj.diamond" count 1
        2 weight "obj.uncut_dragonstone" count 1
        1 weight "obj.dragonstone" count 1
    },
)

@field:RegisterDropTable
@JvmField
public val morUlRekOreStallDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Shop counter (ore) (Thieving)",
    locs = locs("loc.tzhaar_shopcounter_ore"),
    mainTable = rsPlayerWeightedTable(total = 80) {
        name("Shop counter (ore) (Thieving)")
        25 weight "obj.iron_ore" count 1
        15 weight "obj.coal" count 1
        10 weight "obj.silver_ore" count 1
        10 weight "obj.gold_ore" count 1
        10 weight "obj.mithril_ore" count 1
        8 weight "obj.adamantite_ore" count 1
        2 weight "obj.runite_ore" count 1
    },
)
