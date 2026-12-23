package org.rsmod.content.skills.farming.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.PluginPack
import dev.openrune.rscm.RSCM.asRSCM
import org.rsmod.map.CoordGrid

class FarmingGuildPack : PluginPack() {
    override fun dbTables(): List<DBTable> = listOf(guild())

    private fun guild() = dbTable("dbtable.farming_guild", serverOnly = true) {
        column("gates", 0, VarType.INT, VarType.COORDGRID, VarType.COORDGRID, VarType.STRING, VarType.INT)
        column("entrance", 1, VarType.LOC, VarType.LOC, VarType.COORDGRID, VarType.COORDGRID, VarType.INT)
        column("bounds", 2, VarType.COORDGRID, VarType.COORDGRID)
        row("dbrow.farming_guild") {
            column(0,
                1, CoordGrid(1248, 3723, 0).packed, CoordGrid(1249, 3723, 0).packed, "NORTH", 45,
                2, CoordGrid(1244, 3729, 0).packed, CoordGrid(1244, 3730, 0).packed, "WEST", 65,
                3, CoordGrid(1248, 3745, 0).packed, CoordGrid(1249, 3745, 0).packed, "NORTH", 85,
            )
            column(1,
                "loc.kebos_farming_guild_door_left_closed".asRSCM(),
                "loc.kebos_farming_guild_door_left_open".asRSCM(),
                CoordGrid(1248, 3723, 0).packed, CoordGrid(1248, 3722, 0).packed, 0,
                "loc.kebos_farming_guild_door_right_closed".asRSCM(),
                "loc.kebos_farming_guild_door_right_open".asRSCM(),
                CoordGrid(1249, 3723, 0).packed, CoordGrid(1249, 3722, 0).packed, 2,
            )
            column(2, CoordGrid(1220, 3723, 0).packed, CoordGrid(1277, 3765, 0).packed)
        }
    }
}
