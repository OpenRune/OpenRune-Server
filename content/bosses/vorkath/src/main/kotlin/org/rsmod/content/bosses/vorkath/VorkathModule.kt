package org.rsmod.content.bosses.vorkath

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerDeathPreDropHook
import org.rsmod.content.other.gravestones.RetrievalService
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.module.PluginModule

internal class VorkathModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackValidateHook>(VorkathAttackValidateHook::class.java)
        addSetBinding<PlayerDeathHook>(VorkathDeathHook::class.java)
        addSetBinding<PlayerDeathPreDropHook>(TorfinnRetrieval::class.java)
        addSetBinding<RetrievalService>(TorfinnRetrieval::class.java)
    }
}

/** The crater is single-way, yet players must be able to turn on the spawn mid-fight and back. */
internal class VorkathAttackValidateHook : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult =
        if (npc.isVisType("npc.vorkath_spawn") || npc.isVisType("npc.vorkath")) {
            NpcAttackValidateResult.BypassSingleWayPvnRestriction
        } else {
            NpcAttackValidateResult.Pass
        }
}
