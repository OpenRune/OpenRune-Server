package org.rsmod.game.worldentity

import org.rsmod.map.CoordGrid

/**
 * The world entities in the game, by index. An index freed by a removed entity is handed out again
 * only after every other free index has been, so that observers never see a new entity take an
 * index in the same cycle its old one left.
 */
public class WorldEntityList(public val capacity: Int = DEFAULT_CAPACITY) : Iterable<WorldEntity> {
    private val entries = arrayOfNulls<WorldEntity>(capacity + 1)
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
        return true
    }

    public fun remove(entity: WorldEntity) {
        val index = entity.index
        if (index == WorldEntity.INVALID_INDEX || entries[index] !== entity) {
            return
        }
        entries[index] = null
        entity.index = WorldEntity.INVALID_INDEX
        count--
    }

    /** The entity whose deck holds [coords], if any. */
    public fun findByDeck(coords: CoordGrid): WorldEntity? {
        for (entity in this) {
            if (entity.containsDeck(coords)) {
                return entity
            }
        }
        return null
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
