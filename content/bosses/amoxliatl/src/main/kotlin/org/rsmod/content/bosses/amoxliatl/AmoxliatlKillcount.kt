package org.rsmod.content.bosses.amoxliatl

import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class AmoxliatlKillcount : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogin { player.moveLegacyKillcount() }
    }

    /** Kills used to count in a varp that the collection log does not read. */
    private fun Player.moveLegacyKillcount() {
        val legacy = vars[LEGACY_KILLS]
        if (legacy == 0) return
        VarPlayerIntMapSetter.set(this, KILLS, vars[KILLS] + legacy)
        VarPlayerIntMapSetter.set(this, LEGACY_KILLS, 0)
    }

    private companion object {
        private const val KILLS = "varp.total_amoxliatl_kills"
        private const val LEGACY_KILLS = "varp.kc_amoxliatl"
    }
}
