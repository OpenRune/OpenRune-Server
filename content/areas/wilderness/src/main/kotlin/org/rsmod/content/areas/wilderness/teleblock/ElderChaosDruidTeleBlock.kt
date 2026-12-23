package org.rsmod.content.areas.wilderness.teleblock

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.npc.NpcAttackHook
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.proj.ProjAnim

/** Elder Chaos druids recast during the immunity, and even before the running block has ended. */
internal class ElderChaosDruidTeleBlock
@Inject
constructor(
    private val worldRepo: WorldRepository,
    private val random: GameRandom,
    private val mapClock: MapClock,
) : NpcAttackHook {
    override fun onAttack(npc: Npc, target: Player) {}

    override fun replacesAttack(npc: Npc, target: Player): Boolean {
        val blocked = target.teleBlockTicks >= RECAST_TICKS
        if (blocked || npc.visType.gameval != "npc.wilderness_chaos_druid") {
            return false
        }
        // UNVERIFIED: ten of the twelve recorded first chances were taken.
        if (random.randomBoolean(6)) {
            return false
        }
        cast(npc, target)
        return true
    }

    private fun cast(npc: Npc, target: Player) {
        npc.actionDelay = mapClock.cycle + TICKS_UNTIL_NEXT_ATTACK
        npc.anim("seq.human_casting_tele_block")

        val travel = "spotanim.teleport_reverse".asRSCM(RSCMType.SPOTANIM)
        val projectile =
            ProjAnim.fromCoordToPlayer(npc.coords, target, travel, "projanim.npc_tele_block")
        val impactDelay = projectile.durations.clientDelay
        worldRepo.projAnim(projectile)
        worldRepo.soundArea(npc, "synth.teleportblock_cast", radius = SOUND_RADIUS)
        worldRepo.soundArea(target, "synth.teleportblock_impact", impactDelay, radius = SOUND_RADIUS)
        target.spotanim("spotanim.tele_block_impact", impactDelay)

        target.teleBlock("an Elder Chaos druid")
    }

    private companion object {
        const val RECAST_TICKS = 20
        const val TICKS_UNTIL_NEXT_ATTACK = 2
        const val SOUND_RADIUS = 10
    }
}
