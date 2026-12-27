package org.rsmod.content.areas.city.taverley.locs

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.generic.locs.doors.doorCrossing
import org.rsmod.content.generic.locs.doors.swingThrough
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The dusty key gate in Taverley Dungeon, which only needs its key on the way in. */
class DeepDungeonGate @Inject constructor(private val locRepo: LocRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.deepdungeondoor") { passGate(it.loc) }
    }

    private suspend fun ProtectedAccess.passGate(gate: BoundLocInfo) {
        val (near, _) = doorCrossing(coords, gate.coords, gate.shape, gate.angle)
        val entering = near == gate.coords
        if (entering && "obj.dusty_key" !in inv) {
            mes("This gate is locked.")
            return
        }
        mes(if (entering) "You unlock the gate." else "The gate locks shut behind you.")
        swingThrough(locRepo, gate, "loc.ctratgatea", "synth.iron_door_open")
    }
}
