package org.rsmod.content.skills.sailing.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.DBTableBuilder
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * The hazardous waters by 8x8 zone, from each hazard's decor locs in the cache map (level 0), closed
 * over one-zone gaps. The Barracuda Trials' courses are left out, but not the Storm Tempor storm.
 */
object SeaHazardsTable {
    const val HAZARD = 0
    const val ZONE_Z = 1
    const val ZONE_X = 2

    private const val FIRST_ROW = 58100

    fun zones(): DBTable =
        dbTable("dbtable.sailing_hazard_zone", serverOnly = true) {
            column("hazard", HAZARD, VarType.STRING)
            column("zone_z", ZONE_Z, VarType.INT)
            column("zone_x", ZONE_X, VarType.INT)

            with(SeaHazardRows(this, FIRST_ROW)) {
                crystalFlecked()
                eternalCold()
                fetid()
                icy()
                jaggedReefs()
                profane()
                scalding()
                stormy()
                sunbaked()
                tangledKelp()
            }
        }
}

internal class SeaHazardRows(private val table: DBTableBuilder, private var nextRow: Int) {
    /** The zones of [hazard] at zone [z]: the first and last zone x of each run. */
    fun zones(hazard: String, z: Int, vararg x: Int) {
        table.row(nextRow++) {
            column(SeaHazardsTable.HAZARD, hazard)
            column(SeaHazardsTable.ZONE_Z, z)
            column(SeaHazardsTable.ZONE_X, *x.toTypedArray())
        }
    }
}
