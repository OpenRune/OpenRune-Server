package org.rsmod.content.areas.misc.abyss.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.columnCoord
import org.rsmod.map.CoordGrid

/**
 * The twelve ways into the inner ring. `outside` and `inside` are the tiles in front of and behind
 * one, `arrival` is where the Mage of Zamorak sends a player while that entrance is blocked.
 *
 * Both tiles of the north-north-west entrance, the inside of the east one and the arrivals of the
 * south-south-west and east-south-east ones are recorded; the inside of the north one comes from
 * the Shortest Path plugin.
 * UNVERIFIED: every other inside and arrival tile is read off the collision map.
 */
object AbyssEntrancesTable {
    const val LOC = 0
    const val LAYOUT = 1
    const val OUTSIDE = 2
    const val INSIDE = 3
    const val ARRIVAL = 4

    fun entrances() =
        dbTable("dbtable.abyss_entrance", serverOnly = true) {
            column("loc", LOC, VarType.LOC)
            column("blocked_layout", LAYOUT, VarType.INT)
            column("outside", OUTSIDE, VarType.COORDGRID)
            column("inside", INSIDE, VarType.COORDGRID)
            column("arrival", ARRIVAL, VarType.COORDGRID)

            fun entrance(
                row: String,
                loc: String,
                layout: Int,
                outside: CoordGrid,
                inside: CoordGrid,
                arrival: CoordGrid,
            ) {
                row(row) {
                    columnRSCM(LOC, loc)
                    column(LAYOUT, layout)
                    columnCoord(OUTSIDE, outside)
                    columnCoord(INSIDE, inside)
                    columnCoord(ARRIVAL, arrival)
                }
            }

            entrance(
                "dbrow.abyss_entrance_south", "loc.rcu_outer_multi1", 0,
                CoordGrid(3042, 4810), CoordGrid(3041, 4819), CoordGrid(3042, 4809),
            )
            entrance(
                "dbrow.abyss_entrance_south_south_west", "loc.rcu_outer_multi2", 1,
                CoordGrid(3027, 4812), CoordGrid(3030, 4821), CoordGrid(3027, 4809),
            )
            entrance(
                "dbrow.abyss_entrance_west_south_west", "loc.rcu_outer_multi3", 2,
                CoordGrid(3017, 4822), CoordGrid(3027, 4826), CoordGrid(3016, 4824),
            )
            entrance(
                "dbrow.abyss_entrance_west", "loc.rcu_outer_multi4", 3,
                CoordGrid(3017, 4834), CoordGrid(3026, 4834), CoordGrid(3015, 4834),
            )
            entrance(
                "dbrow.abyss_entrance_west_north_west", "loc.rcu_outer_multi5", 4,
                CoordGrid(3020, 4843), CoordGrid(3028, 4841), CoordGrid(3018, 4844),
            )
            entrance(
                "dbrow.abyss_entrance_north_north_west", "loc.rcu_outer_multi6", 5,
                CoordGrid(3029, 4851), CoordGrid(3032, 4844), CoordGrid(3029, 4854),
            )
            entrance(
                "dbrow.abyss_entrance_north", "loc.rcu_outer_multi7", 6,
                CoordGrid(3039, 4855), CoordGrid(3039, 4844), CoordGrid(3039, 4856),
            )
            entrance(
                "dbrow.abyss_entrance_north_north_east", "loc.rcu_outer_multi8", 7,
                CoordGrid(3050, 4851), CoordGrid(3047, 4843), CoordGrid(3052, 4854),
            )
            entrance(
                "dbrow.abyss_entrance_east_north_east", "loc.rcu_outer_multi9", 8,
                CoordGrid(3060, 4840), CoordGrid(3051, 4839), CoordGrid(3062, 4841),
            )
            entrance(
                "dbrow.abyss_entrance_east", "loc.rcu_outer_multi10", 9,
                CoordGrid(3062, 4831), CoordGrid(3052, 4831), CoordGrid(3063, 4832),
            )
            entrance(
                "dbrow.abyss_entrance_east_south_east", "loc.rcu_outer_multi11", 10,
                CoordGrid(3059, 4822), CoordGrid(3050, 4823), CoordGrid(3062, 4823),
            )
            entrance(
                "dbrow.abyss_entrance_south_south_east", "loc.rcu_outer_multi12", 11,
                CoordGrid(3050, 4812), CoordGrid(3047, 4820), CoordGrid(3052, 4810),
            )
        }
}
