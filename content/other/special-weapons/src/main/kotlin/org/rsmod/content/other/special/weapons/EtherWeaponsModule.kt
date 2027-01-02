package org.rsmod.content.other.special.weapons

import org.rsmod.api.death.PlayerDeathStorageHook
import org.rsmod.api.weapons.WeaponMap
import org.rsmod.content.other.special.weapons.ether.EtherWeaponDeath
import org.rsmod.content.other.special.weapons.melee.EtherChainmaceWeapons
import org.rsmod.content.other.special.weapons.ranged.EtherBowWeapons
import org.rsmod.plugin.module.PluginModule

class EtherWeaponsModule : PluginModule() {
    override fun bind() {
        addSetBinding<WeaponMap>(EtherBowWeapons::class.java)
        addSetBinding<WeaponMap>(EtherChainmaceWeapons::class.java)
        addSetBinding<PlayerDeathStorageHook>(EtherWeaponDeath::class.java)
    }
}
