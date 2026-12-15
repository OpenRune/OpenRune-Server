package org.rsmod.content.bosses.yama

import org.rsmod.api.bosses.dsl.lockMovement
import org.rsmod.api.bosses.dsl.sequence
import org.rsmod.api.bosses.dsl.setVarn
import org.rsmod.api.bosses.dsl.unlockMovement
import org.rsmod.api.bosses.spec.Effect

/**
 * In phases 1 and 2 the last style his target used sets his stance: after melee he chases to
 * melee range with -30 magic defence; after magic or ranged he stands still with +60. Phase 3
 * keeps him in the centre with raised defence bonuses. The values are offsets from `npc.yama`'s
 * cache bonuses.
 */
internal object YamaStance {
    private const val RANGED_STANCE_MAGIC = 90

    val melee: Effect = sequence(unlockMovement(), setVarn("varn.defence_magic_mod", 0))

    val ranged: Effect =
        sequence(lockMovement(), setVarn("varn.defence_magic_mod", RANGED_STANCE_MAGIC))

    val phaseThree: Effect =
        sequence(
            setVarn("varn.defence_stab_mod", 35),
            setVarn("varn.defence_slash_mod", 28),
            setVarn("varn.defence_crush_mod", 116),
            setVarn("varn.defence_magic_mod", 111),
            setVarn("varn.defence_light_mod", 116),
            setVarn("varn.defence_standard_mod", 77),
            setVarn("varn.defence_heavy_mod", 116),
        )
}
