package org.rsmod.content.minigames.tempoross.scripts

import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onCommand
import org.rsmod.content.minigames.tempoross.TemporossEncounterManager
import org.rsmod.content.minigames.tempoross.TemporossEnvironment
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.Cheat
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TemporossDebugScript
@Inject
constructor(
    private val encounters: TemporossEncounterManager,
    private val environment: TemporossEnvironment,
    private val mapClock: MapClock,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onCommand("tempoross") {
            desc = "Tempoross encounter debug controls"
            invalidArgs = USAGE
            cheat { execute() }
        }
    }

    private fun Cheat.execute() {
        val game = encounters.gameForPlayer(player) ?: run {
            player.mes("You are not inside a Tempoross encounter.")
            return
        }
        val players = encounters.playersIn(game)
        val tick = mapClock.cycle + 1
        val sub = args.firstOrNull()?.lowercase()
        when (sub) {
            null,
            "info" -> info(game)
            "torrent" -> {
                val cannon = args.getOrNull(1)?.toIntOrNull()
                environment.forceTorrent(game, players, tick, cannon)
                game.instantHud = true
                player.mes("Forced a torrent${cannon?.let { " at cannon $it" } ?: ""}.")
            }
            "wave" -> {
                environment.forceWave(game, players, tick)
                player.mes("Forced a colossal wave.")
            }
            "lightning" -> {
                environment.forceLightning(game, players, tick)
                player.mes("Forced a lightning attack.")
            }
            "fire" -> {
                val region = args.getOrNull(1)?.toIntOrNull()
                if (environment.forceFire(game, region, tick)) {
                    player.mes("Forced a fire${region?.let { " in region $it" } ?: ""}.")
                } else {
                    player.mes("No free fire site.")
                }
            }
            "clearfires" -> {
                environment.clearFires(game)
                player.mes("Cleared all fires.")
            }
            "storm" -> {
                val value = args.getOrNull(1)?.toIntOrNull() ?: throw NumberFormatException()
                game.storm = value.coerceIn(0, TemporossConstants.STORM_MAX)
                game.instantHud = true
                player.mes("Storm set to ${game.storm}.")
            }
            "energy" -> {
                val value = args.getOrNull(1)?.toIntOrNull() ?: throw NumberFormatException()
                game.energy = value.coerceIn(0, game.energyMax)
                game.instantHud = true
                player.mes("Energy set to ${game.energy}.")
            }
            "essence" -> {
                val value = args.getOrNull(1)?.toIntOrNull() ?: throw NumberFormatException()
                game.essence = value.coerceIn(0, game.essenceMax)
                game.instantHud = true
                player.mes("Essence set to ${game.essence}.")
            }
            "points" -> {
                val value = args.getOrNull(1)?.toIntOrNull() ?: throw NumberFormatException()
                val points = value.coerceIn(0, TemporossConstants.MAX_POINTS)
                val id = player.uuid ?: return
                game.points[id] = points
                VarPlayerIntMapSetter.set(player, TemporossConstants.VARBIT_POINTS, points)
                player.mes("Points set to $points.")
            }
            "permits" -> {
                val value = args.getOrNull(1)?.toIntOrNull() ?: throw NumberFormatException()
                VarPlayerIntMapSetter.set(
                    player,
                    TemporossConstants.VARBIT_PERMITS,
                    value.coerceIn(0, TemporossConstants.MAX_PERMITS),
                )
                player.mes("Permits set to $value.")
            }
            "disable" -> {
                val index = args.getOrNull(1)?.toIntOrNull() ?: throw NumberFormatException()
                val ticks = args.getOrNull(2)?.toIntOrNull() ?: 24
                if (index !in 0..3) {
                    player.mes("Cannon index must be 0-3.")
                    return
                }
                game.cannons[index].disabledUntil = tick + ticks
                game.instantHud = true
                player.mes("Cannon $index disabled for $ticks ticks.")
            }
            "spots" -> {
                encounters.debugMoveFishingSpots(player)
                encounters.debugSpawnSpecialSpot(player)
                player.mes("Moved the fishing spots and spawned the double spot.")
            }
            "enrage" -> {
                encounters.debugEnrage(player)
                player.mes("Forced the enrage phase.")
            }
            "win" -> {
                val points = args.getOrNull(1)?.toIntOrNull() ?: 5_000
                val seconds = args.getOrNull(2)?.toIntOrNull() ?: 108
                encounters.debugWin(player, points, seconds)
                player.mes("Forced a win with $points points and ${seconds}s.")
            }
            else -> player.mes(USAGE)
        }
    }

    private fun Cheat.info(game: org.rsmod.content.minigames.tempoross.TemporossEncounter) {
        player.mes(
            "Tempoross: phase=${game.phase}, storm=${game.storm}, " +
                "energy=${game.energy}/${game.energyMax}, essence=${game.essence}/${game.essenceMax}, " +
                "points=${player.uuid?.let(game::pointsFor) ?: 0}, cycle=${game.cycle}.",
        )
        player.mes(
            "torrent=${game.torrentImpact} cannon=${game.torrentCannon} " +
                "disable=${game.cannons.map { it.disabledUntil }}.",
        )
    }

    private companion object {
        private const val USAGE =
            "Use ::tempoross info|torrent [cannon]|wave|lightning|fire [region]|clearfires|" +
                "storm n|energy n|essence n|points n|permits n|disable cannon [ticks]|" +
                "spots|enrage|win [points] [seconds]"
    }
}
