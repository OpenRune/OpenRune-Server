package org.rsmod.content.minigames.tempoross

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants

internal object TemporossHud {
    private val TYPES: CharArray = charArrayOf('1', *CharArray(14) { 'i' })

    val scriptId: Int = TemporossConstants.HUD_UPDATE_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT)

    fun arguments(game: TemporossEncounter, points: Int): Pair<CharArray, List<Any>> =
        TYPES to
            listOf(
                game.instantHud,
                points,
                game.energy,
                game.essence,
                game.energyMax,
                game.essenceMax,
                game.storm.coerceIn(0, TemporossConstants.STORM_MAX),
                1,
                1,
                1,
                1,
                0,
                0,
                0,
                0,
            )
}
