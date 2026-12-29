package org.rsmod.content.other.monsters.dragons

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ProjAnimType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.Accuracy
import org.rsmod.api.bosses.dsl.BossSpecBuilder
import org.rsmod.api.bosses.dsl.Magic
import org.rsmod.api.bosses.dsl.Ranged
import org.rsmod.api.bosses.dsl.WithinMeleeRange
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.external
import org.rsmod.api.bosses.dsl.npcMaxHit
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.spec.AbilityRef
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.config.refs.done.hitmark_groups
import org.rsmod.api.mechanics.toxins.ToxinImmunity
import org.rsmod.api.npc.heal
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Rune and adamant dragons, which share their attacks apart from two specials each. */
class LithkrenDragons @Inject constructor(private val deps: BossDeps) : PluginScript() {
    override fun ScriptContext.startup() {
        val extensions = deps.extensionRegistry
        extensions.register(LIFE_LEECH) { _, npc, target, _ -> lifeLeech(npc, target) }
        extensions.register(ELECTRICITY) { _, npc, target, _ -> electricity(npc, target) }
        extensions.register(BLOOD_FORFEIT) { _, npc, target, _ -> bloodForfeit(npc, target) }
        extensions.register(POISON_BALL) { _, npc, target, _ -> poisonBall(npc, target) }
        BossCombat.register(this, runeDragon(), deps)
        BossCombat.register(this, adamantDragon(), deps)
    }

    private fun runeDragon(): BossSpec =
        boss("npc.rune_dragon") {
            val magic = wave("spotanim.waterwave_travel", "spotanim.waterwave_impact")
            val bolt =
                ability("life_leech") {
                    anim(BREATH_SEQ)
                    include(external(LIFE_LEECH))
                }
            val area =
                ability("electricity") {
                    anim(BREATH_SEQ)
                    include(external(ELECTRICITY))
                }
            combat(magic, bolt, area)
        }

    private fun adamantDragon(): BossSpec =
        boss("npc.adamant_dragon") {
            val magic =
                wave(
                    "spotanim.earthwave_travel",
                    "spotanim.earthwave_impact",
                    synth = "synth.earthwave_cast_and_fire",
                )
            val bolt =
                ability("blood_forfeit") {
                    anim(BREATH_SEQ)
                    soundTo("synth.blood_sacrifice", delay = 20)
                    include(external(BLOOD_FORFEIT))
                }
            val area =
                ability("poison_ball") {
                    anim(BREATH_SEQ)
                    soundTo("synth.bane_tolna_spit", delay = 40)
                    include(external(POISON_BALL))
                }
            combat(magic, bolt, area)
        }

    private fun BossSpecBuilder.combat(magic: AbilityRef, bolt: AbilityRef, area: AbilityRef) {
        stats(attackRate = 4)
        val melee = dragonMelee("seq.dragon_attack")
        val fireball = fireball()
        val ranged =
            ability("ranged") {
                anim(BREATH_SEQ)
                soundTo("synth.crossbow", delay = 20)
                projectile(
                    spotanim = "spotanim.crossbowbolt_travel",
                    travel = "projanim.dragon_bolt",
                    hit = Effect.Hit(damage = Accuracy(on = npcMaxHit()), type = Ranged),
                )
            }
        phase("combat") {
            weightedSelectorRandom {
                +random(ranged, weight = 25)
                +random(fireball, weight = 25)
                +random(melee, weight = 21, requires = WithinMeleeRange)
                +random(magic, weight = 12)
                +random(bolt, weight = 9)
                +random(area, weight = 8)
            }
        }
    }

    private fun BossSpecBuilder.wave(travel: String, impact: String, synth: String? = null): AbilityRef =
        ability("magic") {
            anim(BREATH_SEQ)
            synth?.let { soundTo(it, delay = 51) }
            projectile(
                spotanim = travel,
                travel = "projanim.dragon_wave",
                hit =
                    Effect.Hit(
                        damage = Accuracy(on = npcMaxHit()),
                        type = Magic,
                        spotanim = impact,
                        spotanimHeight = 92,
                        missSpotanim = "spotanim.failedspell_impact",
                    ),
            )
        }

    /** Hits up to 30% harder than a normal bolt and heals the dragon by the full roll. */
    private fun lifeLeech(npc: Npc, target: Player) {
        val landed = deps.accuracy.rollRangedAccuracy(npc, target, deps.random)
        val maxHit = deps.maxHit.getRangedMaxHit(npc, target) * LEECH_PERCENT / 100
        val damage = if (landed) deps.random.of(maxHit + 1) else 0
        specialBolt(npc, target, damage, "spotanim.xbows_life_leach_spot_anim".takeIf { landed })
        npc.heal(damage, showHitsplat = true)
    }

    /** Takes a fifth of the target's hitpoints for a tenth of the dragon's own. */
    private fun bloodForfeit(npc: Npc, target: Player) {
        val landed = deps.accuracy.rollRangedAccuracy(npc, target, deps.random)
        val damage = if (landed) target.hitpoints / 5 else 0
        specialBolt(npc, target, damage, "spotanim.xbows_blood_sacrifice_spot_anim".takeIf { landed })
        if (landed) {
            npc.queueHit(1, HitType.Typeless, npc.hitpoints / 10, NpcHitModifier {})
        }
    }

    private fun specialBolt(npc: Npc, target: Player, damage: Int, impact: String?) {
        val type = projectile("projanim.dragon_special_bolt")
        val bolt = deps.worldRepo.projAnimSourced(npc, target, spotanim("spotanim.crossbowbolt_travel"), type)
        impact?.let { target.spotanim(it, delay = bolt.clientCycles) }
        target.finishNpcHit(
            npc,
            bolt.serverCycles,
            HitType.Ranged,
            damage,
            deps.playerHitModifier,
            penetration = FULL_PENETRATION,
        )
    }

    /** Two bolts of electricity that shock the target every tick they stay next to one. */
    private fun electricity(npc: Npc, target: Player) {
        val near = deps.random.of(target.coords, 1)
        val (dx, dz) = deps.random.pick(TWO_TILES_AWAY)
        vortex(npc, target, near, "projanim.rune_dragon_vortex", drifts = false)
        vortex(npc, target, target.coords.translate(dx, dz), "projanim.rune_dragon_vortex_far", drifts = true)
    }

    /**
     * UNVERIFIED: how the second bolt moves. In the recordings it reached the player from its third
     * tick on in two casts out of five.
     */
    private fun vortex(npc: Npc, target: Player, landing: CoordGrid, travel: String, drifts: Boolean) {
        val graphic = spotanim("spotanim.rune_dragon_electovortex")
        val bolt = deps.worldRepo.projAnimSourced(npc, landing, graphic, projectile(travel))
        var tile = landing
        for (tick in 0 until VORTEX_TICKS) {
            deps.worldQueues.add(bolt.landingTicks + tick) {
                if (!npc.isValidTarget() || !target.isValidTarget()) return@add
                if (drifts && tick == VORTEX_DRIFT_TICK && !target.isBeside(tile) && deps.random.of(5) < 2) {
                    tile = tile.stepTowards(target.coords)
                }
                if (target.isBeside(tile)) shock(npc, target)
            }
        }
    }

    private fun shock(npc: Npc, target: Player) {
        val damage = if (INSULATED_BOOTS in target.worn) deps.random.of(1, 2) else deps.random.of(4, 7)
        target.queueHit(npc, 1, HitType.Typeless, damage, deps.playerHitModifier)
    }

    /** A poison ball that bursts on the target's tile and throws two more onto the tiles around it. */
    private fun poisonBall(npc: Npc, target: Player) {
        val centre = target.coords
        val graphic = spotanim("spotanim.adamant_dragon_poisonball")
        val ball =
            deps.worldRepo.projAnimSourced(npc, centre, graphic, projectile("projanim.adamant_dragon_poison"))
        deps.worldQueues.add(ball.landingTicks) {
            if (!npc.isValidTarget()) return@add
            burst(npc, target, centre)
            val first = deps.random.of(ADJACENT.size)
            val second = (first + 1 + deps.random.of(ADJACENT.size - 1)) % ADJACENT.size
            splash(npc, target, centre, ADJACENT[first], "projanim.adamant_dragon_poison_splash")
            splash(npc, target, centre, ADJACENT[second], "projanim.adamant_dragon_poison_splash_late")
        }
    }

    private fun splash(npc: Npc, target: Player, from: CoordGrid, offset: Pair<Int, Int>, travel: String) {
        val tile = from.translate(offset.first, offset.second)
        val graphic = spotanim("spotanim.adamant_dragon_poisonball").id
        val ball = ProjAnim.fromCoordToCoord(from, tile, graphic, travel)
        deps.worldRepo.projAnim(ball)
        deps.worldQueues.add(ball.landingTicks) { if (npc.isValidTarget()) burst(npc, target, tile) }
    }

    private fun burst(npc: Npc, target: Player, tile: CoordGrid) {
        deps.worldRepo.spotanimMap(spotanim("spotanim.adamant_dragon_poisonbang"), tile)
        if (!target.isValidTarget() || !target.isBeside(tile)) return
        val damage =
            if (ToxinImmunity.hasPoisonImmunity(target)) deps.random.of(4, 8) else deps.random.of(14, 25)
        target.queueHit(
            npc,
            1,
            HitType.Typeless,
            damage,
            deps.playerHitModifier,
            hitmark = hitmark_groups.poison_damage,
        )
    }

    private val ProjAnim.landingTicks: Int
        get() = serverCycles - 1

    private fun Player.isBeside(tile: CoordGrid): Boolean =
        coords.level == tile.level && coords.chebyshevDistance(tile) <= 1

    private fun CoordGrid.stepTowards(other: CoordGrid): CoordGrid =
        translate((other.x - x).coerceIn(-1, 1), (other.z - z).coerceIn(-1, 1))

    private fun projectile(name: String): ProjAnimType =
        ServerCacheManager.getProjectile(name) ?: error("Projectile not found: $name")

    private fun spotanim(name: String): SpotanimType = SpotanimType(name.asRSCM(RSCMType.SPOTANIM))

    private companion object {
        const val LIFE_LEECH = "rune_dragon.life_leech"
        const val ELECTRICITY = "rune_dragon.electricity"
        const val BLOOD_FORFEIT = "adamant_dragon.blood_forfeit"
        const val POISON_BALL = "adamant_dragon.poison_ball"
        const val INSULATED_BOOTS = "obj.slayer_boots"
        const val LEECH_PERCENT = 130
        const val FULL_PENETRATION = 100
        const val VORTEX_TICKS = 4
        const val VORTEX_DRIFT_TICK = 2

        val ADJACENT =
            listOf(0 to 1, 1 to 1, 1 to 0, 1 to -1, 0 to -1, -1 to -1, -1 to 0, -1 to 1)

        val TWO_TILES_AWAY =
            (-2..2).flatMap { dx -> (-2..2).map { dz -> dx to dz } }
                .filter { (dx, dz) -> maxOf(kotlin.math.abs(dx), kotlin.math.abs(dz)) == 2 }
    }
}
