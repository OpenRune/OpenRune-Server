package org.rsmod.api.combat

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.CombatAttack.NpcDefenceRoll
import org.rsmod.api.combat.commons.npc.attackRate
import org.rsmod.api.combat.commons.npc.combatPlayDefendAnim
import org.rsmod.api.combat.commons.npc.queueCombatRetaliate
import org.rsmod.api.combat.formulas.AccuracyFormulae
import org.rsmod.api.combat.formulas.MaxHitFormulae
import org.rsmod.api.combat.npc.lastAttack
import org.rsmod.api.combat.npc.resolveNpcAttack
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.hit.HitType
import org.rsmod.game.queue.WorldQueueList

internal class NvNCombat
@Inject
constructor(
    private val accuracy: AccuracyFormulae,
    private val maxHits: MaxHitFormulae,
    private val worldRepo: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val hitModifier: NpcHitModifier,
) {
    fun attack(access: StandardNpcAccess, target: Npc) {
        access.strike(target)
    }

    private fun StandardNpcAccess.strike(target: Npc) {
        if (actionDelay > mapClock) {
            return
        }
        actionDelay = mapClock + npc.attackRate()
        npc.lastAttack = mapClock
        playAttackFx()

        val attack = npc.resolveNpcAttack()
        val melee = attack is CombatAttack.NpcMelee
        val maxHit = if (melee) maxHits.getMeleeMaxHit(npc) else maxHits.getRangedMaxHit(npc)
        val damage = if (rollAccuracy(target, attack)) random.of(0..maxHit) else 0
        val flight = if (melee) 0 else FLIGHT_BASE + FLIGHT_PER_TILE * npc.distanceTo(target)
        val ticks = if (melee) 1 else flight / CLIENT_CYCLES_PER_TICK

        target.queueCombatRetaliate(npc, delay = if (melee) ticks else ticks + 1)
        target.combatPlayDefendAnim(clientDelay = flight)
        target.queueHit(
            source = npc,
            delay = queueDelay(target, ticks),
            type = if (melee) HitType.Melee else HitType.Ranged,
            damage = damage,
            modifier = hitModifier,
        )
        target.visType.paramOrNull(params.defend_sound)?.let { sound ->
            worldQueues.add(ticks) {
                if (target.isSlotAssigned) worldRepo.soundArea(target, sound, radius = SOUND_RADIUS)
            }
        }
    }

    private fun StandardNpcAccess.playAttackFx() {
        val type = npc.visType
        val npcAnim = type.paramOrNull(params.attack_anim_npc)
        val attackAnim = npcAnim ?: type.param(params.attack_anim)
        anim(RSCM.getReverseMapping(RSCMType.SEQ, attackAnim.id))
        val sound =
            type.paramOrNull(params.attack_sound_npc)
                ?: type.paramOrNull(params.attack_sound)?.takeIf { npcAnim == null }
        sound?.let { worldRepo.soundArea(npc, it, radius = SOUND_RADIUS) }
    }

    /** Casters have no spell for other npcs: they strike with their usually untrained Ranged. */
    private fun StandardNpcAccess.rollAccuracy(
        target: Npc,
        attack: CombatAttack.NpcAttack,
    ): Boolean =
        when (attack) {
            is CombatAttack.NpcMelee ->
                when (attack.defence) {
                    NpcDefenceRoll.SameStyle ->
                        accuracy.rollMeleeAccuracy(npc, target, attack.type, random)
                    NpcDefenceRoll.Ranged -> accuracy.rollRangedMeleeAccuracy(npc, target, random)
                    NpcDefenceRoll.Magic -> accuracy.rollMagicalMeleeAccuracy(npc, target, random)
                }
            is CombatAttack.NpcRanged ->
                if (attack.defence == NpcDefenceRoll.Magic) {
                    accuracy.rollMagicalRangedAccuracy(npc, target, random)
                } else {
                    accuracy.rollRangedAccuracy(npc, target, random)
                }
            is CombatAttack.NpcMagic -> accuracy.rollRangedAccuracy(npc, target, random)
        }

    /** A target that has yet to be processed this cycle will count this cycle towards its queues. */
    private fun StandardNpcAccess.queueDelay(target: Npc, ticks: Int): Int =
        if (target.processedMapClock == mapClock) ticks else ticks + 1

    private companion object {
        private const val FLIGHT_BASE = 46
        private const val FLIGHT_PER_TILE = 5
        private const val CLIENT_CYCLES_PER_TICK = 30
        private const val SOUND_RADIUS = 10
    }
}
