package org.rsmod.content.skills.crafting.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object AncientRings {
    private const val OLD_RING = 0
    private const val OLD_ICON = 1
    private const val VESTIGE = 2
    private const val ICON = 3
    private const val RING = 4
    private const val BOSS_KILLS = 5

    fun rings(): DBTable =
        dbTable("dbtable.ancient_ring", serverOnly = true) {
            column("old_ring", OLD_RING, VarType.OBJ)
            column("old_icon", OLD_ICON, VarType.OBJ)
            column("vestige", VESTIGE, VarType.OBJ)
            column("icon", ICON, VarType.OBJ)
            column("ring", RING, VarType.OBJ)
            column("boss_kills", BOSS_KILLS, VarType.VARP)

            row("dbrow.ancient_ring_ultor") {
                columnRSCM(OLD_RING, "obj.berzerker_ring")
                columnRSCM(OLD_ICON, "obj.berserker_icon")
                columnRSCM(VESTIGE, "obj.ultor_vestige")
                columnRSCM(ICON, "obj.ultor_icon")
                columnRSCM(RING, "obj.ultor_ring")
                columnRSCM(BOSS_KILLS, "varp.total_vardorvis_kills")
            }
            row("dbrow.ancient_ring_venator") {
                columnRSCM(OLD_RING, "obj.ranger_ring")
                columnRSCM(OLD_ICON, "obj.archer_icon")
                columnRSCM(VESTIGE, "obj.venator_vestige")
                columnRSCM(ICON, "obj.venator_icon")
                columnRSCM(RING, "obj.venator_ring")
                columnRSCM(BOSS_KILLS, "varp.total_leviathan_kills")
            }
            row("dbrow.ancient_ring_bellator") {
                columnRSCM(OLD_RING, "obj.warrior_ring")
                columnRSCM(OLD_ICON, "obj.warrior_icon")
                columnRSCM(VESTIGE, "obj.bellator_vestige")
                columnRSCM(ICON, "obj.bellator_icon")
                columnRSCM(RING, "obj.bellator_ring")
                columnRSCM(BOSS_KILLS, "varp.total_whisperer_kills")
            }
            row("dbrow.ancient_ring_magus") {
                columnRSCM(OLD_RING, "obj.seer_ring")
                columnRSCM(OLD_ICON, "obj.seer_icon")
                columnRSCM(VESTIGE, "obj.magus_vestige")
                columnRSCM(ICON, "obj.magus_icon")
                columnRSCM(RING, "obj.magus_ring")
                columnRSCM(BOSS_KILLS, "varp.total_duke_sucellus_kills")
            }
        }
}
