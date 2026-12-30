package org.rsmod.content.skills.hunter

import dtx.rs.RSWeightedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.game.entity.Player

internal object BirdHouseDropTables {
    val nest: RSWeightedTable<Player, DropRollItem> = nestTable(emptyNests = 65)

    val nestStrungRabbitFoot: RSWeightedTable<Player, DropRollItem> = nestTable(emptyNests = 60)

    val feathers: RSWeightedTable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 4) {
            name("Bird house feathers")
            1 weight "obj.feather" count 30
            1 weight "obj.feather" count 40
            1 weight "obj.feather" count 50
            1 weight "obj.feather" count 60
        }

    private fun nestTable(emptyNests: Int): RSWeightedTable<Player, DropRollItem> =
        rsPlayerWeightedTable(total = 35 + emptyNests) {
            name("Bird house nests")
            32 weight "obj.bird_nest_ring" count 1
            1 weight "obj.bird_nest_egg_red" count 1
            1 weight "obj.bird_nest_egg_green" count 1
            1 weight "obj.bird_nest_egg_blue" count 1
            emptyNests weight "obj.bird_nest_empty" count 1
        }
}
