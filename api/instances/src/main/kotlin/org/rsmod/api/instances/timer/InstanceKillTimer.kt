package org.rsmod.api.instances.timer

import org.rsmod.api.instances.INSTANCE_KILL_TIMER_MAX_PLAYERS
import org.rsmod.api.instances.INSTANCE_KILL_TIMER_MAX_TICKS
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.instances.instanceKillBest
import org.rsmod.api.instances.recordInstanceKillBest
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

/** A kill time in Jagex's timer format, as the fight duration message shows it. */
public fun formatInstanceKillTime(ticks: Int, precise: Boolean): String =
    InstanceKillTimer.formatDuration(ticks, precise)

internal object InstanceKillTimer {

    fun tracksKillTime(session: InstanceSession): Boolean =
        session.spec.maxPlayers <= INSTANCE_KILL_TIMER_MAX_PLAYERS

    fun formatDuration(ticks: Int, precise: Boolean): String {
        val centis = ticks * TICK_CENTIS
        val wholeSeconds = (centis + if (precise) 0 else 50) / 100
        val hours = wholeSeconds / 3600
        val minutes = wholeSeconds / 60 % 60
        val seconds = wholeSeconds % 60
        val clock =
            if (hours > 0) {
                "%d:%02d:%02d".format(hours, minutes, seconds)
            } else {
                "%d:%02d".format(minutes, seconds)
            }
        return if (precise) "%s.%02d".format(clock, centis % 100) else clock
    }

    fun reportKillTime(player: Player, session: InstanceSession, elapsedTicks: Int): Boolean {
        val precise = player.vars["varbit.option_precise_timing"] != 0
        val duration = formatDuration(elapsedTicks, precise)

        if (elapsedTicks > INSTANCE_KILL_TIMER_MAX_TICKS) {
            player.mes(
                "<col=ff0000>Your kill time of $duration was too long to record a personal best.</col>",
                ChatType.Engine,
            )
            return false
        }

        val varp = session.spec.bestTimeVarp
        val improved =
            if (varp == null) {
                player.recordInstanceKillBest(session.bestTimeKey, elapsedTicks)
            } else {
                val previous = player.vars[varp]
                (previous == 0 || elapsedTicks < previous).also {
                    if (it) VarPlayerIntMapSetter.set(player, varp, elapsedTicks)
                }
            }
        val bestTicks = if (varp == null) player.instanceKillBest(session.bestTimeKey) else player.vars[varp]
        val best = bestTicks?.let { formatDuration(it, precise) }

        val message =
            when {
                improved -> "Fight duration: <col=ff0000>$duration</col> (new personal best)"
                best != null -> "Fight duration: <col=ff0000>$duration</col>. Personal best: $best"
                else -> "Fight duration: <col=ff0000>$duration</col>."
            }
        player.mes(message, ChatType.Engine)
        return improved
    }

    private const val TICK_CENTIS = 60
}
