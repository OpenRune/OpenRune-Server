package org.rsmod.content.generic.locs.lockpick

import org.rsmod.plugin.module.PluginModule

class LockpickModule : PluginModule() {
    override fun bind() {
        newSetBinding<LockedDoorPass>()
    }
}
