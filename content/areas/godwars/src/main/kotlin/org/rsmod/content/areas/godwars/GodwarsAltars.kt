package org.rsmod.content.areas.godwars

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GodwarsAltars : PluginScript() {
    override fun ScriptContext.startup() {
        GodwarsFaction.load()
        for (faction in GodwarsFaction.ALL) {
            onOpLoc1(faction.altar) { prayAtGodwarsAltar(faction.wornItems(player)) }
        }
        onPlayerSoftTimer(ALTAR_TIMER) { player.tickAltarDelay() }
        onPlayerLogin {
            if (player.vars[ALTAR_DELAY] > 0) player.softTimer(ALTAR_TIMER, 1)
        }
    }

    private fun Player.tickAltarDelay() {
        val ticks = (vars[ALTAR_DELAY_TICKS] - 1).coerceAtLeast(0)
        // Every save reads the backing map, but going through the setter would queue one each tick.
        vars.backing[ALTAR_DELAY_TICKS.asRSCM(RSCMType.VARP)] = ticks
        val minutes = (ticks + TICKS_PER_MINUTE - 1) / TICKS_PER_MINUTE
        if (vars[ALTAR_DELAY] != minutes) VarPlayerIntMapSetter.set(this, ALTAR_DELAY, minutes)
        if (ticks == 0) clearSoftTimer(ALTAR_TIMER)
    }
}

/** The altars of all five gods share one delay. Returns `false` if the prayer goes unheard. */
suspend fun ProtectedAccess.prayAtGodwarsAltar(wornGodItems: Int): Boolean {
    arriveDelay()
    if (isInCombat()) {
        spam("You cannot pray at the altar while in combat.")
        return false
    }
    val minutes = vars[ALTAR_DELAY]
    if (minutes > 0) {
        val left = if (minutes == 1) "minute" else "$minutes minutes"
        mes("The gods blessed you recently. They will ignore your prayers for another $left.")
        return false
    }
    anim("seq.human_pray")
    soundSynth("synth.prayer_recharge")
    statRestore("stat.prayer")
    if (wornGodItems > 0) {
        statBoost("stat.prayer", constant = wornGodItems, percent = 0)
    }
    vars[ALTAR_DELAY] = ALTAR_DELAY_MINUTES
    vars[ALTAR_DELAY_TICKS] = ALTAR_DELAY_MINUTES * TICKS_PER_MINUTE
    softTimer(ALTAR_TIMER, 1)
    spam("You recharge your Prayer.")
    return true
}

private const val ALTAR_DELAY = "varbit.godwars_altar_delay"
private const val ALTAR_DELAY_TICKS = "varp.godwars_altar_delay_ticks"
private const val ALTAR_TIMER = "timer.godwars_altar_delay"
private const val ALTAR_DELAY_MINUTES = 10
private const val TICKS_PER_MINUTE = 100
