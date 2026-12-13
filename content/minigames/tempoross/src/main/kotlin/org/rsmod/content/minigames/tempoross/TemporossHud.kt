package org.rsmod.content.minigames.tempoross

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants

internal object TemporossHud {
    private val TYPES: CharArray = charArrayOf('1', *CharArray(14) { 'i' })

    val scriptId: Int
        get() = TemporossConstants.HUD_UPDATE_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT)

    fun arguments(game: TemporossEncounter, points: Int): Pair<CharArray, List<Any>> {
        if (game.instantHud) {
            return TYPES to
                listOf(
                    1,
                    0,
                    TemporossConstants.HUD_INTRO_ENERGY,
                    TemporossConstants.HUD_INTRO_ESSENCE,
                    TemporossConstants.HUD_INTRO_ENERGY_MAX,
                    TemporossConstants.HUD_INTRO_ESSENCE_MAX,
                    0,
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
        return TYPES to
            listOf(
                0,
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
}
