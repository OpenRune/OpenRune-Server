package org.rsmod.content.minigames.mahoganyhomes

import org.rsmod.api.stats.xpmod.XpMod
import org.rsmod.content.generic.locs.lockpick.LockedDoorPass
import org.rsmod.plugin.module.PluginModule

class MahoganyHomesModule : PluginModule() {
    override fun bind() {
        addSetBinding<XpMod>(CarpenterXpModifiers::class.java)
        addSetBinding<LockedDoorPass>(RossDoorPass::class.java)
    }
}
