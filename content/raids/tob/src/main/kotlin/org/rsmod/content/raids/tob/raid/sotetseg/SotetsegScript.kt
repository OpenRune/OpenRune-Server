package org.rsmod.content.raids.tob.raid.sotetseg

import jakarta.inject.Inject
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.raids.tob.raid.TobEncounters
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SotetsegScript
@Inject
constructor(private val encounters: TobEncounters, private val raids: TobRaids) : PluginScript() {
    override fun ScriptContext.startup() {
        encounters.register(TobRoom.Sotetseg) { raid, raids -> SotetsegFight(raid, raids) }
        onOpLoc1(SotetsegFight.PORTAL) { (raids.of(player)?.fight as? SotetsegFight)?.leaveRealm(player) }
    }
}
