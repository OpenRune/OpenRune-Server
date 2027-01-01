package org.rsmod.content.quest.area.kandarin.grandtree

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.npc.owner.isSpawnOwnedByOther
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/** Npcs the quest raises for one player can only be fought by that player. */
class GrandTreeAttackHook : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult =
        if (SUMMONED.any(npc::isType) && npc.isSpawnOwnedByOther(player)) {
            // UNVERIFIED: the refusal's wording (guess).
            NpcAttackValidateResult.Deny("This isn't your fight.")
        } else {
            NpcAttackValidateResult.Pass
        }

    override val stopsApproach: Boolean
        get() = true

    private companion object {
        val SUMMONED = listOf("npc.grandtree_blackdemon", "npc.grandtree_foreman")
    }
}
