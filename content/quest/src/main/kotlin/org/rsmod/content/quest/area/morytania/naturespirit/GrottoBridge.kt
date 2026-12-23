package org.rsmod.content.quest.area.morytania.naturespirit

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The gap in the bridge to Filliman's camp. */
class GrottoBridge
@Inject
constructor(private val random: GameRandom, private val world: WorldRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.druidjump_loc") { jump(it.loc.coords) }
    }

    private suspend fun ProtectedAccess.jump(edge: CoordGrid) {
        arriveDelay()
        if (coords != edge) {
            playerWalk(edge)
            delay(1)
        }
        val crossing = if (edge.z == SOUTH_EDGE.z) NORTHWARD else SOUTHWARD
        if (statRandom("stat.agility", low = 60, high = 252, invisibleBoost = 0)) {
            anim("seq.human_steppingstonejump", delay = 30)
            leap(edge, crossing.landing, crossing.direction)
            delay(2)
            soundSynth("synth.jump")
            delay(2)
            statAdvance("stat.agility", SUCCESS_XP)
        } else {
            fall(edge, crossing)
        }
    }

    private suspend fun ProtectedAccess.fall(edge: CoordGrid, crossing: Crossing) {
        anim(crossing.fall, delay = 30)
        leap(edge, SWAMP, crossing.direction)
        delay(1)
        soundSynth("synth.jump")
        delay(1)
        val splash = SpotanimType("spotanim.watersplash".asRSCM(RSCMType.SPOTANIM))
        world.spotanimMap(splash, SWAMP, height = 0, delay = 3)
        soundSynth("synth.pool_plop")
        delay(3)
        teleport(crossing.washedUp)
        resetAnim()
        mes("You nearly drown in the disgusting swamp.")
        queueHit(1, HitType.Typeless, random.of(DAMAGE))
        statAdvance("stat.agility", FAIL_XP)
    }

    private fun ProtectedAccess.leap(from: CoordGrid, to: CoordGrid, direction: Int) {
        exactMove(from, to, delay1 = 58, delay2 = if (to == SWAMP) 60 else 70, dir = direction)
    }

    private class Crossing(
        val landing: CoordGrid,
        val washedUp: CoordGrid,
        val fall: String,
        val direction: Int,
    )

    private companion object {
        val SOUTH_EDGE = CoordGrid(3440, 3329)
        val SWAMP = CoordGrid(3439, 3330)

        val NORTHWARD =
            Crossing(
                landing = CoordGrid(3440, 3331),
                washedUp = CoordGrid(3438, 3332),
                fall = "seq.human_wobbleandfall_l",
                direction = 1024,
            )
        val SOUTHWARD =
            Crossing(
                landing = CoordGrid(3441, 3329),
                washedUp = CoordGrid(3438, 3327),
                fall = "seq.human_wobbleandfall_r",
                direction = 0,
            )

        const val SUCCESS_XP = 15.0
        const val FAIL_XP = 2.0
        val DAMAGE = 2..7
    }
}
