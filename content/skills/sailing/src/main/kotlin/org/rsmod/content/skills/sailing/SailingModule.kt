package org.rsmod.content.skills.sailing

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.player.hook.HeldEquipValidateHook
import org.rsmod.api.player.hook.SpadeDigHook
import org.rsmod.content.skills.sailing.porttasks.CargoEquipBlock
import org.rsmod.content.skills.sailing.seacombat.SeaCannonAttackHook
import org.rsmod.plugin.module.PluginModule

class SailingModule : PluginModule() {
    override fun bind() {
        addSetBinding<HeldEquipValidateHook>(CargoEquipBlock::class.java)
        addSetBinding<NpcAttackValidateHook>(SeaCannonAttackHook::class.java)
        addSetBinding<SpadeDigHook>(LostSchematicDig::class.java)
    }
}
