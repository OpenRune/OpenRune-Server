package org.rsmod.content.bosses.vorkath

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.CurrentTarget
import org.rsmod.api.bosses.dsl.Self
import org.rsmod.api.bosses.dsl.Typeless
import org.rsmod.api.bosses.dsl.WithinMeleeRange
import org.rsmod.api.bosses.dsl.after
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.external
import org.rsmod.api.bosses.dsl.hit
import org.rsmod.api.bosses.dsl.hitDamageAtLeast
import org.rsmod.api.bosses.dsl.hitWithObj
import org.rsmod.api.bosses.dsl.mapSpotanim
import org.rsmod.api.bosses.dsl.sequence
import org.rsmod.api.bosses.dsl.targetWithin
import org.rsmod.api.bosses.dsl.unfreeze
import org.rsmod.api.bosses.dsl.whenever
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.runAbility
import org.rsmod.api.bosses.spec.DamageExpr
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.script.onNpcQueue
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The zombified spawn: walks at the frozen player and explodes on reaching them, for more the
 * healthier it still is. Either way it goes, Vorkath is told through [Vorkath.SPAWN_GONE].
 */
internal class VorkathSpawn
@Inject
constructor(
    deps: BossDeps,
    private val npcList: NpcList,
    private val npcDeath: NpcDeath,
    private val aiPlayerInteractions: AiPlayerInteractions,
) : BossPluginScript(deps) {

    override val spec =
        boss("npc.vorkath_spawn") {
            stats(attackRate = 1)

            val explode =
                ability("explode") {
                    transitionTo("spent")
                    anim("seq.ds2_spawn_attack")
                    include(
                        mapSpotanim("spotanim.watersurge_impact", Self, EXPLOSION_HEIGHT, EXPLOSION_DELAY)
                    )
                    soundTo("synth.abyssal_leech_suck")
                    soundTo("synth.waterblast_hit", delay = EXPLOSION_DELAY)
                    message(
                        "<col=ff3045>The spawn violently explodes, unfreezing you as it does so.</col>"
                    )
                    include(unfreeze())
                    include(after(1, blast(), requireAlive = false))
                }

            phase("hunt") {
                weightedSelectorRandom { +random(explode, weight = 1, requires = WithinMeleeRange) }
            }
            phase("spent") {}

            incoming {
                rule(hitWithObj("obj.39_crumble_undead") and hitDamageAtLeast(1)) { lethal() }
            }
        }

    private fun blast() =
        sequence(
            whenever(
                targetWithin(BLAST_REACH, Self),
                hit {
                    damage(DamageExpr.Custom { npc, _ -> blastDamage(npc) })
                    type(Typeless)
                    target = CurrentTarget
                    noReaction()
                },
            ),
            external(GONE),
        )

    private fun blastDamage(npc: Npc): Int =
        npc.hitpoints * BLAST_MAX_HIT / npc.baseHitpointsLvl.coerceAtLeast(1)

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)

        deps.extensionRegistry.register(HUNT) { _, npc, target, _ -> hunt(npc, target) }
        deps.extensionRegistry.register(GONE) { _, npc, target, _ -> remove(npc, target) }

        val type = checkNotNull(ServerCacheManager.getNpc("npc.vorkath_spawn".asRSCM(RSCMType.NPC)))
        onNpcQueue(type, "queue.death") { spawnDeath() }
    }

    /** The spawn stands still on the tick it crawls out of the egg. */
    private fun hunt(npc: Npc, target: Player) {
        deps.worldQueues.add(1) {
            if (!npc.isValidTarget() || !target.isValidTarget()) return@add
            npc.apRangeOverride = 1
            npc.actionDelay = NEVER_RETALIATE
            npc.apPlayer2(target, aiPlayerInteractions)
        }
    }

    private fun remove(npc: Npc, target: Player) {
        val vorkath = ownerOf(npc)
        if (npc.isSlotAssigned) deps.npcRepo.del(npc, Int.MAX_VALUE)
        if (vorkath != null) deps.runAbility(vorkath, target, Vorkath.SPAWN_GONE)
    }

    private suspend fun StandardNpcAccess.spawnDeath() {
        if (deps.encounter(npc).currentPhaseName == "spent") return
        noneMode()
        hideAllOps()
        delay(CRUMBLE_TICKS)
        val vorkath = ownerOf(npc)
        val target = vorkath?.let { deps.encounter(it).lastTarget }
        if (vorkath != null && target != null) {
            CombatEffects.unfreeze(target)
            target.mes("<col=229628>You become unfrozen as you kill the spawn.</col>")
            deps.runAbility(vorkath, target, Vorkath.SPAWN_GONE)
        }
        deps.worldRepo.soundArea(npc, "synth.abyssal_leech_death", radius = DEATH_SOUND_RADIUS)
        npcDeath.deathNoDrops(this)
    }

    private fun ownerOf(spawn: Npc): Npc? =
        npcList.firstOrNull {
            it.isType("npc.vorkath") && deps.encounter(it).hasOwnedNpc { owned -> owned === spawn }
        }

    internal companion object {
        const val HUNT = "vorkath_spawn.hunt"
        private const val GONE = "vorkath_spawn.gone"

        // Retaliating would swap its approach for a melee one, which can't explode diagonally.
        private const val NEVER_RETALIATE = Int.MAX_VALUE / 2

        private const val BLAST_MAX_HIT = 60
        private const val BLAST_REACH = 2
        private const val EXPLOSION_HEIGHT = 30
        private const val EXPLOSION_DELAY = 22
        private const val CRUMBLE_TICKS = 2
        private const val DEATH_SOUND_RADIUS = 12
    }
}
