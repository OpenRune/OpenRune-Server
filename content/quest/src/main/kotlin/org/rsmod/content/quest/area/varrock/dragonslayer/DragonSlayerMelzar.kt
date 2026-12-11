package org.rsmod.content.quest.area.varrock.dragonslayer

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.bosses.dsl.AbilityBuilder
import org.rsmod.api.bosses.dsl.Magic
import org.rsmod.api.bosses.dsl.Melee
import org.rsmod.api.bosses.dsl.WithinMeleeRange
import org.rsmod.api.bosses.dsl.boss
import org.rsmod.api.bosses.dsl.external
import org.rsmod.api.bosses.dsl.roll
import org.rsmod.api.bosses.runtime.BossCombat
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.BossPluginScript
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.statDrain
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.LineValidator
import org.rsmod.routefinder.flag.CollisionFlag

/**
 * Melzar the Mad: kicks and punches up close, casts Fire Strike, Curse and Weaken, and sometimes
 * conjures a cabbage somewhere in his room instead of attacking.
 */
class MelzarTheMad
@Inject
constructor(
    deps: BossDeps,
    private val objRepo: ObjRepository,
) : BossPluginScript(deps) {

    private val lineValidator = LineValidator(deps.collision)

    override fun ScriptContext.startup() {
        BossCombat.register(this, spec, deps)
        deps.extensionRegistry.register(CURSE) { _, npc, target, _ ->
            landDrainSpell(npc, target, DrainSpell.Curse)
        }
        deps.extensionRegistry.register(WEAKEN) { _, npc, target, _ ->
            landDrainSpell(npc, target, DrainSpell.Weaken)
        }
        deps.extensionRegistry.register(CABBAGE) { _, npc, target, _ -> conjureCabbage(npc, target) }
    }

    override val spec =
        boss(MELZAR) {
            stats(attackRate = ATTACK_RATE)
            val kick =
                ability("kick") {
                    anim(KICK_SEQ)
                    sound(KICK_SOUND)
                    hit {
                        damage(0..MAX_HIT).roll()
                        type(Melee)
                    }
                }
            val punch =
                ability("punch") {
                    anim(PUNCH_SEQ)
                    sound(PUNCH_SOUND)
                    hit {
                        damage(0..MAX_HIT).roll()
                        type(Melee)
                    }
                }
            val fireStrike =
                ability("fire_strike") {
                    cast(FIRE_STRIKE_SEQ, FIRE_STRIKE_CASTING, FIRE_STRIKE_SOUND)
                    projectile {
                        spotanim = FIRE_STRIKE_TRAVEL
                        config = STRIKE_FLIGHT
                        hit {
                            damage(0..MAX_HIT).roll()
                            type(Magic)
                            spotanim(FIRE_STRIKE_IMPACT, IMPACT_HEIGHT)
                            missSpotanim(SPELL_FAIL_IMPACT)
                            missSound(SPELL_FAIL_SOUND)
                        }
                    }
                }
            val curse =
                ability("curse") {
                    cast(CURSE_SEQ, CURSE_CASTING, CURSE_SOUND)
                    projectile(CURSE_TRAVEL, config = STRIKE_FLIGHT, onImpact = external(CURSE))
                }
            val weaken =
                ability("weaken") {
                    cast(WEAKEN_SEQ, WEAKEN_CASTING, WEAKEN_SOUND)
                    projectile(WEAKEN_TRAVEL, config = WEAKEN_FLIGHT, onImpact = external(WEAKEN))
                }
            val cabbage =
                ability("cabbage") {
                    cast(CABBAGE_SEQ, CABBAGE_CASTING, synth = null)
                    include(external(CABBAGE))
                }
            phase("combat") {
                weightedSelectorRandom {
                    +random(kick, weight = KICK_WEIGHT, requires = WithinMeleeRange)
                    +random(punch, weight = PUNCH_WEIGHT, requires = WithinMeleeRange)
                    +random(fireStrike, weight = FIRE_STRIKE_WEIGHT)
                    +random(curse, weight = CURSE_WEIGHT)
                    +random(weaken, weight = WEAKEN_WEIGHT)
                    +random(cabbage, weight = CABBAGE_WEIGHT)
                }
            }
        }

    private fun AbilityBuilder.cast(seq: String, casting: String, synth: String?) {
        faceTarget()
        anim(seq)
        spotanim(casting, height = CAST_HEIGHT)
        synth?.let(::sound)
    }

    private fun landDrainSpell(npc: Npc, target: Player, spell: DrainSpell) {
        if (!deps.accuracy.rollMagicAccuracy(npc, target, deps.random)) {
            target.spotanim(SPELL_FAIL_IMPACT, height = IMPACT_HEIGHT)
            target.soundSynth(SPELL_FAIL_SOUND)
            return
        }
        target.spotanim(spell.impact, height = IMPACT_HEIGHT)
        target.soundSynth(spell.hitSound)
        target.statDrain(spell.stat, DRAIN_CONSTANT, DRAIN_PERCENT)
        target.mes("You feel weakened.")
    }

    /** The cabbage appears a few ticks after the cast, in a puff of smoke, for the target only. */
    private fun conjureCabbage(npc: Npc, target: Player) {
        val tile = randomOpenTile(npc.coords) ?: return
        deps.worldQueues.add(CABBAGE_DELAY) {
            if (!npc.isSlotAssigned) return@add
            val smoke = SpotanimType(SMOKE_PUFF.asRSCM(RSCMType.SPOTANIM))
            deps.worldRepo.spotanimMap(smoke, tile, height = IMPACT_HEIGHT)
            objRepo.add(CABBAGE_OBJ, tile, CABBAGE_DURATION, receiver = target)
        }
    }

    private fun randomOpenTile(centre: CoordGrid): CoordGrid? {
        repeat(CABBAGE_TILE_ATTEMPTS) {
            val dx = deps.random.of(-CABBAGE_RADIUS, CABBAGE_RADIUS)
            val dz = deps.random.of(-CABBAGE_RADIUS, CABBAGE_RADIUS)
            val tile = centre.translate(dx, dz)
            val open = deps.collision[tile.x, tile.z, tile.level] and BLOCKED_FLAGS == 0
            if (open && lineValidator.hasLineOfWalk(tile.level, centre.x, centre.z, tile.x, tile.z)) {
                return tile
            }
        }
        return null
    }

    private enum class DrainSpell(val stat: String, val impact: String, val hitSound: String) {
        Curse("stat.defence", "spotanim.curse_impact", "synth.curse_hit"),
        Weaken("stat.strength", "spotanim.weaken_impact", "synth.weaken_hit"),
    }

    private companion object {
        const val MELZAR = "npc.melzar_the_mad"
        const val ATTACK_RATE = 4
        const val MAX_HIT = 5
        const val CAST_HEIGHT = 92
        const val IMPACT_HEIGHT = 124
        const val DRAIN_CONSTANT = 1
        const val DRAIN_PERCENT = 5

        const val KICK_WEIGHT = 2
        const val PUNCH_WEIGHT = 1
        const val FIRE_STRIKE_WEIGHT = 3
        const val CURSE_WEIGHT = 2
        const val WEAKEN_WEIGHT = 2
        const val CABBAGE_WEIGHT = 5

        const val CURSE = "dragonslayer.melzar_curse"
        const val WEAKEN = "dragonslayer.melzar_weaken"
        const val CABBAGE = "dragonslayer.melzar_cabbage"

        const val KICK_SEQ = "seq.human_unarmedkick"
        const val KICK_SOUND = "synth.unarmed_kick"
        const val PUNCH_SEQ = "seq.human_unarmedpunch"
        const val PUNCH_SOUND = "synth.unarmed_punch"
        const val FIRE_STRIKE_SEQ = "seq.human_caststrike_walkmerge"
        const val FIRE_STRIKE_CASTING = "spotanim.firestrike_casting"
        const val FIRE_STRIKE_TRAVEL = "spotanim.firestrike_travel"
        const val FIRE_STRIKE_IMPACT = "spotanim.firestrike_impact"
        const val FIRE_STRIKE_SOUND = "synth.firestrike_cast_and_fire"
        const val CURSE_SEQ = "seq.human_castcurse_walkmerge"
        const val CURSE_CASTING = "spotanim.curse_casting"
        const val CURSE_TRAVEL = "spotanim.curse_travel"
        const val CURSE_SOUND = "synth.curse_cast_and_fire"
        const val WEAKEN_SEQ = "seq.human_castweaken_walkmerge"
        const val WEAKEN_CASTING = "spotanim.weaken_casting"
        const val WEAKEN_TRAVEL = "spotanim.weaken_travel"
        const val WEAKEN_SOUND = "synth.weaken_cast_and_fire"
        const val SPELL_FAIL_IMPACT = "spotanim.failedspell_impact"
        const val SPELL_FAIL_SOUND = "synth.spellfail"
        const val CABBAGE_SEQ = "seq.human_castentangle"
        const val CABBAGE_CASTING = "spotanim.entangle_casting"
        const val CABBAGE_OBJ = "obj.cabbage"
        const val SMOKE_PUFF = "spotanim.smokepuff"
        const val CABBAGE_DELAY = 3
        const val CABBAGE_DURATION = 100
        const val CABBAGE_RADIUS = 4
        const val CABBAGE_TILE_ATTEMPTS = 20
        const val BLOCKED_FLAGS =
            CollisionFlag.LOC or
                CollisionFlag.BLOCK_WALK or
                CollisionFlag.GROUND_DECOR or
                CollisionFlag.BLOCK_PLAYERS

        /** Every captured cast lands 90 client cycles after launch; weaken 60, launching at 44. */
        val STRIKE_FLIGHT = ProjectileConfig.fixed(172, 124, delay = 51, travel = 39, angle = 16, progress = 64)
        val WEAKEN_FLIGHT = ProjectileConfig.fixed(172, 124, delay = 44, travel = 16, angle = 16, progress = 64)
    }
}
