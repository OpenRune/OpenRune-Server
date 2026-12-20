package org.rsmod.game.worldentity

import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

/**
 * The world entities in the game, by index. An index freed by a removed entity is handed out again
 * only after every other free index has been, so that observers never see a new entity take an
 * index in the same cycle its old one left.
 */
public class WorldEntityList(public val capacity: Int = DEFAULT_CAPACITY) : Iterable<WorldEntity> {
    private val entries = arrayOfNulls<WorldEntity>(capacity + 1)
    private val byDeckZone = HashMap<ZoneKey, WorldEntity>()
    private var lastIndex = capacity
    private var count = 0

    public val size: Int
        get() = count

    public operator fun get(index: Int): WorldEntity? = entries.getOrNull(index)

    public fun add(entity: WorldEntity): Boolean {
        check(entity.index == WorldEntity.INVALID_INDEX) { "Entity already added: $entity" }
        val index = nextFreeIndex() ?: return false
        entries[index] = entity
        entity.index = index
        lastIndex = index
        count++
        indexDeckZones(entity, add = true)
        return true
    }

    public fun remove(entity: WorldEntity) {
        val index = entity.index
        if (index == WorldEntity.INVALID_INDEX || entries[index] !== entity) {
            return
        }
        indexDeckZones(entity, add = false)
        entries[index] = null
        entity.index = WorldEntity.INVALID_INDEX
        count--
    }

    /** The entity whose deck holds [coords], if any. */
    public fun findByDeck(coords: CoordGrid): WorldEntity? {
        val entity = byDeckZone[ZoneKey(coords.x shr 3, coords.z shr 3, 0)] ?: return null
        return if (entity.containsDeck(coords)) entity else null
    }

    private fun indexDeckZones(entity: WorldEntity, add: Boolean) {
        val baseX = entity.deckSouthWest.x shr 3
        val baseZ = entity.deckSouthWest.z shr 3
        for (dx in 0 until entity.zoneWidth) {
            for (dz in 0 until entity.zoneLength) {
                val key = ZoneKey(baseX + dx, baseZ + dz, 0)
                if (add) {
                    byDeckZone[key] = entity
                } else if (byDeckZone[key] === entity) {
                    byDeckZone.remove(key)
                }
            }
        }
    }

    private fun nextFreeIndex(): Int? {
        for (step in 1..capacity) {
            val index = ((lastIndex - 1 + step) % capacity) + 1
            if (entries[index] == null) {
                return index
            }
        }
        return null
    }

    override fun iterator(): Iterator<WorldEntity> =
        entries.asSequence().filterNotNull().iterator()

    public companion object {
        public const val DEFAULT_CAPACITY: Int = 4095
    }
}
