package org.rsmod.content.bosses.grotesqueguardians

import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid

internal object DuskForms {
    const val SHIELDED = "npc.gargboss_dusk_phase1_defensive"
    const val EXPOSED = "npc.gargboss_dusk_phase2_attacking"
    const val FLYING = "npc.gargboss_dusk_phase1_flytransition"
    const val SHIELDED_AGAIN = "npc.gargboss_dusk_phase3_defensive"
    const val ABSORBING = "npc.gargboss_dusk_phase3_transition"
    const val RISING = "npc.gargboss_dusk_phase4_spawn"
    const val ENRAGED = "npc.gargboss_dusk_phase4"
    const val DYING = "npc.gargboss_dusk_death"

    val ALL =
        listOf(SHIELDED, EXPOSED, FLYING, SHIELDED_AGAIN, ABSORBING, RISING, ENRAGED, DYING)
}

internal object DawnForms {
    const val AIRBORNE = "npc.gargboss_dawn_phase1"
    const val LEAVING = "npc.gargboss_dawn_phase1_transition"
    const val AIRBORNE_AGAIN = "npc.gargboss_dawn_phase3"
    const val DYING = "npc.gargboss_dawn_death"

    val ALL = listOf(AIRBORNE, LEAVING, AIRBORNE_AGAIN, DYING)
}

internal object DuskPhases {
    const val SHIELDED = "shielded"
    const val EXPOSED = "exposed"
    const val FLYING = "flying"
    const val SHIELDED_AGAIN = "shielded_again"
    const val ABSORBING = "absorbing"
    const val RISING = "rising"
    const val ENRAGED = "enraged"
}

internal object DawnPhases {
    const val AIRBORNE = "airborne"
    const val LEAVING = "leaving"
    const val AIRBORNE_AGAIN = "airborne_again"
}

internal val Npc.isDusk: Boolean
    get() = DuskForms.ALL.any(::isVisType)

internal val Npc.isDawn: Boolean
    get() = DawnForms.ALL.any(::isVisType)

/** How many tiles [tile] is away from the npc's body; zero underneath it. */
internal fun Npc.edgeDistanceTo(tile: CoordGrid): Int {
    val dx = maxOf(coords.x - tile.x, tile.x - (coords.x + size - 1), 0)
    val dz = maxOf(coords.z - tile.z, tile.z - (coords.z + size - 1), 0)
    return maxOf(dx, dz)
}
