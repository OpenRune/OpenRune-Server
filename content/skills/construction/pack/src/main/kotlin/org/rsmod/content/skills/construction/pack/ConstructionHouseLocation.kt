package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * What the estate agent charges to move a house, and the order the areas appear in his list.
 *
 * [LOCATION_ID] is the value `varbit.poh_house_location` holds and the key into
 * `enum.poh_house_locations`, which is where the names come from — the ids are 1-based and have
 * gaps, so they cannot be inferred from the list position. Only the price and the ordering are
 * ours; the cache carries neither.
 */
object ConstructionHouseLocation {
    const val LOCATION_ID = 0
    const val COST = 1
    const val MENU_ORDER = 2

    fun table() = dbTable("dbtable.construction_house_location", serverOnly = true) {
        column("location_id", LOCATION_ID, VarType.INT)
        column("cost", COST, VarType.INT)
        column("menu_order", MENU_ORDER, VarType.INT)

        fun area(name: String, id: Int, cost: Int, order: Int) {
            row("dbrow.construction_house_location_$name") {
                column(LOCATION_ID, id)
                column(COST, cost)
                column(MENU_ORDER, order)
            }
        }

        area("rimmington", 1, 5_000, 0)
        area("taverley", 2, 5_000, 1)
        area("pollnivneach", 3, 7_500, 2)
        area("hosidius", 8, 8_750, 3)
        area("rellekka", 4, 10_000, 4)
        area("aldarin", 13, 12_500, 5)
        area("brimhaven", 5, 15_000, 6)
        area("yanille", 6, 25_000, 7)
        area("prifddinas", 9, 50_000, 8)
    }
}
