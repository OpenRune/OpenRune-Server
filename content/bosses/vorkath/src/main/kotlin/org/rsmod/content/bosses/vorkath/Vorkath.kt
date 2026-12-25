package org.rsmod.content.bosses.vorkath

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bossbar.plugin.BossHpBarScript
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.runtime.clearOwnedLocs
import org.rsmod.api.bosses.runtime.clearOwnedNpcs
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.interrupt
import org.rsmod.api.bosses.runtime.runAbility
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.LandingFx
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.combat.commons.DragonfireProtection
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Six standard attacks, then one of the two specials, which alternate. The phase says which special
 * is due: [ACID_NEXT] and [ICE_NEXT] share the standard attacks, and each special hands over to the
 * other's phase when it ends.
 */
internal class Vorkath
@Inject
constructor(
    deps: BossDeps,
    private val crater: VorkathCrater,
    private val instances: InstanceManager,
    private val hpBar: BossHpBarScript,
    private val npcDeath: NpcDeath,
    private val aiPlayerInteractions: AiPlayerInteractions,
) : BossPluginScript(deps) {
    private val tiles = VorkathTiles(deps.collision::isWalkBlocked)

    private val head = customTile { npc, target -> tiles.head(npc.spawnCoords, target.coords) }
    private val arena =
        area(
            spawnTile(VorkathTiles.ARENA_MIN, VorkathTiles.ARENA_MIN),
            spawnTile(VorkathTiles.ARENA_MAX, VorkathTiles.ARENA_MAX),
        )
    private val targetInCrater = targetWithin(CRATER_RADIUS)

    override val spec =
        boss("npc.vorkath") {
            stats(attackRate = 5)

            val melee = ability("melee", melee())
            val ranged = ability("ranged", rangedShot())
            val magic = ability("magic", magicShot())
            val fire = ability("fire_breath", fireBreath())
            val venom = ability("venom_breath", venomBreath())
            val prayer = ability("prayer_breath", prayerBreath())
            val fireball = ability("fireball", fireball())
            val acid = ability("acid", acid(), attackDelay = ACID_ATTACK_DELAY)
            val ice = ability("ice", ice())
            val immune = ability("immune", message("The dragon is currently immune to your attacks."))
            val release =
                ability("release", sequence(external(CLEAR_SPAWN), unfreeze(), run(SPAWN_GONE)))

            ability("wake", wake())
            ability(
                SPAWN_GONE,
                whenever(
                    InPhase(ZOMBIFIED),
                    sequence(vulnerable(), transitionTo(ACID_NEXT), nextAttackIn(1)),
                ),
            )

            phase(ASLEEP) {}
            phase("waking") {}

            for ((phase, special) in listOf(ACID_NEXT to acid, ICE_NEXT to ice)) {
                phase(phase) {
                    weightedSelectorRandom {
                        +random(ranged, weight = 30)
                        +random(magic, weight = 24)
                        +random(melee, weight = 19, requires = WithinMeleeRange)
                        +random(fire, weight = 15)
                        +random(venom, weight = 11)
                        +random(fireball, weight = 11)
                        +random(prayer, weight = 8)
                    }
                    forceEveryAttacks(ATTACKS_PER_SPECIAL, ATTACKS_PER_SPECIAL, special)
                }
            }

            phase(RAPID_FIRE) {}
            phase(ZOMBIFIED) {
                val spawnLost =
                    phaseTicksAtLeast(SPAWN_DUE_TICKS) and
                        Condition.Custom { npc, _ ->
                            !deps.encounter(npc).hasOwnedNpc { it.isSlotAssigned }
                        }
                forceWhen(spawnLost or phaseTicksAtLeast(FREEZE_TICKS), release)
            }

            incoming {
                // UNVERIFIED: whether the halving ends with the last spit or with the pools.
                rule(InPhase(RAPID_FIRE)) { scalePercent(50) }
                rule(InPhase(ZOMBIFIED)) { run(immune) }
            }
        }

    private fun wake(): Effect =
        sequence(
            transitionTo("waking"),
            wait(1),
            transmog("npc.vorkath_sleeping_noop", Int.MAX_VALUE),
            anim("seq.ds2_vorkath_spawn"),
            soundTo("synth.vorkath_spawn", delay = 25),
            soundTo("synth.vorkath_attack_2", delay = 115),
            wait(RISE_TICKS),
            transmog("npc.vorkath", Int.MAX_VALUE),
            external(START_FIGHT),
            oneOf(transitionTo(ACID_NEXT), transitionTo(ICE_NEXT)),
            nextAttackIn(1),
        )

    private fun melee(): Effect =
        sequence(
            anim("seq.ds2_vorkath_attack_melee"),
            soundTo("synth.vorkath_attack"),
            hit {
                damage(Accuracy(on = (0..32).roll()))
                type(Melee)
            },
        )

    private fun rangedShot(): Effect =
        sequence(
            soundTo("synth.dragon_attack", delay = 10),
            soundTo("synth.zygo_spore_cast_and_fire", delay = 20),
            shot(
                spotanim = "spotanim.vorkath_ranged_travel",
                landing = landingFx("spotanim.vorkath_ranged_impact", HIT_HEIGHT, "synth.fi_rock_hit"),
                hit =
                    hit {
                        damage(Accuracy(on = (0..32).roll()))
                        type(Ranged)
                    },
            ),
        )

    private fun magicShot(): Effect =
        sequence(
            soundTo("synth.dragon_attack", delay = 10),
            soundTo("synth.windwave_cast_and_fire", delay = 20),
            shot(
                spotanim = "spotanim.vorkath_magic_travel",
                landing = landingFx("spotanim.vorkath_magic_impact", HIT_HEIGHT, "synth.windwave_hit"),
                hit =
                    hit {
                        damage(Accuracy(on = (0..30).roll()))
                        type(Magic)
                    },
            ),
        )

    private fun fireBreath(): Effect =
        sequence(
            soundTo("synth.dragonbreath"),
            breath(
                spotanim = "spotanim.dragon_ranged_fire_attack",
                landing = landingFx("spotanim.firesurge_impact", HIT_HEIGHT, "synth.fireblast_hit"),
                onLanding = external(BREATH_MESSAGE, "fiery"),
            ),
        )

    private fun venomBreath(): Effect =
        sequence(
            soundTo("synth.toxicbreath"),
            breath(
                spotanim = "spotanim.dragon_ranged_venom_attack",
                landing =
                    landingFx("spotanim.dragon_venom_impact", HIT_HEIGHT, "synth.earthblast_hit"),
                onLanding = sequence(external(BREATH_MESSAGE, "venomous"), venom(1, 2)),
            ),
        )

    private fun prayerBreath(): Effect =
        sequence(
            soundTo("synth.banshee_attack_normal"),
            breath(
                spotanim = "spotanim.dragon_ranged_corrupting_attack",
                landing =
                    landingFx("spotanim.dragon_corrupting_impact", HIT_HEIGHT, "synth.earthwave_hit"),
                onLanding =
                    sequence(
                        external(BREATH_MESSAGE, "corrupting"),
                        message("<col=ff3045>Your prayers have been disabled!</col>"),
                        disablePrayers(),
                    ),
            ),
        )

    /** Protect from Magic only lowers the breath's cap, so it must not block the hit as well. */
    private fun breath(spotanim: String, landing: LandingFx, onLanding: Effect): Effect =
        sequence(
            soundTo("synth.dragonslayer_dragonbreath", delay = 15),
            shot(
                spotanim = spotanim,
                landing = landing,
                resolveOnImpact = true,
                hit =
                    hit {
                        damage(Accuracy(on = Fixed(80), miss = Fixed(50)))
                        type(DragonfireVorkath)
                        penetration(100)
                        onHit(onLanding, evenOnMiss = true)
                    },
            ),
        )

    private fun shot(
        spotanim: String,
        landing: LandingFx,
        hit: Effect.Hit? = null,
        resolveOnImpact: Boolean = false,
        onImpact: Effect? = null,
    ): Effect =
        sequence(
            anim("seq.ds2_vorkath_ranged"),
            projectile(
                spotanim = spotanim,
                config = SHOT,
                from = head,
                landing = landing,
                hit = hit,
                resolveOnImpact = resolveOnImpact,
                onImpact = onImpact,
                onImpactWithHit = true,
            ),
        )

    private fun fireball(): Effect =
        sequence(
            anim("seq.ds2_vorkath_ranged_up"),
            soundTo("synth.vorkath_area", delay = 20),
            wait(1),
            withTile(
                "bomb",
                CurrentTargetTile,
                sequence(
                    projectile(
                        spotanim = "spotanim.vorkath_area_travel",
                        target = tile("bomb"),
                        config = ProjectileConfig.fixed(340, 38, 0, 120, LOB_ANGLE, LOB_PROGRESS),
                        from = head,
                    ),
                    after(
                        4,
                        sequence(
                            mapSpotanim("spotanim.firesurge_impact", tile("bomb"), height = 38),
                            sound("synth.firewave_hit", radius = 12, at = tile("bomb")),
                            onEach(
                                AllInRadius(1, tile("bomb")),
                                whenever(
                                    targetWithin(0, tile("bomb")),
                                    hit((80..120).roll(), Typeless),
                                    hit((40..60).roll(), Typeless),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )

    private fun acid(): Effect {
        val pools =
            customTiles(arena) { npc, target, random ->
                tiles.acidPools(npc.spawnCoords, target.coords, random)
            }
        return sequence(
            transitionTo(RAPID_FIRE),
            anim("seq.ds2_vorkath_acid"),
            soundTo("synth.salamander_blaze", delay = 20),
            withTiles(
                "pools",
                pools,
                sequence(
                    onTiles(
                        bound("pools"),
                        projectile(
                            spotanim = "spotanim.vorkath_acid_travel",
                            target = CurrentTile,
                            config = ProjectileConfig.fixed(340, 0, 32, 58, LOB_ANGLE, LOB_PROGRESS),
                            from = head,
                        ),
                    ),
                    wait(3),
                    onTiles(bound("pools"), acidPool()),
                    wait(1),
                    repeat(SPITS, gap = 1, effect = whenever(targetInCrater, spit())),
                    onTiles(bound("pools"), removeLoc(CurrentTile)),
                ),
            ),
            transitionTo(ICE_NEXT),
        )
    }

    private fun acidPool(): Effect {
        val burn =
            hit {
                damage((1..10).roll())
                type(Typeless)
                noReaction()
                lifesteal(100, showHitsplat = true)
            }
        return sequence(
            oneOf(List(4) { angle -> spawnLoc("loc.vorkath_acid", CurrentTile, angle, onStand = burn) }),
            sound("synth.barbassault_splat", radius = 5, at = CurrentTile),
        )
    }

    private fun spit(): Effect =
        withTile(
            "spit",
            CurrentTargetTile,
            sequence(
                projectile(
                    spotanim = "spotanim.vorkath_area_small_travel",
                    target = tile("spit"),
                    config = ProjectileConfig.fixed(138, 30, 0, 30, 22, LOB_PROGRESS),
                    from = head,
                ),
                soundTo("synth.dragonslayer_dragonball", delay = 2),
                after(
                    1,
                    sequence(
                        mapSpotanim("spotanim.fireblast_impact", tile("spit"), height = 30),
                        sound("synth.firebolt_hit", radius = 12, at = tile("spit")),
                        onEach(playersOn(tile("spit")), hit((25..41).roll(), Typeless)),
                    ),
                ),
            ),
        )

    private fun ice(): Effect =
        sequence(
            transitionTo(ZOMBIFIED),
            invulnerable(),
            soundTo("synth.kingicebreath"),
            soundTo("synth.dragonslayer_dragonbreath", delay = 15),
            shot(
                spotanim = "spotanim.dragon_ranged_ice_attack",
                landing =
                    landingFx("spotanim.ice_barrage_impact", synth = "synth.ice_barrage_impact"),
                onImpact = whenever(targetInCrater, freezeAndSpawn()),
            ),
        )

    private fun freezeAndSpawn(): Effect =
        sequence(
            message("<col=ff3045>You have been frozen!</col>"),
            freeze(FREEZE_TICKS, force = true, notify = false),
            anim("seq.ds2_vorkath_ranged_up"),
            soundTo("synth.bane_tolna_spit", delay = 28),
            withTile(
                "landing",
                customTile { npc, target ->
                    tiles.spawnLanding(npc.spawnCoords, target.coords, deps.random)
                        ?: tiles.head(npc.spawnCoords, target.coords)
                },
                sequence(
                    projectile(
                        spotanim = "spotanim.vorkath_spawn_travel",
                        target = tile("landing"),
                        config = ProjectileConfig.fixed(340, 0, 32, 88, LOB_ANGLE, LOB_PROGRESS),
                        from = head,
                    ),
                    after(
                        4,
                        sequence(
                            summon(
                                npc = "npc.vorkath_spawn",
                                radius = 0,
                                centeredOn = tile("landing"),
                                mode = NpcMode.None,
                                duration = Int.MAX_VALUE,
                                onSummon = VorkathSpawn.HUNT,
                                owned = true,
                            ),
                            sound("synth.abyssal_leech_suck", radius = 16, at = tile("landing")),
                        ),
                    ),
                ),
            ),
        )

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)

        deps.extensionRegistry.register(START_FIGHT) { _, npc, target, _ -> startFight(npc, target) }
        deps.extensionRegistry.register(CLEAR_SPAWN) { _, npc, _, _ -> deps.clearOwnedNpcs(npc) }
        deps.extensionRegistry.register(BREATH_MESSAGE) { _, _, target, kind ->
            breathMessages(target, kind as String)
        }

        onEvent<NpcStateEvents.Create> { if (npc.isType("npc.vorkath")) sleep(npc) }
        onOpNpc1("npc.vorkath_sleeping") { poke(player, it.npc) }
        onNpcQueue(vorkathType, "queue.death") { vorkathDeath() }
    }

    @OptIn(InternalApi::class)
    private fun sleep(npc: Npc) {
        npc.transmog(sleepingType, Int.MAX_VALUE)
        npc.assignUid()
    }

    private fun poke(player: Player, npc: Npc) {
        val session = crater.sessionOf(npc) ?: return
        if (deps.encounter(npc).currentPhaseName != ASLEEP) return
        player.anim("seq.human_pickupfloor")
        player.soundSynth("synth.pick", 1, 15)
        crater.fight(session, player)
        deps.runAbility(npc, player, "wake")
    }

    private fun startFight(npc: Npc, target: Player) {
        npc.apRequiresLineOfSight = false
        npc.apRangeOverride = CRATER_RADIUS
        instances.startBossFight(npc)
        if (!target.isValidTarget() || crater.sessionOf(npc) != instances.sessionForPlayer(target)) return
        hpBar.onOpen(target, npc)
        npc.apPlayer2(target, aiPlayerInteractions)
    }

    private fun breathMessages(target: Player, kind: String) {
        val protections = DragonfireProtection.protections(target)
        if (protections.none) {
            target.mes("You're horribly burnt by the dragon's $kind breath!")
            return
        }
        if (protections.prayer) {
            target.spam("Your prayers resist some of the dragon's $kind breath!")
        }
        if (protections.shield) {
            target.spam("Your shield absorbs most of the dragon's $kind breath!")
        }
        if (protections.superAntifire) {
            target.spam(
                "Your super antifire potion helps to protect you from the dragon's $kind breath!"
            )
        }
        if (protections.antifire) {
            target.spam("Your antifire potion helps to protect you from the dragon's breath!")
        }
    }

    private suspend fun StandardNpcAccess.vorkathDeath() {
        val encounter = deps.encounter(npc)
        val target = encounter.lastTarget
        noneMode()
        hideAllOps()
        if (encounter.currentPhaseName == ZOMBIFIED) target?.let(CombatEffects::unfreeze)
        deps.interrupt(npc)
        deps.clearOwnedLocs(npc)
        deps.clearOwnedNpcs(npc)
        target?.soundSynth("synth.vorkath_death")
        anim("seq.ds2_vorkath_death")
        delay(DEATH_TICKS)

        spawnLoot(target)
        sleepAgain(npc, target)
    }

    private fun StandardNpcAccess.spawnLoot(target: Player?) {
        val coords = tiles.loot(npc.spawnCoords, target?.coords ?: npc.spawnCoords)
        val usualDuration = target?.lootDropDuration
        target?.lootDropDuration = LOOT_TICKS
        try {
            npcDeath.spawnDrops(this, coords)
        } finally {
            target?.lootDropDuration = usualDuration
        }
    }

    private fun sleepAgain(npc: Npc, target: Player?) {
        val session = crater.sessionOf(npc)
        val sleeping = Npc(vorkathType, npc.spawnCoords)
        sleeping.mode = NpcMode.None
        deps.npcRepo.del(npc, Int.MAX_VALUE)
        if (session == null) return
        deps.npcRepo.add(sleeping, Int.MAX_VALUE)
        instances.attachNpc(session.id, sleeping)
        crater.calm(session, target?.takeIf { instances.sessionForPlayer(it) == session })
    }

    internal companion object {
        const val SPAWN_GONE = "spawn_gone"
        const val ZOMBIFIED = "zombified"

        private const val ASLEEP = "asleep"
        private const val ACID_NEXT = "acid_next"
        private const val ICE_NEXT = "ice_next"
        private const val RAPID_FIRE = "rapid_fire"

        private const val START_FIGHT = "vorkath.start_fight"
        private const val CLEAR_SPAWN = "vorkath.clear_spawn"
        private const val BREATH_MESSAGE = "vorkath.breath_message"

        private const val ATTACKS_PER_SPECIAL = 6
        private const val ACID_ATTACK_DELAY = 33
        private const val SPITS = 25
        private const val RISE_TICKS = 7
        private const val DEATH_TICKS = 6
        private const val LOOT_TICKS = 18_000
        private const val CRATER_RADIUS = 16

        private const val SPAWN_DUE_TICKS = 12

        // UNVERIFIED: the freeze always ended with the spawn, so its real length is unknown.
        private const val FREEZE_TICKS = 60

        private const val HIT_HEIGHT = 124
        private const val LOB_ANGLE = 46
        private const val LOB_PROGRESS = 128
        private val SHOT =
            ProjectileConfig(
                startHeight = 142,
                endHeight = HIT_HEIGHT,
                startDelay = 30,
                travelTime = 40,
                angle = 14,
                progress = 128,
                stepMultiplier = 5,
            )

        private val vorkathType: NpcServerType = npcType("npc.vorkath")
        private val sleepingType: NpcServerType = npcType("npc.vorkath_sleeping")

        private fun npcType(name: String): NpcServerType =
            checkNotNull(ServerCacheManager.getNpc(name.asRSCM(RSCMType.NPC))) { "Missing $name." }
    }
}
