package org.rsmod.content.areas.wilderness

import dev.openrune.util.Wearpos
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.utils.time.epochMinute
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ForinthrySurgeScript : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogin { player.continueForinthrySurge() }
        onPlayerSoftTimer(MINUTE_TIMER) { player.countForinthrySurge() }
        onPlayerSoftTimer(UNWORN_TIMER) { player.loseForinthrySurge() }
        onOpWorn2("obj.wild_cave_amulet") {
            // UNVERIFIED: the message without a surge.
            val left =
                if (player.surgeMinutes == 0) "You don't have Forinthry surge."
                else "You have less than ${minutes(player.surgeMinutes)} of Forinthry surge left."
            player.mes(left)
        }
    }

    // Logging in costs a minute, as changing worlds does.
    private fun Player.continueForinthrySurge() {
        if (surgeMinutes == 0) return
        surgeMinutes--
        if (!hasForinthrySurge()) return loseForinthrySurge()
        surgeEnd = epochMinute() + surgeMinutes
        softTimer(MINUTE_TIMER, MINUTE_TICKS)
        refreshSkullIcon()
    }

    private fun Player.countForinthrySurge() {
        surgeMinutes--
        if (surgeMinutes <= 0) return loseForinthrySurge()
        if (surgeMinutes in WARNINGS) {
            val left = "You have ${minutes(surgeMinutes)} of Forinthry Surge left."
            mes("<col=7f007f>$left</col>", ChatType.Spam)
        }
    }

    private fun Player.loseForinthrySurge() {
        clearForinthrySurge()
        refreshSkullIcon()
        mes("<col=7f007f>You have lost your Forinthry Surge.</col>")
    }

    private fun minutes(count: Int): String = if (count == 1) "1 min" else "$count mins"
}

internal fun Player.grantForinthrySurge() {
    if (!wearsAmuletOfAvarice()) {
        mes("<col=7f007f>You can't have Forinthry Surge without wearing an Amulet of Avarice</col>")
        return
    }
    surgeMinutes = SURGE_MINUTES
    surgeEnd = epochMinute() + SURGE_MINUTES
    softTimer(MINUTE_TIMER, MINUTE_TICKS)
    refreshSkullIcon()
    mes(
        "<col=006000>You feel the power of Forinthry Surge granting you additional strength " +
            "against the revenants.</col>"
    )
}

internal fun Player.hasForinthrySurge(): Boolean = surgeMinutes > 0 && wearsAmuletOfAvarice()

// The minutes run on while the amulet is off, so swapping it cannot stretch the surge.
internal fun Player.pauseForinthrySurge() {
    if (surgeMinutes == 0) return
    surgeInWarning = true
    softTimer(UNWORN_TIMER, UNWORN_TICKS)
    mes(
        "<col=7f007f>Removing the Amulet of Avarice stops Forinthry Surge; re-equip it within " +
            "30 seconds or lose Forinthry Surge permanently.</col>",
        ChatType.Spam,
    )
}

internal fun Player.resumeForinthrySurge() {
    if (surgeMinutes == 0) return
    surgeInWarning = false
    clearSoftTimer(UNWORN_TIMER)
    mes(
        "<col=006000>You feel the power of Forinthry Surge as the Amulet of Avarice is " +
            "equipped.</col>",
        ChatType.Spam,
    )
}

internal fun Player.clearForinthrySurge() {
    surgeMinutes = 0
    surgeEnd = 0
    surgeInWarning = false
    clearSoftTimer(MINUTE_TIMER)
    clearSoftTimer(UNWORN_TIMER)
}

private var Player.surgeMinutes by intVarp("varp.revenant_reward_time_remaining")
private var Player.surgeEnd by intVarp("varp.revenant_reward_timed_buff_end")
private var Player.surgeInWarning by boolVarBit("varbit.revenant_reward_timed_buff_in_warning")

private fun Player.wearsAmuletOfAvarice(): Boolean =
    worn[Wearpos.Front.slot].isType("obj.wild_cave_amulet")

private const val MINUTE_TIMER = "timer.forinthry_surge"
private const val UNWORN_TIMER = "timer.forinthry_surge_unworn"
private const val SURGE_MINUTES = 30
private const val MINUTE_TICKS = 100
private const val UNWORN_TICKS = 50
private val WARNINGS = setOf(5, 2, 1)
