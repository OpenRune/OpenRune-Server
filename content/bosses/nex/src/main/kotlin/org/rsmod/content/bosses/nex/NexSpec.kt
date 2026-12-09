package org.rsmod.content.bosses.nex

import kotlin.random.Random
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Condition
import org.rsmod.api.bosses.spec.DamageExpr
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

internal object NexAbilities {
    const val MELEE = "nex_melee"
    const val ZAROS_MELEE = "nex_zaros_melee"
    const val SMOKE_AUTO = "nex_smoke_auto"
    const val SHADOW_AUTO = "nex_shadow_auto"
    const val BLOOD_AUTO = "nex_blood_auto"
    const val ICE_AUTO = "nex_ice_auto"
    const val ZAROS_AUTO = "nex_zaros_auto"
    const val SMOKE_STYLE = "nex_smoke_style"
    const val SHADOW_STYLE = "nex_shadow_style"
    const val BLOOD_STYLE = "nex_blood_style"
    const val ICE_STYLE = "nex_ice_style"
    const val ZAROS_STYLE = "nex_zaros_style"
    const val SMOKE_SPECIAL = "nex_smoke_special"
    const val SHADOW_SPECIAL = "nex_shadow_special"
    const val BLOOD_SPECIAL = "nex_blood_special"
    const val ICE_SPECIAL = "nex_ice_special"
    const val ZAROS_CURSE = "nex_zaros_curse"
    const val VIRUS = "nex_virus"
    const val DASH = "nex_dash"
    const val SMASH = "nex_smash"
    const val DARKNESS = "nex_darkness"
    const val SIPHON = "nex_siphon"
    const val SACRIFICE = "nex_sacrifice"
    const val PRISON = "nex_prison"
    const val CONTAINMENT = "nex_containment"
    const val CALL_SMOKE = "nex_call_smoke"
    const val CALL_SHADOW = "nex_call_shadow"
    const val CALL_BLOOD = "nex_call_blood"
    const val CALL_ICE = "nex_call_ice"
    const val SUMMON_SMOKE = "nex_summon_smoke"
    const val SUMMON_SHADOW = "nex_summon_shadow"
    const val SUMMON_BLOOD = "nex_summon_blood"
    const val SUMMON_ICE = "nex_summon_ice"
    const val INTRO = "nex_intro"
    const val WRATH = "nex_wrath"
}

internal object NexExternals {
    const val CALL_MAGE = "nex.call_mage"
    const val TRACK_MAGE = "nex.track_mage"
    const val BEGIN_FIGHT = "nex.begin_fight"
    const val FINISH_DEATH = "nex.finish_death"
    const val VIRUS = "nex.virus"
    const val DASH = "nex.dash"
    const val SMASH = "nex.smash"
    const val DARKNESS = "nex.darkness"
    const val SIPHON = "nex.siphon"
    const val SACRIFICE = "nex.sacrifice"
    const val PRISON = "nex.prison"
    const val CONTAIN_HOLD = "nex.contain_hold"
    const val WRATH_VISUALS = "nex.wrath_visuals"
}

private const val SPAWN_PHASE = "spawning"

private val ARENA = area(spawnTile(-14, -14), spawnTile(16, 16))
private val BLOOD_SPLASH = area(offset(ImpactTile, -1, -1), offset(ImpactTile, 1, 1))
private val BODY_BOX = area(offset(Centre, -2, -2), offset(Centre, 2, 2))
private const val MISS_HEIGHT = 124

private fun autoFlight(startHeight: Int, endHeight: Int) =
    ProjectileConfig(
        startHeight = startHeight,
        endHeight = endHeight,
        startDelay = 46,
        travelTime = 0,
        angle = 5,
        progress = 84,
        stepMultiplier = 10,
        minFlight = 60,
    )

private fun barrageFlight(endHeight: Int) =
    ProjectileConfig(
        startHeight = 172,
        endHeight = endHeight,
        startDelay = 51,
        travelTime = -5,
        angle = 16,
        progress = 64,
        stepMultiplier = 10,
    )

private fun shadowMax(npc: Npc, target: Player): Int {
    val distance = npc.edgeDistanceTo(target.coords).coerceIn(1, 10)
    return (60 - (distance - 1) * 58 / 9).coerceIn(2, 60)
}

internal fun isInMeleeReach(npc: Npc, target: Player): Boolean {
    val dx = target.coords.x - npc.coords.x
    val dz = target.coords.z - npc.coords.z
    val size = npc.size
    return (dx == -1 && dz in 0 until size) ||
        (dx == size && dz in 0 until size) ||
        (dz == -1 && dx in 0 until size) ||
        (dz == size && dx in 0 until size)
}

private val sideReach = Condition.Custom { npc, target -> target != null && isInMeleeReach(npc, target) }

private val meleeUnlocked: Condition = varnIs(MELEE_LOCK, 0) or varnExpired(MELEE_LOCK)

internal val meleeReady: Condition = Condition.And(sideReach, meleeUnlocked)

private fun spell(accuracyMax: Int): DamageExpr = Accuracy(on = Roll(0..accuracyMax))

private fun meleeEffect(penetration: Int): Effect =
    sequence(
        anim("seq.nex_attack"),
        hit {
            damage(Accuracy(on = Roll(0..27), meleeAttackType = MeleeAttackType.Crush))
            type(Melee)
            penetration(penetration)
        },
        addVarn(MELEE_CHAIN, 1, max = MELEE_CHAIN_MAX),
        whenever(
            varnAtLeast(MELEE_CHAIN, MELEE_CHAIN_MAX),
            sequence(setVarn(MELEE_LOCK, Now + MELEE_LOCK_TICKS), setVarn(MELEE_CHAIN, 0)),
        ),
    )

private val smokeAuto: Effect =
    sequence(
        setVarn(MELEE_CHAIN, 0),
        anim("seq.nex_cast_attack"),
        sound("synth.nex2021_smoke_magic_attack", radius = 15),
        onEach(
            AllInRadius(ATTACK_RANGE, of = Centre),
            projectile(
                spotanim = "spotanim.nex_smoke_attack_proj",
                config = autoFlight(100, 96),
                resolveOnImpact = true,
                hit =
                    hit {
                        damage(spell(33))
                        type(Magic)
                        penetration(50)
                        spotanim("spotanim.nex_smoke_attack_impact", height = 100)
                        missSpotanim("spotanim.failedspell_impact", height = MISS_HEIGHT)
                        missSound("synth.spellfail")
                        onHit(sequence(soundTo("synth.nex2021_smoke_magic_attack_impact"), poison(8)))
                    },
            ),
        ),
    )

private val shadowAuto: Effect =
    sequence(
        setVarn(MELEE_CHAIN, 0),
        anim("seq.nex_cast_attack"),
        sound("synth.nex2021_shadow_cast", radius = 15),
        onEach(
            AllInRadius(ATTACK_RANGE, of = Centre),
            projectile(
                spotanim = "spotanim.nex_shadow_attack_proj",
                config = autoFlight(140, 130),
                resolveOnImpact = true,
                hit =
                    hit {
                        damage(
                            Accuracy(
                                on =
                                    DamageExpr.Custom { npc, target ->
                                        Random.nextInt(shadowMax(npc, target) + 1)
                                    }
                            )
                        )
                        type(Ranged)
                        penetration(50)
                        missSpotanim("spotanim.failedspell_impact", height = MISS_HEIGHT)
                        missSound("synth.spellfail")
                        onHit(soundTo("synth.nex2021_shadow_ranged_impact"))
                    },
            ),
        ),
    )

private val bloodSplash: Effect =
    onEach(
        playersIn(BLOOD_SPLASH),
        hit {
            damage(spell(33))
            type(Magic)
            penetration(34)
            spotanim("spotanim.nex_blood_attack_impact")
            missSpotanim("spotanim.failedspell_impact", height = MISS_HEIGHT)
            missSound("synth.spellfail")
            onHit(soundTo("synth.nex2021_blood_magic_attack_impact"))
        },
    )

private val bloodAuto: Effect =
    sequence(
        setVarn(MELEE_CHAIN, 0),
        anim("seq.nex_alternate_cast_attack"),
        sound("synth.nex2021_blood_magic_attack", radius = 15),
        projectile(
            spotanim = "spotanim.nex_blood_attack_proj",
            config = autoFlight(50, 40),
            target = CurrentTarget,
            onImpact = bloodSplash,
        ),
    )

private val iceAuto: Effect =
    sequence(
        setVarn(MELEE_CHAIN, 0),
        anim("seq.nex_alternate_cast_attack"),
        sound("synth.ice_cast", radius = 15),
        onEach(
            AllInRadius(ATTACK_RANGE, of = Centre),
            projectile(
                spotanim = "spotanim.nex_ice_attack_proj",
                config = autoFlight(60, 50),
                resolveOnImpact = true,
                hit =
                    hit {
                        damage(spell(33))
                        type(Magic)
                        penetration(50)
                        spotanim("spotanim.nex_ice_attack_impact")
                        missSpotanim("spotanim.failedspell_impact", height = MISS_HEIGHT)
                        missSound("synth.spellfail")
                        onHit(
                            sequence(
                                soundTo("synth.ice_barrage_impact"),
                                whenever(!TargetPraying(Magic), freeze(15)),
                            )
                        )
                    },
            ),
        ),
    )

private val zarosAuto: Effect =
    sequence(
        setVarn(MELEE_CHAIN, 0),
        anim("seq.nex_cast_attack"),
        sound("synth.nex2021_finale_magic_attack", radius = 15),
        onEach(
            AllInRadius(ATTACK_RANGE, of = Centre),
            projectile(
                spotanim = "spotanim.nex_finale_attack_proj",
                config = autoFlight(100, 96),
                resolveOnImpact = true,
                hit =
                    hit {
                        damage(spell(33))
                        type(Magic)
                        penetration(50)
                        spotanim("spotanim.nex_finale_attack_impact", height = 124)
                        missSpotanim("spotanim.failedspell_impact", height = MISS_HEIGHT)
                        missSound("synth.spellfail")
                        onHit(soundTo("synth.nex2021_finale_magic_attack_impact"))
                    },
            ),
        ),
    )

private fun styleChoice(spell: String, melee: String = NexAbilities.MELEE): Effect =
    whenever(meleeReady, run(melee), run(spell))

private fun style(spell: String, counter: String, max: Int, melee: String = NexAbilities.MELEE) =
    sequence(styleChoice(spell, melee), addVarn(counter, 1, max = max))

private fun laneSpecial(first: String, second: String): Effect =
    sequence(
        whenever(
            varnIs(SPECIAL_LANE, 0),
            sequence(run(first), setVarn(SPECIAL_LANE, 1)),
            sequence(run(second), setVarn(SPECIAL_LANE, 0)),
        ),
        setVarn(SPECIAL_IN, 0),
    )

private fun callMage(line: String, key: String): Effect =
    sequence(say(line), external(NexExternals.CALL_MAGE, params = key))

private fun summonMage(
    line: String,
    anim: String,
    sound: String,
    mage: String,
    dx: Int,
    dz: Int,
    key: String,
): Effect =
    sequence(
        say(line),
        faceTile(spawnTile(dx, dz)),
        anim(anim),
        sound(sound, radius = 15),
        summon(
            mage,
            radius = 0,
            centeredOn = spawnTile(dx, dz),
            duration = Int.MAX_VALUE,
            owned = true,
            onSummon = NexExternals.TRACK_MAGE,
            onSummonParams = key,
        ),
    )

private val intro: Effect =
    sequence(
        wait(5),
        run(NexAbilities.SUMMON_SMOKE),
        wait(4),
        run(NexAbilities.SUMMON_SHADOW),
        wait(4),
        run(NexAbilities.SUMMON_BLOOD),
        wait(4),
        run(NexAbilities.SUMMON_ICE),
        wait(4),
        transitionTo("smoke"),
        external(NexExternals.BEGIN_FIGHT),
        nextAttackIn(PHASE_OPEN_TICKS),
    )

private val zarosCurse: Effect =
    sequence(
        switch(
            CURSE_STEP,
            0 to sequence(setVarn(CURSE_STEP, 1), transmog(NEX_SOULSPLIT, Int.MAX_VALUE)),
            1 to sequence(setVarn(CURSE_STEP, 2), transmog(NEX_DEFLECT, Int.MAX_VALUE)),
            2 to sequence(setVarn(CURSE_STEP, 0), transmog(NEX, Int.MAX_VALUE)),
        ),
        styleChoice(NexAbilities.ZAROS_AUTO, NexAbilities.ZAROS_MELEE),
        sound("synth.mah4_curses_soulsplit", radius = 15),
        setVarn(CURSE_IN, 0),
    )

private val wrath: Effect =
    sequence(
        say("Taste my wrath!"),
        transmog(NEX_DYING, Int.MAX_VALUE),
        lockMovement(),
        wait(1),
        anim("seq.nex_death"),
        wait(3),
        external(NexExternals.WRATH_VISUALS),
        hit {
            target = playersIn(BODY_BOX)
            damage(Roll(0..50))
            type(Typeless)
            delay = 3
            hazard()
        },
        wait(4),
        external(NexExternals.FINISH_DEATH),
    )

internal fun nexSpec(): BossSpec =
    boss(NEX, NEX_SPAWNING, NEX_SOULSPLIT, NEX_DEFLECT, NEX_DYING) {
        stats(attackRate = ATTACK_RATE)

        ability(NexAbilities.MELEE, meleeEffect(20))
        ability(NexAbilities.ZAROS_MELEE, meleeEffect(33))
        ability(NexAbilities.SMOKE_AUTO, smokeAuto)
        ability(NexAbilities.SHADOW_AUTO, shadowAuto)
        ability(NexAbilities.BLOOD_AUTO, bloodAuto)
        ability(NexAbilities.ICE_AUTO, iceAuto)
        ability(NexAbilities.ZAROS_AUTO, zarosAuto)

        ability(NexAbilities.SMOKE_STYLE, style(NexAbilities.SMOKE_AUTO, SPECIAL_IN, SPECIAL_READY))
        ability(NexAbilities.SHADOW_STYLE, style(NexAbilities.SHADOW_AUTO, SPECIAL_IN, SPECIAL_READY))
        ability(NexAbilities.BLOOD_STYLE, style(NexAbilities.BLOOD_AUTO, SPECIAL_IN, SPECIAL_READY))
        ability(NexAbilities.ICE_STYLE, style(NexAbilities.ICE_AUTO, SPECIAL_IN, SPECIAL_READY))
        ability(
            NexAbilities.ZAROS_STYLE,
            style(NexAbilities.ZAROS_AUTO, CURSE_IN, CURSE_EVERY, NexAbilities.ZAROS_MELEE),
        )

        ability(NexAbilities.SMOKE_SPECIAL, laneSpecial(NexAbilities.VIRUS, NexAbilities.DASH))
        ability(NexAbilities.SHADOW_SPECIAL, laneSpecial(NexAbilities.DARKNESS, NexAbilities.SMASH))
        ability(NexAbilities.BLOOD_SPECIAL, laneSpecial(NexAbilities.SIPHON, NexAbilities.SACRIFICE))
        ability(NexAbilities.ICE_SPECIAL, laneSpecial(NexAbilities.PRISON, NexAbilities.CONTAINMENT))
        ability(NexAbilities.ZAROS_CURSE, zarosCurse)

        ability(
            NexAbilities.VIRUS,
            sequence(
                say("Let the virus flow through you!"),
                anim("seq.nex_alternate_cast_attack"),
                sound("synth.nex2021_alternate_cast_attack", radius = 15),
                external(NexExternals.VIRUS),
                nextAttackIn(4),
            ),
        )
        ability(
            NexAbilities.DASH,
            sequence(
                say("There is..."),
                anim("seq.nex_dash_attack", delay = 80),
                external(NexExternals.DASH),
                nextAttackIn(12),
            ),
        )
        ability(
            NexAbilities.SMASH,
            sequence(
                say("Fear the shadow!"),
                anim("seq.nex_smash_attack"),
                external(NexExternals.SMASH),
                nextAttackIn(4),
            ),
        )
        ability(
            NexAbilities.DARKNESS,
            sequence(
                say("Embrace darkness!"),
                anim("seq.nex_blast_away"),
                sound("synth.nex2021_embrace_darkness", radius = 15),
                external(NexExternals.DARKNESS),
                nextAttackIn(4),
            ),
        )
        ability(
            NexAbilities.SIPHON,
            sequence(
                say("A siphon will solve this!"),
                anim("seq.nex_blood_siphon"),
                spotanim("spotanim.nex_blood_siphon"),
                external(NexExternals.SIPHON),
                nextAttackIn(10),
            ),
        )
        ability(
            NexAbilities.SACRIFICE,
            sequence(
                say("I demand a blood sacrifice!"),
                external(NexExternals.SACRIFICE),
                nextAttackIn(8),
            ),
        )
        ability(
            NexAbilities.PRISON,
            sequence(
                say("Die now, in a prison of ice!"),
                anim("seq.nex_alternate_cast_attack"),
                sound("synth.nex2021_ice_prison_attack", radius = 15),
                projectile(
                    spotanim = "spotanim.nex_ice_prison_proj",
                    config = autoFlight(30, 20),
                    target = CurrentTarget,
                    onImpact = external(NexExternals.PRISON, at = ImpactTile),
                ),
                nextAttackIn(8),
            ),
        )
        ability(
            NexAbilities.CONTAINMENT,
            sequence(
                say("Contain this!"),
                anim("seq.nex_smash_attack"),
                lockMovement(),
                after(
                    5,
                    sequence(
                        onTiles(
                            customTiles(ARENA) { npc, _, _ ->
                                ring(npc.centreTile.x, npc.centreTile.z, npc, 2)
                            },
                            sequence(
                                spawnLoc("loc.nex_icicle_1", CurrentTile, blockPlayersOnly = true),
                                after(10, removeLoc(CurrentTile)),
                            ),
                        ),
                        onTiles(
                            customTiles(ARENA) { npc, _, _ -> bodyTiles(npc) },
                            sequence(
                                spawnLoc("loc.invisible_type8_blocking", CurrentTile, blockPlayersOnly = true),
                                after(10, removeLoc(CurrentTile)),
                            ),
                        ),
                        sound("synth.nex2021_ice_spawn", radius = 12),
                        onEach(playersIn(BODY_BOX), external(NexExternals.CONTAIN_HOLD)),
                        hit {
                            target = playersIn(BODY_BOX)
                            damage(Roll(0..60))
                            type(Ranged)
                            delay = 1
                            penetration(50)
                        },
                    ),
                ),
                after(15, unlockMovement()),
                nextAttackIn(7),
            ),
        )

        ability(NexAbilities.CALL_SMOKE, callMage("Fumus, don't fail me!", "smoke"))
        ability(NexAbilities.CALL_SHADOW, callMage("Umbra, don't fail me!", "shadow"))
        ability(NexAbilities.CALL_BLOOD, callMage("Cruor, don't fail me!", "blood"))
        ability(NexAbilities.CALL_ICE, callMage("Glacies, don't fail me!", "ice"))

        ability(
            NexAbilities.SUMMON_SMOKE,
            summonMage("Fumus!", "seq.nex_cast_attack", "synth.nex2021_first_cast_attack", FUMUS, -11, 13, "smoke"),
        )
        ability(
            NexAbilities.SUMMON_SHADOW,
            summonMage(
                "Umbra!",
                "seq.nex_alternate_cast_attack",
                "synth.nex2021_alternate_cast_attack",
                UMBRA,
                13,
                13,
                "shadow",
            ),
        )
        ability(
            NexAbilities.SUMMON_BLOOD,
            summonMage("Cruor!", "seq.nex_cast_attack", "synth.nex2021_first_cast_attack", CRUOR, 13, -11, "blood"),
        )
        ability(
            NexAbilities.SUMMON_ICE,
            summonMage(
                "Glacies!",
                "seq.nex_alternate_cast_attack",
                "synth.nex2021_alternate_cast_attack",
                GLACIES,
                -11,
                -11,
                "ice",
            ),
        )

        ability(NexAbilities.INTRO, intro)
        ability(NexAbilities.WRATH, wrath)

        phase(SPAWN_PHASE, lockMovement = true, idleAnim = "seq.nex_ready") {}
        phase("smoke", transmog = NEX) {
            attackRate = ATTACK_RATE
            weightedSelectorRandom { +random(NexAbilities.SMOKE_STYLE, weight = 1) }
            forceWhen(varnAtLeast(SPECIAL_IN, SPECIAL_READY), NexAbilities.SMOKE_SPECIAL)
        }
        phase("shadow", transmog = NEX) {
            attackRate = ATTACK_RATE
            weightedSelectorRandom { +random(NexAbilities.SHADOW_STYLE, weight = 1) }
            forceWhen(varnAtLeast(SPECIAL_IN, SPECIAL_READY), NexAbilities.SHADOW_SPECIAL)
        }
        phase("blood", transmog = NEX) {
            attackRate = ATTACK_RATE
            weightedSelectorRandom { +random(NexAbilities.BLOOD_STYLE, weight = 1) }
            forceWhen(varnAtLeast(SPECIAL_IN, SPECIAL_READY), NexAbilities.BLOOD_SPECIAL)
        }
        phase("ice", transmog = NEX) {
            attackRate = ATTACK_RATE
            weightedSelectorRandom { +random(NexAbilities.ICE_STYLE, weight = 1) }
            forceWhen(varnAtLeast(SPECIAL_IN, SPECIAL_READY), NexAbilities.ICE_SPECIAL)
        }
        phase("zaros", transmog = NEX) {
            attackRate = ATTACK_RATE
            weightedSelectorRandom { +random(NexAbilities.ZAROS_STYLE, weight = 1) }
            forceWhen(varnAtLeast(CURSE_IN, CURSE_EVERY), NexAbilities.ZAROS_CURSE)
        }

        triggers {
            on(HpBelow(0.80, inclusive = true)) runs run(NexAbilities.CALL_SMOKE)
            on(HpBelow(0.60, inclusive = true)) runs run(NexAbilities.CALL_SHADOW)
            on(HpBelow(0.40, inclusive = true)) runs run(NexAbilities.CALL_BLOOD)
            on(HpBelow(0.20, inclusive = true)) runs run(NexAbilities.CALL_ICE)
        }
    }

private fun mageSpec(npc: String, cast: Effect): BossSpec =
    boss(npc) {
        stats(attackRate = 5)
        ability("cast", cast)
        phase("cast") {
            attackRate = 5
            weightedSelectorRandom { +random("cast", weight = 1) }
        }
    }

internal fun fumusSpec(): BossSpec =
    mageSpec(
        FUMUS,
        sequence(
            anim("seq.zaros_vertical_casting"),
            sound("synth.smoke_cast", radius = 12),
            projectile(
                spotanim = "spotanim.smoke_barrage_travel",
                config = barrageFlight(endHeight = 124),
                resolveOnImpact = true,
                hit =
                    hit {
                        damage(spell(29))
                        type(Magic)
                        spotanim("spotanim.smoke_barrage_impact", height = 124)
                        onHit(poison(20))
                    },
            ),
        ),
    )

internal fun umbraSpec(): BossSpec =
    mageSpec(
        UMBRA,
        sequence(
            anim("seq.zaros_vertical_casting"),
            sound("synth.shadow_cast", radius = 12),
            hit {
                damage(spell(29))
                type(Magic)
                delay = 2
                spotanim("spotanim.shadow_barrage_impact")
                onHit(
                    sequence(
                        message("You have been blinded!"),
                        statDrainPercent("stat.attack", percent = 15),
                    )
                )
            },
        ),
    )

internal fun cruorSpec(): BossSpec =
    mageSpec(
        CRUOR,
        sequence(
            anim("seq.zaros_vertical_casting"),
            sound("synth.blood_cast", radius = 12),
            hit {
                damage(spell(29))
                type(Magic)
                delay = 2
                spotanim("spotanim.spell_blood_barrage_impact")
            },
        ),
    )

internal fun glaciesSpec(): BossSpec =
    mageSpec(
        GLACIES,
        sequence(
            anim("seq.zaros_vertical_casting"),
            sound("synth.ice_cast", radius = 12),
            projectile(
                spotanim = "spotanim.ice_barrage_travel",
                config = barrageFlight(endHeight = 0),
                resolveOnImpact = true,
                hit =
                    hit {
                        damage(spell(29))
                        type(Magic)
                        spotanim("spotanim.ice_barrage_impact")
                        onHit(freeze(6))
                    },
            ),
        ),
    )

private fun bodyTiles(npc: Npc): List<org.rsmod.map.CoordGrid> =
    (0 until npc.size).flatMap { dx -> (0 until npc.size).map { dz -> npc.coords.translate(dx, dz) } }

internal fun ring(cx: Int, cz: Int, npc: Npc, radius: Int): List<org.rsmod.map.CoordGrid> {
    val level = npc.coords.level
    val tiles = mutableListOf<org.rsmod.map.CoordGrid>()
    for (dx in -radius..radius) {
        for (dz in -radius..radius) {
            if (maxOf(kotlin.math.abs(dx), kotlin.math.abs(dz)) != radius) continue
            tiles += org.rsmod.map.CoordGrid(cx + dx, cz + dz, level)
        }
    }
    return tiles
}
