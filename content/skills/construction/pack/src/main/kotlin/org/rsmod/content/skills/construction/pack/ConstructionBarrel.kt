package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionBarrel {
    const val BARREL = 0
    const val ALE = 1
    const val POUR_ANIM = 2

    fun table() = dbTable("dbtable.construction_barrel", serverOnly = true) {
        column("barrel", BARREL, VarType.LOC)
        column("ale", ALE, VarType.OBJ)
        column("pour_anim", POUR_ANIM, VarType.SEQ)

        row("dbrow.construction_barrel_beer") {
            columnRSCM(BARREL, "loc.poh_barrel_1")
            columnRSCM(ALE, "obj.beer")
            columnRSCM(POUR_ANIM, "seq.poh_barrel_use2_beer")
        }

        row("dbrow.construction_barrel_cider") {
            columnRSCM(BARREL, "loc.poh_barrel_2")
            columnRSCM(ALE, "obj.cider")
            columnRSCM(POUR_ANIM, "seq.poh_barrel_use2_cider")
        }

        row("dbrow.construction_barrel_asgarnian_ale") {
            columnRSCM(BARREL, "loc.poh_barrel_3")
            columnRSCM(ALE, "obj.asgarnian_ale")
            columnRSCM(POUR_ANIM, "seq.poh_barrel_use2_asgarnian_ale")
        }

        row("dbrow.construction_barrel_greenmans_ale") {
            columnRSCM(BARREL, "loc.poh_barrel_4")
            columnRSCM(ALE, "obj.greenmans_ale")
            columnRSCM(POUR_ANIM, "seq.poh_barrel_use2_greenmans_ale")
        }

        row("dbrow.construction_barrel_dragon_bitter") {
            columnRSCM(BARREL, "loc.poh_barrel_5")
            columnRSCM(ALE, "obj.dragon_bitter")
            columnRSCM(POUR_ANIM, "seq.poh_barrel_use2_dragon_bitter")
        }

        row("dbrow.construction_barrel_chefs_delight") {
            columnRSCM(BARREL, "loc.poh_barrel_6")
            columnRSCM(ALE, "obj.chefs_delight")
            columnRSCM(POUR_ANIM, "seq.poh_barrel_use2_moonlight_mead")
        }
    }
}
