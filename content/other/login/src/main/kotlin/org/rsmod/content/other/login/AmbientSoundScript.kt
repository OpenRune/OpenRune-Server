package org.rsmod.content.other.login

import org.rsmod.api.player.output.stopAmbience
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class AmbientSoundScript : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogin {
            player.stopAmbience()
            player.softTimer(AMBIENT_SOUND_TIMER, AMBIENT_SOUND_INTERVAL)
        }
        onPlayerSoftTimer(AMBIENT_SOUND_TIMER) { player.stopAmbience() }
    }

    private companion object {
        const val AMBIENT_SOUND_TIMER = "timer.ambient_sound_stop"
        const val AMBIENT_SOUND_INTERVAL = 5
    }
}
