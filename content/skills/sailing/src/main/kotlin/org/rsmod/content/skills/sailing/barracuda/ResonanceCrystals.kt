package org.rsmod.content.skills.sailing.barracuda

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spotanimMapPrivate
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatDeck
import org.rsmod.content.skills.sailing.BoatLocSpec
import org.rsmod.content.skills.sailing.DeckTile
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.hit.HitType
import org.rsmod.game.worldentity.DeckLoc
import org.rsmod.map.CoordGrid

/**
 * The Gwenith Glide's resonance crystals and the crystallised helm (Wiki: Gwenith Glide; ported from
 * - 35 resonance crystals stand in the narrows. Every 20 ticks they all fire together, each its own
 *   way: they turn the tick before, a trail of crystal runs 5 tiles toward a spot 6 tiles off, and 3
 *   ticks later a 3x3 field of spikes rises there, again every 2 ticks, 9 times in all.
 * - A boat caught in a field, in a trial or not: "Some crystals attach to the helm, hurting anyone
 *   who touches them!", the helm becomes the crystallised helm with its headbar NPC (headbar 82 at
 *   40), its spotanim and sound. Whoever holds it is hit the next tick and every 4 ticks after: 1, 1,
 *   1, 2, 2, 2... up to 5.
 * - Break-crystals three times: the headbar 40, 27, 14 with a sound on the first two; the third takes
 *   them off with a burst of speed. A run's reset takes them off with the message, no sound or burst.
 * 3 tiles of the field's middle), who sees a wave (boats within 40 tiles) and the burst's size; the
 * helm's "splintered crystals linger" message after clearing isn't sent.
 */
@Singleton
public class ResonanceCrystals
@Inject
constructor(
    private val boats: SailingBoats,
    private val npcRepo: NpcRepository,
    private val clock: MapClock,
) {
    private class Crystal(val npc: Npc, var aim: CoordGrid? = null)

    private class Field(val tile: CoordGrid, val from: Int, val until: Int)

    private class Crystallised(val helm: DeckLoc, val name: String, val npc: Npc?, val since: Int) {
        var strikes: Int = 0
        var hits: Int = 0
    }

    private val crystals = ArrayList<Crystal>()
    private val fields = ArrayList<Field>()
    private val helms = HashMap<Boat, Crystallised>()

    /** Set by [GwenithMechanic]: the third strike's burst of speed. */
    internal var burst: (Boat) -> Unit = {}

    public fun spawn() {
        if (crystals.isNotEmpty()) {
            return
        }
        val type = ServerCacheManager.getNpc(CRYSTAL.asRSCM(RSCMType.NPC)) ?: return
        for (tile in GwenithGlide.RESONANCE_CRYSTALS) {
            val npc = Npc(type, tile)
            npc.mode = NpcMode.None
            if (runCatching { npcRepo.add(npc, Int.MAX_VALUE) }.isSuccess) {
                crystals += Crystal(npc)
            }
        }
    }

    /** Player boats on the course with their owner aboard. */
    private fun boatsOnCourse(): List<Boat> =
        boats.all.filter {
            GwenithGlide.COURSE.inBounds(it.motion.tileX, it.motion.tileZ) && boats.boatAboard(it.owner) === it
        }

    private fun viewers(on: List<Boat>, at: CoordGrid): List<Player> =
        on.filter { maxOf(abs(it.motion.tileX - at.x), abs(it.motion.tileZ - at.z)) <= VIEW_RANGE }.map { it.owner }

    public fun tick() {
        val now = clock.cycle
        val on = boatsOnCourse()
        for ((boat, crystallised) in helms.toList()) {
            if (boats.boatAboard(boat.owner) !== boat) {
                clear(boat, By.Gone)
                continue
            }
            hurt(boat, crystallised)
        }
        if (now % WAVE_EVERY == WAVE_EVERY - 1) {
            aim()
        }
        if (now % WAVE_EVERY == 0) {
            fire(on)
        }
        fields.removeAll { it.until < now }
        for (field in fields) {
            if (field.from > now) {
                continue
            }
            if ((now - field.from) % FIELD_EVERY == 0) {
                pulse(field, on)
            }
            for (boat in on) {
                if (maxOf(abs(boat.motion.tileX - field.tile.x), abs(boat.motion.tileZ - field.tile.z)) <= FIELD_REACH) {
                    crystallise(boat)
                }
            }
        }
    }

    /** The tick before a wave: each crystal picks its spot and turns to it. */
    private fun aim() {
        for (crystal in crystals) {
            val angle = Random.nextDouble() * Math.PI * 2
            val at = crystal.npc.coords
            val aim = CoordGrid(at.x + (cos(angle) * SHOT_DISTANCE).roundToInt(), at.z + (sin(angle) * SHOT_DISTANCE).roundToInt(), 0)
            crystal.aim = aim
            crystal.npc.faceSquare(aim)
        }
    }

    private fun fire(on: List<Boat>) {
        val now = clock.cycle
        for (crystal in crystals) {
            val aim = crystal.aim ?: continue
            crystal.aim = null
            val from = crystal.npc.coords
            val watching = viewers(on, from)
            if (watching.isNotEmpty()) {
                val trail = SPOT_TRAIL.asRSCM(RSCMType.SPOTANIM)
                for ((i, delay) in TRAIL_DELAYS.withIndex()) {
                    val t = (i + 1).toDouble() / SHOT_DISTANCE
                    val tile =
                        CoordGrid(
                            (from.x + (aim.x - from.x) * t).roundToInt(),
                            (from.z + (aim.z - from.z) * t).roundToInt(),
                            0,
                        )
                    for (player in watching) player.spotanimMapPrivate(trail, tile, 0, delay)
                }
            }
            fields += Field(aim, now + FIELD_AFTER, now + FIELD_AFTER + (FIELD_PULSES - 1) * FIELD_EVERY)
        }
    }

    private fun pulse(field: Field, on: List<Boat>) {
        val loud = SPOT_SPIKES.asRSCM(RSCMType.SPOTANIM)
        val quiet = SPOT_SPIKES_QUIET.asRSCM(RSCMType.SPOTANIM)
        for (player in viewers(on, field.tile)) {
            for (dx in -1..1) {
                for (dz in -1..1) {
                    val tile = field.tile.translate(dx, dz)
                    if (dx == 0 && dz == 0) {
                        player.spotanimMapPrivate(loud, tile, 0)
                    } else {
                        player.spotanimMapPrivate(quiet, tile, 0, Random.nextInt(10, 21))
                    }
                }
            }
        }
    }

    /* The crystallised helm */

    private fun helmOf(boat: Boat): DeckLoc? = boat.entity.deckLocs.firstOrNull { BoatDeck.isHelm(boat, it) }

    public fun crystallised(boat: Boat): Boolean = boat in helms

    /** A wind mote's burst of speed keeps the spikes off the helm while it lasts (the Wiki). */
    private fun moteImmune(boat: Boat): Boolean {
        val wind = boat.wind
        val ends = wind.boostEnds ?: return false
        return wind.released && wind.clock < ends
    }

    public fun crystallise(boat: Boat) {
        if (boat in helms || moteImmune(boat)) {
            return
        }
        val helm = helmOf(boat) ?: return
        val name = BoatDeck.nameOf(helm)
        val crystal = crystallisedName(name) ?: return
        val player = boat.owner
        player.mes(CRYSTALLISED)
        boats.setDeckLoc(boat, helm.x, helm.z, helm.level, BoatLocSpec(crystal, helm.x, helm.z, helm.level, helm.shape, helm.angle, interactive = true))
        val npc =
            ServerCacheManager.getNpc(HEADBAR_NPC.asRSCM(RSCMType.NPC))?.let { type ->
                Npc(type, boat.deck(DeckTile(helm.x, helm.z))).also {
                    it.mode = NpcMode.None
                    if (runCatching { npcRepo.add(it, Int.MAX_VALUE) }.isFailure) return@let null
                }
            }
        val crystallised = Crystallised(helm, name, npc, clock.cycle)
        helms[boat] = crystallised
        showHeadbar(crystallised)
        BoatDeck.spotanim(boat, SPOT_HELM) { it.x == helm.x && it.z == helm.z && it.level == helm.level }
        player.soundSynth(SOUND_HELM)
    }

    /** Break-crystals on the crystallised helm. */
    public fun strike(player: Player, boat: Boat) {
        val crystallised = helms[boat] ?: return
        crystallised.strikes++
        if (crystallised.strikes >= STRIKES) {
            clear(boat, By.Strikes)
            return
        }
        player.soundSynth(SOUND_STRIKE)
        showHeadbar(crystallised)
    }

    private fun showHeadbar(crystallised: Crystallised) {
        val fill = HEADBAR_FILLS[crystallised.strikes.coerceAtMost(HEADBAR_FILLS.size - 1)]
        crystallised.npc?.showHeadbar(Headbar.fromNoSource(HEADBAR, HEADBAR, fill, fill, 0, 0))
    }

    /** Hits whoever holds a crystallised helm: the tick after, then every 4 ticks, harder every third, at most 5. */
    private fun hurt(boat: Boat, crystallised: Crystallised) {
        val since = clock.cycle - crystallised.since
        // Queued a tick ahead, so the hits land the tick after and every 4 ticks from then.
        if (since < 0 || since % HIT_EVERY != 0) {
            return
        }
        val damage = minOf(MAX_HIT, crystallised.hits / 3 + 1)
        crystallised.hits++
        val holder = boat.helmPlayer ?: return
        holder.queueHit(1, HitType.Typeless, damage, NoopPlayerHitModifier)
    }

    public enum class By {
        Strikes,
        Reset,
        Gone,
    }

    /**
     * Takes the crystals off the helm: the third strike (message, spotanim, sound and a burst), a
     * reset (message and spotanim), or the owner gone (nothing sent).
     */
    public fun clear(boat: Boat, by: By) {
        val crystallised = helms.remove(boat) ?: return
        crystallised.npc?.let { if (it.isSlotAssigned) npcRepo.del(it, Int.MAX_VALUE) }
        val helm = crystallised.helm
        boats.setDeckLoc(boat, helm.x, helm.z, helm.level, BoatLocSpec(crystallised.name, helm.x, helm.z, helm.level, helm.shape, helm.angle, interactive = true))
        if (by == By.Gone) {
            return
        }
        val player = boat.owner
        player.mes(CLEARED)
        BoatDeck.spotanim(boat, SPOT_HELM) { it.x == helm.x && it.z == helm.z && it.level == helm.level }
        if (by != By.Strikes) {
            return
        }
        player.soundSynth(SOUND_HELM)
        burst(boat)
    }

    /** A run's reset or end takes the crystals off its boat (with the message when it's still aboard). */
    public fun reset(run: TrialRun, packets: Boolean) {
        val aboard = boats.boatAboard(run.player) === run.boat
        clear(run.boat, if (packets && aboard) By.Reset else By.Gone)
    }

    public companion object {
        public const val CRYSTAL: String = "npc.sailing_bt_gwenith_glide_resonance_crystal"
        public const val HEADBAR_NPC: String = "npc.sailing_bt_gwenith_glide_crystal_steering_headbar_npc"
        public val CRYSTALLISED_HELMS: List<String> =
            listOf("1x3", "2x5", "3x8").map { LOC_BOAT_STEERING_KANDARIN_CRYSTALLISED.getValue("$it") }
        public const val HEADBAR: Int = 82
        public val HEADBAR_FILLS: List<Int> = listOf(40, 27, 14)
        public const val SPOT_SPIKES: String = "spotanim.bt_crystal_resonance_attack_01"
        public const val SPOT_SPIKES_QUIET: String = "spotanim.bt_crystal_resonance_attack_01_nosound"
        public const val SPOT_TRAIL: String = "spotanim.bt_crystal_resonance_trail_01"
        public const val SPOT_HELM: String = "spotanim.bt_sailing_boats_helm_kandarin_2x5_crystal_spawn_vfx"
        public const val SOUND_HELM: String = "synth.bt_gwenith_glide_crystal_helm_spawn_despawn_02"
        public const val SOUND_STRIKE: String = "synth.sote_dark_lord_hit"
        public const val CRYSTALLISED: String = "<col=ff3045>Some crystals attach to the helm, hurting anyone who touches them!"
        public const val CLEARED: String =
            "<col=229628>The crystals have been successfully removed from the helm, granting a burst of speed."
        public const val LINGER: String = "The splintered crystals linger on the helm, making it difficult to touch."
        private val TRAIL_DELAYS = listOf(0, 12, 24, 36, 48)
        public const val WAVE_EVERY: Int = 20
        private const val SHOT_DISTANCE = 6
        private const val FIELD_AFTER = 3
        private const val FIELD_PULSES = 9
        private const val FIELD_EVERY = 2
        private const val FIELD_REACH = 3
        private const val VIEW_RANGE = 40
        private const val HIT_EVERY = 4
        private const val MAX_HIT = 5
        private const val STRIKES = 3

        /** The helm's crystallised form for its boat size ("…_kandarin_2x5_oak" to "…_kandarin_2x5_crystallised"). */
        public fun crystallisedName(helm: String): String? {
            val size = Regex("^loc\\.sailing_boat_steering_kandarin_(\\dx\\d)_").find(helm)?.groupValues?.get(1) ?: return null
            return LOC_BOAT_STEERING_KANDARIN_CRYSTALLISED.getValue("$size")
        }
    }
}

private val LOC_BOAT_STEERING_KANDARIN_CRYSTALLISED: Map<String, String> =
    mapOf(
        "1x3" to "loc.sailing_boat_steering_kandarin_1x3_crystallised",
        "2x5" to "loc.sailing_boat_steering_kandarin_2x5_crystallised",
        "3x8" to "loc.sailing_boat_steering_kandarin_3x8_crystallised",
    )
