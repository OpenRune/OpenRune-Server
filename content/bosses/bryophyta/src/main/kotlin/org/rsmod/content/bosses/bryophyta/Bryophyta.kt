package org.rsmod.content.bosses.bryophyta

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import java.util.IdentityHashMap
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.dsl.poison as poisonEffect
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossExtensionContext
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.combat.manager.PlayerAttackManager
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.combat.weapon.types.AttackTypes
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.mechanics.toxins.impl.PlayerPoison
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.events.AttackKind
import org.rsmod.api.player.events.PlayerAttackEvents
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.script.onPlayerAttackPrepare
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.interact.InteractionNpc
import org.rsmod.plugin.scripts.ScriptContext

class Bryophyta
@Inject
constructor(
    deps: BossDeps,
    private val aiPlayerInteractions: AiPlayerInteractions,
    private val instances: InstanceManager,
    private val attackStyles: AttackStyles,
    private val attackTypes: AttackTypes,
    private val attackManager: PlayerAttackManager,
    private val npcDeath: NpcDeath,
) : BossPluginScript(deps) {

    private var Player.bryophytaKills by intVarp("varp.total_bryophyta_kills")

    private val growthlings = IdentityHashMap<Npc, MutableList<Npc>>()
    private val growthlingOwner = IdentityHashMap<Npc, Npc>()

    private val growthlingsAlive = Condition.Custom { npc, _ -> hasLivingGrowthlings(npc) }

    private val poisonCondition =
        Condition.Custom { _, target ->
            target != null && target.members && !PlayerPoison.isPoisoned(target)
        }

    private val summonRequirements =
        HpBelow(0.75, inclusive = true) and
            (varnIs(GROWTHLING_COOLDOWN, 0) or varnExpired(GROWTHLING_COOLDOWN)) and
            Condition.Custom { npc, target ->
                target != null &&
                    (target.interaction as? InteractionNpc)?.target === npc &&
                    !hasTrackedGrowthlings(npc)
            }

    private val summonChance = chance(1, SUMMON_CHANCE)

    private val growthlingSummon =
        sequence(
            summon(
                npc = BryophytaGrowthling.NPC,
                count = GROWTHLING_COUNT,
                radius = GROWTHLING_RADIUS,
                mode = NpcMode.OpPlayer2,
                duration = Int.MAX_VALUE,
                onSummon = GROWTHLING_SUMMON,
                owned = true,
            ),
            setVarn(GROWTHLING_COOLDOWN, Now + GROWTHLING_COOLDOWN_TICKS),
        )

    private val summonRoll = whenever(summonRequirements and summonChance, growthlingSummon)

    private val hitSummonRoll = whenever(summonChance, growthlingSummon)

    override fun ScriptContext.startup() {
        BossCombat.register(
            this,
            spec,
            deps,
            onLethal = { npc -> onBossKilled(npc) },
            onModifyHit = { onBossHit(npc, hit) },
        )

        deps.extensionRegistry.register(GROWTHLING_SUMMON) { context ->
            onGrowthlingSummoned(context)
        }

        val growthlingType =
            ServerCacheManager.getNpc(BryophytaGrowthling.NPC.asRSCM(RSCMType.NPC))!!
        onOpNpcU(BryophytaGrowthling.NPC) {
            val npc = it.npc
            val weapon = it.objType ?: return@onOpNpcU
            if (!BryophytaGrowthling.isAxeOrSecateurs(weapon)) {
                player.mes(TOO_STRONG_MESSAGE)
                return@onOpNpcU
            }
            pruneGrowthling(npc, awardXp = false)
        }
        onModifyNpcHit(growthlingType) { onGrowthlingHit(npc, hit) }
        onPlayerAttackPrepare { onGrowthlingAttackPrepare(this) }
        onNpcQueue(growthlingType, "queue.death") {
            npcDeath.deathNoDrops(this, deathDelay = GROWTHLING_DEATH_TICKS)
        }

        onEvent<NpcStateEvents.Delete> {
            if (npc.isType(BryophytaGrowthling.NPC)) {
                onGrowthlingDeleted(npc)
            } else if (npc.isType(BOSS_NPC)) {
                growthlings.remove(npc)?.forEach { growthlingOwner.remove(it) }
            }
        }
    }

    override val spec =
        boss(BOSS_NPC) {
            stats(attackRate = ATTACK_RATE)

            val melee =
                ability("melee") {
                    anim("seq.giant_update_moss_attack")
                    hit {
                        damage(Accuracy(Roll(0..16), meleeAttackType = MeleeAttackType.Crush))
                        type(Melee)
                        onHit(poisonEffect(condition = poisonCondition))
                    }
                }

            val magic =
                ability("magic") {
                    anim("seq.giant_basic_spell")
                    sound("synth.earthblast_cast_and_fire")
                    projectile {
                        spotanim = "spotanim.earthblast_travel"
                        travel = "projanim.bryophyta_earthblast"
                        hit {
                            spotanim("spotanim.earthblast_impact", height = 124)
                            missSpotanim("spotanim.earthblast_impact")
                            missSound("synth.spellfail")
                            damage(Accuracy(Roll(0..10)))
                            type(Magic)
                            onHit(poisonEffect(condition = poisonCondition))
                        }
                    }
                }

            val summonAbility = ability(SUMMON_ABILITY, hitSummonRoll)
            onIncomingHit(
                summonAbility,
                requires = summonRequirements and hitDamageAtLeast(1),
            )

            phase("combat", lockMovement = true) {
                attackRate = ATTACK_RATE
                weightedSelectorRandom {
                    +random(melee, weight = 1, requires = WithinMeleeRange)
                    +random(magic, weight = 1)
                }
                every(ATTACK_RATE, summonRoll)
            }

            incoming {
                rule(growthlingsAlive) {
                    cap(0)
                }
            }
        }

    private suspend fun ProtectedAccess.pruneGrowthling(
        growthling: Npc,
        awardXp: Boolean,
    ) {
        if (growthling.hitpoints <= 0) return
        player.mes(BryophytaGrowthling.PRUNE_MESSAGE, ChatType.Spam)
        BryophytaGrowthling.prune(
            player = player,
            npc = growthling,
            awardXp = awardXp,
            attackStyles = attackStyles,
            attackTypes = attackTypes,
            attackManager = attackManager,
        )
        delay(1)
    }

    private fun onBossHit(npc: Npc, hit: HitBuilder) {
        if (hasLivingGrowthlings(npc) && hit.sourceUid != null) {
            hit.damage = 0
        }
    }

    private fun onGrowthlingSummoned(context: BossExtensionContext) {
        val growthling = context.npc
        growthling.respawns = false
        val target = context.targetOrNull ?: return
        val boss = (target.interaction as? InteractionNpc)?.target ?: return
        growthlings.getOrPut(boss) { mutableListOf() } += growthling
        growthlingOwner[growthling] = boss
        growthling.opPlayer2(target, aiPlayerInteractions)
        deps.worldRepo.spotanimMap(
            SpotanimType(SMOKE_SPOTANIM.asRSCM(RSCMType.SPOTANIM)),
            growthling.coords,
        )
        deps.worldRepo.soundArea(boss.coords, "synth.smokepuff", radius = 5)
    }

    internal fun onGrowthlingAttackPrepare(event: PlayerAttackEvents.AttackPrepare) {
        if (event.kind != AttackKind.Melee) return
        val growthling = event.target as? Npc ?: return
        if (!growthling.isType(BryophytaGrowthling.NPC)) return
        if (growthling.hitpoints <= 0) return
        val weapon = event.weapon ?: return
        if (!BryophytaGrowthling.isOneClick(weapon)) return
        event.cycles = 1
        event.player.mes(BryophytaGrowthling.PRUNE_MESSAGE, ChatType.GameMessage)
        BryophytaGrowthling.prune(
            player = event.player,
            npc = growthling,
            awardXp = true,
            attackStyles = attackStyles,
            attackTypes = attackTypes,
            attackManager = attackManager,
        )
    }

    internal fun onGrowthlingHit(growthling: Npc, hit: HitBuilder) {
        if (!hit.isFromPlayer) return
        if (growthling.hitpoints <= 0) {
            hit.damage = 0
            return
        }
        val attacker = hit.sourceUid?.let { PlayerUid(it).resolve(deps.playerList) } ?: return
        if (growthling.hitpoints - hit.damage <= 0) {
            hit.damage = (growthling.hitpoints - 1).coerceAtLeast(0)
        }
        if (BryophytaGrowthling.isAxeOrSecateurs(hit.righthandType())) return
        if (growthling.vars[GROWTHLING_WARNED] == 0) {
            growthling.vars[GROWTHLING_WARNED] = 1
            attacker.mes(CUT_MESSAGE)
        }
    }

    private fun onGrowthlingDeleted(growthling: Npc) {
        val boss = growthlingOwner.remove(growthling) ?: return
        val list = growthlings[boss] ?: return
        list.remove(growthling)
        if (list.isEmpty() && boss.isSlotAssigned && boss.hitpoints > 0) {
            boss.vars[GROWTHLING_COOLDOWN] = deps.mapClock.cycle + GROWTHLING_COOLDOWN_TICKS
        }
    }

    private fun hasLivingGrowthlings(boss: Npc): Boolean {
        val list = growthlings[boss] ?: return false
        return list.any { it.isSlotAssigned && it.hitpoints > 0 }
    }

    private fun hasTrackedGrowthlings(boss: Npc): Boolean {
        val list = growthlings[boss] ?: return false
        list.removeIf { !it.isSlotAssigned }
        return list.isNotEmpty()
    }

    private fun onBossKilled(npc: Npc) {
        val player = killer(npc) ?: return
        player.bryophytaKills += 1
        player.mes("Your Bryophyta kill count is: <col=ff0000>${player.bryophytaKills}</col>.")
    }

    private fun killer(npc: Npc): Player? {
        npc.findHero(deps.playerList)?.let { return it }
        val instanceId = instances.instanceForNpc(npc) ?: return null
        val session = instances.sessionForId(instanceId) ?: return null
        return deps.playerList.firstOrNull { it.uuid in session.occupants }
    }

    private companion object {
        private const val BOSS_NPC = "npc.gb_mossgiant"
        private const val SMOKE_SPOTANIM = "spotanim.smokepuff_large"
        private const val SUMMON_ABILITY = "summon_growthlings"
        private const val GROWTHLING_SUMMON = "bryophyta.summon_growthlings"
        private const val GROWTHLING_COOLDOWN = "varn.bryophyta_growthling_cooldown"
        private const val GROWTHLING_WARNED = "varn.bryophyta_growthling_warned"

        private const val ATTACK_RATE = 6
        private const val SUMMON_CHANCE = 5
        private const val GROWTHLING_COUNT = 3
        private const val GROWTHLING_RADIUS = 3
        private const val GROWTHLING_COOLDOWN_TICKS = 20
        private const val GROWTHLING_DEATH_TICKS = 2

        private const val CUT_MESSAGE = "Cut the growthling down with an axe or secateurs."
        private const val TOO_STRONG_MESSAGE = "The Growthling is too strong to be hurt by that!"
    }
}
