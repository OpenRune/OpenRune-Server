package org.rsmod.content.areas.wilderness.ferox

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SoulWarsPortals : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.soul_wars_edgeville_portal") { enter(ISLE_OF_SOULS) }
        onOpLoc1("loc.soul_wars_enclave_portal") { enter(ISLE_OF_SOULS) }
        onOpLoc2("loc.soul_wars_leave_soulwars_portal") { enter(EDGEVILLE) }
        onOpLoc3("loc.soul_wars_leave_soulwars_portal") { enter(FEROX_ENCLAVE) }
    }

    private suspend fun ProtectedAccess.enter(destination: CoordGrid) {
        arriveDelay()
        telejump(destination)
        soundSynth("synth.teleport_all")
    }

    private companion object {
        val ISLE_OF_SOULS = CoordGrid(2206, 2858)
        val EDGEVILLE = CoordGrid(3081, 3475)
        val FEROX_ENCLAVE = CoordGrid(3158, 10027)
    }
}
