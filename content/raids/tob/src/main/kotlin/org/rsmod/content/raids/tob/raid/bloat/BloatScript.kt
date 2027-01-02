package org.rsmod.content.raids.tob.raid.bloat

import jakarta.inject.Inject
import org.rsmod.api.route.RayCastValidator
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.content.raids.tob.raid.TobEncounters
import org.rsmod.content.raids.tob.raid.TobFight
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BloatScript
@Inject
constructor(
    private val encounters: TobEncounters,
    private val raids: TobRaids,
    private val rays: RayCastValidator,
) : PluginScript() {
    override fun ScriptContext.startup() {
        encounters.register(TobRoom.Bloat) { raid, raids -> BloatFight(raid, raids, rays) }
        for (type in TYPES) {
            onModifyNpcHit(TobFight.npcType(type)) { raids.fightOf(npc)?.modifyHit(npc, hit) }
        }
    }

    private companion object {
        val TYPES = listOf("npc.tob_bloat", "npc.tob_bloat_story")
    }
}
