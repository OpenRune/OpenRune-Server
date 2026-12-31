package org.rsmod.content.skills.sailing.barracuda

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.content.skills.sailing.BoatMovement
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.region.Region
import org.rsmod.game.worldentity.WorldEntity
import org.rsmod.game.worldentity.WorldEntityList
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

/** A Barracuda boat on its course: its deck, its world entity and the NPCs standing on it. */
public class StaticShip(
    public val spec: StaticShipSpec,
    public val region: Region,
    public val entity: WorldEntity,
    public val npcs: List<Npc>,
    /** The root tiles this ship blocked, packed by [BoatMovement.pack]; open again when it goes. */
    public val blockedTiles: List<Int> = emptyList(),
) {
    public fun deck(x: Int, z: Int): CoordGrid = region.southWest.translate(x, z)

    /** The root tile under the loc players use on it (the ship's centre when it has none). */
    public val locRoot: CoordGrid
        get() = spec.locTile?.let { entity.deckToRoot(deck(it.x, it.z)) } ?: root

    /** The root tile under the ship's centre. */
    public val root: CoordGrid
        get() = entity.coords
}

/**
 * and the supply boats lie out on the course, each with a rat aboard. They're public world
 * entities of type 10 that nobody boards, built from their own template zones, which hold the
 * hull, sails and crates the client draws. The one loc players use from their own boat (the rum
 * crates) is put on the deck here, as the map's deck locs aren't loaded on level 0.
 */
@Singleton
public class BarracudaShips
@Inject
constructor(
    private val regionRepo: RegionRepository,
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val worldEntities: WorldEntityList,
    private val collision: CollisionFlagMap,
) {
    private val ships = LinkedHashMap<String, StaticShip>()

    public val all: Collection<StaticShip>
        get() = ships.values

    public fun ship(key: String): StaticShip? = ships[key]

    /** The ship [entity] is, if it's one of ours. */
    public fun shipOf(entity: WorldEntity?): StaticShip? = entity?.let { e -> ships.values.firstOrNull { it.entity === e } }

    public fun spawnAll() {
        for (spec in TrialCourses.all.flatMap { it.ships }) {
            if (spec.key !in ships) {
                spawn(spec)?.let { ships[spec.key] = it }
            }
        }
    }

    private fun spawn(spec: StaticShipSpec): StaticShip? {
        val template = RegionTemplate.create { this[0, 0, 0] = ZoneKey(spec.templateZoneX, spec.templateZoneZ, 0) }
        val region = regionRepo.addWorldEntity(template) ?: return null
        val templateZones = HashMap<ZoneKey, ZoneKey>()
        for (level in 0..3) {
            templateZones[ZoneKey(0, 0, level)] = ZoneKey(spec.templateZoneX, spec.templateZoneZ, level)
        }
        val entity =
            WorldEntity(
                type = TemporTantrum.SHIP_CONFIG,
                ownerSlot = NO_OWNER,
                deckSouthWest = region.southWest,
                zoneWidth = 1,
                zoneLength = 1,
                deckCentreX = TemporTantrum.SHIP_DECK_CENTRE,
                deckCentreZ = TemporTantrum.SHIP_DECK_CENTRE,
                templateZones = templateZones,
                fineX = spec.placement.fineX,
                fineZ = spec.placement.fineZ,
                level = spec.placement.level,
                angle = spec.placement.angle,
                deckLevel = TemporTantrum.SHIP_DECK_LEVEL,
            )
        if (!worldEntities.add(entity)) {
            regionRepo.removeWorldEntity(region)
            return null
        }
        val loc = spec.loc
        val locTile = spec.locTile
        if (loc != null && locTile != null) {
            locRepo.add(region.southWest.translate(locTile.x, locTile.z), loc, Int.MAX_VALUE, LocAngle[0], LocShape[CENTREPIECE])
        }
        val npcs =
            spec.npcs.mapNotNull { (name, tile) ->
                val type = ServerCacheManager.getNpc(name.asRSCM(RSCMType.NPC)) ?: return@mapNotNull null
                val npc = Npc(type, region.southWest.translate(tile.x, tile.z))
                npc.mode = NpcMode.None
                npc.scriptedMovement = true
                npc.movementLocked = name !in PACING_CREW
                npcRepo.add(npc, Int.MAX_VALUE)
                npc
            }
        return StaticShip(spec, region, entity, npcs, blockHull(spec))
    }

    /** Takes a ship off the course: its NPCs, its loc, its world entity and the water it blocked. */
    public fun despawn(key: String) {
        val ship = ships.remove(key) ?: return
        for (npc in ship.npcs) {
            if (npc.isSlotAssigned) npcRepo.del(npc, Int.MAX_VALUE)
        }
        ship.spec.locTile?.let { tile ->
            locRepo.findExact(ship.deck(tile.x, tile.z), LocShape[CENTREPIECE])?.let { locRepo.del(it, Int.MAX_VALUE) }
        }
        val level = ship.spec.placement.level
        for (tile in ship.blockedTiles) {
            collision.remove(BoatMovement.unpackX(tile), BoatMovement.unpackZ(tile), level, CollisionFlag.BLOCK_WALK)
        }
        worldEntities.remove(ship.entity)
        regionRepo.removeWorldEntity(ship.region)
    }

    /**
     * Blocks the water under the ship's hull, as players' boats only sail open water. Tiles the map
     * already blocks are left out, so taking the ship away never opens them.
     */
    private fun blockHull(spec: StaticShipSpec): List<Int> {
        val placement = spec.placement
        val blocked = ArrayList<Int>()
        for (tile in BoatMovement.hullTiles(spec.hull, placement.fineX, placement.fineZ, placement.angle)) {
            val x = BoatMovement.unpackX(tile)
            val z = BoatMovement.unpackZ(tile)
            if (collision[x, z, placement.level] and CollisionFlag.BLOCK_WALK != 0) {
                continue
            }
            collision.add(x, z, placement.level, CollisionFlag.BLOCK_WALK)
            blocked += tile
        }
        return blocked
    }

    private companion object {
        /** Nobody owns them: everyone sees the same boat. */
        const val NO_OWNER = -1
        const val CENTREPIECE = 10

        /** Crew a script walks about the deck (Ros); everyone else stands still on their tile. */
        val PACING_CREW = setOf(JubblyJive.ROS_PARENT)
    }
}
