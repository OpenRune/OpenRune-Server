package org.rsmod.api.combat

import dev.openrune.types.StatType

/** The stat-draining spells that wizards cast in between their damaging ones. */
internal enum class NpcCurse(
    val stat: String,
    val castAnim: String,
    val launch: String,
    val travel: String,
    val projectile: String,
    val impact: String,
    val castSound: String,
    val hitSound: String,
) {
    Confuse(
        stat = "stat.attack",
        castAnim = "seq.human_castconfuse_walkmerge",
        launch = "spotanim.confuse_casting",
        travel = "spotanim.confuse_travel",
        projectile = "projanim.npc_confuse",
        impact = "spotanim.confuse_impact",
        castSound = "synth.confuse_cast_and_fire",
        hitSound = "synth.confuse_hit",
    ),
    Weaken(
        stat = "stat.strength",
        castAnim = "seq.human_castweaken_walkmerge",
        launch = "spotanim.weaken_casting",
        travel = "spotanim.weaken_travel",
        projectile = "projanim.npc_weaken",
        impact = "spotanim.weaken_impact",
        castSound = "synth.weaken_cast_and_fire",
        hitSound = "synth.weaken_hit",
    ),
    ;

    companion object {
        fun forStat(stat: StatType): NpcCurse? = entries.firstOrNull { it.stat == stat.gameval }
    }
}
