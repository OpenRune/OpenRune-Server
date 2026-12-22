package org.rsmod.content.drops.tables.monsters

import dtx.rs.RSDropTable
import dtx.rs.RSWeightedTable
import dtx.rs.npcs
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.ringNothing
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.shouldDropLootingBag
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

private val UNARMED_MONEY = listOf(16 to 15, 12 to 28, 12 to 5, 4 to 62, 3 to 42, 1 to 1)

private fun Npc.isOnKaramja(): Boolean = spawnCoords.x in 2740..2965 && spawnCoords.z in 2880..3188

internal val hobgoblinUnarmedMainTable: RSWeightedTable<Player, DropRollItem> =
    rsPlayerWeightedTable {
        name("Hobgoblin Unarmed")
        3 weight "obj.bronze_spear" count 1
        3 weight "obj.iron_sword" count 1
        3 weight "obj.steel_dagger" count 1
        2 weight "obj.iron_spear" count 1
        2 weight "obj.steel_spear" count 1
        1 weight "obj.steel_longsword" count 1
        3 weight "obj.lawrune" count 2
        2 weight "obj.waterrune" count 2
        2 weight "obj.firerune" count 7
        2 weight "obj.bodyrune" count 6
        2 weight "obj.chaosrune" count 3
        2 weight "obj.naturerune" count 4
        1 weight "obj.cosmicrune" count 2
        for ((rolls, amount) in UNARMED_MONEY) {
            rolls weight "obj.coins" count amount killCondition { _, npc, _ -> !npc.isOnKaramja() }
            rolls weight "obj.village_trade_sticks" count amount killCondition { _, npc, _ ->
                npc.isOnKaramja()
            }
        }
        22 weight "obj.limpwurt_root" count 1
        2 weight "obj.goblin_armour" count 1
        1 weight ringNothing()

        7 weight SharedDropTables.herb
        2 weight SharedDropTables.gem
        18 weight SharedDropTables.seed
    }

@field:RegisterDropTable
@JvmField
public val hobgoblinDropTableUnarmed: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Hobgoblin Unarmed",
    npcs = npcs(
        "npc.hobgoblin_unarmed",
        "npc.rimmington_hobgoblin_unarmed_1",
        "npc.rimmington_hobgoblin_unarmed_2",
        "npc.rimmington_hobgoblin_unarmed_3",
    ),
    mainTable = hobgoblinUnarmedMainTable,
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 5 weight "obj.looting_bag" count 1 condition { player ->
            player.shouldDropLootingBag()
        }
        1 outOf 5000 weight "obj.champions_challenge_hobgoblin" count 1
        1 outOf 70 chance clue(ClueTier.Beginner)
    },
)

@field:RegisterDropTable
@JvmField
public val hobgoblinDropTableArmed: RSDropTable<Player, DropRollItem> = RSDropTable(
    tableIdentifier = "Hobgoblin Armed",
    npcs = npcs(
        "npc.godwars_ancient_hobgoblin",
        "npc.hobgoblin_armed",
        "npc.rimmington_hobgoblin_armed_1",
    ),
    mainTable = rsPlayerWeightedTable(total = 128) {
        name("Hobgoblin Armed")
        3 weight "obj.iron_sword" count 1
        3 weight "obj.steel_dagger" count 1
        1 weight "obj.steel_longsword" count 1
        3 weight "obj.lawrune" count 2
        2 weight "obj.waterrune" count 2
        2 weight "obj.firerune" count 7
        2 weight "obj.bodyrune" count 6
        2 weight "obj.chaosrune" count 3
        2 weight "obj.naturerune" count 4
        1 weight "obj.cosmicrune" count 2
        1 weight "obj.iron_javelin" count 5
        34 weight "obj.coins" count 15
        12 weight "obj.coins" count 5
        4 weight "obj.coins" count 28
        4 weight "obj.coins" count 62
        3 weight "obj.coins" count 42
        4 weight "obj.coins" count 1
        21 weight "obj.limpwurt_root" count 1
        2 weight "obj.goblin_armour" count 1
        1 weight ringNothing()

        7 weight SharedDropTables.herb
        2 weight SharedDropTables.gem
        12 weight SharedDropTables.uncommonSeed
    },
    tertiaries = rsPlayerTertiaryTable {
        1 outOf 5000 weight "obj.champions_challenge_hobgoblin" count 1
    },
)
