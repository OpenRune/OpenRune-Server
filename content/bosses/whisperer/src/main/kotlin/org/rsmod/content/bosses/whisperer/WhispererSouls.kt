package org.rsmod.content.bosses.whisperer

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.npc.heal
import org.rsmod.api.npc.hit.modifier.StandardNpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.statHeal
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.table.WhispererArenaRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid

/** In the order the whisper names them. */
private enum class Phrase(val word: String, val count: Int, val recolours: List<Int>) {
    Sanitas("Sanitas", 3, listOf(33602, 33591, 33581, 33552)),
    Mors("Mors", 4, listOf(26434, 26423, 26413, 26386)),
    Vita("Vita", 2, emptyList()),
    Oratio("Oratio", 3, listOf(39746, 39735, 40749, 40720)),
}

private class SoulPair(val phrase: Phrase, val real: Npc, val shadow: Npc) {
    var dead = false
}

@Singleton
internal class WhispererSouls
@Inject
constructor(
    private val fights: WhispererFights,
    private val npcHitModifier: StandardNpcHitModifier,
) {
    private val deps = fights.deps

    fun start(fight: WhispererFight, target: Player, finish: () -> Unit) {
        val boss = fight.boss
        boss.anim(CHANT_START_SEQ)
        target.mes(TRIGGER_MESSAGE)
        fights.later(fight, PULSE_AT) {
            boss.anim(CHANT_IDLE_SEQ)
            fights.energizeFragment(target)
            target.soundSynth(CHANT_SYNTH)
        }
        fights.later(fight, SOULS_AT) {
            chant(fight, target, fight.difficulty.siphonTicks - SOULS_AT, finish)
        }
    }

    private fun chant(fight: WhispererFight, target: Player, ticks: Int, finish: () -> Unit) {
        val souls = spawnSouls(fight, target, ticks)
        fight.cancelSpecial = { souls.filter { !it.dead }.forEach(::kill) }
        target.soundSynth(SOULS_SYNTH)
        fights.chargeBar(fight, ticks)
        for (tick in 1..ticks) {
            fights.later(fight, tick) {
                souls.filter { !it.dead && (isDown(it.shadow) || isDown(it.real)) }.forEach(::kill)
                val alive = souls.filter { !it.dead }
                if (tick % CHANT_INTERVAL == 0 && tick < ticks) {
                    alive.forEach {
                        it.shadow.say("${it.phrase.word}!")
                        it.shadow.anim(SOUL_CHANT_SEQ)
                    }
                }
                if (tick == ticks) release(fight, target, alive, finish)
            }
        }
    }

    private fun spawnSouls(fight: WhispererFight, target: Player, ticks: Int): List<SoulPair> {
        val resolve = fights.resolver(target)
        val realType = ServerCacheManager.getNpc(SOUL_NPC)!!
        val shadowType = ServerCacheManager.getNpc(SHADOW_SOUL_NPC)!!
        val arena = WhispererArenaRow.getRow("dbrow.whisperer_arena")
        val spawns = if (fight.awakened) arena.souls + arena.awakenedSouls else arena.souls
        val phrases =
            Phrase.entries
                .flatMap { phrase ->
                    List(if (fight.awakened) AWAKENED_SOULS_PER_PHRASE else phrase.count) { phrase }
                }
                .shuffled()
        return spawns.mapIndexed { index, spawn ->
            val real = resolve(spawn)
            val phrase = phrases[index]
            val shadow = spawnSoul(shadowType, real.translate(-REALM_OFFSET_X, 0), ticks)
            if (phrase.recolours.isNotEmpty()) shadow.setBodyRecolours(phrase.recolours)
            SoulPair(phrase, spawnSoul(realType, real, ticks), shadow)
        }
    }

    private fun spawnSoul(type: NpcServerType, coords: CoordGrid, ticks: Int): Npc {
        val soul = Npc(type, coords)
        soul.mode = NpcMode.None
        soul.movementLocked = true
        deps.npcRepo.add(soul, ticks + DESPAWN_BUFFER)
        soul.anim(SOUL_SPAWN_SEQ)
        return soul
    }

    private fun isDown(soul: Npc): Boolean = !soul.isSlotAssigned || soul.hitpoints <= 0

    private fun kill(pair: SoulPair) = remove(pair, KILLED_DESPAWN_DELAY)

    private fun remove(pair: SoulPair, delay: Int) {
        pair.dead = true
        for (soul in listOf(pair.real, pair.shadow).filterNot(::isDown)) {
            soul.anim(SOUL_DEATH_SEQ)
            deps.worldQueues.add(delay) {
                if (soul.isSlotAssigned) deps.npcRepo.del(soul, Int.MAX_VALUE)
            }
        }
    }

    private fun release(
        fight: WhispererFight,
        target: Player,
        alive: List<SoulPair>,
        finish: () -> Unit,
    ) {
        val left = alive.mapTo(mutableSetOf()) { it.phrase }
        val inShadow = fights.isInShadow(target)
        for (pair in alive) {
            pair.real.say("")
            pair.shadow.say("")
            remove(pair, RELEASED_DESPAWN_DELAY)
            flyToBoss(fight, if (inShadow) pair.shadow else pair.real, inShadow)
        }
        fight.cancelSpecial = null
        fight.boss.anim(CHANT_END_SEQ, delay = CHANT_END_SEQ_DELAY)
        if (alive.isNotEmpty()) target.soundSynth(RELEASE_SYNTH_1)
        target.soundSynth(RELEASE_SYNTH_2)
        target.soundSynth(RELEASE_SYNTH_3, delay = RELEASE_SYNTH_3_DELAY)
        fights.drainFragment(target)
        fights.later(fight, RESULT_DELAY) {
            if (target.isValidTarget()) resolve(fight, target, left)
            finish()
        }
    }

    private fun flyToBoss(fight: WhispererFight, soul: Npc, inShadow: Boolean) {
        val spotanim = if (inShadow) SOUL_TRAVEL_SHADOW_SPOTANIM else SOUL_TRAVEL_SPOTANIM
        deps.bossProjectile(
            spotanim = spotanim.asRSCM(RSCMType.SPOTANIM),
            src = soul.coords,
            target = fight.boss.coords.translate(1, 1),
            startHeight = 0,
            endHeight = SOUL_TRAVEL_END_HEIGHT,
            delay = 0,
            travel = SOUL_TRAVEL_CYCLES,
            curve = SOUL_TRAVEL_ANGLE,
            progress = SOUL_TRAVEL_PROGRESS,
        )
    }

    private fun resolve(fight: WhispererFight, target: Player, left: Set<Phrase>) {
        val silenced = Phrase.entries - left
        val message =
            when {
                silenced.isEmpty() -> FAILED_MESSAGE
                left.isEmpty() -> ALL_SILENCED_MESSAGE
                fight.awakened -> SOME_LEFT_MESSAGE
                else -> SOME_SILENCED_MESSAGE
            }
        target.mes(message)
        if (left.isNotEmpty()) {
            val whisper = Phrase.entries.filter { it in left }.joinToString(" ") { it.word }
            target.mes("Strange Whisper| $whisper.", ChatType.NpcSay)
        }
        target.soundSynth(RESULT_SYNTH)
        val spotanim = if (fights.isInShadow(target)) IMPACT_SHADOW_SPOTANIM else IMPACT_SPOTANIM
        target.spotanim(spotanim, slot = IMPACT_SLOT)

        if (silenced.isEmpty() && !fight.awakened) {
            fights.hitWithSanity(fight.boss, target, FAILED_DAMAGE)
            healBoss(fight)
            return
        }
        for (phrase in silenced) help(fight, target, phrase, all = left.isEmpty())
        if (fight.awakened) left.forEach { harm(fight, target, it) }
    }

    private fun help(fight: WhispererFight, target: Player, phrase: Phrase, all: Boolean) {
        when (phrase) {
            Phrase.Vita ->
                target.statHeal("stat.hitpoints", constant = 0, percent = RESTORE_PERCENT)
            Phrase.Oratio -> target.statHeal("stat.prayer", constant = 0, percent = RESTORE_PERCENT)
            Phrase.Sanitas -> fights.restoreSanity(target, SANITAS_SANITY)
            Phrase.Mors -> {
                val damage = if (all) MORS_DAMAGE_ALL else MORS_DAMAGE
                fight.boss.spotanim(IMPACT_SPOTANIM)
                fight.boss.queueHit(target, 1, HitType.Typeless, damage, npcHitModifier)
            }
        }
    }

    private fun harm(fight: WhispererFight, target: Player, phrase: Phrase) {
        when (phrase) {
            Phrase.Mors -> {
                fights.spoilPerfectKill(fight.boss)
                fights.hit(fight.boss, target, HitType.Typeless, AWAKENED_MORS_DAMAGE)
            }
            Phrase.Sanitas -> fights.hitWithSanity(fight.boss, target, AWAKENED_SANITAS_DAMAGE)
            Phrase.Oratio -> target.statSub("stat.prayer", AWAKENED_ORATIO_DRAIN, 0)
            // UNVERIFIED: the amount. No recording leaves these souls alive in the awakened fight.
            Phrase.Vita -> healBoss(fight)
        }
    }

    private fun healBoss(fight: WhispererFight) {
        fight.boss.spotanim(IMPACT_SPOTANIM)
        fight.boss.heal(BOSS_HEAL, showHitsplat = true)
    }

    private companion object {
        private const val PULSE_AT = 2
        private const val SOULS_AT = 3
        private const val CHANT_INTERVAL = 3
        private const val RESULT_DELAY = 3
        private const val DESPAWN_BUFFER = 5
        private const val KILLED_DESPAWN_DELAY = 4
        private const val RELEASED_DESPAWN_DELAY = 3

        private const val SOUL_NPC = "npc.whisperer_soul"
        private const val SHADOW_SOUL_NPC = "npc.whisperer_soul_vulnerable"
        private const val SOUL_SPAWN_SEQ = "seq.ghost_update_thrall_spawn"
        private const val SOUL_CHANT_SEQ = "seq.ghost_update_tendrill_summoning"
        private const val SOUL_DEATH_SEQ = "seq.ghost_update_tendrill_death"
        private const val SOUL_TRAVEL_SPOTANIM = "spotanim.projanim_whisperer_ghost_spawn_01"
        private const val SOUL_TRAVEL_SHADOW_SPOTANIM =
            "spotanim.projanim_whisperer_ghost_spawn_02"
        private const val SOUL_TRAVEL_CYCLES = 60
        private const val SOUL_TRAVEL_END_HEIGHT = 400
        private const val SOUL_TRAVEL_ANGLE = 127
        private const val SOUL_TRAVEL_PROGRESS = 128

        private const val CHANT_START_SEQ = "seq.npc_whisperer_01_teleport_summon_souls_01_start"
        private const val CHANT_IDLE_SEQ = "seq.npc_whisperer_01_teleport_summon_souls_01_idle"
        private const val CHANT_END_SEQ = "seq.npc_whisperer_01_teleport_summon_souls_01_attack"
        private const val CHANT_END_SEQ_DELAY = 60
        private const val CHANT_SYNTH = "synth.dt2_whisperer_ghost_projectile_02"
        private const val SOULS_SYNTH = "synth.dt2_whisperer_souls_landing_06"
        private const val RELEASE_SYNTH_1 = "synth.dt2_whisperer_soul_projectile_to_whisperer_05"
        private const val RELEASE_SYNTH_2 = "synth.dt2_whisperer_attack_screech_04"
        private const val RELEASE_SYNTH_3 = "synth.dt2_whisperer_summon_souls_end_relax_01"
        private const val RELEASE_SYNTH_3_DELAY = 76
        private const val RESULT_SYNTH = "synth.dt2_whisperer_nightmare_01"
        private const val IMPACT_SPOTANIM = "spotanim.whisperer_impact_soul_spotanim"
        private const val IMPACT_SHADOW_SPOTANIM = "spotanim.whisperer_impact_soul_spotanim_shadow"
        private const val IMPACT_SLOT = 2

        private const val TRIGGER_MESSAGE =
            "<col=a53fff>The Whisperer begins to call upon the lost..."
        private const val SOME_SILENCED_MESSAGE =
            "<col=229628>You manipulated the Whisperer's chant in your favour."
        private const val ALL_SILENCED_MESSAGE =
            "<col=229628>You fully disturb the Whisperer's chant."
        private const val SOME_LEFT_MESSAGE =
            "<col=ff3045>You manipulated the Whisperer's chant, but she takes advantage of the " +
                "souls you left behind."
        private const val FAILED_MESSAGE =
            "<col=ff3045>You fail to disrupt the Whisperer's chant."

        private const val RESTORE_PERCENT = 20
        private const val SANITAS_SANITY = 15
        private const val MORS_DAMAGE = 50
        private const val MORS_DAMAGE_ALL = 75
        private const val FAILED_DAMAGE = 40
        private const val BOSS_HEAL = 75

        private const val AWAKENED_SOULS_PER_PHRASE = 4
        private const val AWAKENED_MORS_DAMAGE = 75
        private const val AWAKENED_SANITAS_DAMAGE = 35
        private const val AWAKENED_ORATIO_DRAIN = 40
    }
}
