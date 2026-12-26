package org.rsmod.api.net.rsprot

import net.rsprot.protocol.game.outgoing.zone.header.UpdateZoneFullFollowsV2
import net.rsprot.protocol.game.outgoing.zone.header.UpdateZonePartialFollowsV2
import net.rsprot.protocol.game.outgoing.zone.payload.LocAnim
import net.rsprot.protocol.game.outgoing.zone.payload.LocDel
import net.rsprot.protocol.game.outgoing.zone.payload.MapAnim
import net.rsprot.protocol.message.OutgoingGameMessage
import org.rsmod.api.player.output.locAddChangePacket
import org.rsmod.game.worldentity.DeckEvent
import org.rsmod.game.worldentity.DeckLoc
import org.rsmod.game.worldentity.DeckLocChange
import org.rsmod.game.worldentity.WorldEntity
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

/** One client's view of the decks it has been shown: what it was sent and what it may still hold. */
internal class DeckSync(private val queue: (OutgoingGameMessage) -> Unit) {
    private val sentChanges = HashMap<Int, Int>()
    private val sentEvents = HashMap<Int, Int>()
    private val heldZones = HashMap<Int, MutableSet<ZoneKey>>()

    /** The deck was just built for this client: reset its zones and send its locs. */
    fun built(entity: WorldEntity) {
        heldZones.remove(entity.index)
        sendZones(entity)
        sentEvents[entity.index] = entity.deckEventCount
    }

    /** Sends a deck this client already has the locs and animations it hasn't been sent. */
    fun update(entity: WorldEntity) {
        sendLocChanges(entity)
        sendEvents(entity)
    }

    /**
     * One flush's decks, in live order: indices gone this tick are forgotten first, so a deck
     * that takes a freed index is tracked from its own build. An added world is rebuilt (its
     * npc update origin, deck and npc info, by [rebuild]) and then its zones are reset; any other
     * is sent its deck changes before its npc update origin and npc info ([refresh]).
     */
    fun <W> flush(
        removed: Collection<Int>,
        worlds: Iterable<W>,
        entityOf: (W) -> WorldEntity?,
        isAdded: (W) -> Boolean,
        activate: (W) -> Unit,
        rebuild: (W, WorldEntity) -> Unit,
        refresh: (W) -> Unit,
    ) {
        forget(removed)
        for (world in worlds) {
            activate(world)
            val entity = entityOf(world)
            if (isAdded(world) && entity != null) {
                rebuild(world, entity)
                built(entity)
                continue
            }
            entity?.let(::update)
            refresh(world)
        }
    }

    /** Forgets the decks that left this client's view; one coming back is built afresh. */
    fun forget(indices: Collection<Int>) {
        for (index in indices) {
            sentChanges.remove(index)
            sentEvents.remove(index)
            heldZones.remove(index)
        }
    }

    /**
     * Resets the deck's mapped zones and any zone holding a loc, plus every zone this client may
     * still show an old loc on, and sends the locs on each.
     */
    private fun sendZones(entity: WorldEntity) {
        val byZone = entity.deckLocs.groupBy(::zoneOf)
        val zones = entity.deckZones()
        val held = heldZones[entity.index].orEmpty()
        for (zone in (zones + held).distinct()) {
            queue(UpdateZoneFullFollowsV2(zone.x * ZONE_LENGTH, zone.z * ZONE_LENGTH, zone.level))
            for (loc in byZone[zone].orEmpty()) {
                queue(loc.addPacket())
            }
        }
        heldZones[entity.index] = zones.toMutableSet()
        sentChanges[entity.index] = entity.deckChangeCount
    }

    private fun sendLocChanges(entity: WorldEntity) {
        val sent = sentChanges[entity.index] ?: 0
        if (sent >= entity.deckChangeCount) {
            return
        }
        val changes = entity.deckChangesFrom(sent)
        if (changes == null) {
            sendZones(entity)
            return
        }
        val held = heldZones.getOrPut(entity.index) { HashSet() }
        for (change in changes) {
            val loc =
                when (change) {
                    is DeckLocChange.Add -> change.loc
                    is DeckLocChange.Remove -> change.loc
                }
            val zone = zoneOf(loc)
            queue(UpdateZonePartialFollowsV2(zone.x * ZONE_LENGTH, zone.z * ZONE_LENGTH, zone.level))
            when (change) {
                is DeckLocChange.Add -> {
                    held += zone
                    queue(loc.addPacket())
                }
                is DeckLocChange.Remove -> queue(LocDel(loc.x and 7, loc.z and 7, loc.shape, loc.angle))
            }
        }
        sentChanges[entity.index] = entity.deckChangeCount
    }

    private fun sendEvents(entity: WorldEntity) {
        val sent = sentEvents[entity.index] ?: entity.deckEventCount
        if (sent >= entity.deckEventCount) {
            sentEvents[entity.index] = entity.deckEventCount
            return
        }
        for (event in entity.deckEventsFrom(sent)) {
            val (x, z, level) =
                when (event) {
                    is DeckEvent.LocAnim -> Triple(event.loc.x, event.loc.z, event.loc.level)
                    is DeckEvent.MapAnim -> Triple(event.x, event.z, event.level)
                }
            queue(UpdateZonePartialFollowsV2((x shr 3) * ZONE_LENGTH, (z shr 3) * ZONE_LENGTH, level))
            when (event) {
                is DeckEvent.LocAnim ->
                    queue(LocAnim(event.seq, x and 7, z and 7, event.loc.shape, event.loc.angle))
                is DeckEvent.MapAnim ->
                    queue(MapAnim(event.spotanim, event.delay, event.height, x and 7, z and 7))
            }
        }
        sentEvents[entity.index] = entity.deckEventCount
    }

    private fun zoneOf(loc: DeckLoc): ZoneKey = ZoneKey(loc.x shr 3, loc.z shr 3, loc.level)

    private fun DeckLoc.addPacket() =
        locAddChangePacket(CoordGrid(x, z, level), id, shape, angle, opFlags.toByte())

    private companion object {
        const val ZONE_LENGTH = 8
    }
}
