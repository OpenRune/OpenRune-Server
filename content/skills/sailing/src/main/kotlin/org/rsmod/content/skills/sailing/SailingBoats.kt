package org.rsmod.content.skills.sailing

import dev.openrune.map.MapSingletons
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.content.skills.sailing.crew.CrewMember
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.region.Region
import org.rsmod.game.worldentity.DeckLoc
import org.rsmod.game.worldentity.WorldEntity
import org.rsmod.game.worldentity.WorldEntityList
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

/** A boat at sea or at a dock with someone aboard: its deck, its world entity and its motion. */
public class Boat(
    public val owner: Player,
    public val slot: Int,
    public val type: BoatType,
    public val region: Region,
    public val entity: WorldEntity,
    public val motion: BoatMotion,
) {
    /** The port the boat is moored at, or null while it is at sea. */
    public var dockedAt: SailingPort? = null

    /** The player steering from the helm. */
    public var helmPlayer: Player? = null

    /** Shown in the shipyard for its owner to customise: it never moves. */
    public var inShipyard: Boolean = false

    /** Where the owner goes if they log out while the boat is shown in the shipyard. */
    public var shipyardReturn: CoordGrid? = null

    /** The wind on the sails: its gusts and a trim's burst of speed. */
    public val wind: BoatWind = BoatWind()

    /** Ticks the helmsman has been at the helm, for the helm's loop. */
    public var helmTicks: Int = 0

    /** The sails' state they come to rest in next tick, once they've moved to it. */
    public var sailsSettle: String? = null

    /** The crew aboard, by slot. */
    public val crew: MutableList<CrewMember> = ArrayList()

    /** Every crewmate who has sailed this trip: they count as aboard until it ends (rsprox). */
    public val crewSailed: MutableSet<Int> = HashSet()

    public val deckBase: CoordGrid
        get() = region.southWest

    public fun deck(tile: DeckTile): CoordGrid = deckBase.translate(tile.x, tile.z)

    /** The root tile under [tile], given where the boat is and how it faces. */
    public fun rootOf(tile: DeckTile): CoordGrid = entity.deckToRoot(deck(tile))

    /** Copies the motion onto the world entity, which observers' clients follow. */
    internal fun syncEntity() {
        entity.moveTo(motion.fineX, motion.fineZ, motion.angle)
    }
}

/**
 * `Trim.Helm.js`): when the next gust comes, when a waiting gust dies down, and when a trim's
 * burst of speed ends.
 */
public class BoatWind {
    public var started: Boolean = false
    public var clock: Int = 0
    public var nextGust: Int = 0
    public var gustStarted: Int = 0
    public var gustEnds: Int? = null
    public var boostEnds: Int? = null
    public var trimmedAt: Int = 0

    /** The burst came from a wind mote rather than a trim, so the helm plays no trim loop. */
    public var released: Boolean = false

    /** A gust is waiting to be caught. */
    public val gusting: Boolean
        get() = gustEnds != null

    /** The sails are trimmed: a burst of speed is on. */
    public val trimmed: Boolean
        get() = boostEnds != null
}

/**
 * Spawns, moves and removes players' boats. Each boat is a world entity whose deck is a world
 * entity region built from the boat type's template zones: walkable deck tiles are open, the rest
 * are blocked, and the deck's interactive locs (helm, sails) are spawned on deck level 0.
 */
@Singleton
public class SailingBoats
@Inject
constructor(
    private val regionRepo: RegionRepository,
    private val locRepo: LocRepository,
    private val collision: CollisionFlagMap,
    private val worldEntities: WorldEntityList,
) {
    private val boats = LinkedHashMap<Player, Boat>()

    /** Whether a hull may cover a root tile: open water on level 0 with nothing on it. */
    public var sailable: SailableCheck = SailableCheck { x, z, level ->
        level == 0 &&
            MapSingletons.water.isWater(x, z) &&
            collision[x, z, 0] and (CollisionFlag.BLOCK_WALK or CollisionFlag.LOC) == 0
    }

    public val all: Collection<Boat>
        get() = boats.values

    public fun boatOf(owner: Player): Boat? = boats[owner]

    /** The boat whose deck [player] stands on, theirs or not. */
    public fun boatAboard(player: Player): Boat? {
        val entity = player.worldEntity ?: return null
        return boats.values.firstOrNull { it.entity === entity }
    }

    public fun spawn(
        owner: Player,
        slot: Int,
        type: BoatType,
        placement: BoatPlacement,
        facilityLocs: List<BoatLocSpec> = emptyList(),
        ownerOnly: Boolean = false,
        look: BoatLook = BoatParts.baseLook(type),
    ): Boat? {
        val locs = look.locs + facilityLocs
        // A better hull is the same deck in the template zones east of the first: one a tier.
        val templateX = type.templateZoneX + look.hullTier
        check(owner !in boats) { "Player already has a boat out: $owner" }
        val template =
            RegionTemplate.create {
                for (dx in 0 until type.zoneWidth) {
                    for (dz in 0 until type.zoneLength) {
                        this[dx, dz, 0] = ZoneKey(templateX + dx, type.templateZoneZ + dz, 0)
                    }
                }
            }
        val region = regionRepo.addWorldEntity(template) ?: return null
        blockDeck(region.southWest, type)

        val templateZones = HashMap<ZoneKey, ZoneKey>()
        for (level in 0..3) {
            for (dx in 0 until type.zoneWidth) {
                for (dz in 0 until type.zoneLength) {
                    val normal = ZoneKey(templateX + dx, type.templateZoneZ + dz, level)
                    templateZones[ZoneKey(dx, dz, level)] = normal
                }
            }
        }
        val deckLocs = locs.map { it.toDeckLoc() }
        val entity =
            WorldEntity(
                type = type.configId,
                ownerSlot = owner.slotId,
                deckSouthWest = region.southWest,
                zoneWidth = type.zoneWidth,
                zoneLength = type.zoneLength,
                deckCentreX = type.deckCentreX,
                deckCentreZ = type.deckCentreZ,
                templateZones = templateZones,
                fineX = placement.fineX,
                fineZ = placement.fineZ,
                level = placement.level,
                angle = placement.angle,
                deckLevel = type.deckLevel,
                deckLocs = deckLocs,
                ownerOnly = ownerOnly,
            )
        if (!worldEntities.add(entity)) {
            regionRepo.removeWorldEntity(region)
            return null
        }
        for (loc in locs.filter { it.interactive }) {
            val coords = region.southWest.translate(loc.x, loc.z)
            locRepo.add(coords, loc.loc, Int.MAX_VALUE, LocAngle[loc.angle], LocShape[loc.shape])
        }
        val motion =
            BoatMotion(
                hull = type.hull,
                fineX = placement.fineX,
                fineZ = placement.fineZ,
                level = placement.level,
                angle = placement.angle,
                baseSpeed = look.stats.baseSpeed,
                acceleration = look.stats.acceleration,
                speedCap = look.stats.speedCap.takeIf { it > 0 } ?: BoatMotion.NO_CAP,
            )
        val boat = Boat(owner, slot, type, region, entity, motion)
        boats[owner] = boat
        return boat
    }

    public fun despawn(boat: Boat) {
        boats.remove(boat.owner)
        worldEntities.remove(boat.entity)
        regionRepo.removeWorldEntity(boat.region)
    }

    /** Moves every boat a tick; returns the boats that moved or turned. */
    public fun tick(): List<Pair<Boat, BoatStep>> {
        val steps = ArrayList<Pair<Boat, BoatStep>>()
        for (boat in boats.values) {
            boat.sailsSettle?.let { state ->
                boat.sailsSettle = null
                BoatDeck.playSails(boat, state)
            }
            if (boat.dockedAt != null || boat.inShipyard) {
                continue
            }
            val step = BoatMovement.tick(boat.motion, sailable)
            if (step.moved || step.turned) {
                boat.syncEntity()
            }
            steps += boat to step
        }
        return steps
    }

    /** Puts a docked boat back at [placement] at once, as when it moors at a port. */
    public fun moor(boat: Boat, placement: BoatPlacement) {
        boat.motion.fineX = placement.fineX
        boat.motion.fineZ = placement.fineZ
        boat.motion.angle = placement.angle
        boat.motion.heading = placement.angle
        boat.motion.velocity = 0
        boat.motion.moveMode = BoatMoveMode.Stopped
        boat.entity.teleport(placement.fineX, placement.fineZ, placement.level, placement.angle)
    }

    /** Sends a boat to [placement] at once, keeping its sails and speed (a Gwenith Glide portal). */
    public fun teleport(boat: Boat, placement: BoatPlacement) {
        boat.motion.fineX = placement.fineX
        boat.motion.fineZ = placement.fineZ
        boat.motion.angle = placement.angle
        boat.motion.heading = placement.angle
        boat.entity.teleport(placement.fineX, placement.fineZ, placement.level, placement.angle)
    }

    /**
     * Puts [spec] on a deck tile in place of whatever stood on its ground layer there (or just
     * clears it with null): for the client, and the interactive copy everyone aboard clicks.
     */
    public fun setDeckLoc(boat: Boat, x: Int, z: Int, level: Int, spec: BoatLocSpec?) {
        boat.entity.removeDeckLoc(x, z, level, GROUND_LAYER)
        val coords = boat.deckBase.translate(x, z)
        for (loc in locRepo.findAll(coords).toList()) {
            if (loc.layer == GROUND_LAYER) {
                locRepo.del(loc, Int.MAX_VALUE)
            }
        }
        if (spec == null) {
            return
        }
        boat.entity.setDeckLoc(spec.toDeckLoc())
        if (spec.interactive) {
            locRepo.add(coords, spec.loc, Int.MAX_VALUE, LocAngle[spec.angle], LocShape[spec.shape])
        }
    }

    private fun blockDeck(southWest: CoordGrid, type: BoatType) {
        for (x in 0 until type.zoneWidth * ZONE_LENGTH) {
            for (z in 0 until type.zoneLength * ZONE_LENGTH) {
                val flags = if (type.isWalkable(x, z)) 0 else CollisionFlag.BLOCK_WALK
                collision[southWest.x + x, southWest.z + z, 0] = flags
            }
        }
    }

    private companion object {
        private const val ZONE_LENGTH = 8
        private const val GROUND_LAYER = 2
    }
}

private fun String.locId(): Int = asRSCM(RSCMType.LOC)

private fun BoatLocSpec.toDeckLoc(): DeckLoc = DeckLoc(loc.locId(), x, z, level, shape, angle, opFlags)
