package org.rsmod.content.minigames.shadesofmortton

import org.rsmod.api.combat.commons.npc.NpcAttackHook
import org.rsmod.api.combat.commons.npc.NpcAttackOverrideHook
import org.rsmod.plugin.module.PluginModule

class ShadesOfMorttonModule : PluginModule() {
    override fun bind() {
        bindInstance<ShadeForms>()
        bindInstance<FlamtaerTemple>()
        addSetBinding<NpcAttackHook>(ShadeAttacks::class.java)
        addSetBinding<NpcAttackOverrideHook>(ShadeAttacks::class.java)
    }
}
