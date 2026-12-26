package org.rsmod.content.skills.sailing.seacombat

import jakarta.inject.Inject
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/**
 * Attack on a sea creature while manning a cannon aims the cannon at it instead of the player's
 * own attack: the cannon takes it as its target, or
 * says "I can't reach that!" when it's out of reach or on the other side. Without a cannon the
 * player's own attack goes on as normal.
 */
internal class SeaCannonAttackHook @Inject constructor(private val combat: SeaCombat) : NpcAttackValidateHook {
    override val stopsApproach: Boolean
        get() = true

    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult {
        if (!combat.manning(player) || combat.creatureOf(npc) == null) {
            return NpcAttackValidateResult.Pass
        }
        combat.target(player, npc)
        // The cannon has the target (or has said why not): the player's own attack stops quietly.
        return NpcAttackValidateResult.Deny("")
    }
}
