package org.rsmod.content.minigames.tempoross

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants

internal object TemporossHud {
    private val TYPES: CharArray = charArrayOf('1', *CharArray(14) { 'i' })

    val scriptId: Int
        get() = TemporossConstants.HUD_UPDATE_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT)

    fun arguments(game: TemporossEncounter, points: Int): Pair<CharArray, List<Any>> =
        TYPES to
            listOf(
                if (game.instantHud) 1 else 0,
                points,
                game.energy,
                game.essence,
                game.energyMax,
                game.essenceMax,
                game.storm.coerceIn(0, TemporossConstants.STORM_MAX),
                game.mastFlags[0],
                game.mastFlags[1],
                game.mastFlags[2],
                game.mastFlags[3],
                game.fireFlags[0],
                game.fireFlags[1],
                game.fireFlags[2],
                game.fireFlags[3],
            )
}
