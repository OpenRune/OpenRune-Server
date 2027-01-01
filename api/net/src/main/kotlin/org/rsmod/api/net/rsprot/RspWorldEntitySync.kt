package org.rsmod.api.net.rsprot

import net.rsprot.protocol.game.outgoing.info.worldentityinfo.WorldEntityAvatar
import net.rsprot.protocol.game.outgoing.info.worldentityinfo.WorldEntityAvatarFactory
import org.rsmod.game.worldentity.WorldEntity
import org.rsmod.game.worldentity.WorldEntityList

/** Keeps a protocol avatar for every world entity, in step with its position and facing. */
class RspWorldEntitySync(
    private val factory: WorldEntityAvatarFactory,
    private val entities: WorldEntityList,
) {
    private val avatars = HashMap<Int, Entry>()

    fun sync() {
        val iterator = avatars.entries.iterator()
        while (iterator.hasNext()) {
            val (index, entry) = iterator.next()
            if (entities[index] !== entry.entity) {
                factory.release(entry.avatar)
                iterator.remove()
            }
        }
        for (entity in entities) {
            val entry = avatars[entity.index]
            if (entry == null) {
                avatars[entity.index] = Entry(entity, alloc(entity))
            } else {
                entry.avatar.updateCoord(entity.level, entity.fineX, entity.fineZ, entity.teleported)
                entry.avatar.updateAngle(entity.angle)
            }
            entity.teleported = false
        }
    }

    private fun alloc(entity: WorldEntity): WorldEntityAvatar {
        val baseZoneX = entity.deckSouthWest.x shr 3
        val baseZoneZ = entity.deckSouthWest.z shr 3
        return factory.alloc(
            index = entity.index,
            id = entity.type,
            ownerIndex = entity.ownerSlot,
            sizeX = entity.zoneWidth,
            sizeZ = entity.zoneLength,
            southWestZoneX = baseZoneX,
            southWestZoneZ = baseZoneZ,
            minLevel = 0,
            maxLevel = MAX_LEVEL,
            fineX = entity.fineX,
            fineZ = entity.fineZ,
            projectedLevel = entity.level,
            activeLevel = entity.deckLevel,
            angle = entity.angle,
        )
    }

    private data class Entry(val entity: WorldEntity, val avatar: WorldEntityAvatar)

    private companion object {
        private const val MAX_LEVEL = 3
    }
}
