package org.rsmod.content.quest.area.kandarin.grandtree

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.droptable.NpcKillExtraDrops
import org.rsmod.api.player.hook.PlayerNpcOpHook
import org.rsmod.plugin.module.PluginModule

class GrandTreeModule : PluginModule() {
    override fun bind() {
        bindInstance<GrandTreeQuest>()
        bindInstance<GrandTreePilot>()
        bindInstance<GrandTreeForeman>()
        addSetBinding<PlayerNpcOpHook>(GrandTreePilot::class.java)
        addSetBinding<NpcAttackValidateHook>(GrandTreeAttackHook::class.java)
        addSetBinding<NpcDeathKillHook>(GrandTreeForeman::class.java)
        addSetBinding<NpcKillExtraDrops>(GrandTreeForeman::class.java)
    }
}
