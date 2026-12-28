package org.rsmod.api.specials

import org.rsmod.api.death.PlayerDeathCleanupHook
import org.rsmod.api.specials.energy.SpecialAttackEnergy
import org.rsmod.api.specials.scripts.SpecialEnergyScript
import org.rsmod.api.specials.weapon.SpecialAttackWeapons
import org.rsmod.plugin.module.PluginModule

public class SpecialAttackModule : PluginModule() {
    override fun bind() {
        bindInstance<SpecialAttackEnergy>()
        bindInstance<SpecialAttackManager>()
        bindInstance<SpecialAttackRegistry>()
        bindInstance<SpecialAttackRepository>()
        bindInstance<SpecialAttackWeapons>()
        bindInstance<SpecialEnergyScript>()

        addSetBinding<PlayerDeathCleanupHook>(SpecialEnergyScript::class.java)
        newSetBinding<SpecialAttackMap>()
    }
}
