package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object BirdHouseSpacesTable {
    const val LOC = 0
    const val TRANSMIT_VARP = 1
    const val SEEDED_VARP = 2
    const val SEEDS_VARP = 3

    fun birdHouseSpaces() =
        dbTable("dbtable.birdhouse_spaces", serverOnly = true) {
            column("loc", LOC, VarType.LOC)
            column("transmit_varp", TRANSMIT_VARP, VarType.VARP)
            column("seeded_varp", SEEDED_VARP, VarType.VARP)
            column("seeds_varp", SEEDS_VARP, VarType.VARP)

            row("dbrow.birdhouse_space_1") {
                columnRSCM(LOC, "loc.birdhouse_1")
                columnRSCM(TRANSMIT_VARP, "varp.birdhouse_transmit_a")
                columnRSCM(SEEDED_VARP, "varp.birdhouse_seeded_a")
                columnRSCM(SEEDS_VARP, "varp.birdhouse_seeds_a")
            }

            row("dbrow.birdhouse_space_2") {
                columnRSCM(LOC, "loc.birdhouse_2")
                columnRSCM(TRANSMIT_VARP, "varp.birdhouse_transmit_b")
                columnRSCM(SEEDED_VARP, "varp.birdhouse_seeded_b")
                columnRSCM(SEEDS_VARP, "varp.birdhouse_seeds_b")
            }

            row("dbrow.birdhouse_space_3") {
                columnRSCM(LOC, "loc.birdhouse_3")
                columnRSCM(TRANSMIT_VARP, "varp.birdhouse_transmit_c")
                columnRSCM(SEEDED_VARP, "varp.birdhouse_seeded_c")
                columnRSCM(SEEDS_VARP, "varp.birdhouse_seeds_c")
            }

            row("dbrow.birdhouse_space_4") {
                columnRSCM(LOC, "loc.birdhouse_4")
                columnRSCM(TRANSMIT_VARP, "varp.birdhouse_transmit_d")
                columnRSCM(SEEDED_VARP, "varp.birdhouse_seeded_d")
                columnRSCM(SEEDS_VARP, "varp.birdhouse_seeds_d")
            }
        }
}
