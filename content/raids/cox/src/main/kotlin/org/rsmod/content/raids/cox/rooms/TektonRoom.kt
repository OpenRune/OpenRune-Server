package org.rsmod.content.raids.cox.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.npc.heal
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.raid.CoxMonsterKind
import org.rsmod.content.raids.cox.raid.CoxProjectile
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxRoom
import org.rsmod.content.raids.cox.raid.CoxStat
import org.rsmod.content.raids.cox.raid.besideFootprint
import org.rsmod.content.raids.cox.raid.centre
import org.rsmod.content.raids.cox.raid.coxMaxHit
import org.rsmod.content.raids.cox.raid.distance
import org.rsmod.content.raids.cox.raid.raidMessage
import org.rsmod.content.raids.cox.raid.rollAccuracy
import org.rsmod.content.raids.cox.raid.scripted
import org.rsmod.content.raids.cox.raid.strike
import org.rsmod.content.raids.cox.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

/**
 * Tekton's room, from tsps `Tekton.ChambersOfXeric.js`.
 *
 * Wiki: immune to Ranged, a fifth from Magic. He walks to a raider, plants himself and swings at
 * the side he faces and the side to his right (max 52, 59 enraged; protection lets half through).
 * After his swings run out, or with nobody in reach, he repairs at the anvil (1% + 1 every 3 ticks)
 * while two sparks fly at each raider (3x3, 10-20), then comes back enraged for 6 swings. Anyone
 * under him as he walks takes 1-3. rsprox captures give the 4-tick wake pulse, forms, animations
 * and timings.
 */
class TektonRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private enum class State {
        Idle,
        Rising,
        Engaging,
        Fighting,
        Returning,
        Anvil,
        Dead,
        Done,
    }

    private var tekton: Npc? = null
    private var state = State.Idle
    private var enraged = false
    private var repaired = false
    private var pulse = 0
    private var steps = 0
    private var wait = 0
    private var swings = 0
    private var swingLimit = SWINGS_FIRST
    private var searching = 0
    private var anvilTicks = 0
    private var anvilFor = 0
    private var target: Player? = null
    private var home: CoordGrid? = null
    private var safeTile: CoordGrid? = null
    private var sparkTiles: List<CoordGrid> = emptyList()
    private var fire: LocInfo? = null
    private var block: LocInfo? = null

    override fun load() {
        val room = record ?: return
        val (anvilX, anvilZ) = ANVIL_TILES[room.variant]
        val npc = spawnNpc(IDLE, tile(anvilX, anvilZ, SIZE), CoxMonsterKind.Tekton, scale = false) ?: return
        raids.scale(raid, npc, CoxMonsterKind.Tekton, true, FIGHTING)
        npc.scripted()
        tekton = npc
        home = npc.coords
        val (safeX, safeZ) = SAFE_TILES[room.variant]
        safeTile = tile(safeX, safeZ)
        sparkTiles = SPARK_TILES[room.variant].map { (x, z) -> tile(x, z) }
        blockExit(CRYSTAL_TILES, CRYSTAL)
    }

    override fun combatPoints(): Int = tekton?.let { (5 * it.baseHitpointsLvl * 105) / 100 } ?: 0

    private fun living(): Npc? = tekton?.takeIf(::alive)

    override fun tick() {
        pulse++
        if (state == State.Dead) return finish()
        val npc = living() ?: return
        npc.scripted()
        if (npc.routeDestination.isNotEmpty()) {
            stomp(npc)
            if (steps++ % STEP_SOUND_TICKS == 0) soundAt(npc.centre(), STEP_SOUND, radius = 7)
        } else {
            steps = 0
        }
        when (state) {
            State.Idle -> watch(npc)
            State.Rising -> rise(npc)
            State.Engaging -> approach(npc)
            State.Fighting -> fight(npc)
            State.Returning -> returnHome(npc)
            State.Anvil -> smith(npc)
            State.Dead,
            State.Done -> {}
        }
    }

    /** rsprox captures: anyone within 4 tiles of him on a pulse wakes him. */
    private fun watch(npc: Npc) {
        if (pulse % PULSE != 0) return
        val at = npc.coords
        val near =
            raiders().any {
                it.coords.x in at.x - WAKE_RANGE until at.x + npc.size + WAKE_RANGE &&
                    it.coords.z in at.z - WAKE_RANGE until at.z + npc.size + WAKE_RANGE
            }
        if (near) wake(npc)
    }

    private fun wake(npc: Npc) {
        state = State.Rising
        wait = RISE_TICKS
        npc.anim(if (enraged) RISE_ENRAGED else RISE)
    }

    private fun rise(npc: Npc) {
        if (--wait > 0) return
        transmog(npc, if (enraged) ENRAGED_WALKING else WALKING)
        if (fire == null) {
            val (x, z) = FIRE_TILES[record?.variant ?: 0]
            fire = placeLoc(FIRE, tile(x, z, 2), 0)
        }
        state = State.Engaging
        target = null
        searching = 0
        approach(npc)
    }

    private fun reachable(npc: Npc): List<Player> = livingRaiders().filter { besideFootprint(npc, it.coords) }

    private fun approach(npc: Npc) {
        val current = target
        if (current == null || current.hitpoints <= 0 || current !in raiders()) {
            val choices = livingRaiders().filter { it.coords != safeTile }
            if (choices.isEmpty()) return retreat(npc)
            target = choices[deps.random.of(0, choices.size - 1)]
        }
        val chosen = target ?: return
        npc.faceSquare(chosen.coords)
        if (chosen in reachable(npc)) return plant(npc)
        val dest = besideTile(npc, chosen.coords)
        if (npc.routeDestination.isEmpty() || npc.routeDestination.lastOrNull() != dest) {
            if (npc.coords == dest && ++searching > 3) return retreat(npc)
            npc.walk(dest)
        }
    }

    /** Where he should stand to have [player] beside him: the nearest of the four sides. */
    private fun besideTile(npc: Npc, player: CoordGrid): CoordGrid {
        val size = npc.size
        val offset = (size - 1) / 2
        val sides =
            listOf(
                CoordGrid(player.x - offset, player.z + 1, player.level),
                CoordGrid(player.x - offset, player.z - size, player.level),
                CoordGrid(player.x + 1, player.z - offset, player.level),
                CoordGrid(player.x - size, player.z - offset, player.level),
            )
        return sides.minBy { distance(it, npc.coords) }
    }

    /** Fighting form, stance and the walk-blocker on one tick; the first swing 3 ticks on (2 enraged). */
    private fun plant(npc: Npc) {
        npc.abortRoute()
        state = State.Fighting
        swings = 0
        swingLimit = if (repaired) SWINGS_AFTER_REPAIR else SWINGS_FIRST
        wait = if (enraged) FIRST_SWING_ENRAGED else FIRST_SWING
        transmog(npc, if (enraged) ENRAGED_FIGHTING else FIGHTING)
        npc.anim(if (enraged) STANCE_ENRAGED else STANCE, delay = STANCE_DELAY)
        solid(npc, true)
    }

    private fun solid(npc: Npc, on: Boolean) {
        val placed = block
        if (on && placed == null) {
            block = placeLoc(BLOCK, npc.coords, 0)
        } else if (!on && placed != null) {
            removeLoc(placed)
            block = null
        }
    }

    private fun fight(npc: Npc) {
        if (--wait > 0) return
        val reachable = reachable(npc)
        if (reachable.isEmpty()) return retreat(npc)
        val chosen = target?.takeIf { it in reachable } ?: reachable[deps.random.of(0, reachable.size - 1)]
        target = chosen
        val style = deps.random.of(0, 2)
        npc.anim(SWING_ANIMS[style][if (enraged) 1 else 0])
        val facing = facingTowards(npc, chosen.coords)
        npc.faceSquare(chosen.coords)
        later(if (style == 1) 2 else 1) { swing(facing) }
        swings++
        wait = SWING_TICKS
        if (enraged && swings == SWINGS_ENRAGED) calmDown(npc)
        if (swings >= swingLimit) retreat(npc)
    }

    private fun calmDown(npc: Npc) {
        enraged = false
        raids.scale(raid, npc, CoxMonsterKind.Tekton, true, FIGHTING, keepHitpoints = true)
        transmog(npc, FIGHTING)
    }

    private fun facingTowards(npc: Npc, at: CoordGrid): Int {
        val half = (npc.size - 1) / 2.0
        val dx = at.x - (npc.coords.x + half)
        val dz = at.z - (npc.coords.z + half)
        return if (kotlin.math.abs(dx) > kotlin.math.abs(dz)) {
            if (dx > 0) EAST else WEST
        } else {
            if (dz > 0) NORTH else SOUTH
        }
    }

    /** The swing lands on the side he faces and the side to his right. */
    private fun swing(facing: Int) {
        val npc = living() ?: return
        val sides = setOf(facing, (facing + 1) % 4)
        val max = npc.coxMaxHit(if (enraged) MAX_ENRAGED else MAX, CoxStat.Strength).toDouble()
        val size = npc.size
        for (player in reachable(npc)) {
            val x = player.coords.x - npc.coords.x
            val z = player.coords.z - npc.coords.z
            val side =
                when {
                    z == -1 -> SOUTH
                    z == size -> NORTH
                    x == -1 -> WEST
                    else -> EAST
                }
            if (side !in sides) continue
            val landed = deps.rollAccuracy(npc, player, HitType.Melee)
            player.strike(npc, HitType.Melee, max, 1, { deps.random.of(0, it) }, PRAYER, landed)
        }
    }

    /** Raiders under him as he walks take 1-3. */
    private fun stomp(npc: Npc) {
        for (player in livingRaiders()) {
            val x = player.coords.x - npc.coords.x
            val z = player.coords.z - npc.coords.z
            if (x in 0 until npc.size && z in 0 until npc.size) player.typeless(deps.random.of(1, 3))
        }
    }

    /** Back to the anvil: walking again, the blocker gone, on the tick of his last swing. */
    private fun retreat(npc: Npc) {
        state = State.Returning
        wait = LEAVE_TICKS
        searching = 0
        solid(npc, false)
        enraged = false
        transmog(npc, WALKING)
    }

    private fun returnHome(npc: Npc) {
        val home = home ?: return
        if (wait > 0) {
            if (--wait == 0) npc.walk(home)
            return
        }
        if (npc.routeDestination.isNotEmpty()) return
        if (npc.coords != home) {
            if (++searching > HOME_TRIES) npc.telejump(deps.collision, home) else npc.walk(home)
            return
        }
        state = State.Anvil
        raids.scale(raid, npc, CoxMonsterKind.Tekton, true, FIGHTING, keepHitpoints = true)
        npc.anim(TO_ANVIL, delay = TO_ANVIL_DELAY)
        transmog(npc, ANVIL)
        anvilTicks = 0
        anvilFor = ANVIL_TICKS[deps.random.of(0, ANVIL_TICKS.size - 1)]
    }

    private fun smith(npc: Npc) {
        val tick = ++anvilTicks
        val safe = safeTile
        val targets = livingRaiders().filter { safe == null || distance(it.coords, safe) > 1 }
        if (targets.isEmpty()) {
            state = State.Idle
            transmog(npc, IDLE)
            return
        }
        if ((tick - 1) % SPARK_EVERY == 0 && sparkTiles.isNotEmpty()) {
            var spark = 0
            for (player in targets) {
                repeat(SPARKS_PER_RAIDER) { spark(player, sparkTiles[spark++ % sparkTiles.size]) }
            }
        }
        if (tick >= anvilFor) {
            enraged = true
            repaired = true
            raids.scale(raid, npc, CoxMonsterKind.Tekton, true, ENRAGED_FIGHTING, keepHitpoints = true)
            wake(npc)
        } else if (tick % HEAL_TICKS == 0) {
            npc.heal(npc.baseHitpointsLvl / 100 + 1, showHitsplat = true)
        }
    }

    /** One spark from a fixed spot onto or beside the raider. */
    private fun spark(player: Player, from: CoordGrid) {
        val to = player.coords.translate(deps.random.of(-1, 1), deps.random.of(-1, 1))
        val start = deps.random.of(1, 27)
        val flight =
            CoxProjectile(
                delay = start,
                perTile = SPARK_PER_TILE,
                startHeight = 0,
                endHeight = 0,
                angle = deps.random.of(20, 25),
                progress = 0,
                duration = SPARK_END - start,
            )
        val landsIn = flight.send(deps.worldRepo, SPARK_PROJECTILE, from, to)
        soundAt(from, SPARK_SOUND, radius = 8, delay = start)
        val delay = deps.random.of(0, 5)
        later(landsIn) {
            if (living() == null) return@later
            graphicAt(to, SPARK_GFX, delay)
            soundAt(to, SPARK_HIT_SOUND, radius = 8, delay = delay)
            for (raider in livingRaiders()) {
                if (distance(raider.coords, to) <= 1) {
                    raider.typeless(deps.random.of(SPARK_MIN, SPARK_MAX))
                }
            }
        }
    }

    private fun transmog(npc: Npc, form: String) {
        val type = ServerCacheManager.getNpc(form.asRSCM(RSCMType.NPC)) ?: return
        npc.transmog(type, Int.MAX_VALUE)
    }

    /** Wiki: immune to Ranged, a fifth from Magic; nothing while he repairs at the anvil. */
    override fun hitpointsFloor(npc: Npc, hit: Hit, source: Player?): Int {
        if (npc !== tekton) return 0
        if (state == State.Anvil) {
            source?.mes("Tekton's anvil protects him from your attacks.")
            return npc.hitpoints
        }
        return when (hit.type) {
            HitType.Ranged -> npc.hitpoints
            HitType.Magic -> allow(npc, (hit.damage * MAGIC_FACTOR).toInt())
            else -> 0
        }
    }

    override fun attack(npc: Npc, target: Player): Boolean = npc === tekton

    override fun onNpcDeath(npc: Npc, killer: Player?) {
        if (npc !== tekton) return
        state = State.Dead
        block?.let(::removeLoc)
        block = null
        if (killer == null) return
        val name = killer.displayName
        for (player in raid.players) {
            player.raidMessage("As Tekton is slain by $name, his supplies are dropped for all.")
        }
    }

    /** The pulse after he goes: the exit crystal shatters and the fire goes. */
    private fun finish() {
        if (pulse % PULSE != 0) return
        state = State.Done
        complete()
        fire?.let(::removeLoc)
        fire = null
    }

    /** The fire at the way in: crossing it puts the raider on its other side (tsps `crossFire`). */
    fun fireCrossing(player: Player, at: CoordGrid): CoordGrid {
        val px = player.coords.x
        val pz = player.coords.z
        val horizontal = kotlin.math.abs(px - (at.x + 0.5)) > kotlin.math.abs(pz - (at.z + 0.5))
        return if (horizontal) {
            CoordGrid(if (px < at.x + 0.5) at.x + 2 else at.x - 1, pz, at.level)
        } else {
            CoordGrid(px, if (pz < at.z + 0.5) at.z + 2 else at.z - 1, at.level)
        }
    }

    companion object {
        const val FIRE = "loc.raids_tekton_fire"
        private const val IDLE = "npc.raids_tekton_waiting"
        private const val WALKING = "npc.raids_tekton_walking_standard"
        private const val FIGHTING = "npc.raids_tekton_fighting_standard"
        private const val ENRAGED_WALKING = "npc.raids_tekton_walking_enraged"
        private const val ENRAGED_FIGHTING = "npc.raids_tekton_fighting_enraged"
        private const val ANVIL = "npc.raids_tekton_hammering"
        private const val CRYSTAL = "loc.raids_blockage_orange"
        private const val BLOCK = "loc.raids_tekton_walkblocker"
        private const val RISE = "seq.tekton_avil_transition_to_idle"
        private const val RISE_ENRAGED = "seq.tekton_avil_transition_to_idle_enraged"
        private const val STANCE = "seq.tekton_idle_transition_to_ready"
        private const val STANCE_ENRAGED = "seq.tekton_idle_transition_to_ready_enraged"
        private const val STANCE_DELAY = 30
        private const val TO_ANVIL = "seq.tekton_idle_transition_to_anvil"
        private const val TO_ANVIL_DELAY = 15
        private val SWING_ANIMS =
            listOf(
                listOf("seq.tekton_attack_stab", "seq.tekton_attack_stab_enraged"),
                listOf("seq.tekton_slash", "seq.tekton_slash_enraged"),
                listOf("seq.tekton_hammer_crush", "seq.tekton_hammer_crush_enraged"),
            )
        private const val STEP_SOUND = "synth.whip"
        private const val SPARK_SOUND = "synth.fireblast_cast_and_fire"
        private const val SPARK_HIT_SOUND = "synth.fireblast_hit"
        private const val SPARK_PROJECTILE = "spotanim.wild_falloff_meteor_flying"
        private const val SPARK_GFX = "spotanim.wild_falloff_meteor_blast"
        private const val SPARK_MIN = 10
        private const val SPARK_MAX = 20
        private const val SPARK_EVERY = 4
        private const val SPARKS_PER_RAIDER = 2
        private const val SPARK_END = 60
        private const val SPARK_PER_TILE = 5
        private const val SWINGS_FIRST = 9
        private const val SWINGS_AFTER_REPAIR = 16
        private const val SWINGS_ENRAGED = 6
        private const val PULSE = 4
        private const val RISE_TICKS = 2
        private const val FIRST_SWING = 3
        private const val FIRST_SWING_ENRAGED = 2
        private const val SWING_TICKS = 3
        private const val LEAVE_TICKS = 2
        private const val HEAL_TICKS = 3
        private const val STEP_SOUND_TICKS = 4
        private const val HOME_TRIES = 6
        private const val SIZE = 4
        private const val WAKE_RANGE = 4
        private const val MAGIC_FACTOR = 0.2
        private const val PRAYER = 0.5
        private const val MAX = 52
        private const val MAX_ENRAGED = 59
        private const val SOUTH = 0
        private const val WEST = 1
        private const val NORTH = 2
        private const val EAST = 3
        private val ANVIL_TICKS = listOf(12, 15, 18, 21)

        /** Cache tiles by version (tsps). */
        private val ANVIL_TILES = listOf(3279 to 5298, 3307 to 5294, 3341 to 5298)
        private val CRYSTAL_TILES = listOf(3271 to 5294, 3310 to 5303, 3350 to 5296)
        private val FIRE_TILES = listOf(3279 to 5281, 3311 to 5281, 3343 to 5281)
        private val SAFE_TILES = listOf(3280 to 5280, 3312 to 5280, 3344 to 5280)
        private val SPARK_TILES =
            listOf(
                listOf(3271 to 5291, 3284 to 5285, 3290 to 5300, 3276 to 5306),
                listOf(
                    3320 to 5289,
                    3321 to 5303,
                    3317 to 5302,
                    3303 to 5295,
                    3305 to 5288,
                    3305 to 5301,
                ),
                listOf(3350 to 5289, 3334 to 5288, 3335 to 5302, 3343 to 5304, 3350 to 5303),
            )
    }
}
