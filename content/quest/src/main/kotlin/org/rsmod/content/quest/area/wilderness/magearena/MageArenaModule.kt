package org.rsmod.content.quest.area.wilderness.magearena

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.npc.aggression.NpcAggressionHook
import org.rsmod.api.spells.attack.SpellCastHook
import org.rsmod.plugin.module.PluginModule

class MageArenaModule : PluginModule() {
    override fun bind() {
        bindInstance<KolodionDuel>()
        bindInstance<MageArenaMiniquest>()
        addSetBinding<NpcAttackValidateHook>(KolodionAttackHook::class.java)
        addSetBinding<NpcAggressionHook>(BattleMageAggression::class.java)
        addSetBinding<SpellCastHook>(GodSpellTraining::class.java)
    }
}
