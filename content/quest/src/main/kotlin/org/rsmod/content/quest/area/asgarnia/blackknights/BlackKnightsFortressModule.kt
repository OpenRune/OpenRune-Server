package org.rsmod.content.quest.area.asgarnia.blackknights

import org.rsmod.plugin.module.PluginModule

class BlackKnightsFortressModule : PluginModule() {
    override fun bind() {
        bindInstance<BlackKnightsFortress>()
        bindInstance<BlackKnightsScene>()
    }
}
