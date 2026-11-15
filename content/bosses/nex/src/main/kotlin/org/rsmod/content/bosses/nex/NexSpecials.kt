package org.rsmod.content.bosses.nex

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sign
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.bosses.runtime.removeOwnedLoc
import org.rsmod.api.bosses.runtime.spawnOwnedLoc
import org.rsmod.api.bosses.runtime.spawnOwnedNpc
import org.rsmod.api.bosses.runtime.suppressAttacks
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.npc.apPlayer2
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.lockOverheads
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statSub
import dev.openrune.util.Wearpos
import org.rsmod.game.inv.isType
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.hit.HitType as EngineHitType
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.map.CoordGrid

class PrisonState(val centre: CoordGrid, val locs: List<CoordGrid>, val victims: MutableList<Player>) {
    var broken = false
}

@Singleton
class NexSpecials
@Inject
constructor(
    private val fight: NexFight,
    private val deps: BossDeps,
    private val interactions: AiPlayerInteractions,
) {
    private val prisons = java.util.IdentityHashMap<NexState, PrisonState>()

    private val now: Int
        get() = deps.mapClock.cycle

    fun register() {
        val registry = deps.extensionRegistry
        registry.register(NexExternals.CALL_MAGE) { ctx ->
            fight.callMage(ctx.npc, ctx.params as String, ctx.targetOrNull)
        }
        registry.register(NexExternals.TRACK_MAGE) { ctx -> fight.trackMage(ctx.npc, ctx.params as String) }
        registry.register(NexExternals.BEGIN_FIGHT) { ctx -> fight.stateOf(ctx.npc)?.let(fight::beginFight) }
        registry.register(NexExternals.FINISH_DEATH) { ctx -> fight.stateOf(ctx.npc)?.let(fight::finishDeath) }
        registry.register(NexExternals.VIRUS) { ctx -> fight.stateOf(ctx.npc)?.let(::virus) }
        registry.register(NexExternals.DASH) { ctx -> fight.stateOf(ctx.npc)?.let(::dash) }
        registry.register(NexExternals.SMASH) { ctx -> fight.stateOf(ctx.npc)?.let(::smash) }
        registry.register(NexExternals.DARKNESS) { ctx -> fight.stateOf(ctx.npc)?.let(::darkness) }
        registry.register(NexExternals.SIPHON) { ctx -> fight.stateOf(ctx.npc)?.let(::siphon) }
        registry.register(NexExternals.SACRIFICE) { ctx -> fight.stateOf(ctx.npc)?.let(::sacrifice) }
        registry.register(NexExternals.PRISON) { ctx ->
            val state = fight.stateOf(ctx.npc)
            val tile = ctx.tile
            if (state != null && tile != null) prison(state, tile)
        }
        registry.register(NexExternals.CONTAIN_HOLD) { ctx ->
            CombatEffects.freeze(ctx.target, HOLD_TICKS)
            ctx.target.lockOverheads(HOLD_TICKS)
        }
        fight.tickHooks += ::tickEffects
        fight.phaseEndHooks += ::endEffects
    }

    private fun tickEffects(state: NexState, players: List<Player>) {
        tickVirus(state, players)
        tickDarkness(state, players)
        tickPrison(state)
    }

    private fun endEffects(state: NexState) {
        state.infected.clear()
        endDarkness(state, fight.playersInArena(state))
        for (reaver in state.reavers) {
            if (reaver.isSlotAssigned) deps.npcRepo.del(reaver, Int.MAX_VALUE)
        }
        state.reavers.clear()
        state.siphonUntil = 0
        state.boss.movementLocked = false
        breakPrison(state)
    }

    private fun drain(player: Player, amount: Int) {
        player.statSub("stat.prayer", amount, 0)
    }

    private fun distance(state: NexState, player: Player): Int =
        state.boss.edgeDistanceTo(player.coords)

    // ---- virus -------------------------------------------------------------------------------

    private fun virus(state: NexState) {
        val target =
            fight.playersInArena(state).maxByOrNull { distance(state, it) } ?: return
        state.infected[target.slotId] = now
        deps.worldQueues.add(1) { target.mes("You have been infected with a virus!") }
    }

    private fun protectedFromVirus(player: Player): Boolean {
        val head = player.worn[Wearpos.Hat.slot]
        return VIRUS_MASKS.any { head.isType(it) }
    }

    private fun tickVirus(state: NexState, players: List<Player>) {
        if (state.infected.isEmpty()) return
        val byslot = players.associateBy { it.slotId }
        val iterator = state.infected.entries.iterator()
        val spreads = mutableListOf<Player>()
        while (iterator.hasNext()) {
            val (slot, start) = iterator.next()
            val player = byslot[slot]
            val masked = player != null && protectedFromVirus(player)
            val end = if (masked) VIRUS_MASKED_TICKS else VIRUS_TICKS
            val elapsed = now - start
            if (player == null || elapsed >= end) {
                iterator.remove()
                continue
            }
            if (elapsed in VIRUS_COUGHS) {
                player.say("*Cough*")
                player.spotanim("spotanim.darkbow_smoke_arrow_impact", height = 160)
                player.soundSynth("synth.nex2021_player_smoked")
                val amount = if (masked) VIRUS_DRAIN / 2 else VIRUS_DRAIN
                drain(player, amount)
                CombatEffects.statDrain(player, listOf(bestOffensiveStat(player)), amount)
                if (!masked) spreads += players.filter { it !== player && it.coords.chebyshevDistance(player.coords) <= 1 }
            }
        }
        for (other in spreads) {
            if (other.slotId !in state.infected && !protectedFromVirus(other)) {
                state.infected[other.slotId] = now
            }
        }
    }

    private fun bestOffensiveStat(player: Player): String =
        listOf("stat.attack", "stat.ranged", "stat.magic").maxBy { player.stat(it) }

    // ---- smoke dash --------------------------------------------------------------------------

    private class Aisle(
        val endDx: Int,
        val endDz: Int,
        val angle: Int,
        val dx: IntRange,
        val dz: IntRange,
    )

    private fun dash(state: NexState) {
        val boss = state.boss
        val aisle = AISLES.random()
        val home = boss.spawnCoords
        val end = home.translate(aisle.endDx, aisle.endDz)
        state.actionLockUntil = now + DASH_ACTION_TICKS
        boss.clearInteraction()
        boss.resetFaceEntity()
        boss.movementLocked = true
        deps.suppressAttacks(boss, DASH_SUPPRESS_TICKS)
        deps.worldQueues.add(DASH_TURN_TICK) {
            if (live(state)) boss.faceSquare(end.translate(1, 1))
        }
        deps.worldQueues.add(DASH_ESCAPE_TICK) {
            if (!live(state)) return@add
            boss.say("NO ESCAPE!")
            state.immuneUntil = now + (DASH_STOP_TICK - DASH_ESCAPE_TICK)
            PathingEntityCommon.telejump(boss, deps.collision, end)
            boss.faceSquare(home.translate(1, 1))
        }
        deps.worldQueues.add(DASH_MOVE_TICK) {
            if (!live(state)) return@add
            val victims = fight.playersInArena(state).filter { inAisle(home, aisle, it) }
            PathingEntityCommon.exactMove(boss, end, home, 0, DASH_GLIDE_CYCLES, aisle.angle, deps.collision)
            deps.worldQueues.add(1) { if (live(state)) for (player in victims) throwOut(state, player, home, aisle) }
        }
        deps.worldQueues.add(DASH_STOP_TICK) {
            if (!live(state)) return@add
            boss.resetAnim()
            fight.releaseMovement(state)
            fight.playersInArena(state).minByOrNull { boss.edgeDistanceTo(it.coords) }?.let(boss::facePlayer)
        }
    }

    private fun live(state: NexState): Boolean = state.boss.isSlotAssigned && !state.dying

    private fun inAisle(home: CoordGrid, aisle: Aisle, player: Player): Boolean {
        val c = player.coords
        return c.level == home.level && c.x - home.x in aisle.dx && c.z - home.z in aisle.dz
    }

    private fun throwOut(state: NexState, player: Player, home: CoordGrid, aisle: Aisle) {
        if (!player.isValidTarget()) return
        val towardX = sign((-aisle.endDx).toDouble()).toInt()
        val towardZ = sign((-aisle.endDz).toDouble()).toInt()
        var land: CoordGrid? = null
        for (step in THROW_TILES downTo 0) {
            val tile = home.translate(towardX * step, towardZ * step)
            if (!deps.collision.isWalkBlocked(tile)) {
                land = tile
                break
            }
        }
        if (land != null) {
            player.anim("seq.human_troll_flyback", 0, 0)
            PathingEntityCommon.exactMove(
                player,
                player.coords,
                land,
                THROW_START_CYCLES,
                THROW_END_CYCLES,
                aisle.angle,
                deps.collision,
            )
        }
        deps.worldQueues.add(1) {
            if (!live(state) || !player.isValidTarget()) return@add
            player.mes("<col=ff289d>Nex dashes into you and knocks you out of the way!</col>")
            player.queueHit(
                state.boss,
                1,
                EngineHitType.Typeless,
                deps.random.of(DASH_MAX_HIT + 1),
                deps.playerHitModifier,
            )
        }
    }

    // ---- shadow smash ------------------------------------------------------------------------

    private fun smash(state: NexState) {
        val boss = state.boss
        val tiles = fight.playersInArena(state).map { it.coords }.distinct()
        for (tile in tiles) deps.spawnOwnedLoc(boss, tile, "loc.nex_shadow_smash", 0, false)
        deps.worldQueues.add(SMASH_ERUPT_TICKS) {
            if (!boss.isSlotAssigned || state.dying) return@add
            val players = fight.playersInArena(state)
            for (tile in tiles) {
                deps.removeOwnedLoc(boss, tile)
                deps.worldRepo.spotanimMap(
                    dev.openrune.types.aconverted.SpotanimType(
                        "spotanim.shadow_barrage_impact".asRSCM(RSCMType.SPOTANIM)
                    ),
                    tile,
                )
            }
            deps.worldRepo.soundArea(state.centre, "synth.nex2021_smash_attack_impact", radius = 12)
            for (player in players) {
                if (player.coords !in tiles) continue
                player.mes("Nex's shadow consumes you!")
                player.queueHit(boss, 1, EngineHitType.Typeless, deps.random.of(SMASH_MAX_HIT + 1), deps.playerHitModifier)
            }
        }
    }

    // ---- embrace darkness --------------------------------------------------------------------

    private fun darkness(state: NexState) {
        state.darknessStart = now
        state.darknessShade.clear()
        state.darknessEngulf.clear()
    }

    private fun tickDarkness(state: NexState, players: List<Player>) {
        if (state.darknessStart < 0) return
        val elapsed = now - state.darknessStart
        if (elapsed >= DARKNESS_TICKS) {
            endDarkness(state, players)
            return
        }
        for (player in players) {
            val wanted = shadeFor(distance(state, player))
            val current = state.darknessShade[player.slotId] ?: SHADE_CLEAR
            val next =
                when {
                    current > wanted -> maxOf(wanted, current - SHADE_STEP)
                    current < wanted -> minOf(wanted, current + SHADE_STEP)
                    else -> current
                }
            state.darknessShade[player.slotId] = next
            player.runClientScript(DARKNESS_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT), next)
            val engulfed = state.darknessEngulf[player.slotId]
            if (next <= SHADE_DARKEST && engulfed == null && elapsed >= ENGULF_AFTER_TICKS) {
                state.darknessEngulf[player.slotId] = now
                player.mes("The darkness starts to engulf you!")
            }
            if (state.darknessEngulf.containsKey(player.slotId) && next <= SHADE_DARKEST) {
                player.soundSynth("synth.nex2021_shadow_presence_damage_impact")
                player.queueHit(state.boss, 1, EngineHitType.Typeless, ENGULF_MIN + deps.random.of(ENGULF_MAX - ENGULF_MIN + 1), deps.playerHitModifier)
            } else {
                state.darknessEngulf.remove(player.slotId)
            }
        }
    }

    private fun endDarkness(state: NexState, players: List<Player>) {
        if (state.darknessStart < 0) return
        state.darknessStart = -1
        for (player in players) {
            player.runClientScript(DARKNESS_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT), SHADE_CLEAR)
            player.mes("The darkness recedes.")
        }
        state.darknessShade.clear()
        state.darknessEngulf.clear()
    }

    private fun shadeFor(distance: Int): Int =
        when {
            distance <= 1 -> SHADE_DARKEST
            distance <= 3 -> 100
            distance <= 6 -> 150
            distance <= 10 -> 200
            else -> SHADE_CLEAR
        }

    // ---- blood siphon ------------------------------------------------------------------------

    private fun siphon(state: NexState) {
        val boss = state.boss
        val players = fight.playersInArena(state)
        for (old in state.reavers) {
            if (old.isSlotAssigned) deps.npcRepo.del(old, Int.MAX_VALUE)
        }
        state.reavers.clear()
        val count = minOf(MAX_REAVERS, maxOf(1, ceil(players.size / 3.0).toInt()))
        val centre = state.centre
        val free = ringTiles(centre, REAVER_RING).filter { deps.collision.isWalkBlocked(it).not() }.shuffled()
        for (tile in free.take(count)) {
            val reaver = deps.spawnOwnedNpc(boss, REAVER, tile, REAVER_LIFETIME) ?: continue
            state.reavers += reaver
            reaver.spotanim("spotanim.nex_summon", 0, 0, 0)
            players.randomOrNull()?.let { reaver.apPlayer2(it, interactions) }
        }
        deps.worldRepo.soundArea(centre, "synth.lore_summon", radius = 15)
        state.siphonUntil = now + SIPHON_TICKS
        boss.movementLocked = true
        deps.suppressAttacks(boss, SIPHON_SUPPRESS_TICKS)
        deps.worldQueues.add(SIPHON_TICKS) {
            if (boss.isSlotAssigned && !state.dying) boss.movementLocked = false
        }
    }

    // ---- blood sacrifice ---------------------------------------------------------------------

    private fun sacrifice(state: NexState) {
        val boss = state.boss
        val victim = fight.playersInArena(state).randomOrNull() ?: return
        victim.mes("Nex has marked you for a blood sacrifice! RUN!")
        deps.worldRepo.soundArea(state.centre, "synth.nex2021_sacrifice_start", radius = 15)
        victim.soundSynth("synth.nex2021_sacrifice_player_marked")
        deps.worldQueues.add(SACRIFICE_TICKS) {
            if (!boss.isSlotAssigned || state.dying || !victim.isValidTarget()) return@add
            if (distance(state, victim) >= SACRIFICE_SAFE_DISTANCE) {
                victim.mes("You managed to escape Nex's blood sacrifice.")
                return@add
            }
            victim.mes("Nex has sacrificed you!")
            boss.anim("seq.nex_alternate_cast_attack", 0, 0)
            deps.worldRepo.soundArea(state.centre, "synth.nex2021_sacrifice_cast", radius = 15)
            val spot = "spotanim.nex_blood_siphon_proj".asRSCM(RSCMType.SPOTANIM)
            deps.bossProjectile(spot, state.centre, victim.coords, 25, 24, 30, 60, 5, 0, victim)
            var healed = 0
            val impacted = mutableListOf(victim)
            state.suppressedImpacts += victim.slotId
            val landed =
                victim.finishNpcHit(boss, 2, EngineHitType.Magic, deps.random.of(SACRIFICE_MAX_HIT + 1), deps.playerHitModifier, SACRIFICE_PENETRATION)
            healed += landed.damage
            drain(victim, victim.stat("stat.prayer") / 3)
            for (other in fight.playersInArena(state)) {
                if (other === victim || other.coords.chebyshevDistance(victim.coords) > 1) continue
                state.suppressedImpacts += other.slotId
                val splash = other.finishNpcHit(boss, 2, EngineHitType.Magic, deps.random.of(SACRIFICE_SPLASH_MAX + 1), deps.playerHitModifier, 0)
                healed += splash.damage
                impacted += other
            }
            deps.worldQueues.add(4) {
                for (player in impacted) state.suppressedImpacts.remove(player.slotId)
                if (boss.isSlotAssigned && !state.dying) fight.healBoss(boss, healed)
            }
        }
    }

    // ---- ice prison --------------------------------------------------------------------------

    private fun prison(state: NexState, centre: CoordGrid) {
        val boss = state.boss
        breakPrison(state)
        val ring = ringTiles(centre, 1).filter { !deps.collision.isWalkBlocked(it) }
        val victims = fight.playersInArena(state).filter { it.coords == centre }.toMutableList()
        val placed = mutableListOf<CoordGrid>()
        for (tile in ring) {
            deps.spawnOwnedLoc(boss, tile, "loc.nex_icicle_2", 0, true)
            placed += tile
        }
        deps.spawnOwnedLoc(boss, centre, "loc.nex_icicle_1", 0, true)
        placed += centre
        val prison = PrisonState(centre, placed, victims)
        prisons[state] = prison
        for (player in victims) {
            CombatEffects.freeze(player, PRISON_TICKS + 1)
            player.lockOverheads(PRISON_TICKS)
            player.mes("You've been trapped in a prison of ice!")
        }
        deps.worldQueues.add(PRISON_TICKS) {
            if (prisons[state] !== prison || prison.broken) return@add
            deps.worldRepo.soundArea(centre, "synth.nex2021_iceprison_impact_02", radius = 12)
            for (player in prison.victims) {
                player.mes("The ice prison shatters...")
                if (boss.isSlotAssigned && !state.dying) {
                    player.queueHit(boss, 1, EngineHitType.Typeless, deps.random.of(PRISON_MAX_HIT + 1), deps.playerHitModifier)
                }
            }
            breakPrison(state)
        }
    }

    private fun tickPrison(state: NexState) {
        val prison = prisons[state] ?: return
        if (state.boss.isSlotAssigned && !state.dying) return
        breakPrison(state)
        prison.broken = true
    }

    fun breakPrison(state: NexState) {
        val prison = prisons.remove(state) ?: return
        prison.broken = true
        for (tile in prison.locs) deps.removeOwnedLoc(state.boss, tile)
    }

    fun tryBreakPrison(player: Player, loc: CoordGrid, bonus: Int, salamander: Boolean): Boolean {
        val state = fight.allStates().firstOrNull { prisons[it]?.locs?.contains(loc) == true } ?: return false
        val prison = prisons[state] ?: return false
        if (player in prison.victims) {
            player.mes("You're frozen and unable to free yourself!")
            return true
        }
        val chance = if (salamander) 1.0 else 0.25 + minOf(1.0, bonus / PRISON_BONUS_SCALE) * 0.75
        if (deps.random.of(1000) < (chance * 1000).toInt()) {
            deps.worldRepo.soundArea(prison.centre, "synth.nex2021_ice_destroyed", radius = 12)
            for (victim in prison.victims) victim.mes("The ice prison breaks!")
            breakPrison(state)
        }
        return true
    }

    private fun ringTiles(centre: CoordGrid, radius: Int): List<CoordGrid> {
        val tiles = mutableListOf<CoordGrid>()
        for (dx in -radius..radius) {
            for (dz in -radius..radius) {
                if (maxOf(abs(dx), abs(dz)) == radius) tiles += centre.translate(dx, dz)
            }
        }
        return tiles
    }

    // ---- drag (smoke) ------------------------------------------------------------------------

    fun drag(state: NexState, player: Player) {
        val centre = state.centre
        val dx = sign((centre.x - player.coords.x).toDouble()).toInt()
        val dz = sign((centre.z - player.coords.z).toDouble()).toInt()
        val reach = distance(state, player)
        if (reach !in DRAG_MIN..DRAG_MAX) return
        for (step in (reach - 1) downTo 1) {
            val dest = CoordGrid(player.coords.x + dx * step, player.coords.z + dz * step, player.coords.level)
            if (!deps.collision.isWalkBlocked(dest)) {
                player.lockOverheads(DRAG_LOCK_TICKS)
                PathingEntityCommon.exactMove(player, player.coords, dest, 0, THROW_CYCLES, 0, deps.collision)
                return
            }
        }
    }

    private companion object {
        val VIRUS_MASKS = listOf("obj.gasmask", "obj.slayer_facemask", "obj.slayer_helm", "obj.slayer_helm_i")
        const val VIRUS_TICKS = 11
        const val VIRUS_MASKED_TICKS = 6
        val VIRUS_COUGHS = setOf(2, 5, 8)
        const val VIRUS_DRAIN = 4
        const val DASH_GLIDE_CYCLES = 60
        const val DASH_SUPPRESS_TICKS = 12
        const val DASH_ACTION_TICKS = 12
        const val DASH_TURN_TICK = 2
        const val DASH_ESCAPE_TICK = 5
        const val DASH_MOVE_TICK = 6
        const val DASH_STOP_TICK = 9
        const val THROW_START_CYCLES = 30
        const val THROW_END_CYCLES = 80
        val AISLES =
            listOf(
                Aisle(10, 0, 512, 2..10, 0..2),
                Aisle(0, -10, 1024, 0..2, -10..0),
                Aisle(0, 10, 0, 0..2, 2..12),
                Aisle(-10, 0, 1536, -10..0, 0..2),
            )
        const val DASH_MAX_HIT = 50
        const val THROW_TILES = 3
        const val THROW_CYCLES = 30
        const val SMASH_ERUPT_TICKS = 4
        const val SMASH_MAX_HIT = 50
        const val DARKNESS_TICKS = 31
        const val ENGULF_AFTER_TICKS = 7
        const val ENGULF_MIN = 9
        const val ENGULF_MAX = 17
        const val SHADE_CLEAR = 255
        const val SHADE_DARKEST = 50
        const val SHADE_STEP = 40
        const val DARKNESS_SCRIPT = "clientscript.[clientscript,script5313]"
        const val MAX_REAVERS = 8
        const val REAVER_RING = 7
        const val REAVER_LIFETIME = 500
        const val SIPHON_TICKS = 8
        const val SIPHON_SUPPRESS_TICKS = 10
        const val SACRIFICE_TICKS = 6
        const val SACRIFICE_SAFE_DISTANCE = 7
        const val SACRIFICE_MAX_HIT = 80
        const val SACRIFICE_SPLASH_MAX = 12
        const val SACRIFICE_PENETRATION = 38
        const val PRISON_TICKS = 8
        const val PRISON_MAX_HIT = 75
        const val PRISON_BONUS_SCALE = 130.0
        const val HOLD_TICKS = 10
        const val DRAG_MIN = 2
        const val DRAG_MAX = 6
        const val DRAG_LOCK_TICKS = 2
    }
}
