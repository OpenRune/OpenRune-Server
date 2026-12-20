package org.rsmod.game.worldentity

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

/**
 * An entity of its own world drawn at a moving position in the root world, such as a boat. Its
 * contents live in a deck: a block of instance zones, built from [templateZones], whose south-west
 * tile is [deckSouthWest]. Anyone aboard stands on deck coords, on level 0.
 *
 * Positions are in fine units (128 a tile) and [angle] goes 0 to 2047, where 0 faces south, 512
 * west, 1024 north and 1536 east.
 */
public class WorldEntity(
    public val type: Int,
    public val ownerSlot: Int,
    public val deckSouthWest: CoordGrid,
    public val zoneWidth: Int,
    public val zoneLength: Int,
    public val deckCentreX: Int,
    public val deckCentreZ: Int,
    public val templateZones: Map<ZoneKey, ZoneKey>,
    fineX: Int,
    fineZ: Int,
    level: Int,
    angle: Int,
    /** The template level the client draws the deck on; deck locs live on level 0 here. */
    public val deckLevel: Int = 0,
    /** Locs sent to clients that build the deck, at the template levels they're drawn on. */
    deckLocs: List<DeckLoc> = emptyList(),
    /** Seen only by its owner, as a boat being customised in the shipyard is. */
    public val ownerOnly: Boolean = false,
) {
    private val locs = LinkedHashMap<DeckLoc.Slot, DeckLoc>().apply { deckLocs.forEach { put(it.slot, it) } }

    private val changes = ArrayDeque<DeckLocChange>()

    /** The deck's locs as they are now, sent whole to a client that builds the deck. */
    public val deckLocs: Collection<DeckLoc>
        get() = locs.values

    /** How many deck loc changes have been made; a client shown the deck is sent the rest. */
    public var deckChangeCount: Int = 0
        private set

    /**
     * The changes made from [from] (a [deckChangeCount] a client was brought up to), or null when
     * some of them are no longer kept and the client has to be sent the whole deck again.
     */
    public fun deckChangesFrom(from: Int): List<DeckLocChange>? {
        val first = deckChangeCount - changes.size
        if (from < first) {
            return null
        }
        return changes.toList().drop(from - first)
    }

    /** Puts [loc] on the deck, in place of any loc on its tile and layer. */
    public fun setDeckLoc(loc: DeckLoc) {
        val old = locs.put(loc.slot, loc)
        if (old == loc) {
            return
        }
        addChange(DeckLocChange.Add(loc))
    }

    /** Takes the loc off a deck tile's [layer], if one is there. */
    public fun removeDeckLoc(x: Int, z: Int, level: Int, layer: Int) {
        val old = locs.remove(DeckLoc.Slot(x, z, level, layer)) ?: return
        addChange(DeckLocChange.Remove(old))
    }

    private fun addChange(change: DeckLocChange) {
        changes.addLast(change)
        deckChangeCount++
        while (changes.size > MAX_DECK_LOC_CHANGES) {
            changes.removeFirst()
        }
    }

    /**
     * Every zone of the deck, relative to [deckSouthWest], on each level it is drawn on: a client
     * that builds the deck resets each one, empty or not.
     */
    public fun deckZones(): List<ZoneKey> {
        val levels = (templateZones.keys.map(ZoneKey::level) + locs.values.map(DeckLoc::level))
        val zones = ArrayList<ZoneKey>()
        for (level in levels.toSortedSet()) {
            for (zoneX in 0 until zoneWidth) {
                for (zoneZ in 0 until zoneLength) {
                    zones += ZoneKey(zoneX, zoneZ, level)
                }
            }
        }
        return zones
    }

    private val events = ArrayDeque<DeckEvent>()

    /** How many deck events have been shown; a client shown the deck is sent the newer ones. */
    public var deckEventCount: Int = 0
        private set

    /** Shows [event] to everyone who sees the deck now. Only the latest few are kept. */
    public fun addDeckEvent(event: DeckEvent) {
        events.addLast(event)
        deckEventCount++
        while (events.size > MAX_DECK_EVENTS) {
            events.removeFirst()
        }
    }

    /** The events shown from [from] (a [deckEventCount] a client was brought up to) that are kept. */
    public fun deckEventsFrom(from: Int): List<DeckEvent> {
        val first = deckEventCount - events.size
        return events.toList().drop(maxOf(0, from - first))
    }

    public var index: Int = INVALID_INDEX
        internal set

    public var fineX: Int = fineX
        private set

    public var fineZ: Int = fineZ
        private set

    public var level: Int = level
        private set

    public var angle: Int = angle and ANGLE_MASK
        private set

    /** Set when the entity jumps to a new position, so observers place it there at once. */
    public var teleported: Boolean = false

    public val coords: CoordGrid
        get() = CoordGrid(fineX shr FINE_SHIFT, fineZ shr FINE_SHIFT, level)

    public val deckWidth: Int
        get() = zoneWidth * ZONE_LENGTH

    public val deckLength: Int
        get() = zoneLength * ZONE_LENGTH

    public fun moveTo(fineX: Int, fineZ: Int, angle: Int = this.angle) {
        this.fineX = fineX
        this.fineZ = fineZ
        this.angle = angle and ANGLE_MASK
    }

    public fun teleport(fineX: Int, fineZ: Int, level: Int = this.level, angle: Int = this.angle) {
        moveTo(fineX, fineZ, angle)
        this.level = level
        this.teleported = true
    }

    public fun containsDeck(coords: CoordGrid): Boolean {
        val dx = coords.x - deckSouthWest.x
        val dz = coords.z - deckSouthWest.z
        return dx in 0 until deckWidth && dz in 0 until deckLength
    }

    /** The root world tile under the centre of the deck tile [deck]. */
    public fun deckToRoot(deck: CoordGrid): CoordGrid {
        val localX = (deck.x - deckSouthWest.x) * FINE_PER_TILE + HALF_TILE - deckCentreX
        val localZ = (deck.z - deckSouthWest.z) * FINE_PER_TILE + HALF_TILE - deckCentreZ
        val radians = angle * Math.PI / 1024.0
        val cos = cos(radians)
        val sin = sin(radians)
        val rootX = fineX + localX * cos + localZ * sin
        val rootZ = fineZ + localZ * cos - localX * sin
        val x = floor(rootX / FINE_PER_TILE).toInt()
        val z = floor(rootZ / FINE_PER_TILE).toInt()
        return CoordGrid(x, z, level)
    }

    override fun toString(): String =
        "WorldEntity(index=$index, type=$type, ownerSlot=$ownerSlot, coords=$coords, " +
            "angle=$angle, deckSouthWest=$deckSouthWest)"

    public companion object {
        public const val INVALID_INDEX: Int = -1
        public const val FINE_PER_TILE: Int = 128
        public const val FINE_SHIFT: Int = 7
        public const val ANGLE_MASK: Int = 2047
        private const val HALF_TILE: Int = 64
        private const val ZONE_LENGTH: Int = 8

        /** Events kept for clients yet to be sent them: far more than a deck shows in a tick. */
        private const val MAX_DECK_EVENTS: Int = 64

        /** Loc changes kept for clients yet to be sent them; one further behind gets the deck again. */
        private const val MAX_DECK_LOC_CHANGES: Int = 256
    }
}
