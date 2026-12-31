package org.rsmod.content.drops.tables.thieving

import dtx.rs.RSDropTable
import dtx.rs.locs
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val stealingValuablesDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Stealing valuables",
    locs =
        locs(
            "loc.varlamore_thieving_house_chest04",
            "loc.varlamore_thieving_house_wardrobe02",
            "loc.varlamore_thieving_house_jewellery_case01",
        ),
    mainTable = rsPlayerWeightedTable(total = 6250) {
        name("Stealing valuables")
        12 weight "obj.varlamore_bone_statuette01" count 1
        12 weight "obj.varlamore_bone_statuette02" count 1
        12 weight "obj.varlamore_bone_statuette03" count 1
        10 weight "obj.gold_necklace" count 1
        10 weight "obj.strung_gold_amulet" count 1
        10 weight "obj.gold_ring" count 1
        10 weight "obj.strung_emerald_amulet" count 1
        10 weight "obj.strung_sapphire_amulet" count 1
        9 weight "obj.emerald_necklace" count 1
        9 weight "obj.sapphire_necklace" count 1
        5 weight "obj.strung_ruby_amulet" count 1
        5 weight "obj.ruby_necklace" count 1
        3 weight "obj.strung_diamond_amulet" count 1
        2 weight "obj.ruby_ring" count 1
        2 weight "obj.emerald_ring" count 1
        2 weight "obj.sapphire_ring" count 1
        1 weight "obj.diamond_ring" count 1
        1 weight "obj.diamond_necklace" count 1
        6125 weight nothing()
    },
)
