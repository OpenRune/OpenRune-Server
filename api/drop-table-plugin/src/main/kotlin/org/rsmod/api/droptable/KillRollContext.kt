package org.rsmod.api.droptable

import dtx.core.ArgKey
import dtx.rs.brimstoneRarityDenominator
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.game.entity.Npc

public object KillRollContext {
    public val npc: ArgKey<Npc?> = ArgKey("killRollNpc", null)
    public val areaChecker: ArgKey<AreaChecker?> = ArgKey("killRollAreaChecker", null)

    /** The player is on a bounty for the npc that still wants parts. */
    public val activeBounty: ArgKey<Boolean> = ArgKey("killRollActiveBounty", false)

    /** The player's share of the damage dealt to the npc, from 0 to 1. */
    public val damageShare: ArgKey<Double> = ArgKey("killRollDamageShare", 1.0)
}

public fun brimstoneKeyRollDenominator(combatLevel: Int, konarTaskBonus: Boolean): Int =
    brimstoneRarityDenominator(combatLevel, konarTaskBonus)
