package org.rsmod.content.areas.wilderness.locs

import org.rsmod.api.config.Constants
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class WildernessDitchScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.ditch_wilderness_cover") { cross(it.loc) }
    }

    private suspend fun ProtectedAccess.cross(ditch: BoundLocInfo) {
        arriveDelay()
        val start = coords
        val width = ditch.adjustedWidth
        val length = ditch.adjustedLength
        val dest: CoordGrid
        val facing: Int
        if (width > length) {
            val eastbound = start.x <= ditch.coords.x
            val span = width + 1
            dest = start.translateX(if (eastbound) span else -span)
            facing = if (eastbound) Constants.em_face_east else Constants.em_face_west
        } else {
            val northbound = start.z <= ditch.coords.z
            val span = length + 1
            dest = start.translateZ(if (northbound) span else -span)
            facing = if (northbound) Constants.em_face_north else Constants.em_face_south
        }

        exactMove(start, dest, LEAP_DELAY, LAND_DELAY, facing, TeleportType.Exempt)
        if (coords != dest) {
            return
        }
        anim("seq.wild_ditch_jump")
        soundSynth("synth.jump2", delay = SOUND_DELAY)
        delay(CROSS_CYCLES)
    }

    private companion object {
        private const val LEAP_DELAY = 33
        private const val LAND_DELAY = 60
        private const val SOUND_DELAY = 25
        private const val CROSS_CYCLES = 2
    }
}
