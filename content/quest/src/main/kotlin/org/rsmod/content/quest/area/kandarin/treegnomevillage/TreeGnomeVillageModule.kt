package org.rsmod.content.quest.area.kandarin.treegnomevillage

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.droptable.NpcKillExtraDrops
import org.rsmod.plugin.module.PluginModule

class TreeGnomeVillageModule : PluginModule() {
    override fun bind() {
        bindInstance<TreeGnomeVillageQuest>()
        bindInstance<ElkoyEscort>()
        addSetBinding<NpcAttackValidateHook>(WarlordAttackHook::class.java)
        addSetBinding<NpcDeathKillHook>(WarlordKillHook::class.java)
        addSetBinding<NpcKillExtraDrops>(OrbDrops::class.java)
    }
}
