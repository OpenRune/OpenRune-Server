package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Obstacles that players climb across, for as long as they have Agility left. */
class ClimbingScript
@Inject
constructor(private val locRepo: LocRepository, private val exit: MazeExit) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.roguesden_obstacle_contortion_bars") { squeezeThrough(it.loc) }
        onOpLoc1(HANGING_LEDGE) { swingAlong(it.loc) }
        onOpLoc1(BALANCING_LEDGE) { balanceAcross(it.loc) }
    }

    private suspend fun ProtectedAccess.squeezeThrough(bars: BoundLocInfo) {
        arriveDelay()
        val direction = coords.directionTo(bars.coords) ?: return
        if (!spendLevels(AGILITY, BARS_COST)) {
            mes("You don't have enough Agility skill left!")
            return
        }
        val across = bars.coords.step(direction)
        exactMove(coords, across, 30, 94, direction.heading, TeleportType.Exempt)
        anim("seq.roguesden_contortion")
        soundSynth("synth.rogue_squeeze")
        delay(BARS_TICKS)
    }

    private suspend fun ProtectedAccess.swingAlong(ledge: BoundLocInfo) {
        arriveDelay()
        val direction = coords.directionTo(ledge.coords) ?: return
        faceLoc(ledge)
        delay(1)
        // UNVERIFIED for ledges on a northern wall: only southern ones were recorded.
        val swing = if (direction == ledge.angle.turn(rotations = 1)) Swing.Right else Swing.Left
        val facing = ledge.angle.heading
        val ledges = countLedges(HANGING_LEDGE, direction)

        swing(coords.step(direction), facing, swing.first, "synth.handholds_grab", start = 0)
        repeat(ledges - 1) {
            if (!spendLevels(AGILITY, 1)) {
                exit.returnToLobby(this)
                return
            }
            swing(coords.step(direction), facing, swing.middle, "synth.handholds_loop")
        }
        swing(coords.step(direction), facing, swing.last, "synth.handholds_off")
    }

    private suspend fun ProtectedAccess.swing(
        to: CoordGrid,
        facing: Int,
        seq: String,
        synth: String,
        start: Int = 46,
    ) {
        exactMove(coords, to, start, 60, facing, TeleportType.Exempt)
        anim(seq)
        soundSynth(synth)
        delay(2)
    }

    private suspend fun ProtectedAccess.balanceAcross(ledge: BoundLocInfo) {
        arriveDelay()
        val direction = coords.directionTo(ledge.coords) ?: return
        faceLoc(ledge)
        delay(1)
        val steps = countLedges(BALANCING_LEDGE, direction) + 1
        player.walkLike(BALANCING_BAS)
        val across =
            try {
                balance(direction, steps)
            } finally {
                player.walkLike(null)
            }
        if (!across) {
            exit.returnToLobby(this)
        }
    }

    private suspend fun ProtectedAccess.balance(direction: LocAngle, steps: Int): Boolean {
        repeat(steps) { step ->
            if (step > 0 && !spendLevels(AGILITY, 1)) return false
            soundSynth("synth.log_balance")
            forcedWalk(coords.step(direction), crossTiles = 1)
        }
        return true
    }

    private fun ProtectedAccess.countLedges(type: String, direction: LocAngle): Int =
        generateSequence(coords.step(direction)) { it.step(direction) }
            .takeWhile { locRepo.findLoc(it, type) }
            .count()

    private fun Player.walkLike(style: String?) {
        bas = style?.let(ServerCacheManager::getBas)
        rebuildAppearance()
    }

    private enum class Swing(val first: String, val middle: String, val last: String) {
        Right(
            "seq.agilityarena_handholds_first",
            "seq.agilityarena_handholds_middle",
            "seq.agilityarena_handholds_last",
        ),
        Left(
            "seq.agilityarena_handholds_firstreverse",
            "seq.agilityarena_handholds_middlereverse",
            "seq.agilityarena_handholds_lastreverse",
        ),
    }

    private companion object {
        const val HANGING_LEDGE = "loc.roguesden_obstacle_wall_hanging_ledge"
        const val BALANCING_LEDGE = "loc.roguesden_obstacle_floor_balancing_ledge"
        const val BALANCING_BAS = "bas.roguesden_balance"
        const val BARS_COST = 5
        const val BARS_TICKS = 4
    }
}
