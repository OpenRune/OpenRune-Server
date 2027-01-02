package org.rsmod.content.areas.misc.revenantcaves

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.npc.events.NpcHitEvents
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcQueue
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

internal const val MALEDICTUS = "npc.wild_cave_superior"

internal val Npc.centre: CoordGrid
    get() = coords.translate(size / 2, size / 2)

/** Unlike the other revenants it strikes every player in reach at once, with spells in between. */
internal class Maledictus
@Inject
constructor(
    deps: BossDeps,
    private val spells: MaledictusSpells,
    private val awakening: MaledictusAwakening,
    private val supplies: MaledictusSupplies,
    private val npcDeath: NpcDeath,
) : BossPluginScript(deps) {
    override val spec: BossSpec =
        boss(MALEDICTUS) {
            stats(attackRate = ATTACK_RATE)

            val spike =
                ability("spike") {
                    anim("seq.npc_revenant_superior_attack_dot")
                    addVarn(MaledictusSpells.ATTACKS_LEFT, -1)
                    include(external(ENGAGE))
                    include(onEach(AllInRadius(MaledictusSpells.REACH), sequence(spikeShot, spikeHit)))
                }
            val airSurge =
                ability("air_surge") {
                    attackDelay = AIR_SURGE_RECOVERY
                    anim("seq.npc_revenant_superior_attack_melee", delay = AIR_SURGE_ANIM_DELAY)
                    include(external(AIR_SURGE))
                }
            val ice =
                ability("ice") {
                    attackDelay = SPELL_RECOVERY
                    anim("seq.npc_revenant_superior_attack_stun")
                    include(external(ICE))
                }
            val blood =
                ability("blood") {
                    attackDelay = SPELL_RECOVERY
                    anim("seq.npc_revenant_superior_attack_heal")
                    include(external(BLOOD))
                }

            phase("fight") {
                val spellDue = varnIs(MaledictusSpells.ATTACKS_LEFT, 0)
                val airIsNext = varnIs(MaledictusSpells.GROUND_SPELL_NEXT, 0)
                weightedSelectorRandom {
                    +random(spike, weight = 1, requires = !spellDue)
                    +random(airSurge, weight = 1, requires = spellDue and airIsNext)
                    +random(ice, weight = 1, requires = spellDue and !airIsNext and !isWeak)
                    +random(blood, weight = 1, requires = spellDue and !airIsNext and isWeak)
                }
            }
        }

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)
        deps.extensionRegistry.register(ENGAGE) { _, npc, _, _ ->
            deps.worldRepo.soundArea(npc.centre, "synth.growl6", radius = 10)
            spells.engage(npc)
        }
        deps.extensionRegistry.register(AIR_SURGE) { _, npc, target, _ ->
            spells.airSurge(npc, target)
        }
        deps.extensionRegistry.register(ICE) { _, npc, _, _ -> spells.ice(npc) }
        deps.extensionRegistry.register(BLOOD) { _, npc, _, _ -> spells.blood(npc) }
        val type = checkNotNull(ServerCacheManager.getNpc(MALEDICTUS))
        onEvent<NpcStateEvents.Spawn>(type.id) { spells.startCounting(npc) }
        onEvent<NpcHitEvents.Impact>(type.id) { awakening.stayForFight(npc) }
        onNpcQueue(type, "queue.death") {
            spells.cryOut(npc)
            npcDeath.deathWithDrops(this, npc.centre)
            supplies.give(npc)
        }
    }

    private companion object {
        private val spikeShot =
            projectile(
                spotanim = "spotanim.revenant_superior_standard_attack",
                config =
                    ProjectileConfig.fixed(
                        startHeight = 400,
                        endHeight = 50,
                        delay = 30,
                        travel = 60,
                        angle = 10,
                        progress = 32,
                    ),
            )

        private val spikeHit = hit {
            delay = SPIKE_HIT_DELAY
            damage(Accuracy(npcMaxHit(stats = Ranged)))
            type(Ranged)
            penetration(50)
            spotanim(
                "spotanim.dagannoth_arrow_spotanim_hit",
                height = 16,
                delay = 90,
                onAccuracy = true,
            )
            noReaction(retaliate = true)
        }

        private const val ENGAGE = "maledictus.engage"
        private const val AIR_SURGE = "maledictus.air_surge"
        private const val ICE = "maledictus.ice"
        private const val BLOOD = "maledictus.blood"

        // UNVERIFIED: the threshold; it still cast ice at 38% of its health and blood at 19%.
        private val isWeak = HpBelow(0.25)

        private const val ATTACK_RATE = 5
        private const val SPIKE_HIT_DELAY = 4
        private const val AIR_SURGE_RECOVERY = 7
        private const val AIR_SURGE_ANIM_DELAY = 30
        private const val SPELL_RECOVERY = 6
    }
}

/** The caves are singles-plus, but any number of players may fight the maledictus. */
internal class MaledictusAttackRule : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult =
        if (npc.isType(MALEDICTUS)) {
            NpcAttackValidateResult.BypassSingleWayPvnRestriction
        } else {
            NpcAttackValidateResult.Pass
        }
}
