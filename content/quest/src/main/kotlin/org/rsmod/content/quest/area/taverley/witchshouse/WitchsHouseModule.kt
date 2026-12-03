package org.rsmod.content.quest.area.taverley.witchshouse

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.plugin.module.PluginModule

class WitchsHouseModule : PluginModule() {
    override fun bind() {
        bindInstance<WitchsHouseQuest>()
        bindInstance<WitchsHouse>()
        bindInstance<WitchsHouseCellar>()
        bindInstance<WitchsHouseGarden>()
        bindInstance<WitchsExperiment>()
        addSetBinding<NpcAttackValidateHook>(WitchsExperimentAttackHook::class.java)
    }
}
