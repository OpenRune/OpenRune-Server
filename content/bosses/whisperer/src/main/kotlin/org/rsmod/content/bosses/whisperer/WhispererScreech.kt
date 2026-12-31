package org.rsmod.content.bosses.whisperer

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.hit.HitType
import org.rsmod.game.hit.Hitmark
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

private class Pillar(val real: Npc, val shadow: Npc, val cover: Set<CoordGrid>, var hp: Int) {
    var shownHp: Int = hp
}

@Singleton
internal class WhispererScreech @Inject constructor(private val fights: WhispererFights) {
    private val deps = fights.deps

    fun start(fight: WhispererFight, target: Player, finish: () -> Unit) {
        val boss = fight.boss
        boss.anim(TELEPORT_SEQ)
        target.mes(TRIGGER_MESSAGE)
        fights.later(fight, CHARGE_AT) {
            boss.anim(CHARGE_START_SEQ)
            target.soundSynth(CHARGE_SYNTH_1)
            target.soundSynth(CHARGE_SYNTH_2, delay = 2)
            target.soundSynth(CHARGE_SYNTH_3, delay = 3)
        }
        fights.later(fight, PILLARS_AT) {
            boss.anim(CHARGE_IDLE_SEQ)
            val pillars = raisePillars(fight, target)
            fight.cancelSpecial = { pillars.filter { it.real.isSlotAssigned }.forEach(::remove) }
            fights.energizeFragment(target)
            fights.chargeBar(fight, FIRST_SCREECH_AT - PILLARS_AT - 1)
            showHealth(fight, pillars)
            scream(fight, target, pillars, finish)
        }
        fights.later(fight, fight.difficulty.screechEnergyTicks) { fights.drainFragment(target) }
    }

    private fun scream(
        fight: WhispererFight,
        target: Player,
        pillars: List<Pillar>,
        finish: () -> Unit,
    ) {
        val boss = fight.boss
        val screeches = fight.difficulty.screeches
        for (index in 0 until screeches) {
            val at = FIRST_SCREECH_AT - PILLARS_AT + index * SCREECH_INTERVAL
            fights.later(fight, at) { screech(fight, target, pillars) }
            if (index == screeches - 1) {
                fights.later(fight, at + CHARGE_AFTER_SCREECH) {
                    fight.cancelSpecial = null
                    boss.anim(WhispererAttacks.BIND_SEQ)
                }
                fights.later(fight, at) { finish() }
            } else {
                fights.later(fight, at + CHARGE_AFTER_SCREECH) { boss.anim(CHARGE_START_SEQ) }
            }
        }
    }

    private fun screech(fight: WhispererFight, target: Player, pillars: List<Pillar>) {
        val boss = fight.boss
        boss.anim(SCREECH_SEQ)
        boss.spotanim(SCREECH_SPOTANIM, height = SCREECH_SPOTANIM_HEIGHT)
        for ((synth, delay) in SCREECH_SYNTHS) target.soundSynth(synth, delay = delay)

        val standing = pillars.filter { it.hp > 0 }
        wave(boss, target, standing.flatMapTo(mutableSetOf()) { it.cover })
        val shelter = standing.filter { target.coords in it.cover }.toSet()
        if (shelter.isEmpty()) {
            val damage = fight.difficulty.screechDamage
            fights.spoilPerfectKill(boss)
            fights.later(fight, SANITY_DELAY) { fights.drainSanity(target, damage) }
            deps.worldQueues.add(HIT_DELAY) {
                if (boss.isSlotAssigned && target.isValidTarget()) {
                    fights.hit(boss, target, HitType.Typeless, damage)
                }
            }
        }
        damage(standing, shelter)
    }

    /** Every pillar takes [PILLAR_DAMAGE]; the ones the player hid behind are destroyed. */
    private fun damage(standing: List<Pillar>, shelter: Set<Pillar>) {
        val damage =
            standing.associateWith { if (it in shelter) it.hp else minOf(it.hp, PILLAR_DAMAGE) }
        for ((pillar, dealt) in damage) pillar.hp -= dealt
        deps.worldQueues.add(PILLAR_HIT_DELAY) {
            for ((pillar, dealt) in damage) {
                pillar.shownHp = pillar.hp
                if (!pillar.shadow.isSlotAssigned) continue
                pillar.shadow.showHitmark(pillarHitmark(dealt))
            }
        }
        deps.worldQueues.add(PILLAR_HIT_DELAY + 1) {
            damage.keys.filter { it.hp <= 0 }.forEach(::remove)
        }
    }

    private fun pillarHitmark(damage: Int): Hitmark {
        val id = PILLAR_HITMARK.asRSCM(RSCMType.HITMARK)
        return Hitmark.fromNoSource(self = id, source = id, public = id, damage = damage, delay = 0)
    }

    private fun raisePillars(fight: WhispererFight, target: Player): List<Pillar> {
        val resolve = fights.resolver(target)
        val big = fight.difficulty.bigPillars
        val medium = List(deps.random.of(MEDIUM_PILLARS)) { 2 * PILLAR_DAMAGE }
        val small = List(PILLARS.size - big.size - medium.size) { PILLAR_DAMAGE }
        val hitpoints = (big + medium + small).shuffled()
        val duration =
            FIRST_SCREECH_AT + fight.difficulty.screeches * SCREECH_INTERVAL - PILLARS_AT
        return PILLARS.mapIndexed { index, coords ->
            val real = resolve(coords)
            val shadow = real.translate(-REALM_OFFSET_X, 0)
            Pillar(
                real = raise(PILLAR_NPC, real, deps.random.pick(REAL_MODELS), duration),
                shadow = raise(SHADOW_PILLAR_NPC, shadow, FULL_MODEL, duration),
                cover = coverTiles(real) + coverTiles(shadow),
                hp = hitpoints[index],
            )
        }
    }

    private fun raise(npc: String, coords: CoordGrid, model: Int, duration: Int): Npc {
        val pillar = Npc(ServerCacheManager.getNpc(npc)!!, coords)
        pillar.mode = NpcMode.None
        deps.npcRepo.add(pillar, duration)
        pillar.setBodyModel(model)
        deps.locRepo.add(coords, PILLAR_LOC, duration, LocAngle.West, LocShape.CentrepieceStraight)
        for (dx in 0..1) {
            for (dz in 0..1) fights.mapSpot(PILLAR_SPOTANIM, coords.translate(dx, dz))
        }
        return pillar
    }

    private fun remove(pillar: Pillar) {
        val locId = PILLAR_LOC.asRSCM(RSCMType.LOC)
        for (npc in listOf(pillar.real, pillar.shadow)) {
            deps.locRepo.findAll(npc.coords).filter { it.id == locId }.toList().forEach {
                deps.locRepo.del(it, Int.MAX_VALUE)
            }
            if (npc.isSlotAssigned) deps.npcRepo.del(npc, Int.MAX_VALUE)
        }
    }

    private fun showHealth(fight: WhispererFight, pillars: List<Pillar>) {
        val max = fight.difficulty.maxPillarHitpoints
        val bar = ServerCacheManager.getHealthBar(PILLAR_HEADBAR)!!
        for (pillar in pillars) {
            if (!pillar.shadow.isSlotAssigned) continue
            val fill = (pillar.shownHp * bar.segments + max - 1) / max
            pillar.shadow.showHeadbar(Headbar.fromNoSource(bar.id, bar.id, fill, fill, 0, 0))
            pillar.shadow.setBodyModel(shadowModel(pillar.shownHp, max))
        }
        deps.worldQueues.add(1) {
            if (pillars.any { it.shadow.isSlotAssigned }) showHealth(fight, pillars)
        }
    }

    private fun shadowModel(hp: Int, max: Int): Int =
        when {
            hp == max -> FULL_MODEL
            hp * 5 > max * 2 -> CRACKED_MODEL
            else -> BROKEN_MODEL
        }

    private fun coverTiles(pillar: CoordGrid): Set<CoordGrid> = buildSet {
        for (dx in 0..1) {
            for (dz in 0..PILLAR_COVER_DEPTH) add(pillar.translate(dx, dz))
        }
    }

    private fun wave(boss: Npc, target: Player, cover: Set<CoordGrid>) {
        val resolve = fights.resolver(target)
        val toRealRealm = if (fights.isInShadow(boss)) REALM_OFFSET_X else 0
        val centre = boss.coords.translate(toRealRealm + 1, 1)
        for ((z, xs) in SCREECH_WAVE_ROWS) {
            for (x in xs) {
                val real = resolve(CoordGrid(x, z, 0))
                val distance = abs(real.x - centre.x) + abs(real.z - centre.z)
                val delay = WAVE_BASE_DELAY + WAVE_STEP_DELAY * maxOf(0, distance - WAVE_CORE)
                for (tile in listOf(real, real.translate(-REALM_OFFSET_X, 0))) {
                    if (tile !in cover) fights.mapSpot(WAVE_SPOTANIM, tile, delay)
                }
            }
        }
    }

    private companion object {
        private const val CHARGE_AT = 2
        private const val PILLARS_AT = 4
        private const val FIRST_SCREECH_AT = 16
        private const val SCREECH_INTERVAL = 6
        private const val CHARGE_AFTER_SCREECH = 4
        private const val SANITY_DELAY = 1
        private const val HIT_DELAY = 2

        private const val TELEPORT_SEQ = "seq.npc_whisperer_01_teleport_02"
        private const val CHARGE_START_SEQ = "seq.npc_whisperer_01_attack_screech_01_start"
        private const val CHARGE_IDLE_SEQ = "seq.npc_whisperer_01_attack_screech_01_idle"
        private const val SCREECH_SEQ = "seq.npc_whisperer_01_attack_screech_01_end"
        private const val SCREECH_SPOTANIM = "spotanim.vfx_whisperer_01_attack_screech_01_end"
        private const val SCREECH_SPOTANIM_HEIGHT = 125
        private const val TRIGGER_MESSAGE =
            "<col=a53fff>The Whisperer prepares to let out a powerful screech..."

        private const val CHARGE_SYNTH_1 = "synth.dt2_whisperer_screech_shorter_bass_02"
        private const val CHARGE_SYNTH_2 = "synth.dt2_whisperer_att_screech_rise_woosh_05"
        private const val CHARGE_SYNTH_3 = "synth.dt2_whisperer_att_screech_rise_stutter_01"
        private val SCREECH_SYNTHS =
            listOf(
                "synth.dt2_whisperer_area_water_ripple_04" to 0,
                "synth.dt2_whisperer_screech_bass_01" to 0,
                "synth.dt2_whisperer_attack_screech_04" to 2,
                "synth.dt2_whisperer_screech_circle_projection_04" to 5,
                "synth.dt2_whisperer_attack_tentacles_relax_01" to 15,
            )

        private const val WAVE_SPOTANIM = "spotanim.spotanim_water_splash_05"
        private const val WAVE_BASE_DELAY = 5
        private const val WAVE_STEP_DELAY = 3
        private const val WAVE_CORE = 2

        private const val PILLAR_LOC = "loc.whisperer_screech_safespot"
        private const val PILLAR_NPC = "npc.whisperer_screech_safespot"
        private const val SHADOW_PILLAR_NPC = "npc.whisperer_screech_safespot_shadow"
        private const val PILLAR_HEADBAR = "headbar.health_40"
        private const val PILLAR_SPOTANIM = "spotanim.spotanim_water_splash_04"
        private const val PILLAR_HITMARK = "hitmark.regular_damage_tint"
        private const val PILLAR_DAMAGE = 20
        private const val PILLAR_HIT_DELAY = 2
        private const val PILLAR_COVER_DEPTH = 3
        private val MEDIUM_PILLARS = 1..3
        private val REAL_MODELS = listOf(49310, 49312, 49313)
        private const val FULL_MODEL = 49311
        private const val CRACKED_MODEL = 49308
        private const val BROKEN_MODEL = 49309

        private val PILLARS =
            listOf(
                CoordGrid(2646, 6365, 0),
                CoordGrid(2648, 6361, 0),
                CoordGrid(2651, 6363, 0),
                CoordGrid(2654, 6364, 0),
                CoordGrid(2657, 6364, 0),
                CoordGrid(2660, 6363, 0),
                CoordGrid(2663, 6361, 0),
                CoordGrid(2665, 6365, 0),
            )
    }
}
