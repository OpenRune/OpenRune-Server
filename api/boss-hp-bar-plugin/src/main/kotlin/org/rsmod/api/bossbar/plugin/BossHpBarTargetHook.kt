package org.rsmod.api.bossbar.plugin

import jakarta.inject.Inject
import org.rsmod.api.player.hook.PlayerNpcInteractHook
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionOp

public class BossHpBarTargetHook
@Inject
constructor(private val contributor: BossHpBarDamageContributor) : PlayerNpcInteractHook {
    override fun onInteract(player: Player, npc: Npc, op: InteractionOp) {
        if (op != InteractionOp.Op2) return
        contributor.onTarget(player, npc)
    }
}
