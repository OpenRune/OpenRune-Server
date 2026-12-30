package org.rsmod.content.quest.area.kandarin.fishingcontest

import org.rsmod.plugin.module.PluginModule

class FishingContestModule : PluginModule() {
    override fun bind() {
        bindInstance<FishingContestQuest>()
        bindInstance<FishingContestBonzo>()
    }
}
