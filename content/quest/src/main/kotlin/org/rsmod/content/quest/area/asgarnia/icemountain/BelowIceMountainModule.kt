package org.rsmod.content.quest.area.asgarnia.icemountain

import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.plugin.module.PluginModule

class BelowIceMountainModule : PluginModule() {
    override fun bind() {
        bindInstance<BelowIceMountain>()
        bindInstance<BimScenes>()
        bindInstance<BimWorkout>()
        bindInstance<BimRps>()
        bindInstance<BimEntranceScene>()
        bindInstance<BimBetrayalScene>()
        bindInstance<BimGuardian>()
        bindInstance<BimAftermathScene>()
        addSetBinding<PlayerDeathHook>(BimDeathHook::class.java)
    }
}
