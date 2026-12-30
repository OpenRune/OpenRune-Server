package org.rsmod.content.bosses.cerberus

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.bosses.dsl.Magic
import org.rsmod.api.bosses.dsl.Melee
import org.rsmod.api.bosses.dsl.Ranged
import org.rsmod.api.bosses.dsl.TargetPraying
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.repeatTick
import org.rsmod.api.bosses.runtime.spawnOwnedNpc
import org.rsmod.api.bosses.spec.HitType as BossHitType
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.statSub
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType

@Singleton
class CerberusSouls @Inject constructor(private val deps: BossDeps) {
    private class Flight(
        val spotanim: String,
        val delay: Int,
        val cyclesPerTile: Int,
        val angle: Int,
        val progress: Int,
        val startHeight: Int,
    ) {
        fun end(distance: Int): Int = delay + cyclesPerTile * distance
    }

    private enum class Soul(
        val npc: String,
        val style: BossHitType,
        val anim: String?,
        val flight: Flight,
        val synth: String,
        val synthDelay: Int,
    ) {
        Ranger(
            npc = "npc.cerberus_spectre_ranged",
            style = Ranged,
            anim = "seq.spectre_ghost_range_attack",
            flight = Flight("spotanim.black_dart_travel", 30, 10, 40, 0, 30),
            synth = "synth.l5_cerberus_soul_range_proj_01",
            synthDelay = 10,
        ),
        Mage(
            npc = "npc.cerberus_spectre_magic",
            style = Magic,
            anim = "seq.spectre_ghost_mage_attack",
            flight = Flight("spotanim.firestrike_travel", 30, 10, 40, 0, 30),
            synth = "synth.l5_cerberus_soul_mage_proj_01",
            synthDelay = 10,
        ),
        Warrior(
            npc = "npc.cerberus_spectre_melee",
            style = Melee,
            anim = null,
            flight = Flight("spotanim.spectre_melee_proj", 0, 15, 50, 50, 25),
            synth = "synth.l5_cerberus_summoned_soul_leap_01",
            synthDelay = 0,
        ),
    }

    fun summon(boss: Npc, target: Player) {
        boss.anim("seq.cerberus_howl")
        boss.say("Aaarrrooooooo")
        deps.worldRepo.soundArea(boss.cerberusCentre, "synth.lycanthropy", radius = HOWL_RADIUS)

        val waiting = Soul.entries.toMutableList()
        for (place in waiting.indices) {
            val soul = waiting.removeAt(deps.random.of(waiting.size))
            val npc =
                deps.spawnOwnedNpc(boss, soul.npc, boss.spawnCoords.translate(1 + place, ROW_Z)) ?: continue
            npc.mode = NpcMode.None
            npc.ignoreCombatInteractions = true
            perform(boss, npc, soul, target, attackAt = FIRST_ATTACK + place * ATTACK_GAP)
        }
    }

    /** Glides in, attacks once at [attackAt], glides back out and lingers until it is let go. */
    private fun perform(boss: Npc, npc: Npc, soul: Soul, target: Player, attackAt: Int) {
        val leaveAt = attackAt + LINGER
        val retreat = attackAt + RETREAT_DELAY until attackAt + RETREAT_DELAY + RETREAT_TILES
        var speakAt = retreat.last + 1 + deps.random.of(SPEECH_GAP)
        deps.repeatTick(
            ticks = leaveAt,
            onTick = { remaining ->
                val age = leaveAt - remaining + 1
                when {
                    !npc.isSlotAssigned -> return@repeatTick false
                    age in 1..APPROACH_TILES -> npc.glide(-1)
                    age == attackAt && boss.isGone() -> {
                        fade(npc)
                        return@repeatTick false
                    }
                    age == attackAt -> if (canReach(boss, target)) attack(boss, npc, soul, target)
                    age in retreat -> npc.glide(1)
                    age == speakAt -> {
                        npc.say(SPEECH[deps.random.of(SPEECH.size)])
                        speakAt = age + deps.random.of(SPEECH_GAP)
                    }
                }
                true
            },
            onStop = { if (npc.isSlotAssigned) deps.npcRepo.del(npc, Int.MAX_VALUE) },
        )
    }

    private fun canReach(boss: Npc, target: Player): Boolean =
        target.isValidTarget() && CerberusRoom.inChamber(boss.spawnCoords, target.coords)

    private fun Npc.glide(dz: Int) {
        teleport(deps.collision, coords.translate(0, dz))
    }

    private fun fade(npc: Npc) {
        val puff = SpotanimType("spotanim.smokepuff".asRSCM(RSCMType.SPOTANIM))
        deps.worldRepo.spotanimMap(puff, npc.coords)
        deps.worldRepo.soundArea(npc.coords, "synth.spectre_death", radius = FADE_RADIUS)
    }

    private fun attack(boss: Npc, npc: Npc, soul: Soul, target: Player) {
        val flight = soul.flight
        npc.faceSquare(target.coords)
        soul.anim?.let { npc.anim(it) }
        val end = flight.end(npc.coords.chebyshevDistance(target.coords))
        val projectile =
            deps.bossProjectile(
                spotanim = flight.spotanim.asRSCM(RSCMType.SPOTANIM),
                src = npc.coords,
                target = target.coords,
                startHeight = flight.startHeight,
                endHeight = FLIGHT_END_HEIGHT,
                delay = flight.delay,
                travel = end - flight.delay,
                curve = flight.angle,
                progress = flight.progress,
                homing = target,
            )
        target.soundSynth(soul.synth, delay = soul.synthDelay)
        if (soul == Soul.Mage) {
            target.spotanim("spotanim.firestrike_impact", delay = end, height = MAGIC_IMPACT_HEIGHT)
        }

        // Prayer is checked as the soul attacks, not when its projectile lands.
        if (deps.encounter(boss).evaluate(TargetPraying(soul.style), target)) {
            target.statSub("stat.prayer", constant = target.prayerDrain(), percent = 0)
            return
        }
        val damage = if ("obj.elysian" in target.worn) DAMAGE_ELYSIAN else DAMAGE
        target.queueHit(npc, projectile.serverCycles, HitType.Typeless, damage, NoopPlayerHitModifier)
    }

    private fun Player.prayerDrain(): Int {
        val spectral = "obj.spectral" in worn
        val ward = vars["varbit.ward_of_arceuus_active"] > 0
        return when {
            spectral && ward -> DRAIN_SPECTRAL_AND_WARD
            spectral -> DRAIN_SPECTRAL
            ward -> DRAIN_WARD
            else -> DRAIN
        }
    }

    private companion object {
        private const val HOWL_RADIUS = 12
        private const val FADE_RADIUS = 6

        private const val ROW_Z = 15
        private const val APPROACH_TILES = 9
        private const val FIRST_ATTACK = 12
        private const val ATTACK_GAP = 2
        private const val RETREAT_DELAY = 3
        private const val RETREAT_TILES = 10

        private const val LINGER = 41

        private val SPEECH = listOf("I obey.", "Join us.", "Steal your soul.")
        private val SPEECH_GAP = 5..7

        private const val FLIGHT_END_HEIGHT = 25
        private const val MAGIC_IMPACT_HEIGHT = 100

        private const val DAMAGE = 30
        private const val DAMAGE_ELYSIAN = 22
        private const val DRAIN = 30
        private const val DRAIN_SPECTRAL = 15
        private const val DRAIN_WARD = 20
        private const val DRAIN_SPECTRAL_AND_WARD = 10
    }
}
