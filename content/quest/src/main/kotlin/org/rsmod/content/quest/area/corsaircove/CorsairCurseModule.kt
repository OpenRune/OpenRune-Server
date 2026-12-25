package org.rsmod.content.quest.area.corsaircove

import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.player.hook.SpadeDigHook
import org.rsmod.plugin.module.PluginModule

class CorsairCurseModule : PluginModule() {
    override fun bind() {
        bindInstance<CorsairCurse>()
        bindInstance<CurseScenes>()
        bindInstance<CorsairFerry>()
        bindInstance<ColinScene>()
        bindInstance<GnocciScene>()
        bindInstance<TelescopeScene>()
        bindInstance<DriftwoodScene>()
        bindInstance<IthoiFight>()
        addSetBinding<PlayerDeathHook>(IthoiDeathHook::class.java)
        addSetBinding<SpadeDigHook>(DollDigHook::class.java)
    }
}
