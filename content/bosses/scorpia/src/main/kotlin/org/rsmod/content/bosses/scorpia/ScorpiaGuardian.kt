package org.rsmod.content.bosses.scorpia

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ProjAnimType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.runtime.ownerOf
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.npc.heal
import org.rsmod.api.route.RouteFactory
import org.rsmod.game.entity.Npc
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

class ScorpiaGuardian
@Inject
constructor(deps: BossDeps, private val routeFactory: RouteFactory) : BossPluginScript(deps) {

    override val spec =
        boss("npc.scorpia_guardian") {
            ambient()
            stats(attackRate = HEAL_RATE)

            // Re-entering the phase restarts its exit timer, so only a guardian that has gone
            // [ABANDON_TICKS] without healing leaves.
            val mend =
                ability("mend") {
                    include(external(MEND))
                    transitionTo(PHASE_TENDING)
                }
            val leave = ability("leave", external(LEAVE))

            phase(PHASE_TENDING, exitAfter = ABANDON_TICKS, nextPhase = PHASE_LEAVING) {
                weightedSelectorRandom { +random(mend, weight = 1, requires = canMend) }
            }
            phase(PHASE_LEAVING) { entry = "leave" }

            every(1, external(FOLLOW))
            triggers { on(!queenAlive) runs run(leave) }
        }

    private val queenAlive: Condition
        get() = Condition.Custom { guardian, _ -> queenOf(guardian) != null }

    private val canMend: Condition
        get() =
            Condition.Custom { guardian, _ ->
                val queen = queenOf(guardian)
                queen != null &&
                    queen.hitpoints < queen.baseHitpointsLvl &&
                    guardian.distanceTo(queen) in HEAL_REACH
            }

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)
        deps.extensionRegistry.register(MEND) { context -> mend(context.npc) }
        deps.extensionRegistry.register(FOLLOW) { context -> follow(context.npc) }
        deps.extensionRegistry.register(LEAVE) { context -> leave(context.npc) }
    }

    private fun queenOf(guardian: Npc): Npc? =
        deps.ownerOf(guardian)?.takeIf { it.isSlotAssigned && it.hitpoints > 0 }

    private fun mend(guardian: Npc) {
        val queen = queenOf(guardian) ?: return
        val curse = "spotanim.curse_travel".asRSCM(RSCMType.SPOTANIM)
        guardian.faceNpc(queen)
        deps.worldRepo.projAnim(ProjAnim.fromNpcToNpc(guardian, queen, curse, HEAL_FLIGHT))
        queen.heal(HEAL_AMOUNT, showHitsplat = true)
    }

    private fun follow(guardian: Npc) {
        val queen = queenOf(guardian) ?: return
        if (guardian.distanceTo(queen) == 1) {
            guardian.abortRoute()
            return
        }
        val route = routeFactory.create(guardian.avatar, queen.avatar)
        guardian.walk(route.map { CoordGrid(it.x, it.z, it.level) })
    }

    private fun leave(guardian: Npc) {
        if (guardian.isSlotAssigned) deps.npcRepo.del(guardian, Int.MAX_VALUE)
    }

    private companion object {
        private const val PHASE_TENDING = "tending"
        private const val PHASE_LEAVING = "leaving"

        private const val MEND = "scorpia.guardian_mend"
        private const val FOLLOW = "scorpia.guardian_follow"
        private const val LEAVE = "scorpia.guardian_leave"

        private const val HEAL_RATE = 3
        private const val HEAL_AMOUNT = 8
        private const val ABANDON_TICKS = 25

        /** Starts at 1: a guardian underneath her can't heal her. */
        private val HEAL_REACH = 1..3

        // UNVERIFIED: flight heights and timing.
        private val HEAL_FLIGHT =
            ProjAnimType(
                startHeight = 172,
                endHeight = 100,
                delay = 57,
                angle = 15,
                lengthAdjustment = 18,
                progress = 64,
                stepMultiplier = 5,
            )
    }
}
