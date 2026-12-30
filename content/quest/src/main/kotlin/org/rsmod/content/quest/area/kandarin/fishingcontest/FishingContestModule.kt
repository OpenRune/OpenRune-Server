package org.rsmod.content.quest.area.kandarin.fishingcontest

import org.rsmod.api.player.hook.SpadeDigHook
import org.rsmod.plugin.module.PluginModule

class FishingContestModule : PluginModule() {
    override fun bind() {
        bindInstance<FishingContestQuest>()
        bindInstance<FishingContestBonzo>()
        addSetBinding<SpadeDigHook>(FishingContestWoods::class.java)
    }
}
