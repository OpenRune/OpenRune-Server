package org.rsmod.content.raids.tob.raid.maiden

import jakarta.inject.Inject
import org.rsmod.api.player.bonus.WornBonuses
import org.rsmod.content.raids.tob.raid.TobEncounters
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MaidenScript
@Inject
constructor(private val encounters: TobEncounters, private val bonuses: WornBonuses) :
    PluginScript() {
    override fun ScriptContext.startup() {
        encounters.register(TobRoom.Maiden) { raid, raids -> MaidenFight(raid, raids, bonuses) }
    }
}
