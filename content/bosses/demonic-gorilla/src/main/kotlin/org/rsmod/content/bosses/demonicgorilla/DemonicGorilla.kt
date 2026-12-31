package org.rsmod.content.bosses.demonicgorilla

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossEncounter
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.DamageExpr
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.npc.events.NpcHitEvents
import org.rsmod.api.npc.hit.FULL_STYLE_PROTECTION
import org.rsmod.api.npc.isAliveInWorld
import org.rsmod.api.player.events.PlayerHitEvents
import org.rsmod.api.script.onEvent
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DemonicGorilla @Inject constructor(private val deps: BossDeps, private val npcList: NpcList) :
    PluginScript() {

    private val forms: List<Map<GorillaStyle, NpcServerType>> =
        GORILLA_FORMS.map { form ->
            form.mapValues { (_, name) ->
                requireNotNull(ServerCacheManager.getNpc(name)) { "Missing npc type: $name" }
            }
        }

    private val formByTypeId: Map<Int, Map<GorillaStyle, NpcServerType>> =
        forms.flatMap { form -> form.values.map { it.id to form } }.toMap()

    private val prayerByTypeId: Map<Int, GorillaStyle> =
        forms.flatMap { form -> form.map { (style, type) -> type.id to style } }.toMap()

    val spec: BossSpec =
        boss(*GORILLA_FORMS.flatMap { it.values }.toTypedArray()) {
            stats(attackRate = ATTACK_RATE)

            val meleeAttack =
                ability("melee_attack") {
                    anim(MELEE_ATTACK_SEQ)
                    soundTo(MELEE_ATTACK_SOUND)
                    hit {
                        damage(Accuracy(Roll(0..MAX_HIT), meleeAttackType = MeleeAttackType.Crush))
                        type(Melee)
                        delay = MELEE_HIT_DELAY
                    }
                }
            val rangedAttack =
                ability("ranged_attack") {
                    anim(RANGED_ATTACK_SEQ)
                    projectile {
                        spotanim = RANGED_PROJECTILE_SPOT
                        config = RANGED_PROJECTILE_CONFIG
                        landing = landingFx(RANGED_IMPACT_SPOT, synth = RANGED_IMPACT_SOUND)
                        hit {
                            damage(Accuracy(Roll(0..MAX_HIT)))
                            type(Ranged)
                        }
                    }
                }
            val magicAttack =
                ability("magic_attack") {
                    anim(MAGIC_ATTACK_SEQ)
                    soundTo(MAGIC_ATTACK_SOUND)
                    projectile {
                        spotanim = MAGIC_PROJECTILE_SPOT
                        config = MAGIC_PROJECTILE_CONFIG
                        landing =
                            landingFx(
                                MAGIC_IMPACT_SPOT,
                                height = MAGIC_IMPACT_HEIGHT,
                                synth = MAGIC_IMPACT_SOUND,
                            )
                        hit {
                            damage(Accuracy(Roll(0..MAX_HIT)))
                            type(Magic)
                        }
                    }
                }

            val boulder =
                ability("boulder") {
                    anim(SMASH_CHEST_SEQ)
                    include(boulderDrop())
                }

            phase(GorillaStyle.Melee.phase) {
                weightedSelectorRandom { +random(meleeAttack, weight = 1) }
            }
            phase(GorillaStyle.Ranged.phase) {
                weightedSelectorRandom {
                    +random(rangedAttack, weight = 4)
                    +random(boulder, weight = 1)
                }
            }
            phase(GorillaStyle.Magic.phase) {
                weightedSelectorRandom {
                    +random(magicAttack, weight = 4)
                    +random(boulder, weight = 1)
                }
            }
        }

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps, onModifyHit = { countTowardsPrayer(this) })

        onEvent<NpcStateEvents.Create> { if (npc.type.id in formByTypeId) prepare(npc) }
        onEvent<NpcStateEvents.Respawn> { if (npc.type.id in formByTypeId) prepare(npc) }
        onEvent<PlayerHitEvents.Impact> { onAttackImpact(player, hit) }
    }

    private fun boulderDrop(): Effect =
        withTile(
            "boulder",
            CurrentTargetTile,
            sequence(
                projectile(
                    spotanim = BOULDER_TELEGRAPH_SPOT,
                    config =
                        ProjectileConfig.fixed(
                            startHeight = BOULDER_PROJ_START_HEIGHT,
                            endHeight = BOULDER_PROJ_END_HEIGHT,
                            delay = BOULDER_PROJ_START_DELAY,
                            travel = BOULDER_PROJ_TRAVEL,
                            angle = BOULDER_PROJ_ANGLE,
                            progress = PROJECTILE_PROGRESS,
                        ),
                    target = tile("boulder"),
                    from = tile("boulder"),
                ),
                after(
                    BOULDER_WINDUP_TICKS,
                    sequence(
                        mapSpotanim(
                            BOULDER_IMPACT_SPOT,
                            tile("boulder"),
                            height = BOULDER_IMPACT_HEIGHT,
                        ),
                        sound(
                            BOULDER_IMPACT_SOUND,
                            radius = BOULDER_SOUND_RADIUS,
                            at = tile("boulder"),
                        ),
                        whenever(
                            targetWithin(0, of = tile("boulder")),
                            hit(
                                damage = DamageExpr.PercentOfTargetHp(BOULDER_DAMAGE_FRACTION),
                                type = Typeless,
                            ),
                        ),
                    ),
                    requireAlive = false,
                ),
            ),
        )

    /** A gorilla appears praying against melee and picks its real prayer a tick later. */
    private fun prepare(npc: Npc) {
        npc.vars[MISS_STREAK] = 0
        npc.vars[PROTECT_DAMAGE] = 0
        npc.vars[PROTECT_HITS] = 0
        protectAgainstPrayedStyle(npc)

        val style = GorillaStyle.entries[deps.random.of(GorillaStyle.entries.size)]
        fightWith(npc, deps.encounter(npc), style)

        deps.worldQueues.add(1) {
            if (!npc.isAliveInWorld()) return@add
            pray(npc, GorillaStyle.entries[deps.random.of(GorillaStyle.entries.size)])
        }
    }

    private fun fightWith(npc: Npc, encounter: BossEncounter, style: GorillaStyle) {
        encounter.transitionTo(style.phase, deps.mapClock.cycle)
        npc.apRangeOverride = if (style == GorillaStyle.Melee) null else RANGED_MAGIC_AP_RANGE
    }

    private fun countTowardsPrayer(event: NpcHitEvents.Modify) {
        if (!event.hit.isFromPlayer) return
        val style = GorillaStyle.of(event.hit.type) ?: return
        val npc = event.npc
        if (style == prayerByTypeId[npc.visType.id]) return

        npc.vars[PROTECT_DAMAGE] += event.hit.damage
        npc.vars[PROTECT_HITS] += 1
        val switchDue =
            npc.vars[PROTECT_HITS] >= PROTECT_HIT_THRESHOLD &&
                npc.vars[PROTECT_DAMAGE] >= PROTECT_DAMAGE_THRESHOLD
        if (switchDue) pray(npc, style)
    }

    /**
     * Shows the new prayer at once, but it only protects from the next tick on: every hit of the
     * attack that forced the switch still lands.
     */
    @OptIn(InternalApi::class)
    private fun pray(npc: Npc, style: GorillaStyle) {
        val type = formByTypeId.getValue(npc.type.id).getValue(style)
        npc.vars[PROTECT_DAMAGE] = 0
        npc.vars[PROTECT_HITS] = 0
        npc.resetAnim()
        npc.anim(SMASH_CHEST_SEQ)
        npc.transmog(type, Int.MAX_VALUE)
        npc.assignUid()
        deps.encounter(npc).nextAttackTick = deps.mapClock.cycle + ATTACK_RATE
        deps.worldQueues.add(1) { if (npc.isAliveInWorld()) protectAgainstPrayedStyle(npc) }
    }

    private fun protectAgainstPrayedStyle(npc: Npc) {
        val prayed = prayerByTypeId[npc.visType.id]
        for (style in GorillaStyle.entries) {
            npc.vars[style.protectVarn] = if (style == prayed) FULL_STYLE_PROTECTION else 0
        }
    }

    private fun onAttackImpact(target: Player, hit: Hit) {
        if (!hit.isFromNpc || hit.type == HitType.Typeless) return
        val npc = hit.resolveNpcSource(npcList) ?: return
        if (npc.type.id !in formByTypeId) return
        if (hit.damage > 0) {
            npc.vars[MISS_STREAK] = 0
            return
        }
        npc.vars[MISS_STREAK] += 1
        if (npc.vars[MISS_STREAK] < MISS_STREAK_THRESHOLD) return
        npc.vars[MISS_STREAK] = 0

        val encounter = deps.encounter(npc)
        val wait = encounter.lastAbilityTick + STYLE_SWITCH_DELAY - deps.mapClock.cycle
        if (wait <= 0) {
            reconsiderStyle(npc, encounter, target)
            return
        }
        val uid = target.uid
        deps.worldQueues.add(wait) {
            val player = uid.resolve(deps.playerList) ?: return@add
            if (npc.isAliveInWorld() && deps.encounterRegistry.isActive(encounter)) {
                reconsiderStyle(npc, encounter, player)
            }
        }
    }

    /** Picks among the styles [target] isn't praying against, which may be the current one again. */
    private fun reconsiderStyle(npc: Npc, encounter: BossEncounter, target: Player) {
        val open = GorillaStyle.entries.filterNot { encounter.evaluate(it.blocked, target) }
        val next = open[deps.random.of(open.size)]
        if (next.phase == encounter.currentPhaseName) return
        fightWith(npc, encounter, next)
        npc.say(STYLE_SWITCH_CRY)
    }

    private companion object {
        private const val PROTECT_DAMAGE = "varn.gorilla_protect_damage"
        private const val PROTECT_HITS = "varn.gorilla_protect_hits"
        private const val MISS_STREAK = "varn.gorilla_miss_streak"

        private const val ATTACK_RATE = 5
        private const val RANGED_MAGIC_AP_RANGE = 7
        private const val MAX_HIT = 30
        private const val MELEE_HIT_DELAY = 1

        private const val MISS_STREAK_THRESHOLD = 3
        private const val STYLE_SWITCH_DELAY = 2
        private const val STYLE_SWITCH_CRY = "Rhaaaaaaa!"
        private const val PROTECT_HIT_THRESHOLD = 4
        private const val PROTECT_DAMAGE_THRESHOLD = 70

        private const val SMASH_CHEST_SEQ = "seq.demonic_gorilla_smash_chest"

        private const val BOULDER_WINDUP_TICKS = 5

        // UNVERIFIED: the share comes from the wiki, the recordings only hold one boulder hit.
        private const val BOULDER_DAMAGE_FRACTION = 0.33
        private const val BOULDER_TELEGRAPH_SPOT = "spotanim.myarm_rock_roc_travel"
        private const val BOULDER_IMPACT_SPOT = "spotanim.castlewars_catapult_splash"
        private const val BOULDER_IMPACT_SOUND = "synth.castlewars_exploding_vial"
        private const val BOULDER_SOUND_RADIUS = 10
        private const val BOULDER_IMPACT_HEIGHT = 10
        private const val BOULDER_PROJ_START_HEIGHT = 600
        private const val BOULDER_PROJ_END_HEIGHT = 10
        private const val BOULDER_PROJ_START_DELAY = 15
        private const val BOULDER_PROJ_TRAVEL = 135
        private const val BOULDER_PROJ_ANGLE = 10

        private const val MELEE_ATTACK_SEQ = "seq.demonic_gorilla_punch"
        private const val RANGED_ATTACK_SEQ = "seq.demonic_gorilla_range"
        private const val MAGIC_ATTACK_SEQ = "seq.demonic_gorilla_magic"

        private const val MELEE_ATTACK_SOUND = "synth.skeletal_gorilla_attack"
        private const val RANGED_IMPACT_SOUND = "synth.giant_roc_boulder_attack"
        private const val MAGIC_ATTACK_SOUND = "synth.surok_mindcontrol_cast"
        private const val MAGIC_IMPACT_SOUND = "synth.surok_mindcontrol_impact"

        private const val RANGED_IMPACT_SPOT = "spotanim.mm2_gorilla_stonesplat"
        private const val MAGIC_IMPACT_SPOT = "spotanim.mm2_gorilla_spellsplat"
        private const val MAGIC_IMPACT_HEIGHT = 70

        private const val RANGED_PROJECTILE_SPOT = "spotanim.mm2_gorilla_stone"
        private const val MAGIC_PROJECTILE_SPOT = "spotanim.mm2_gorilla_spell"
        private const val PROJECTILE_PROGRESS = 64

        private val RANGED_PROJECTILE_CONFIG =
            ProjectileConfig(
                startHeight = 80,
                endHeight = 0,
                startDelay = 46,
                travelTime = 0,
                angle = 5,
                progress = PROJECTILE_PROGRESS,
                stepMultiplier = 5,
            )

        private val MAGIC_PROJECTILE_CONFIG =
            ProjectileConfig(
                startHeight = 80,
                endHeight = 70,
                startDelay = 46,
                travelTime = 0,
                angle = 5,
                progress = PROJECTILE_PROGRESS,
                stepMultiplier = 4,
            )
    }
}
