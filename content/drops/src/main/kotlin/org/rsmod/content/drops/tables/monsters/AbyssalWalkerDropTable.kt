package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.npcs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.nothing
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.isNextAbyssalPouch
import org.rsmod.game.entity.Player

@field:RegisterDropTable
@JvmField
public val abyssalWalkerDropTable: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Abyssal walker Drops",
    npcs = npcs("npc.abyssal_walker"),
    mainTable = rsPlayerWeightedTable(total = 256) {
        name("Abyssal walker Drops")
        5 weight "obj.air_talisman" count 1
        5 weight "obj.water_talisman" count 1
        5 weight "obj.earth_talisman" count 1
        5 weight "obj.fire_talisman" count 1
        5 weight "obj.mind_talisman" count 1
        5 weight "obj.body_talisman" count 1
        2 weight "obj.cosmic_talisman" count 1
        2 weight "obj.chaos_talisman" count 1
        2 weight "obj.nature_talisman" count 1
        1 weight "obj.elemental_talisman" count 1
        36 weight "obj.cert_blankrune_high" count 1
        34 weight "obj.blankrune_high" count 1
        4 weight "obj.cert_blankrune_high" count 5
        4 weight "obj.cert_blankrune_high" count 10
        4 weight "obj.cert_blankrune_high" count 15
        3 weight "obj.magic_emerald_necklace" count 1
        1 outOf 5 separate "obj.rcu_pouch_small" count 1 condition { player ->
            player.isNextAbyssalPouch("obj.rcu_pouch_small")
        }
        1 outOf 5 separate "obj.rcu_pouch_medium" count 1 condition { player ->
            player.isNextAbyssalPouch("obj.rcu_pouch_medium")
        }
        1 outOf 5 separate "obj.rcu_pouch_large" count 1 condition { player ->
            player.isNextAbyssalPouch("obj.rcu_pouch_large")
        }
        1 outOf 5 separate "obj.rcu_pouch_giant" count 1 condition { player ->
            player.isNextAbyssalPouch("obj.rcu_pouch_giant")
        }
        134 weight nothing()
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 40 weight "obj.arceuus_corpse_abyssal_initial" count 1
        1 outOf 243 chance clue(ClueTier.Medium)
    },
)
