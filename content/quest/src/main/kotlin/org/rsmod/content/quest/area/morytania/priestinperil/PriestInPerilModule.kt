package org.rsmod.content.quest.area.morytania.priestinperil

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.droptable.NpcKillExtraDrops
import org.rsmod.api.player.hook.PlayerPostTickHook
import org.rsmod.plugin.module.PluginModule

class PriestInPerilModule : PluginModule() {
    override fun bind() {
        bindInstance<PriestInPeril>()
        bindInstance<PriestInPerilTravel>()
        bindInstance<PriestInPerilKills>()
        addSetBinding<NpcDeathKillHook>(PriestInPerilKills::class.java)
        addSetBinding<NpcAttackValidateHook>(PriestInPerilKills::class.java)
        addSetBinding<NpcKillExtraDrops>(PriestInPerilKills::class.java)
        addSetBinding<PlayerPostTickHook>(PriestInPerilKills::class.java)
        addSetBinding<PlayerDeathHook>(PriestInPerilDeathHook::class.java)
    }
}
