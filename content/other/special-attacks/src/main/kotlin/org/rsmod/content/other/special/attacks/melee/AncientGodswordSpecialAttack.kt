package org.rsmod.content.other.special.attacks.melee

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.config.constants
import org.rsmod.api.config.refs.done.hitmark_groups
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.currentInstanceId
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseHitpointsLvl
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.stat.statHeal
import org.rsmod.api.specials.SpecialAttackManager
import org.rsmod.api.specials.SpecialAttackMap
import org.rsmod.api.specials.SpecialAttackRepository
import org.rsmod.api.specials.combat.MeleeSpecialAttack
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.hit.HitType
import org.rsmod.game.hit.Hitmark
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid

class AncientGodswordSpecialAttack
@Inject
constructor(
    private val worldQueues: WorldQueueList,
    private val players: PlayerList,
    private val npcs: NpcList,
    private val instances: InstanceManager,
) : SpecialAttackMap {
    private val marks = mutableListOf<Mark>()

    override fun SpecialAttackRepository.register(manager: SpecialAttackManager) {
        val sacrifice = BloodSacrifice(manager)
        registerMelee("obj.ancient_godsword", sacrifice)
        registerMelee("obj.br_ancient_godsword", sacrifice)
    }

    private inner class BloodSacrifice(private val manager: SpecialAttackManager) :
        MeleeSpecialAttack {
        override suspend fun ProtectedAccess.attack(
            target: Npc,
            attack: CombatAttack.Melee,
        ): Boolean {
            strike(target, attack)
            return true
        }

        override suspend fun ProtectedAccess.attack(
            target: Player,
            attack: CombatAttack.Melee,
        ): Boolean {
            strike(target, attack)
            return true
        }

        private fun ProtectedAccess.strike(target: PathingEntity, attack: CombatAttack.Melee) {
            anim("seq.ngs_special_player")
            spotanim(
                spot = "spotanim.ngs_special_spotanim",
                slot = constants.spotanim_slot_combat,
                height = 96,
            )
            soundSynth("synth.godwars_godsword_special_attack")

            val damage =
                manager.rollMeleeDamage(
                    source = this,
                    target = target,
                    attack = attack,
                    accuracyMultiplier = 2.0,
                    maxHitMultiplier = 1.1,
                )
            manager.giveCombatXp(this, target, attack, damage)
            manager.queueMeleeHit(this, target, damage)
            manager.continueCombat(this, target)

            if (damage > 0) {
                mark(player, target)
            }
        }
    }

    private fun mark(attacker: Player, target: PathingEntity) {
        val mark =
            Mark(
                attacker = attacker.uid,
                targetPlayer = (target as? Player)?.uid,
                targetNpc = (target as? Npc)?.uid,
                attackerInstance = attacker.currentInstanceId()?.value,
                targetInstance = targetInstance(target),
                lastCoords = target.coords,
            )
        marks += mark
        watch(mark, SACRIFICE_TICKS)
    }

    private fun watch(mark: Mark, remaining: Int) {
        worldQueues.add(1) {
            if (mark.resolved) {
                return@add
            }
            val attacker = mark.attacker.resolve(players)
            val target = resolveTarget(mark)
            if (attacker == null || !attacker.isValidTarget() || target == null || !alive(target)) {
                finish(mark)
                return@add
            }
            if (cancelled(mark, attacker, target)) {
                finish(mark)
                return@add
            }
            mark.lastCoords = target.coords
            if (remaining <= 1) {
                finish(mark)
                sacrifice(attacker, target)
            } else {
                watch(mark, remaining - 1)
            }
        }
    }

    private fun cancelled(mark: Mark, attacker: Player, target: PathingEntity): Boolean {
        if (target.pendingTeleport || target.pendingTelejump) {
            return true
        }
        if (attacker.currentInstanceId()?.value != mark.attackerInstance) {
            return true
        }
        if (targetInstance(target) != mark.targetInstance) {
            return true
        }
        if (target.coords.level != mark.lastCoords.level) {
            return true
        }
        return tileJump(mark.lastCoords, target.coords) > MAX_RUN_DISTANCE
    }

    private fun sacrifice(attacker: Player, target: PathingEntity) {
        if (target.coords.level != attacker.coords.level) {
            return
        }
        if (target.distanceTo(attacker) >= ESCAPE_DISTANCE) {
            return
        }
        val damage = sacrificeDamage(target)
        val dealt =
            when (target) {
                is Player ->
                    target.queueHit(
                        source = attacker,
                        delay = 1,
                        type = HitType.Typeless,
                        damage = damage,
                        modifier = NoopPlayerHitModifier,
                    )
                is Npc ->
                    target.queueHit(
                        source = attacker,
                        delay = 1,
                        type = HitType.Typeless,
                        damage = damage,
                        modifier = NOOP_NPC_HIT_MODIFIER,
                    )
            }
        val heal =
            bloodSacrificeHeal(
                targetMaxHitpoints = maxHitpoints(target),
                targetIsPlayer = target is Player,
                damageDealt = min(dealt.damage, currentHitpoints(target)),
            )
        if (heal > 0) {
            val attackerUid = attacker.uid
            worldQueues.add(1) {
                val healedAttacker = attackerUid.resolve(players) ?: return@add
                if (!healedAttacker.isValidTarget()) {
                    return@add
                }
                applyHeal(healedAttacker, heal)
            }
        }
    }

    private fun applyHeal(attacker: Player, heal: Int) {
        val before = attacker.hitpoints
        attacker.statHeal("stat.hitpoints", heal, 0)
        val healed = attacker.hitpoints - before
        if (healed > 0) {
            val hitmark = hitmark_groups.heal.lit.asRSCM(RSCMType.HITMARK)
            attacker.showHitmark(
                Hitmark.fromNoSource(
                    self = hitmark,
                    source = hitmark,
                    public = hitmark,
                    damage = healed,
                    delay = 0,
                )
            )
        }
    }

    private fun resolveTarget(mark: Mark): PathingEntity? =
        mark.targetPlayer?.resolve(players) ?: mark.targetNpc?.resolve(npcs)

    private fun targetInstance(target: PathingEntity): Long? =
        when (target) {
            is Player -> target.currentInstanceId()?.value
            is Npc -> instances.instanceForNpc(target)?.value
        }

    private fun finish(mark: Mark) {
        mark.resolved = true
        marks.remove(mark)
    }

    private class Mark(
        val attacker: PlayerUid,
        val targetPlayer: PlayerUid?,
        val targetNpc: NpcUid?,
        val attackerInstance: Long?,
        val targetInstance: Long?,
        var lastCoords: CoordGrid,
        var resolved: Boolean = false,
    )

    private companion object {
        const val SACRIFICE_TICKS = 9
        const val ESCAPE_DISTANCE = 5
        const val MAX_RUN_DISTANCE = 2
        val NOOP_NPC_HIT_MODIFIER = NpcHitModifier {}
    }
}

internal fun bloodSacrificeHeal(
    targetMaxHitpoints: Int,
    targetIsPlayer: Boolean,
    damageDealt: Int,
): Int {
    val cap = if (targetIsPlayer) PLAYER_HEAL_CAP else NPC_HEAL_CAP
    val raw = min(cap, targetMaxHitpoints * HEAL_PERCENT / 100)
    return min(raw, damageDealt.coerceAtLeast(0))
}

internal fun sacrificeDamage(target: PathingEntity): Int =
    if (target is Npc && target.visGameval in MELEE_ONLY_NPCS) {
        0
    } else {
        SACRIFICE_DAMAGE
    }

private fun maxHitpoints(target: PathingEntity): Int =
    when (target) {
        is Player -> target.baseHitpointsLvl
        is Npc -> target.baseHitpointsLvl
    }

private fun currentHitpoints(target: PathingEntity): Int =
    when (target) {
        is Player -> target.hitpoints
        is Npc -> target.hitpoints
    }

private fun alive(target: PathingEntity): Boolean =
    when (target) {
        is Player -> target.isValidTarget()
        is Npc -> target.isSlotAssigned && target.isVisible && target.hitpoints > 0
    }

private fun tileJump(from: CoordGrid, to: CoordGrid): Int =
    max(abs(from.x - to.x), abs(from.z - to.z))

private const val SACRIFICE_DAMAGE = 25
private const val HEAL_PERCENT = 15
private const val NPC_HEAL_CAP = 25
private const val PLAYER_HEAL_CAP = 15

private val MELEE_ONLY_NPCS =
    setOf(
        "npc.warguild_cyclops1",
        "npc.warguild_cyclops2",
        "npc.warguild_cyclops3",
        "npc.warguild_cyclops4",
        "npc.warguild_cyclops5",
        "npc.warguild_cyclops6",
        "npc.warguild_cyclops1_high",
        "npc.warguild_cyclops2_high",
        "npc.warguild_cyclops3_high",
        "npc.warguild_cyclops4_high",
        "npc.warguild_cyclops5_high",
        "npc.warguild_cyclops6_high",
        "npc.warguild_bronze_armour",
        "npc.warguild_iron_armour",
        "npc.warguild_steel_armour",
        "npc.warguild_black_armour",
        "npc.warguild_mithril_armour",
        "npc.warguild_adamant_armour",
        "npc.warguild_rune_armour",
    )
