package org.rsmod.content.raids.tob.raid.nylocas

import jakarta.inject.Inject
import org.rsmod.api.route.RayCastValidator
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.content.raids.tob.raid.TobEncounters
import org.rsmod.content.raids.tob.raid.TobFight
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class NylocasScript
@Inject
constructor(
    private val encounters: TobEncounters,
    private val raids: TobRaids,
    private val rays: RayCastValidator,
    private val routes: RouteFactory,
) : PluginScript() {
    override fun ScriptContext.startup() {
        encounters.register(TobRoom.Nylocas) { raid, raids -> NylocasFight(raid, raids, rays, routes) }
        for (type in NylocasFight.HIT_TYPES) {
            onModifyNpcHit(TobFight.npcType(type)) { raids.fightOf(npc)?.modifyHit(npc, hit) }
        }
    }
}
