package dev.openrune.tables

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object NpcCursesTable {

    const val STAT = 0
    const val CAST_SEQ = 1
    const val LAUNCH = 2
    const val TRAVEL = 3
    const val PROJECTILE = 4
    const val IMPACT = 5
    const val CAST_SYNTH = 6
    const val HIT_SYNTH = 7

    fun npcCurses() =
        dbTable("dbtable.npc_curses", serverOnly = true) {
            column("stat", STAT, VarType.STAT)
            column("cast_seq", CAST_SEQ, VarType.SEQ)
            column("launch", LAUNCH, VarType.STRING)
            column("travel", TRAVEL, VarType.STRING)
            column("projectile", PROJECTILE, VarType.STRING)
            column("impact", IMPACT, VarType.STRING)
            column("cast_synth", CAST_SYNTH, VarType.STRING)
            column("hit_synth", HIT_SYNTH, VarType.STRING)

            row("dbrow.npc_curse_confuse") {
                columnRSCM(STAT, "stat.attack")
                columnRSCM(CAST_SEQ, "seq.human_castconfuse_walkmerge")
                column(LAUNCH, "spotanim.confuse_casting")
                column(TRAVEL, "spotanim.confuse_travel")
                column(PROJECTILE, "projanim.npc_confuse")
                column(IMPACT, "spotanim.confuse_impact")
                column(CAST_SYNTH, "synth.confuse_cast_and_fire")
                column(HIT_SYNTH, "synth.confuse_hit")
            }
            row("dbrow.npc_curse_weaken") {
                columnRSCM(STAT, "stat.strength")
                columnRSCM(CAST_SEQ, "seq.human_castweaken_walkmerge")
                column(LAUNCH, "spotanim.weaken_casting")
                column(TRAVEL, "spotanim.weaken_travel")
                column(PROJECTILE, "projanim.npc_weaken")
                column(IMPACT, "spotanim.weaken_impact")
                column(CAST_SYNTH, "synth.weaken_cast_and_fire")
                column(HIT_SYNTH, "synth.weaken_hit")
            }
        }
}
