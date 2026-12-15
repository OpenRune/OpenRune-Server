package org.rsmod.content.bosses.giantmole.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.columnCoord
import org.rsmod.map.CoordGrid

object GiantMoleTable {
    const val COORDS = 0
    const val OBJECT = 0

    fun hills(): DBTable =
        dbTable("dbtable.giant_mole_hills", serverOnly = true) {
            column("coords", COORDS, VarType.COORDGRID)

            row("dbrow.giant_mole_hill_2984_3387") { columnCoord(COORDS, CoordGrid(2984, 3387)) }
            row("dbrow.giant_mole_hill_2987_3387") { columnCoord(COORDS, CoordGrid(2987, 3387)) }
            row("dbrow.giant_mole_hill_2999_3375") { columnCoord(COORDS, CoordGrid(2999, 3375)) }
            row("dbrow.giant_mole_hill_2996_3377") { columnCoord(COORDS, CoordGrid(2996, 3377)) }
            row("dbrow.giant_mole_hill_3005_3376") { columnCoord(COORDS, CoordGrid(3005, 3376)) }
            row("dbrow.giant_mole_hill_2989_3378") { columnCoord(COORDS, CoordGrid(2989, 3378)) }
        }

    fun burrowPoints(): DBTable =
        dbTable("dbtable.giant_mole_burrow_points", serverOnly = true) {
            column("coords", COORDS, VarType.COORDGRID)

            row("dbrow.giant_mole_burrow_1739_5220") { columnCoord(COORDS, CoordGrid(1739, 5220)) }
            row("dbrow.giant_mole_burrow_1775_5232") { columnCoord(COORDS, CoordGrid(1775, 5232)) }
            row("dbrow.giant_mole_burrow_1737_5208") { columnCoord(COORDS, CoordGrid(1737, 5208)) }
            row("dbrow.giant_mole_burrow_1778_5207") { columnCoord(COORDS, CoordGrid(1778, 5207)) }
            row("dbrow.giant_mole_burrow_1753_5197") { columnCoord(COORDS, CoordGrid(1753, 5197)) }
            row("dbrow.giant_mole_burrow_1778_5187") { columnCoord(COORDS, CoordGrid(1778, 5187)) }
            row("dbrow.giant_mole_burrow_1741_5177") { columnCoord(COORDS, CoordGrid(1741, 5177)) }
            row("dbrow.giant_mole_burrow_1758_5179") { columnCoord(COORDS, CoordGrid(1758, 5179)) }
            row("dbrow.giant_mole_burrow_1746_5170") { columnCoord(COORDS, CoordGrid(1746, 5170)) }
            row("dbrow.giant_mole_burrow_1775_5173") { columnCoord(COORDS, CoordGrid(1775, 5173)) }
            row("dbrow.giant_mole_burrow_1778_5164") { columnCoord(COORDS, CoordGrid(1778, 5164)) }
            row("dbrow.giant_mole_burrow_1760_5163") { columnCoord(COORDS, CoordGrid(1760, 5163)) }
            row("dbrow.giant_mole_burrow_1753_5150") { columnCoord(COORDS, CoordGrid(1753, 5150)) }
        }

    fun extraLightSources(): DBTable =
        dbTable("dbtable.giant_mole_extra_light_sources", serverOnly = true) {
            column("obj", OBJECT, VarType.OBJ)

            row("dbrow.giant_mole_light_skillcape_firemaking") {
                columnRSCM(OBJECT, "obj.skillcape_firemaking")
            }
            row("dbrow.giant_mole_light_skillcape_firemaking_trimmed") {
                columnRSCM(OBJECT, "obj.skillcape_firemaking_trimmed")
            }
            row("dbrow.giant_mole_light_skillcape_max") {
                columnRSCM(OBJECT, "obj.skillcape_max")
            }
            row("dbrow.giant_mole_light_jar_of_light") {
                columnRSCM(OBJECT, "obj.jar_of_light")
            }
            row("dbrow.giant_mole_light_abyssal_lantern") {
                columnRSCM(OBJECT, "obj.abyssal_lantern")
            }
        }
}
