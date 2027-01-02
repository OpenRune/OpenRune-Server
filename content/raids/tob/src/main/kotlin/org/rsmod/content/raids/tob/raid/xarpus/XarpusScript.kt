package org.rsmod.content.raids.tob.raid.xarpus

import jakarta.inject.Inject
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.content.raids.tob.raid.TobEncounters
import org.rsmod.content.raids.tob.raid.TobFight
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class XarpusScript
@Inject
constructor(private val encounters: TobEncounters, private val raids: TobRaids) : PluginScript() {
    override fun ScriptContext.startup() {
        encounters.register(TobRoom.Xarpus) { raid, raids -> XarpusFight(raid, raids) }
        for (type in XarpusFight.HIT_TYPES) {
            onModifyNpcHit(TobFight.npcType(type)) { raids.fightOf(npc)?.modifyHit(npc, hit) }
        }
    }
}
