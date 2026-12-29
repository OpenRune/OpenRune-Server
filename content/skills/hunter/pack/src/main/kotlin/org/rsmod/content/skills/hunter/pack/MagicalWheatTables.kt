package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import org.rsmod.map.CoordGrid

object MagicalWheatTables {
    private const val LOW = 0
    private const val HIGH = 1
    private const val TICKS = 2
    private const val XP = 3
    private const val SEQ = 4
    private const val MESSAGE = 5

    private const val SURROUND = 0
    private const val GROWN = 1
    private const val WILTED = 2

    fun push() =
        dbTable("dbtable.hunter_wheat_push", serverOnly = true) {
            column("low", LOW, VarType.INT)
            column("high", HIGH, VarType.INT)
            column("ticks", TICKS, VarType.INT)
            column("xp", XP, VarType.INT)
            column("seq", SEQ, VarType.SEQ)
            column("message", MESSAGE, VarType.STRING)

            // UNVERIFIED: the lines and animations of the three on a normal world (Leagues captures only)
            row("dbrow.hunter_wheat_push_efficient") {
                column(LOW, 0)
                column(HIGH, 100)
                column(TICKS, 5)
                column(XP, 4)
                columnRSCM(SEQ, "seq.ii_human_walk_thru_wheat_fast")
                column(MESSAGE, "You use your strength to push through the wheat in the most efficient fashion.")
            }
            row("dbrow.hunter_wheat_push_normal") {
                column(LOW, 10)
                column(HIGH, 256)
                column(TICKS, 7)
                column(XP, 2)
                columnRSCM(SEQ, "seq.ii_human_walk_thru_wheat_mid_speed")
                column(MESSAGE, "You use your strength to push through the wheat.")
            }
            row("dbrow.hunter_wheat_push_hard") {
                column(LOW, 256)
                column(HIGH, 256)
                column(TICKS, 9)
                column(XP, 0)
                columnRSCM(SEQ, "seq.ii_human_walk_thru_wheat_slowly")
                column(MESSAGE, "You push through the wheat. It's hard work, though.")
            }
        }

    fun shifts() =
        dbTable("dbtable.hunter_wheat_shifts", serverOnly = true) {
            column("surround", SURROUND, VarType.LOC)
            column("grown", GROWN, VarType.COORDGRID, VarType.COORDGRID)
            column("wilted", WILTED, VarType.COORDGRID, VarType.COORDGRID)

            // UNVERIFIED: the stretches and their order on a normal world (Leagues capture only)
            row("dbrow.hunter_wheat_shifts_rings") {
                columnRSCM(SURROUND, "loc.ii_maze_wheat_surround_gate")
                column(
                    GROWN,
                    horizontal(2595, 4308) + vertical(2580, 4325) + horizontal(2586, 4334) + vertical(2577, 4327) +
                        horizontal(2586, 4302) + vertical(2609, 4309) + horizontal(2601, 4340) + vertical(2612, 4323) +
                        horizontal(2583, 4296) + vertical(2615, 4314) + horizontal(2600, 4293) + vertical(2618, 4304),
                )
                column(
                    WILTED,
                    horizontal(2596, 4331) + vertical(2603, 4313) + horizontal(2599, 4305) + vertical(2606, 4328) +
                        horizontal(2581, 4337) + vertical(2574, 4310) + horizontal(2590, 4299) + vertical(2571, 4315) +
                        horizontal(2595, 4343) + vertical(2568, 4329) + horizontal(2582, 4346) + vertical(2565, 4310),
                )
            }
            row("dbrow.hunter_wheat_shifts_passages") {
                columnRSCM(SURROUND, "loc.ii_maze_wheat_surround_block")
                column(
                    GROWN,
                    vertical(2594, 4329) + vertical(2585, 4309) + vertical(2601, 4332) + vertical(2602, 4306) +
                        vertical(2584, 4335) + vertical(2603, 4303) + vertical(2576, 4338),
                )
                column(
                    WILTED,
                    vertical(2584, 4329) + vertical(2598, 4309) + vertical(2582, 4332) + vertical(2587, 4306) +
                        vertical(2598, 4335) + vertical(2583, 4303) + vertical(2604, 4338),
                )
            }
        }

    private fun horizontal(x: Int, z: Int) = listOf(CoordGrid(x, z, 0).packed, CoordGrid(x + 1, z, 0).packed)

    private fun vertical(x: Int, z: Int) = listOf(CoordGrid(x, z + 1, 0).packed, CoordGrid(x, z, 0).packed)
}
