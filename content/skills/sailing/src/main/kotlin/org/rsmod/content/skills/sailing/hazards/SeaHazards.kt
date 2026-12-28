package org.rsmod.content.skills.sailing.hazards

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.random.Random
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.mechanics.toxins.impl.PlayerDisease
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.statSub
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatHitpoints
import org.rsmod.content.skills.sailing.BoatParts
import org.rsmod.content.skills.sailing.BoatStats
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType

/**
 * The hazardous waters (Wiki: Sailing hazards), in the order one wins over another where two meet.
 * [protectedBy] is the boat's stat that keeps the hazard off (none for those no boat can sail yet).
 */
public enum class Hazard(public val key: String, public val protectedBy: ((BoatStats) -> Int)?) {
    EternalCold("eternal_cold", null),
    Scalding("scalding", null),
    Profane("profane", null),
    Sunbaked("sunbaked", null),
    Icy("icy", BoatStats::icySeasResistance),
    CrystalFlecked("crystal_flecked", BoatStats::crystalFleckedResistance),
    TangledKelp("tangled_kelp", BoatStats::tangledKelpResistance),
    Fetid("fetid", BoatStats::fetidWaterResistance),
    JaggedReefs("jagged_reefs", null),
    Stormy("stormy", BoatStats::stormResistance);

    public fun protects(stats: BoatStats): Boolean = (protectedBy?.invoke(stats) ?: 0) >= 1

    public companion object {
        public fun of(key: String): Hazard? = entries.firstOrNull { it.key == key }
    }
}

/**
 * Where the hazardous waters are (resource `sailing/sea-hazards.tsv`): 8x8 zones taken from each
 * hazard's decor in the cache map, since the cache has no hazard areas of its own.
 */
public object HazardWaters {
    private const val RESOURCE = "sailing/sea-hazards.tsv"

    private val zones: Map<Int, Hazard> by lazy { load() }

    public fun at(x: Int, z: Int): Hazard? = zones[pack(x shr 3, z shr 3)]

    /** Every zone of [hazard], as zone x and z. */
    public fun zonesOf(hazard: Hazard): List<Pair<Int, Int>> =
        zones.filterValues { it == hazard }.keys.map { (it shr 16) to (it and 0xFFFF) }

    private fun pack(zoneX: Int, zoneZ: Int): Int = (zoneX shl 16) or zoneZ

    private fun load(): Map<Int, Hazard> {
        val map = HashMap<Int, Hazard>()
        val stream = HazardWaters::class.java.classLoader.getResourceAsStream(RESOURCE) ?: return map
        stream.bufferedReader().useLines { lines ->
            for (line in lines) {
                if (line.isBlank() || line.startsWith("#")) continue
                val cols = line.split('\t')
                if (cols.size < 3) continue
                val hazard = Hazard.of(cols[0]) ?: continue
                val zoneZ = cols[1].toInt()
                for (run in cols[2].split(',')) {
                    val bounds = run.split('-').map { it.toInt() }
                    for (zoneX in bounds.first()..bounds.last()) {
                        val key = pack(zoneX, zoneZ)
                        val held = map[key]
                        if (held == null || hazard.ordinal < held.ordinal) map[key] = hazard
                    }
                }
            }
        }
        return map
    }
}

/**
 * What the hazardous waters do to a boat without the protection for them (Wiki: Sailing hazards;
 * the messages are its quotes). Every one slows the boat right down (half a tile a tick at most,
 * ours, as the fetid pools). How often each one bites is ours where the Wiki says "every few
 * ticks" (3) or "every few seconds" (5), and so is the wait after a warning (8 ticks):
 * - Stormy seas (sails below oak and linen): every 12 ticks, lightning on the deck and 10 damage
 *   to the boat.
 * - Jagged reefs (nothing keeps them off): 5 damage to the boat around Crandor, 20 at Aehecatl.
 * - Fetid waters (no inoculation station): a warning, then 5 damage to the player and disease.
 * - Crystal-flecked waters (keel below adamant): 20 damage to the boat.
 * - Tangled kelp (helm below adamant): 4 damage to the boat.
 * - Icy seas (no eternal brazier): a warning, then the player is frozen in place, and they and
 *   the boat take damage that grows the longer they stay (2 more each time, ours).
 * - Eternal cold: 50 damage to the boat; then the player is frozen too and takes damage that grows
 *   faster (5 more each time, ours).
 * - Sunbaked seas: a warning, then 1 to 13 damage to the player.
 * - Profane waters: every 12 ticks, 5 damage to the player and the boat and 5 prayer points.
 * - Scalding seas: every tick, 4 damage to the player and 10 to the boat.
 * Not here yet: crewmates panicking (no crew jobs yet), the scalding seas' burn, and the cursed seas,
 * whose effects aren't known.
 */
@Singleton
public class SeaHazards
@Inject
constructor(
    private val boats: SailingBoats,
    private val hitpoints: BoatHitpoints,
    private val clock: MapClock,
    private val npcRepo: NpcRepository,
) {
    public var random: Random = Random

    private class Exposure(val hazard: Hazard, val since: Int) {
        var stage = 0
        var froze = false
    }

    private val exposures = HashMap<Boat, Exposure>()

    /** The hazard holding [boat] back now, if any. */
    public fun exposure(boat: Boat): Hazard? = exposures[boat]?.hazard

    public fun tick() {
        val active = boats.all.toSet()
        for (despawned in exposures.keys.filter { it !in active }) {
            leave(despawned)
        }
        for (boat in active) {
            val owner = boat.owner
            if (owner.worldEntity !== boat.entity) {
                leave(boat)
                continue
            }
            val motion = boat.motion
            val hazard = HazardWaters.at(motion.tileX, motion.tileZ)
            val current = exposures[boat]
            if (hazard == null || (current != null && current.hazard != hazard)) {
                leave(boat)
            }
            if (hazard == null) {
                continue
            }
            val exposure = exposures[boat] ?: enter(boat, hazard) ?: continue
            bite(boat, exposure, clock.cycle - exposure.since)
        }
    }

    /** Into [hazard]'s waters: nothing for a boat built for them. */
    private fun enter(boat: Boat, hazard: Hazard): Exposure? {
        if (hazard.protects(BoatParts.look(boat.owner, boat.slot, boat.type).stats)) {
            return null
        }
        val exposure = Exposure(hazard, clock.cycle)
        exposures[boat] = exposure
        boat.motion.speedLimits[SLOW_KEY] = SLOW_SPEED
        entryMessage(hazard)?.let { boat.owner.mes(it) }
        return exposure
    }

    private fun leave(boat: Boat) {
        val exposure = exposures.remove(boat) ?: return
        boat.motion.speedLimits.remove(SLOW_KEY)
        if (exposure.froze && boat.owner.isFrozen) {
            CombatEffects.unfreeze(boat.owner)
        }
    }

    private fun bite(boat: Boat, exposure: Exposure, ticks: Int) {
        if (ticks <= 0) {
            return
        }
        val player = boat.owner
        when (exposure.hazard) {
            Hazard.Stormy ->
                every(ticks, STORM_TICKS) {
                    player.mes(STORMY)
                    strike(boat)
                    hitpoints.damage(boat, 10)
                }
            Hazard.JaggedReefs ->
                every(ticks, FEW_TICKS) {
                    player.mes(JAGGED)
                    hitpoints.damage(boat, if (boat.motion.tileX < AEHECATL_EAST) 20 else 5)
                }
            Hazard.CrystalFlecked ->
                every(ticks, SECONDS) {
                    player.mes(CRYSTAL)
                    hitpoints.damage(boat, 20)
                }
            Hazard.TangledKelp ->
                every(ticks, FEW_TICKS) {
                    player.mes(KELP)
                    hitpoints.damage(boat, 4)
                }
            Hazard.Fetid -> {
                if (ticks == WARNING) {
                    player.mes(FETID_INFECTS)
                }
                if (ticks >= WARNING && (ticks - WARNING) % FEW_TICKS == 0) {
                    hit(player, 5)
                    if (!PlayerDisease.isDiseased(player)) PlayerDisease.tryDisease(player, FETID_DISEASE)
                }
            }
            Hazard.Icy -> freezing(boat, exposure, ticks, ICY_FREEZES, ICY_STEP, boatStep = ICY_STEP)
            Hazard.EternalCold -> {
                every(ticks, SECONDS) { hitpoints.damage(boat, 50) }
                freezing(boat, exposure, ticks, ETERNAL_FREEZES, ETERNAL_STEP, boatStep = 0)
            }
            Hazard.Sunbaked ->
                if (ticks >= WARNING && (ticks - WARNING) % SECONDS == 0) {
                    player.mes(SUNBAKED_THIRST)
                    hit(player, random.nextInt(1, 14))
                }
            Hazard.Profane ->
                every(ticks, PROFANE_TICKS) {
                    player.mes(PROFANE)
                    hit(player, 5)
                    hitpoints.damage(boat, 5)
                    player.statSub(PRAYER, 5, 0)
                }
            Hazard.Scalding -> {
                if (ticks % SECONDS == 0) player.mes(SCALDING)
                hit(player, 4)
                hitpoints.damage(boat, 10)
            }
        }
    }

    /** UNVERIFIED: captures strike different deck tiles; which ones it picks from isn't known. */
    private fun strike(boat: Boat) {
        val type = checkNotNull(ServerCacheManager.getNpc(LIGHTNING.asRSCM(RSCMType.NPC)))
        val npc = Npc(type, boat.deck(boat.type.walkable.random(random)))
        npc.mode = NpcMode.None
        npcRepo.add(npc, LIGHTNING_TICKS)
    }

    /** Frozen after the warning, then damage growing by [step] every few seconds. */
    private fun freezing(boat: Boat, exposure: Exposure, ticks: Int, message: String, step: Int, boatStep: Int) {
        val player = boat.owner
        if (ticks == WARNING) {
            player.mes(message)
            exposure.froze = CombatEffects.freeze(player, FREEZE_TICKS) || exposure.froze
        }
        if (ticks > WARNING && (ticks - WARNING) % SECONDS == 0) {
            exposure.stage++
            if (!player.isFrozen) {
                exposure.froze = CombatEffects.freeze(player, FREEZE_TICKS) || exposure.froze
            }
            hit(player, step * exposure.stage)
            if (boatStep > 0) hitpoints.damage(boat, boatStep * exposure.stage)
        }
    }

    private inline fun every(ticks: Int, interval: Int, block: () -> Unit) {
        if (ticks % interval == 0) block()
    }

    private fun hit(player: Player, damage: Int) {
        player.queueHit(1, HitType.Typeless, damage, NoopPlayerHitModifier)
    }

    private fun entryMessage(hazard: Hazard): String? =
        when (hazard) {
            Hazard.Fetid -> FETID_WARNING
            Hazard.Icy -> ICY_WARNING
            Hazard.EternalCold -> ETERNAL_WARNING
            Hazard.Sunbaked -> SUNBAKED_WARNING
            else -> null
        }

    public companion object {
        public const val SLOW_KEY: String = "hazard"
        public const val SLOW_SPEED: Int = 64

        public const val FEW_TICKS: Int = 3
        public const val SECONDS: Int = 5
        public const val STORM_TICKS: Int = 12
        public const val WARNING: Int = 8
        public const val PROFANE_TICKS: Int = 12
        private const val FREEZE_TICKS = 200
        private const val ICY_STEP = 2
        private const val ETERNAL_STEP = 5
        private const val FETID_DISEASE = 3
        private const val PRAYER = "stat.prayer"
        private const val LIGHTNING = "npc.sailing_sea_stormy_lightning_strike_boat"
        public const val LIGHTNING_TICKS: Int = 2

        /** The jagged reefs west of here are Aehecatl's; east, Crandor's. */
        private const val AEHECATL_EAST = 2000

        public const val STORMY: String =
            "@mes_hl_red@The sails are not strong enough to withstand the lightning in these stormy seas!"
        public const val JAGGED: String = "The jagged reefs here shred the underside of the boat! No hull nor keel can withstand them!"
        public const val FETID_WARNING: String = "Without an inoculation station, the acrid environment will soon start to infect you!"
        public const val FETID_INFECTS: String = "Without an inoculation station, the acrid environment infects you with disease!"
        public const val CRYSTAL: String = "The keel is not strong enough to withstand the sharp crystals floating in the water!"
        public const val KELP: String = "The helm is not strong enough to move through the tangled kelp in these waters!"
        public const val ICY_WARNING: String = "Without a brazier's warmth, the icy seas will soon freeze you to your core!"
        public const val ICY_FREEZES: String =
            "Without a brazier's warmth, the icy seas freeze you to your core, locking you in place!"
        public const val ETERNAL_WARNING: String = "You feel the warmth sap from your body. No boat can withstand these waters!"
        public const val ETERNAL_FREEZES: String = "The endless winter freezes you in place. No boat can withstand these waters!"
        public const val SUNBAKED_WARNING: String =
            "The heat of the sunbaked seas builds around you. You will soon start to die of thirst!"
        public const val SUNBAKED_THIRST: String = "You feel yourself dying of thirst due to the heat of the sunbaked seas!"
        public const val PROFANE: String = "No boat can withstand these profane waters!"
        public const val SCALDING: String = "The scalding seas sear your flesh. No boat can withstand these waters!"
    }
}
