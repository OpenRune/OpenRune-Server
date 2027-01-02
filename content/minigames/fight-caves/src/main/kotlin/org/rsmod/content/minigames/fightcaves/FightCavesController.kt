package org.rsmod.content.minigames.fightcaves

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.analytics.MinigameTracker
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.repeatTick
import org.rsmod.api.bosses.runtime.suppressAttacks
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.heal
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.dialogue.BaseMesAnims
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.ironman.markNextDeathSafe
import org.rsmod.api.player.midiJingle
import org.rsmod.api.player.midiSong
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.content.slayer.core.SlayerTaskManager
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.movement.RouteRequestPathingEntity
import org.rsmod.map.CoordGrid

@Singleton
internal class FightCavesController
@Inject
constructor(
    private val deps: BossDeps,
    private val instances: InstanceManager,
    private val interactions: AiPlayerInteractions,
    private val launcher: ProtectedAccessLauncher,
    private val rewards: FightCavesRewards,
) {
    private val runs = HashMap<InstanceId, FightCaveRun>()

    fun runFor(player: Player): FightCaveRun? =
        instances.sessionForPlayer(player)?.let { runs[it.id] }

    private fun runFor(npc: Npc): FightCaveRun? = instances.instanceForNpc(npc)?.let { runs[it] }

    fun begin(player: Player, session: InstanceSession) {
        player.fcLogoutRequested = false
        val resumed = player.fcWave in 1..FightCaves.FINAL_WAVE
        if (!resumed) {
            player.fcWave = 1
            player.fcRotation = currentRotation()
            player.fcElapsedTicks = 0
        }
        val wave = player.fcWave
        val run =
            FightCaveRun(
                player = player.uid,
                session = session,
                rotation = player.fcRotation,
                exit = deps.random.pick(FightCaves.EXITS),
                deathExit = deps.random.pick(FightCaves.DEATH_EXITS),
            )
        run.completedWaves = wave - 1
        runs[session.id] = run
        awaitWelcome(run, wave)
    }

    /** The first wave waits until the welcome has been closed, and no less than its delay. */
    private fun awaitWelcome(run: FightCaveRun, wave: Int) {
        val earliest = deps.mapClock.cycle + FIRST_WAVE_DELAY
        deps.repeatTick(
            Int.MAX_VALUE,
            onTick = { _ ->
                val player = playerOf(run)
                if (player == null || !isActive(run) || run.wave != 0) {
                    return@repeatTick false
                }
                val reading = player.ui.getModalOrNull("component.chatbox:chatmodal") != null
                if (reading || deps.mapClock.cycle < earliest) {
                    return@repeatTick true
                }
                startWave(run, wave)
                false
            },
        )
    }

    /** Forgets the run; a player who only logged out keeps their wave to resume from. */
    fun onPlayerLeft(player: Player, instance: InstanceId) {
        val run = runs.remove(instance) ?: return
        run.finished = true
        if (run.jadKilled) {
            giveVictory(run, player)
            return
        }
        if (player.loggingOut || player.pendingLogout) {
            if (!run.paused && run.startCycle != null) player.fcElapsedTicks = elapsed(run)
        } else {
            player.fcWave = 0
            cancelJadChallenge(player)
        }
    }

    fun onInstanceEnded(instance: InstanceId) {
        runs.remove(instance)?.finished = true
    }

    fun jumpTo(player: Player, wave: Int) {
        val run = runFor(player)
        if (run == null) {
            player.fcWave = wave
            player.fcRotation = currentRotation()
            player.fcElapsedTicks = 0
            player.mes("Your next Fight Caves run starts on wave $wave.")
            return
        }
        if (run.finished) return
        npcs(run).forEach(::remove)
        run.taggedHealers.clear()
        run.mejKotHealCycles.clear()
        startWave(run, wave)
    }

    fun onNpcRemoved(npc: Npc) {
        val type = FightCaveNpc.of(npc) ?: return
        val run = runFor(npc) ?: return
        instances.detachNpc(npc)
        run.taggedHealers.remove(npc.uid)
        run.mejKotHealCycles.remove(npc.uid)
        if (run.finished) return
        // TzTok-Jad's own kill is credited by the normal task kill hook.
        if (npc.hitpoints == 0 && type != FightCaveNpc.TZTOK_JAD) awardSlayerXp(run, npc)
        val split = type == FightCaveNpc.TZ_KEK || type == FightCaveNpc.TZ_KEK_ALT
        if (split && npc.hitpoints == 0) {
            splitKek(run, npc)
            return
        }
        if (run.wave < FightCaves.FINAL_WAVE && npcs(run).isEmpty()) waveCleared(run)
    }

    fun canMejKotHeal(mejKot: Npc): Boolean {
        val run = runFor(mejKot) ?: return false
        val readyCycle = run.mejKotHealCycles[mejKot.uid] ?: 0
        return deps.mapClock.cycle >= readyCycle && mejKotHealTarget(run, mejKot) != null
    }

    fun mejKotHeal(mejKot: Npc) {
        val run = runFor(mejKot) ?: return
        val target = mejKotHealTarget(run, mejKot) ?: return
        run.mejKotHealCycles[mejKot.uid] = deps.mapClock.cycle + COMBAT_HEAL_INTERVAL
        healWith(run, target, MEJKOT_HEAL)
    }

    private fun mejKotHealTarget(run: FightCaveRun, mejKot: Npc): Npc? {
        if (mejKot.isBelowHalfHealth()) return mejKot
        return npcs(run).firstOrNull {
            it.isBelowHalfHealth() && it.isWithinDistance(mejKot, ALLY_HEAL_RANGE)
        }
    }

    fun onJadHit(jad: Npc, damage: Int) {
        val run = runFor(jad) ?: return
        if (run.finished || !run.healersReady || jad.hitpoints == 0) return
        val hitpointsBeforeHit = jad.hitpoints + damage
        if (hitpointsBeforeHit >= HEALER_SPAWN_HP) return
        run.healersReady = false
        // UNVERIFIED: healers still alive from an earlier spawn count towards the four.
        val missing = FightCaves.HEALER_SPAWNS.size - healers(run).size
        for (point in FightCaves.HEALER_SPAWNS.take(missing)) {
            val coords = instances.resolveCoord(run.session, point) ?: continue
            val healer = add(run, FightCaveNpc.YT_HURKOT, coords)
            healer.noneMode()
            healer.followJad(jad)
        }
    }

    fun onJadKilled(jad: Npc) {
        val run = runFor(jad) ?: return
        val player = playerOf(run) ?: return
        if (run.finished) return
        run.finished = true
        run.jadKilled = true
        player.fcWave = 0
        rewards.announceKill(player, elapsed(run))
        player.midiSong("midi.silence")
        player.midiJingle(WAVE_JINGLE)
        healers(run).forEach(::remove)
        val inferno = jad.coords.translate(2, 2)
        deps.worldQueues.add(JAD_INFERNO_DELAY) {
            val spotanim = SpotanimType("spotanim.tzhaar_inferno".asRSCM(RSCMType.SPOTANIM))
            deps.worldRepo.spotanimMap(spotanim, inferno)
        }
        deps.worldQueues.add(CHEER_DELAY) { playerIn(run)?.anim("seq.emote_cheer") }
        deps.worldQueues.add(COMPLETION_EXIT_DELAY) { complete(run) }
    }

    fun tagHealer(healer: Npc, attacker: Player) {
        val run = runFor(healer) ?: return
        val newlyTagged = run.taggedHealers.putIfAbsent(healer.uid, 0) == null
        if (newlyTagged) healer.opPlayer2(attacker, interactions)
    }

    /** A healer fighting the player spends its attack on healing when someone nearby is hurt. */
    fun healInsteadOfAttack(healer: Npc): Boolean {
        val run = runFor(healer) ?: return false
        val cycle = deps.mapClock.cycle
        val readyCycle = run.taggedHealers[healer.uid] ?: return false
        if (run.finished || cycle < readyCycle) return false
        val target = combatHealTarget(run, healer) ?: return false
        run.taggedHealers[healer.uid] = cycle + COMBAT_HEAL_INTERVAL
        healer.anim(FightCaves.HEAL_SEQ)
        healWith(run, target, HURKOT_HEAL)
        return true
    }

    /** An injured TzTok-Jad in reach comes first; only otherwise does a healer look to itself. */
    private fun combatHealTarget(run: FightCaveRun, healer: Npc): Npc? {
        val jad =
            npcs(run).firstOrNull {
                FightCaveNpc.of(it) == FightCaveNpc.TZTOK_JAD &&
                    it.hitpoints in 1 until it.baseHitpointsLvl &&
                    healer.isWithinDistance(it, JAD_HEAL_RANGE)
            }
        if (jad != null) return jad
        if (healer.isBelowHalfHealth()) return healer
        return healers(run).firstOrNull {
            it.isBelowHalfHealth() && healer.isWithinDistance(it, ALLY_HEAL_RANGE)
        }
    }

    private fun Npc.isBelowHalfHealth(): Boolean =
        hitpoints > 0 && hitpoints * 2 < baseHitpointsLvl

    fun onPlayerDied(player: Player): Boolean {
        val run = runFor(player) ?: return false
        run.finished = true
        player.fcLogoutRequested = false
        player.fcWave = 0
        player.markNextDeathSafe()
        if (run.jadKilled) {
            launchWhenFree(player) { with(rewards) { victoryTalk() } }
            return true
        }
        player.mes("You have been defeated!")
        player.midiJingle("jingle.death2")
        cancelJadChallenge(player)
        rewards.giveConsolation(player, run.completedWaves, run.deathExit)
        launchWhenFree(player) { with(rewards) { consolationTalk(run.completedWaves) } }
        return true
    }

    fun launchWhenFree(player: Player, block: suspend ProtectedAccess.() -> Unit) {
        deps.repeatTick(
            LAUNCH_ATTEMPTS,
            onTick = { _ -> player.isSlotAssigned && !launcher.launch(player, block = block) },
        )
    }

    private fun currentRotation(): Int =
        FightCaves.rotationAt(System.currentTimeMillis() / MILLIS_PER_MINUTE)

    private fun isActive(run: FightCaveRun): Boolean =
        runs[run.session.id] === run && !run.finished

    private fun playerOf(run: FightCaveRun): Player? = run.player.resolve(deps.playerList)

    private fun playerIn(run: FightCaveRun): Player? =
        playerOf(run)?.takeIf { runs[run.session.id] === run }

    private fun elapsed(run: FightCaveRun): Int =
        run.startCycle?.let { deps.mapClock.cycle - it } ?: 0

    private fun npcs(run: FightCaveRun): List<Npc> =
        instances.npcsForInstance(run.session.id).filter { FightCaveNpc.of(it) != null }

    private fun healers(run: FightCaveRun): List<Npc> =
        npcs(run).filter { FightCaveNpc.of(it) == FightCaveNpc.YT_HURKOT }

    private fun startWave(run: FightCaveRun, wave: Int) {
        val player = playerOf(run) ?: return
        if (run.startCycle == null) run.startCycle = deps.mapClock.cycle - player.fcElapsedTicks
        run.wave = wave
        run.completedWaves = wave - 1
        player.fcWave = wave
        player.fcElapsedTicks = elapsed(run)
        player.mes("<col=ef1020>Wave: $wave</col>")
        player.midiSong("midi.silence")
        if (wave > 1) {
            player.midiJingle(WAVE_JINGLE)
        }
        if (wave == FightCaves.FINAL_WAVE) {
            player.mes("<col=ef1020>Final Challenge!</col>")
            launcher.launch(player) {
                chatNpcSpecificNp(
                    FightCaves.MASTER_NAME,
                    FightCaves.MASTER,
                    BaseMesAnims.angry,
                    "Look out, here comes TzTok-Jad!",
                )
            }
        }
        FightCaveWaves.npcs(wave).forEachIndexed { index, type ->
            val point = FightCaves.spawnPoint(wave, index, run.rotation)
            instances.resolveCoord(run.session, point)?.let { spawn(run, type, it, player) }
        }
    }

    private fun waveCleared(run: FightCaveRun) {
        val player = playerOf(run) ?: return
        val next = run.wave + 1
        if (player.fcLogoutRequested) {
            pause(run, player, next)
            return
        }
        startWave(run, next)
    }

    /** The player stays in the cave until they log out; [next] starts when they return. */
    private fun pause(run: FightCaveRun, player: Player, next: Int) {
        run.finished = true
        run.paused = true
        run.completedWaves = run.wave
        player.fcWave = next
        player.fcElapsedTicks = elapsed(run)
        player.midiSong("midi.silence")
        player.midiJingle(WAVE_JINGLE)
        deps.worldQueues.add(1) {
            playerIn(run)?.mes("<col=ef1020>The Fight Cave has been paused. You may now log out.")
        }
    }

    /** On the Jad challenge, the rest of the cave gives XP but no task credit. */
    private fun awardSlayerXp(run: FightCaveRun, npc: Npc) {
        val player = playerOf(run) ?: return
        if (!SlayerTaskManager.isOnJadTask(player)) return
        TrainingXpSource.note(player, "npc:" + npc.visType.gameval)
        player.statAdvance("stat.slayer", SlayerTaskManager.slayerXpForKill(npc))
    }

    private fun splitKek(run: FightCaveRun, kek: Npc) {
        val player = playerOf(run) ?: return
        deps.worldRepo.soundArea(kek.coords, "synth.pop1")
        val small =
            listOf(kek.coords, kek.coords.translate(1, 1)).map {
                spawn(run, FightCaveNpc.TZ_KEK_SMALL, it, player)
            }
        // Deleting the big Tz-Kek clears the collision under it, including that of the new spawns.
        deps.worldQueues.add(1) {
            small.filter(Npc::isSlotAssigned).forEach {
                it.addBlockWalkCollision(deps.collision, it.coords)
            }
        }
    }

    private fun spawn(
        run: FightCaveRun,
        type: FightCaveNpc,
        coords: CoordGrid,
        target: Player,
    ): Npc {
        val npc = add(run, type, coords)
        if (type == FightCaveNpc.TZTOK_JAD) {
            run.healersReady = true
            deps.suppressAttacks(npc, JAD_FIRST_ATTACK_DELAY)
            deps.repeatTick(Int.MAX_VALUE, onTick = { _ -> tickHealers(run, npc) })
        }
        if (npc.attackRange > 1) {
            npc.apPlayer2(target, interactions)
        } else {
            npc.opPlayer2(target, interactions)
        }
        return npc
    }

    private fun add(run: FightCaveRun, type: FightCaveNpc, coords: CoordGrid): Npc {
        val npc = Npc(type.type, coords)
        deps.npcRepo.add(npc, Int.MAX_VALUE)
        npc.respawns = false
        instances.attachNpc(run.session.id, npc)
        return npc
    }

    private fun remove(npc: Npc) {
        instances.detachNpc(npc)
        if (npc.isSlotAssigned) deps.npcRepo.del(npc, Int.MAX_VALUE)
    }

    private fun tickHealers(run: FightCaveRun, jad: Npc): Boolean {
        if (!isActive(run) || !jad.isSlotAssigned || jad.hitpoints <= 0) return false
        val cycle = deps.mapClock.cycle
        for (healer in healers(run)) {
            if (healer.hitpoints <= 0) continue
            if (healer.uid in run.taggedHealers) {
                if (healer.mode == NpcMode.OpPlayer2) continue
                run.taggedHealers.remove(healer.uid)
                healer.noneMode()
            }
            healer.followJad(jad)
            if (healer.isWithinDistance(jad, 1) && cycle >= healer.actionDelay) {
                healer.actionDelay = cycle + HEAL_INTERVAL
                healer.anim(FightCaves.HEAL_SEQ)
                healWith(run, jad, HURKOT_HEAL)
            }
        }
        if (jad.hitpoints >= jad.baseHitpointsLvl) run.healersReady = true
        return true
    }

    private fun Npc.followJad(jad: Npc) {
        faceNpc(jad)
        val underJad = isWithinDistance(jad, 0)
        if (underJad || !isWithinDistance(jad, 1)) {
            routeRequest = RouteRequestPathingEntity(jad.avatar)
        }
    }

    private fun healWith(run: FightCaveRun, target: Npc, amount: Int) {
        val height =
            when (target.size) {
                1 -> 64
                2, 3 -> 128
                else -> 256
            }
        target.spotanim("spotanim.tzhaar_heal", height = height)
        target.heal(amount, showHitsplat = FightCaveNpc.of(target) != FightCaveNpc.TZTOK_JAD)
        playerOf(run)?.soundSynth(FightCaves.HEAL_SYNTH)
    }

    private fun complete(run: FightCaveRun) {
        val player = playerOf(run) ?: return
        deps.repeatTick(
            Int.MAX_VALUE,
            onTick = { _ ->
                runs[run.session.id] === run &&
                    player.isSlotAssigned &&
                    !launcher.launch(player) { exitVictorious(run) }
            },
        )
    }

    fun ProtectedAccess.leave(run: FightCaveRun) {
        instances.leave(player, run.session, deps.mapClock.cycle)
        telejump(run.exit, TeleportType.Exempt)
    }

    private fun cancelJadChallenge(player: Player) {
        if (!SlayerTaskManager.isOnJadTask(player)) return
        SlayerTaskManager.cancelJadChallenge(player)
        // UNVERIFIED: the wiki quotes this message, but no recording shows it.
        player.mes("You no longer have a slayer task as you left the fight cave.")
    }

    private suspend fun ProtectedAccess.exitVictorious(run: FightCaveRun) {
        leave(run)
        player.midiSong("midi.silence")
        midiJingle(WAVE_JINGLE)
        with(rewards) { victoryTalk() }
    }

    private fun giveVictory(run: FightCaveRun, player: Player) {
        if (run.rewarded) return
        run.rewarded = true
        MinigameTracker.completed(player, "fight_caves", "normal", elapsed(run))
        rewards.giveVictory(player, run.exit)
    }

    private companion object {
        private const val MILLIS_PER_MINUTE = 60_000L
        private const val FIRST_WAVE_DELAY = 6
        private const val JAD_FIRST_ATTACK_DELAY = 4
        private const val JAD_INFERNO_DELAY = 3
        private const val CHEER_DELAY = 6
        private const val COMPLETION_EXIT_DELAY = 8
        private const val HEALER_SPAWN_HP = 150
        private const val HEAL_INTERVAL = 4
        private const val COMBAT_HEAL_INTERVAL = 12
        private const val ALLY_HEAL_RANGE = 2
        private const val JAD_HEAL_RANGE = 4
        private const val HURKOT_HEAL = 5
        private const val MEJKOT_HEAL = 10
        private const val LAUNCH_ATTEMPTS = 20
        private const val WAVE_JINGLE = "jingle.arena_wave_complete"
    }
}
