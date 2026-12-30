package org.rsmod.content.bosses.cerberus

import org.rsmod.api.config.SlayerTaskCredit
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.module.PluginModule

class CerberusModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackValidateHook>(CerberusTaskHook::class.java)
    }
}

internal class CerberusTaskHook : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult {
        if (!npc.isType(Cerberus.SITTING_NPC)) return NpcAttackValidateResult.Pass
        if (SlayerTaskCredit.counts(npc.visType, SlayerTaskCredit.taskKey(player))) {
            return NpcAttackValidateResult.Pass
        }
        return NpcAttackValidateResult.Deny(NO_TASK)
    }

    private companion object {
        // UNVERIFIED: wording.
        private const val NO_TASK = "You need a hellhound or Cerberus Slayer task to fight Cerberus."
    }
}
