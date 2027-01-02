package org.rsmod.content.bosses.scurrius

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossEncounter
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.runAbility
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.combat.formulas.attributes.CombatMeleeAttributes
import org.rsmod.api.combat.formulas.attributes.CombatRangedAttributes
import org.rsmod.api.combat.formulas.attributes.collector.CombatMeleeAttributeCollector
import org.rsmod.api.combat.formulas.attributes.collector.CombatRangedAttributeCollector
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.isAliveInWorld
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.isInCombat
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.interact.InteractionPlayer
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

class Scurrius
@Inject
constructor(
    deps: BossDeps,
    private val routeFactory: RouteFactory,
    private val aiPlayerInteractions: AiPlayerInteractions,
    private val meleeAttributes: CombatMeleeAttributeCollector,
    private val rangedAttributes: CombatRangedAttributeCollector,
) : BossPluginScript(deps) {

    private var Player.comMaxHit by intVarp("varp.com_maxhit")
    private var Player.foodPileEatCooldown by intVarp("varp.rat_boss_player_eat_from_food_pile")

    private fun resolveTarget(npc: Npc, preferred: Player): Player? =
        preferred.takeIf(Player::isValidTarget)
            ?: deps.playerList
                .filter {
                    it.isValidTarget() && it.coords.chebyshevDistance(npc.coords) <= TARGET_RADIUS
                }
                .minByOrNull { it.coords.chebyshevDistance(npc.coords) }

    private fun engageRanged(npc: Npc, preferred: Player) {
        val target = resolveTarget(npc, preferred) ?: return
        npc.apRangeOverride = ENGAGE_AP_RANGE
        npc.apRequiresLineOfSight = false
        npc.apPlayer2(target, aiPlayerInteractions)
    }

    private fun engageMelee(npc: Npc, preferred: Player) {
        val target = resolveTarget(npc, preferred) ?: return
        npc.apRangeOverride = null
        npc.apRequiresLineOfSight = true
        npc.opPlayer2(target, aiPlayerInteractions)
    }

    private suspend fun ProtectedAccess.eatFromFoodPile() {
        if (mapClock < player.foodPileEatCooldown) {
            mes("You've already eaten from the food pile recently.")
            return
        }
        if (player.isInCombat()) {
            mes("You can not eat from the food pile while in combat.")
            return
        }
        arriveDelay()
        player.foodPileEatCooldown = mapClock + 1000
        anim("seq.human_eat")
        statHeal("stat.hitpoints", constant = 0, percent = 100)
        mes("You eat from the food pile, restoring your hitpoints to full.")
    }

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)
        for (type in spec.npcTypes) onAiTimer(type) { chaseTick(npc) }
        onOpLoc1("loc.rat_boss_food_pile") { eatFromFoodPile() }
        onOpLoc1("loc.rat_boss_food_pile2") { eatFromFoodPile() }
        val giantRatType =
            ServerCacheManager.getNpc("npc.rat_boss_giant_rat")
                ?: error("Missing npc type: npc.rat_boss_giant_rat")
        onModifyNpcHit(giantRatType) {
            if (!hit.isFromPlayer) return@onModifyNpcHit
            val uid = hit.sourceUid ?: return@onModifyNpcHit
            val attacker = PlayerUid(uid).resolve(deps.playerList) ?: return@onModifyNpcHit
            val maxHit = attacker.comMaxHit
            if (maxHit > 0) {
                hit.damage = maxHit
            }
            val ratbane =
                CombatMeleeAttributes.RatBoneWeapon in meleeAttributes.collect(attacker, null) ||
                    CombatRangedAttributes.RatBoneWeapon in
                        rangedAttributes.collect(attacker, null, null)
            if (ratbane) {
                attacker.actionDelay = attacker.currentMapClock
            }
        }

        deps.extensionRegistry.register("scurrius.run_to_food") { _, npc, target, _ ->
            val pile = FOOD_PILES.random()
            npc.runUninterrupted(pile.stand) {
                val encounter = deps.encounter(npc)
                encounter.transitionTo("feeding_${FEEDING_ROUNDS.random()}", deps.mapClock.cycle)
                encounter.nextAttackTick = deps.mapClock.cycle + ARRIVAL_DELAY
                engageRanged(npc, target)
                npc.lockFacing(npc.spawnCoords + pile.face)
            }
        }

        deps.extensionRegistry.register("scurrius.run_to_centre") { _, npc, target, _ ->
            npc.runUninterrupted(ARENA_CENTRE) {
                val encounter = deps.encounter(npc)
                encounter.transitionTo("enraged", deps.mapClock.cycle)
                encounter.nextAttackTick = deps.mapClock.cycle + ARRIVAL_DELAY
                engageRanged(npc, target)
            }
        }

        deps.extensionRegistry.register("scurrius.resume_combat") { _, npc, target, _ ->
            engageMelee(npc, target)
        }
    }

    private fun chaseTick(npc: Npc) {
        val target = (npc.interaction as? InteractionPlayer)?.target ?: return
        if (!npc.isAliveInWorld() || npc.isWithinDistance(target, 1)) return
        val encounter = deps.encounter(npc)
        val phaseEnd =
            when (encounter.currentPhaseName) {
                OPENING -> FOOD_HP
                HUNGRY -> ENRAGE_HP
                else -> return
            }
        if (encounter.evaluate(phaseEnd)) {
            // Phases only change while he can attack, and melee never reaches a distant target.
            engageRanged(npc, target)
        } else if (encounter.currentPhaseName == OPENING) {
            stompFromAfar(npc, target, encounter)
        }
    }

    private fun stompFromAfar(npc: Npc, target: Player, encounter: BossEncounter) {
        val now = deps.mapClock.cycle
        val readyAt = encounter.nextAttackTick ?: (encounter.lastAbilityTick + ATTACK_RATE)
        if (now < maxOf(readyAt, encounter.busyUntil)) return
        if (!deps.random.randomBoolean(FAR_STOMP_ONE_IN)) return
        deps.runAbility(npc, target, ROCKFALL)
        encounter.nextAttackTick = now + ATTACK_RATE
    }

    /** Ignores combat interactions on the way, as they would cancel the route. */
    private fun Npc.runUninterrupted(fromSpawn: Offset, onArrival: () -> Unit) {
        resetFaceEntity()
        ignoreCombatInteractions = true
        walkTo(routeFactory, spawnCoords + fromSpawn, speed = MoveSpeed.Run) {
            ignoreCombatInteractions = false
            onArrival()
        }
    }

    private fun fallingRocks(seq: String): Effect =
        sequence(
            anim(seq),
            sound("synth.rat_boss_rumble_07", radius = 9),
            sound("synth.rat_boss_rocks_falling_06", radius = 9),
            onTiles(
                tilesUnderPlayers(ARENA) + randomFreeTiles(ARENA, SCATTERED_ROCKS..SCATTERED_ROCKS),
                sequence(
                    mapSpotanim("spotanim.vfx_rat_boss_falling_debris_01", CurrentTile, delay = 60),
                    sound("synth.sote_rock_explode", radius = 5, at = CurrentTile, delay = 240),
                    after(
                        ROCK_FALL_TICKS,
                        whenever(
                            Condition.Custom { npc, _ -> npc.isType("npc.rat_boss_normal") },
                            rock(PUBLIC_ROCK_DAMAGE),
                            rock(ROCK_DAMAGE),
                        ),
                    ),
                ),
            ),
        )

    private fun rock(damage: IntRange): Effect = hit {
        target = playersOn(CurrentTile)
        damage(damage).roll()
        type(Typeless)
        hazard()
    }

    private fun lightning(seq: String, charge: String): Effect =
        sequence(
            anim(seq),
            soundTo("synth.rat_boss_magic_attack_projectile05"),
            projectile(
                spotanim = "spotanim.vfx_rat_boss_proj_magic_01",
                config = PROJECTILE,
                launch = charge,
                hit =
                    hit {
                        damage(Accuracy(npcMaxHit()))
                        type(Magic)
                        spotanim("spotanim.vfx_rat_boss_proj_magic_impact_01", height = 100)
                        hitSound("synth.rat_boss_magic_attack_impact03")
                        missSpotanim("spotanim.failedspell_impact")
                        missSound("synth.spellfail")
                    },
            ),
        )

    private fun furBall(seq: String): Effect =
        sequence(
            anim(seq),
            soundTo("synth.rat_boss_range_attack_projectile04"),
            projectile(
                spotanim = "spotanim.vfx_rat_boss_proj_ranged_01",
                config = PROJECTILE,
                landing =
                    landingFx(
                        "spotanim.vfx_rat_boss_proj_ranged_impact_01",
                        height = 100,
                        synth = "synth.rat_boss_range_attack_impact03",
                    ),
                hit =
                    hit {
                        damage(Accuracy(npcMaxHit()))
                        type(Ranged)
                    },
            ),
        )

    override val spec =
        boss("npc.rat_boss_instance", "npc.rat_boss_normal") {
            stats(attackRate = ATTACK_RATE)

            val runToFood = ability("run_to_food", external("scurrius.run_to_food"))

            val melee =
                ability("melee") {
                    anim("seq.npc_rat_boss_attack_melee_02")
                    hit {
                        damage(Accuracy(npcMaxHit(MeleeAttackType.Slash), meleeAttackType = MeleeAttackType.Slash))
                        type(Melee)
                    }
                }

            val rockfall =
                ability(ROCKFALL, fallingRocks("seq.npc_rat_boss_attack_stomp_01"))

            val magic =
                ability(
                    "magic",
                    lightning(
                        "seq.npc_rat_boss_attack_magic_01",
                        charge = "spotanim.vfx_rat_boss_attack_magic_01",
                    ),
                )

            val ranged = ability("ranged", furBall("seq.npc_rat_boss_attack_ranged_01"))

            val summonRats =
                ability(
                    SUMMON_RATS,
                    sequence(
                        whenever(
                            InPhase("enraged"),
                            anim("seq.npc_rat_boss_enrage_02"),
                            anim("seq.npc_rat_boss_feeding_attack_summon_02"),
                        ),
                        sound("synth.rat_boss_rats_spawn3", radius = 9, delay = 90),
                        after(
                            RAT_SPAWN_DELAY,
                            summon(
                                "npc.rat_boss_giant_rat",
                                count = 6,
                                radius = ARENA_RADIUS,
                                centeredOn = spawnTile(ARENA_CENTRE.dx, ARENA_CENTRE.dz),
                            ),
                        ),
                    ),
                )

            val feedingAttacks =
                mapOf(
                    "feeding_magic" to
                        sequence(
                            lightning(
                                "seq.npc_rat_boss_feeding_attack_magic_01",
                                charge = "spotanim.vfx_rat_boss_feeding_attack_magic_01",
                            ),
                            nextAttackIn(CHEW_TICKS),
                        ),
                    "feeding_ranged" to
                        sequence(
                            furBall("seq.npc_rat_boss_feeding_attack_ranged_01"),
                            nextAttackIn(CHEW_TICKS),
                        ),
                    "feeding_rockfall" to
                        sequence(
                            fallingRocks("seq.npc_rat_boss_feeding_attack_stomp_01"),
                            nextAttackIn(CHEW_TICKS_AFTER_SPECIAL),
                        ),
                    SUMMON_RATS to
                        sequence(run(summonRats), nextAttackIn(CHEW_TICKS_AFTER_SPECIAL)),
                )

            val feedingRound =
                ability(
                    "feeding_round",
                    sequence(
                        oneOf(healSelf(5), healSelf(10)),
                        delay(1),
                        choose(
                            weightedRandom {
                                +random("feeding_magic", weight = 7)
                                +random("feeding_ranged", weight = 7)
                                +random("feeding_rockfall", weight = 1)
                                +random(
                                    SUMMON_RATS,
                                    weight = 1,
                                    cooldown = RAT_SUMMON_COOLDOWN,
                                    persistCooldown = true,
                                )
                            },
                            feedingAttacks,
                        ),
                    ),
                )

            // UNVERIFIED: live chews faster the more he is hit; this rolls over the recorded range.
            val chew = ability("chew", oneOf((1..3).map { nextAttackIn(it) }))

            val finalSpecial =
                sequence(
                    choose(
                        weightedRandom {
                            +random("feeding_rockfall", weight = 2)
                            +random(
                                SUMMON_RATS,
                                weight = 1,
                                cooldown = RAT_SUMMON_COOLDOWN,
                                persistCooldown = true,
                            )
                        },
                        feedingAttacks,
                    ),
                    delay(5),
                )

            val stopEating =
                ability("stop_eating") {
                    clearIdleAnim()
                    include(oneOf(Effect.NoOp, finalSpecial))
                    transitionTo(HUNGRY)
                    include(external("scurrius.resume_combat"))
                }

            val eatAgain =
                ability("eat_again") {
                    transitionTo("approaching_food")
                    run(runToFood)
                }

            phase(OPENING) {
                weightedSelectorRandom {
                    +random(melee, weight = 4, requires = WithinMeleeRange)
                    +random(rockfall, weight = 1)
                }
            }

            phase("approaching_food", entryHp = FOOD_FRACTION) { entry = runToFood.name }

            for (rounds in FEEDING_ROUNDS) {
                phase(
                    "feeding_$rounds",
                    lockMovement = true,
                    idleAnim = "seq.npc_rat_boss_feeding_idle_02",
                ) {
                    forceWhen(ENRAGE_HP and lastAbility(feedingRound), stopEating)
                    rotationSelector {
                        repeat(rounds - 1) {
                            +then(feedingRound)
                            +then(chew)
                        }
                        +then(feedingRound)
                        +then(stopEating)
                    }
                }
            }

            phase(HUNGRY) {
                weightedSelectorRandom {
                    +random(melee, weight = 3, requires = WithinMeleeRange)
                    +random(eatAgain, weight = 1, requires = phaseTicksAtLeast(FULL_TICKS))
                }
            }

            phase("approaching_centre") {}

            phase("enraged", lockMovement = true) {
                weightedSelectorRandom {
                    +random(rockfall, weight = 2)
                    +random(magic, weight = 1)
                    +random(ranged, weight = 1)
                    +random(
                        summonRats,
                        weight = 1,
                        cooldown = RAT_SUMMON_COOLDOWN,
                        persistCooldown = true,
                    )
                }
            }

            triggers {
                ENRAGE_HP and (InPhase(OPENING) or InPhase(HUNGRY)) runs
                    sequence(
                        transitionTo("approaching_centre"),
                        external("scurrius.run_to_centre"),
                    )
            }
        }

    private data class Offset(val dx: Int, val dz: Int)

    private data class FoodPile(val stand: Offset, val face: Offset)

    private operator fun CoordGrid.plus(offset: Offset): CoordGrid = translate(offset.dx, offset.dz)

    private companion object {
        private const val OPENING = "opening"
        private const val HUNGRY = "hungry"
        private const val ROCKFALL = "rockfall"
        private const val SUMMON_RATS = "summon_rats"
        private const val ATTACK_RATE = 4

        // UNVERIFIED: the exact odds. 19 of 55 recorded chances to stomp out of reach were taken.
        private const val FAR_STOMP_ONE_IN = 3
        private const val RAT_SUMMON_COOLDOWN = 40
        private const val RAT_SPAWN_DELAY = 2

        private const val FOOD_FRACTION = 0.80
        private val FOOD_HP = HpBelow(FOOD_FRACTION, inclusive = true)
        private val ENRAGE_HP = HpBelow(0.30, inclusive = true)
        private val FEEDING_ROUNDS = 3..5
        private const val CHEW_TICKS = 3
        private const val CHEW_TICKS_AFTER_SPECIAL = 6

        // UNVERIFIED: the recorded pauses fit a one in four chance per attack after this many ticks.
        private const val FULL_TICKS = 12
        private const val ARRIVAL_DELAY = 2

        private const val ENGAGE_AP_RANGE = 15
        private const val TARGET_RADIUS = 25
        private const val SCATTERED_ROCKS = 11
        private const val ROCK_FALL_TICKS = 9
        private val ROCK_DAMAGE = 15..22
        private val PUBLIC_ROCK_DAMAGE = 15..24
        private val PROJECTILE =
            ProjectileConfig.fixed(
                startHeight = 200,
                endHeight = 100,
                delay = 30,
                travel = 90,
                angle = 40,
            )

        private const val ARENA_RADIUS = 8
        private val ARENA = area(spawnTile(-10, -7), spawnTile(5, 8))
        private val ARENA_CENTRE = Offset(-3, 0)
        private val FOOD_PILES =
            listOf(
                FoodPile(stand = Offset(-4, 6), face = Offset(-3, 9)),
                FoodPile(stand = Offset(3, -1), face = Offset(6, 0)),
                FoodPile(stand = Offset(-3, -7), face = Offset(-2, -8)),
            )
    }
}
