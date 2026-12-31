package org.rsmod.content.skills.sailing.barracuda

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MoveRestrict
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import kotlin.random.Random
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatHitpoints
import org.rsmod.content.skills.sailing.BoatMoveMode
import org.rsmod.content.skills.sailing.BoatParts
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.hazards.SeaRapids
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid

/**
 * The Barracuda Trials' waters, for every boat sailing a course whether in a trial or not, ported
 * - Rapids (the cache map's 5x5 locs: gentle on the Tempor Tantrum, strong on the Jubbly Jive):
 *   each one sailed through adds half a tile a tick to the sails per tier (the sound a tick later),
 *   up to the hull's speed cap; 16 ticks after the last one the extra goes and the boat slows back.
 *   A helm whose rapid resistance is below the tier gets no speed from them, "The boat's helm was
 *   not strong enough to safely traverse the X rapids." and 15 damage. Hitting rocks kills the
 *   momentum, and the extra with it.
 * - Fetid pools (the Jubbly Jive's): half a tile a tick at most for 6 ticks, "The fetid pools
 *   significantly reduce the speed of the boat!", and the rapids' extra lost, unless a burst of
 *   speed (a trim, a wind mote) is up; a burst on a course with pools says "The burst of speed
 *   temporarily protects the boat from the fetid pools effect."
 * - 61 lightning clouds, each within 2 tiles of its spot: it grows, charges 5 ticks later, strikes
 *   4 ticks after that, charges and strikes again, then shrinks; 19 ticks after growing it drifts 1
 *   to 4 tiles, and grows again 31-35 ticks after it last did. A boat under a strike (3 tiles from
 *   its centre, ours): "A lightning strike reduces the speed of the boat!", 3 to 5 damage and half
 *   a tile a tick off for 5 ticks (ours). Camphor mast and canvas sails or better (storm
 *   resistance 2) take no damage from them (Wiki: The Storm Tempor).
 * - The open sea's rapids ([SeaRapids]) work the same way off the courses.
 */
@Singleton
public class TemporHazards
@Inject
constructor(
    private val boats: SailingBoats,
    private val hitpoints: BoatHitpoints,
    private val npcRepo: NpcRepository,
    private val clock: MapClock,
) {
    public var random: Random = Random

    private class Cloud(val npc: Npc, val home: CoordGrid, var tick: Int, var next: Int)

    private class Waters(var lastX: Int, var lastZ: Int, var lastVelocity: Int) {
        var stacks = 0
        var lastRapid: CourseRapid? = null
        var rapidsUntil = 0
        var slowedUntil = 0
        var inPool = false
        var poolUntil = 0
        var boosted = false
    }

    private val clouds = ArrayList<Cloud>()
    private val waters = HashMap<Boat, Waters>()
    private var spawned = false

    public val cloudNpcs: List<Npc>
        get() = clouds.map { it.npc }

    /** The clouds come once, at the first tick. */
    public fun spawnClouds() {
        if (spawned) {
            return
        }
        spawned = true
        val type = ServerCacheManager.getNpc(CLOUD.asRSCM(RSCMType.NPC)) ?: return
        for (home in TemporTantrum.COURSE.stormClouds) {
            val npc = Npc(type, home)
            npc.mode = NpcMode.None
            // The clouds drift over open sea, which nothing walks on.
            npc.moveRestrict = MoveRestrict.NoClip
            if (runCatching { npcRepo.add(npc, Int.MAX_VALUE) }.isFailure) {
                continue
            }
            clouds += Cloud(npc, home, 0, random.nextInt(CYCLE_MAX))
        }
    }

    public fun tick() {
        tickClouds()
        tickWaters()
    }

    /* The rapids */

    private fun tickWaters() {
        for (boat in boats.all.toList()) {
            val motion = boat.motion
            val owner = boat.owner
            if (boats.boatAboard(owner) !== boat) {
                leave(boat)
                continue
            }
            val course = TrialCourses.at(motion.tileX, motion.tileZ)
            // Off the courses, the open sea's rapids: a sea's flow once it's fully charted.
            val open = SeaRapids.flowing(owner, motion.tileX, motion.tileZ)
            if (course == null && open.isEmpty() && boat !in waters) {
                continue
            }
            val state = waters.getOrPut(boat) { Waters(motion.fineX, motion.fineZ, motion.velocity) }
            // Rocks stop the boat dead with its sails still up: the rapids' extra goes too.
            if (state.lastVelocity > 0 && motion.velocity == 0 && motion.moveMode != BoatMoveMode.Stopped) {
                state.stacks = 0
            }
            val tiles = BarracudaTrials.pathTiles(state.lastX, state.lastZ, motion.fineX, motion.fineZ)
            rapids(boat, state, course?.rapids.orEmpty() + open, tiles)
            if (course != null) pools(boat, state, course, tiles) else state.inPool = false
            if (state.stacks > 0 && clock.cycle >= state.rapidsUntil) {
                state.stacks = 0
            }
            if (state.stacks > 0) motion.speedBonuses[RAPIDS_KEY] = STEP * state.stacks else motion.speedBonuses.remove(RAPIDS_KEY)
            if (clock.cycle < state.poolUntil && motion.boost <= 0) {
                motion.speedLimits[FETID_KEY] = POOL_SPEED
            } else {
                motion.speedLimits.remove(FETID_KEY)
            }
            if (state.slowedUntil != 0 && clock.cycle >= state.slowedUntil) {
                state.slowedUntil = 0
                motion.speedBonuses.remove(LIGHTNING_KEY)
            }
            state.lastX = motion.fineX
            state.lastZ = motion.fineZ
            state.lastVelocity = motion.velocity
        }
        waters.keys.retainAll(boats.all.toSet())
    }

    /** The rapid one of [tiles] is on, if any. */
    public fun rapidUnder(course: TrialCourse, tiles: List<CoordGrid>): CourseRapid? =
        course.rapids.firstOrNull { rapid -> tiles.any { rapid.covers(it.x, it.z) } }

    /** The Tempor Tantrum's rapid whose 5x5 square one of [tiles] is on, by its index (-1 for none). */
    public fun rapidUnder(tiles: List<CoordGrid>): Int {
        val rapid = rapidUnder(TemporTantrum.COURSE, tiles) ?: return -1
        return TemporTantrum.COURSE.rapids.indexOf(rapid)
    }

    private fun rapids(boat: Boat, state: Waters, rapids: List<CourseRapid>, tiles: List<CoordGrid>) {
        val rapid = rapids.firstOrNull { rapid -> tiles.any { rapid.covers(it.x, it.z) } }
        if (rapid == null) {
            state.lastRapid = null
            return
        }
        if (rapid.southWest == state.lastRapid?.southWest) {
            return
        }
        state.lastRapid = rapid
        val player = boat.owner
        if (rapidResistance(boat) < rapid.tier) {
            player.mes("The boat's helm was not strong enough to safely traverse the ${rapid.name} rapids.")
            state.stacks = 0
            hitpoints.damage(boat, WEAK_HELM_DAMAGE)
            return
        }
        // The cap holds the speed back; more steps than that don't count.
        val cap = boat.motion.speedCap
        val most = (cap + STEP - 1) / STEP
        state.stacks = minOf(most, state.stacks + rapid.tier)
        state.rapidsUntil = clock.cycle + RAPIDS_TICKS
        player.soundSynth(SOUND_RAPIDS, delay = SOUND_DELAY)
    }

    private fun pools(boat: Boat, state: Waters, course: TrialCourse, tiles: List<CoordGrid>) {
        val player = boat.owner
        val boosted = boat.motion.boost > 0
        if (boosted && !state.boosted && course.poolTiles.isNotEmpty()) {
            player.mes(POOL_PROTECTED)
        }
        state.boosted = boosted
        val inPool = course.poolTiles.isNotEmpty() && tiles.any { CoordGrid(it.x, it.z, 0) in course.poolTiles }
        if (!inPool) {
            state.inPool = false
            return
        }
        if (state.inPool) {
            return
        }
        state.inPool = true
        if (boosted) {
            return
        }
        state.stacks = 0
        state.poolUntil = clock.cycle + POOL_TICKS
        player.mes(POOL_SLOWED)
    }

    /** Whether the fetid pools hold [boat] back now. */
    public fun pooled(boat: Boat): Boolean = FETID_KEY in boat.motion.speedLimits

    private fun rapidResistance(boat: Boat): Int =
        BoatParts.look(boat.owner, boat.slot, boat.type).stats.rapidResistance

    private fun leave(boat: Boat) {
        val state = waters.remove(boat) ?: return
        boat.motion.speedBonuses.remove(RAPIDS_KEY)
        boat.motion.speedLimits.remove(FETID_KEY)
        if (state.slowedUntil != 0) {
            boat.motion.speedBonuses.remove(LIGHTNING_KEY)
        }
    }

    /** The rapids' extra on [boat], in half-tile steps. */
    public fun rapidStacks(boat: Boat): Int = waters[boat]?.stacks ?: 0

    /* The storm clouds */

    private fun tickClouds() {
        for (cloud in clouds) {
            if (!cloud.npc.isSlotAssigned) {
                continue
            }
            cloud.tick++
            val since = cloud.tick - cloud.next
            if (since < 0) {
                continue
            }
            CYCLE.firstOrNull { it.at == since }?.let { step ->
                cloud.npc.anim(step.seq)
                if (step.strikes) strike(cloud.npc.coords)
            }
            if (since == WALK_AT) {
                walk(cloud)
            }
            if (since >= CYCLE_MIN) {
                cloud.next = cloud.tick + random.nextInt(CYCLE_MIN, CYCLE_MAX + 1) - since
            }
        }
    }

    /** A strike at [at]: the bolt for 2 ticks, and every boat under it is hit. */
    public fun strike(at: CoordGrid) {
        ServerCacheManager.getNpc(STRIKE.asRSCM(RSCMType.NPC))?.let { type ->
            val bolt = Npc(type, at)
            bolt.mode = NpcMode.None
            bolt.moveRestrict = MoveRestrict.NoClip
            runCatching { npcRepo.add(bolt, STRIKE_TICKS) }
        }
        for (boat in boats.all.toList()) {
            val motion = boat.motion
            if (maxOf(abs(motion.tileX - at.x), abs(motion.tileZ - at.z)) > STRIKE_RANGE) {
                continue
            }
            if (boats.boatAboard(boat.owner) !== boat) {
                continue
            }
            hit(boat)
        }
    }

    private fun hit(boat: Boat) {
        boat.owner.mes(STRIKE_MESSAGE)
        boat.motion.speedBonuses[LIGHTNING_KEY] = SLOW
        waters[boat]?.slowedUntil = clock.cycle + SLOW_TICKS
        if (waters[boat] == null) {
            waters[boat] = Waters(boat.motion.fineX, boat.motion.fineZ, boat.motion.velocity).also {
                it.slowedUntil = clock.cycle + SLOW_TICKS
            }
        }
        // Camphor and canvas sails or better take no damage from it (Wiki: The Storm Tempor).
        if (BoatParts.look(boat.owner, boat.slot, boat.type).stats.stormResistance >= LIGHTNING_PROOF) {
            return
        }
        // Its own sound comes with the damage.
        hitpoints.damage(boat, random.nextInt(DAMAGE_MIN, DAMAGE_MAX + 1))
    }

    /** A drift of 1-4 tiles, a tile a tick, staying within 2 tiles of the cloud's spot. */
    private fun walk(cloud: Cloud) {
        var x = cloud.npc.coords.x
        var z = cloud.npc.coords.z
        val steps = ArrayList<CoordGrid>()
        repeat(random.nextInt(WALK_MIN, WALK_MAX + 1)) {
            val options = ArrayList<Pair<Int, Int>>()
            for (dx in -1..1) {
                for (dz in -1..1) {
                    if ((dx != 0 || dz != 0) && abs(x + dx - cloud.home.x) <= WANDER && abs(z + dz - cloud.home.z) <= WANDER) {
                        options += dx to dz
                    }
                }
            }
            val (dx, dz) = options[random.nextInt(options.size)]
            x += dx
            z += dz
            steps += CoordGrid(x, z, cloud.home.level)
        }
        cloud.npc.walk(steps)
    }

    private class Step(val at: Int, val seq: String, val strikes: Boolean)

    public companion object {
        public const val CLOUD: String = "npc.sailing_sea_stormy_cloud"
        public const val STRIKE: String = "npc.sailing_sea_stormy_lightning_strike"
        public const val STRIKE_MESSAGE: String = "<col=ff3045>A lightning strike reduces the speed of the boat!"

        private val CYCLE =
            listOf(
                Step(0, "seq.tempoross_lightning_cloud_growing", false),
                Step(5, "seq.tempoross_lightning_cloud_charging_idle", false),
                Step(9, "seq.sailing_lightning_cloud_attack", true),
                Step(10, "seq.tempoross_lightning_cloud_charging_idle", false),
                Step(13, "seq.sailing_lightning_cloud_attack", true),
                Step(14, "seq.tempoross_lightning_cloud_shrinking", false),
            )
        private const val CYCLE_MIN = 31
        private const val CYCLE_MAX = 35
        private const val WALK_AT = 19
        private const val WALK_MIN = 1
        private const val WALK_MAX = 4
        private const val WANDER = 2
        private const val STRIKE_TICKS = 2
        public const val STRIKE_RANGE: Int = 3
        private const val DAMAGE_MIN = 3
        private const val DAMAGE_MAX = 5
        private const val LIGHTNING_PROOF = 2
        public const val SLOW: Int = -64
        public const val SLOW_TICKS: Int = 5

        public const val RAPIDS_KEY: String = "rapids"
        public const val LIGHTNING_KEY: String = "lightning"

        /** The Tempor Tantrum's rapids are gentle: tier 1, half a tile a tick each. */
        public const val RAPID_TIER: Int = 1
        public const val FETID_KEY: String = "fetid"
        public const val POOL_SPEED: Int = 64
        public const val POOL_TICKS: Int = 6
        public const val POOL_SLOWED: String = "<col=ff3045>The fetid pools significantly reduce the speed of the boat!"
        public const val POOL_PROTECTED: String =
            "<col=229628>The burst of speed temporarily protects the boat from the fetid pools effect."
        public const val STEP: Int = 64
        public const val RAPIDS_TICKS: Int = 16
        public const val WEAK_HELM_DAMAGE: Int = 15
        public const val SOUND_RAPIDS: String = "synth.barracuda_rapid_boost_01"
        private const val SOUND_DELAY = 30
    }
}
