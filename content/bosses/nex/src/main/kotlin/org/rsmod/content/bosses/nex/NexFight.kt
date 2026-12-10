package org.rsmod.content.bosses.nex

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.EnumMap
import java.util.IdentityHashMap
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.bosses.runtime.clearOwnedNpcs
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.repeatTick
import org.rsmod.api.bosses.runtime.runAbility
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.heal
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.queueDeath
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.table.NexPhasesRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.hit.HitType as EngineHitType
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid

class NexState(val boss: Npc) {
    var phase: NexPhase = NexPhase.SMOKE
    var active = false
    var mageCalled = false
    var transitioning = false
    var dying = false
    var immuneUntil = 0
    var siphonUntil = 0
    var lastAttackSeen = -1
    var attacksOnTarget = 0
    var specialStartedAt = 0
    var moveUnlockAt = 0
    var actionLockUntil = 0
    val mages = EnumMap<NexPhase, Npc>(NexPhase::class.java)
    val reavers = mutableListOf<Npc>()
    val infected = mutableMapOf<Int, Int>()
    val sacrificeImpacts = mutableSetOf<Int>()
    var darknessStart = -1
    val darknessShade = mutableMapOf<Int, Int>()
    val darknessEngulf = mutableMapOf<Int, Int>()

    val centre: CoordGrid
        get() = boss.centreTile
}

@Singleton
class NexFight @Inject constructor(val deps: BossDeps, private val interactions: AiPlayerInteractions) {

    private val states = IdentityHashMap<Npc, NexState>()

    val rows: EnumMap<NexPhase, NexPhasesRow> =
        EnumMap<NexPhase, NexPhasesRow>(NexPhase::class.java).also { map ->
            for (phase in NexPhase.entries) map[phase] = NexPhasesRow.getRow(phase.rowSymbol)
        }

    val tickHooks = mutableListOf<(NexState, List<Player>) -> Unit>()
    val phaseEndHooks = mutableListOf<(NexState) -> Unit>()

    private val bossIds: Set<Int> =
        listOf(NEX, NEX_SPAWNING, NEX_SOULSPLIT, NEX_DEFLECT, NEX_DYING)
            .map { it.asRSCM(RSCMType.NPC) }
            .toSet()

    private val mageIds: Set<Int> =
        listOf(FUMUS, UMBRA, CRUOR, GLACIES).map { it.asRSCM(RSCMType.NPC) }.toSet()

    val now: Int
        get() = deps.mapClock.cycle

    fun isBoss(npc: Npc): Boolean = npc.visType.id in bossIds

    fun isMage(npc: Npc): Boolean = npc.visType.id in mageIds

    fun stateOf(npc: Npc): NexState? = states[npc]

    fun stateOfMage(mage: Npc): NexState? = states.values.firstOrNull { mage in it.mages.values }

    fun stateOfReaver(reaver: Npc): NexState? = states.values.firstOrNull { reaver in it.reavers }

    fun stateNear(npc: Npc): NexState? =
        states.values.firstOrNull {
            it.boss.coords.level == npc.coords.level &&
                it.boss.spawnCoords.chebyshevDistance(npc.coords) <= ARENA_RADIUS
        }

    fun allStates(): Collection<NexState> = states.values

    fun playersInArena(state: NexState): List<Player> = playersAround(state.boss)

    fun playersAround(boss: Npc): List<Player> =
        deps.playerList.filter {
            it.isValidTarget() &&
                it.coords.level == boss.coords.level &&
                it.coords.chebyshevDistance(boss.spawnCoords) <= ARENA_RADIUS
        }

    fun absorbContributions(state: NexState, minion: Npc) {
        state.boss.damageContributions.absorbFrom(minion.damageContributions)
        minion.damageContributions.clear()
    }

    fun phaseFloor(state: NexState): Int =
        state.boss.baseHitpointsLvl * rows.getValue(state.phase).floorPerMille / 1000

    fun nexImmune(state: NexState): Boolean = !state.active || now < state.immuneUntil

    fun mageVulnerable(mage: Npc): Boolean {
        val state = stateOfMage(mage) ?: return false
        return state.mageCalled && state.mages[state.phase] === mage
    }

    fun start(boss: Npc, player: Player) {
        if (states.containsKey(boss)) return
        val state = NexState(boss)
        states[boss] = state
        boss.movementLocked = true
        boss.noneMode()
        boss.apRangeOverride = ATTACK_RANGE
        boss.defaultMoveSpeed = MoveSpeed.Run
        boss.faceSquare(boss.coords.translate(-1, 1))
        boss.anim("seq.nex_blast_away", 0, 0)
        boss.say("AT LAST!")
        deps.worldRepo.soundArea(state.centre, "synth.shroud_burst_cast", radius = 15)
        deps.runAbility(boss, player, NexAbilities.INTRO)
        deps.repeatTick(
            ticks = FIGHT_LOOP_TICKS,
            onTick = { tick(state) },
            onStop = { stop(boss) },
        )
    }

    fun stop(boss: Npc) {
        val state = states.remove(boss) ?: return
        for (hook in phaseEndHooks) hook(state)
        if (boss.isSlotAssigned) deps.clearOwnedNpcs(boss)
    }

    fun beginFight(state: NexState) {
        val boss = state.boss
        state.active = true
        state.immuneUntil = now + PHASE_OPEN_TICKS
        state.moveUnlockAt = now + OPENING_LOCK_TICKS
        boss.movementLocked = true
        deps.worldQueues.add(OPENING_LOCK_TICKS) { releaseMovement(state) }
        playersInArena(state).minByOrNull { boss.edgeDistanceTo(it.coords) }?.let(boss::facePlayer)
        boss.vars[SPECIAL_IN] = SPECIAL_READY
        boss.vars[SPECIAL_LANE] = 0
        boss.vars[MELEE_CHAIN] = 0
        boss.vars[MELEE_LOCK] = 0
        boss.say(rows.getValue(NexPhase.SMOKE).phaseLine)
        state.mages[NexPhase.SMOKE]?.let { sendPower(state, it) }
    }

    fun releaseMovement(state: NexState) {
        val boss = state.boss
        if (!boss.isSlotAssigned || state.dying || now < state.moveUnlockAt) return
        boss.movementLocked = false
    }

    @OptIn(InternalApi::class)
    private fun tick(state: NexState): Boolean {
        val boss = state.boss
        if (states[boss] !== state) return false
        if (!boss.isSlotAssigned || state.dying && boss.hitpoints <= 0) return false
        val players = playersInArena(state)
        for (hook in tickHooks) hook(state, players)
        if (!state.active || state.dying) return true
        if (players.isEmpty()) return true
        engage(state, boss, players)
        val mage = state.mages[state.phase]
        if (state.mageCalled && mage != null && mage.isSlotAssigned && mage.hitpoints > 0 && !mage.hasInteraction()) {
            mage.apRangeOverride = ATTACK_RANGE
            mage.apPlayer2(nearest(mage, players), interactions)
        }
        return true
    }

    @OptIn(InternalApi::class)
    private fun engage(state: NexState, boss: Npc, players: List<Player>) {
        if (state.transitioning || now < state.actionLockUntil) return
        val encounter = deps.encounter(boss)
        if (encounter.lastAbilityTick != state.lastAttackSeen) {
            state.lastAttackSeen = encounter.lastAbilityTick
            state.attacksOnTarget++
        }
        val attackDue = encounter.nextAttackTick ?: (encounter.lastAbilityTick + ATTACK_RATE)
        if (now - attackDue >= FLY_AFTER_TICKS) {
            flyToTarget(state, boss, players)
            return
        }
        if (!boss.hasInteraction() || state.attacksOnTarget >= RETARGET_EVERY) {
            state.attacksOnTarget = 0
            boss.apRangeOverride = ATTACK_RANGE
            boss.apPlayer2(nearest(boss, players), interactions)
        }
    }

    private fun nearest(npc: Npc, players: List<Player>): Player =
        players.minBy { npc.edgeDistanceTo(it.coords) }

    private fun flyToTarget(state: NexState, boss: Npc, players: List<Player>) {
        val encounter = deps.encounter(boss)
        val target = nearest(boss, players)
        val size = boss.size
        val tx = target.coords.x
        val tz = target.coords.z
        val candidates =
            listOf(
                CoordGrid(tx - size, tz, boss.coords.level),
                CoordGrid(tx + 1, tz, boss.coords.level),
                CoordGrid(tx, tz - size, boss.coords.level),
                CoordGrid(tx, tz + 1, boss.coords.level),
            )
        val dest = candidates.firstOrNull { canStand(it, size) }
        encounter.nextAttackTick = now + 1
        if (dest == null) return
        val start = boss.coords
        state.immuneUntil = now + FLY_IMMUNE_TICKS
        boss.anim("seq.nex_spin_out", 0, 0)
        org.rsmod.game.entity.util.PathingEntityCommon.exactMove(
            boss,
            start,
            dest,
            0,
            FLY_CLIENT_CYCLES,
            faceAngle(start, dest),
            deps.collision,
        )
        boss.apPlayer2(target, interactions)
    }

    fun canStand(origin: CoordGrid, size: Int): Boolean {
        for (dx in 0 until size) {
            for (dz in 0 until size) {
                if (deps.collision.isWalkBlocked(origin.translate(dx, dz))) return false
            }
        }
        return true
    }

    fun trackMage(mage: Npc, key: String) {
        val state = stateNear(mage) ?: return
        val phase = NexPhase.byKey(key) ?: return
        state.mages[phase] = mage
        mage.respawns = false
        mage.movementLocked = true
        mage.noneMode()
        mage.faceNpc(state.boss)
        mage.spotanim("spotanim.abyssal_demon_teleport", 0, 0, 0)
        deps.worldRepo.soundArea(mage.coords, "synth.quick_teleport", radius = MAGE_SOUND_RADIUS)
        sendPower(state, mage)
    }

    fun sendPower(state: NexState, mage: Npc) {
        mage.anim("seq.zaros_vertical_casting", 0, 0)
        val spot = "spotanim.nex_spot_leech_projanim_defence".asRSCM(RSCMType.SPOTANIM)
        deps.bossProjectile(
            spotanim = spot,
            src = mage.coords,
            target = state.centre,
            startHeight = 140,
            endHeight = 190,
            delay = 30,
            travel = 90,
            curve = 3,
        )
        deps.worldRepo.soundArea(
            mage.coords,
            "synth.nex2021_mage_projectile",
            delay = 30,
            radius = MAGE_SOUND_RADIUS,
        )
    }

    fun callMage(boss: Npc, key: String, target: Player?) {
        val state = states[boss] ?: return
        val phase = NexPhase.byKey(key) ?: return
        if (state.phase != phase) return
        state.mageCalled = true
        val mage = state.mages[phase] ?: return
        mage.apRangeOverride = ATTACK_RANGE
        val victim = target ?: playersInArena(state).firstOrNull() ?: return
        mage.apPlayer2(victim, interactions)
    }

    fun onMageDeath(mage: Npc) {
        val state = stateOfMage(mage) ?: return
        val phase = state.mages.entries.firstOrNull { it.value === mage }?.key ?: return
        state.mages.remove(phase)
        absorbContributions(state, mage)
        if (phase != state.phase || state.dying) return
        state.transitioning = true
        for (hook in phaseEndHooks) hook(state)
        val next = phase.next ?: return
        deps.worldQueues.add(1) {
            if (state.boss.isSlotAssigned && !state.dying) enterPhase(state, next)
        }
    }

    fun enterPhase(state: NexState, phase: NexPhase) {
        val boss = state.boss
        state.phase = phase
        state.mageCalled = false
        state.transitioning = false
        state.attacksOnTarget = 0
        val encounter = deps.encounter(boss)
        encounter.transitionTo(phase.key, now)
        encounter.lastAbilityTick = now
        encounter.nextAttackTick = now + PHASE_OPEN_TICKS
        boss.vars[MELEE_CHAIN] = 0
        boss.vars[MELEE_LOCK] = 0
        boss.say(rows.getValue(phase).phaseLine)
        if (phase == NexPhase.ZAROS) {
            boss.anim("seq.nex_turmoil", 0, 0)
            boss.spotanim("spotanim.nex_turmoil", 0, 0, 0)
            healBoss(boss, ZAROS_HEAL)
            boss.vars[CURSE_IN] = CURSE_EVERY
            boss.vars[CURSE_STEP] = 0
            return
        }
        boss.vars[SPECIAL_IN] = SPECIAL_READY
        state.mages[phase]?.let { sendPower(state, it) }
    }

    fun healBoss(boss: Npc, amount: Int) {
        if (amount <= 0 || !boss.isSlotAssigned) return
        boss.heal(amount, showHitsplat = true)
        deps.worldRepo.soundArea(boss.centreTile, "synth.nex2021_nex_heal", radius = 9)
    }

    fun attackerOf(hit: HitBuilder): Player? =
        hit.sourceUid?.takeIf { hit.isFromPlayer }?.let { PlayerUid(it).resolve(deps.playerList) }

    fun onModifyBossHit(boss: Npc, hit: HitBuilder) {
        val state = states[boss] ?: return
        if (nexImmune(state) || state.dying || state.transitioning) {
            hit.damage = 0
            return
        }
        if (now < state.siphonUntil) {
            healBoss(boss, hit.damage)
            hit.damage = 0
            return
        }
        if (boss.isVisType(NEX_DEFLECT) && hit.type == EngineHitType.Melee && hit.damage > 0) {
            val attacker = attackerOf(hit)
            val reflected = hit.damage * DEFLECT_PERCENT / 100
            hit.damage = 0
            attacker?.queueHit(1, EngineHitType.Typeless, reflected, NoopPlayerHitModifier)
            attacker?.mes("<col=ff3045>Nex deflects your damage back at you!</col>")
            return
        }
        checkWrath(state, boss, hit)
    }

    private fun checkWrath(state: NexState, boss: Npc, hit: HitBuilder) {
        if (state.dying || state.phase != NexPhase.ZAROS) return
        if (boss.hitpoints - hit.damage > 0) return
        val target = attackerOf(hit) ?: playersInArena(state).firstOrNull() ?: return
        hit.damage = (boss.hitpoints - 1).coerceAtLeast(0)
        state.dying = true
        for (hook in phaseEndHooks) hook(state)
        deps.runAbility(boss, target, NexAbilities.WRATH)
    }

    fun onBossHitLanded(boss: Npc, hit: Hit) {
        val state = states[boss] ?: return
        if (!hit.isFromPlayer) return
        deps.worldRepo.soundArea(state.centre, "synth.nex2021_defend", radius = 9)
        if (boss.isVisType(NEX_SOULSPLIT) && hit.damage > 0) {
            val attacker = hit.resolvePlayerSource(deps.playerList) ?: return
            soulSplit(state, attacker, hit.damage)
        }
    }

    private fun soulSplit(state: NexState, attacker: Player, damage: Int) {
        val boss = state.boss
        val spot = "spotanim.nex_soulsplit_projanim".asRSCM(RSCMType.SPOTANIM)
        deps.bossProjectile(spot, attacker.coords, state.centre, 120, 190, 0, 60, 5)
        attacker.soundSynth("synth.mah4_curses_soulsplit_launch")
        deps.worldQueues.add(2) {
            if (boss.isSlotAssigned && boss.hitpoints > 0) {
                healBoss(boss, damage * SOULSPLIT_PERCENT / 100)
            }
        }
    }

    fun finishDeath(state: NexState) {
        val boss = state.boss
        if (states[boss] !== state || !boss.isSlotAssigned) return
        boss.hitpoints = 0
        boss.queueDeath()
    }

    fun capDefenceDrain(boss: Npc) {
        val floor = boss.baseDefenceLvl - MAX_DEFENCE_DRAIN
        if (boss.defenceLvl < floor) boss.defenceLvl = floor
    }

    private companion object {
        const val ARENA_RADIUS = 20
        const val FIGHT_LOOP_TICKS = 100_000
        const val FLY_AFTER_TICKS = 8
        const val MAGE_SOUND_RADIUS = 13
        const val FLY_IMMUNE_TICKS = 2
        const val FLY_CLIENT_CYCLES = 30
        const val RETARGET_EVERY = 4
        const val OPENING_LOCK_TICKS = 16
    }
}
