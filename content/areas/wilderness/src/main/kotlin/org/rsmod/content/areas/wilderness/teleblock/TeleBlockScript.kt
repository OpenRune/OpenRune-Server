package org.rsmod.content.areas.wilderness.teleblock

import org.rsmod.api.player.output.spam
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TeleBlockScript : PluginScript() {
    private val Player.today by intVarBit("varbit.current_runeday")
    private var Player.lastTempleWarning by intVarBit("varbit.wildy_chaos_temple_warning_runeday")

    override fun ScriptContext.startup() {
        onPlayerSoftTimer("timer.teleblock") { player.tickTeleBlock() }
        onArea("area.wilderness_chaos_temple") { player.warnAboutDruids() }
    }

    private fun Player.warnAboutDruids() {
        if (lastTempleWarning == today) {
            return
        }
        lastTempleWarning = today
        spam(
            "<col=ff0000>WARNING:</col>: Elder Chaos druids can ignore the immunity period and " +
                "cast <col=c356ef>Tele Block</col> on you before it expires."
        )
    }
}
