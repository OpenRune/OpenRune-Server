package org.rsmod.content.quest.area.varrock.dragonslayer

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.player.hook.HeldEquipValidateHook
import org.rsmod.plugin.module.PluginModule

class DragonSlayerModule : PluginModule() {
    override fun bind() {
        bindInstance<DragonSlayerQuest>()
        bindInstance<DragonSlayerShip>()
        bindInstance<DragonSlayerVoyage>()
        addSetBinding<NpcAttackValidateHook>(WormbrainAttackHook::class.java)
        addSetBinding<NpcDeathKillHook>(WormbrainKillHook::class.java)
        addSetBinding<NpcAttackValidateHook>(ElvargAttackHook::class.java)
        addSetBinding<NpcDeathKillHook>(ElvargKillHook::class.java)
        addSetBinding<HeldEquipValidateHook>(DragonSlayerWearHook::class.java)
    }
}
