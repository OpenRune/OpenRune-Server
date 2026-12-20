package org.rsmod.api.net.rsprot

import net.rsprot.protocol.api.Session
import net.rsprot.protocol.game.outgoing.info.Infos
import net.rsprot.protocol.game.outgoing.info.npcinfo.NpcInfoPacket
import net.rsprot.protocol.game.outgoing.info.util.BuildArea
import net.rsprot.protocol.game.outgoing.info.util.PacketResult
import net.rsprot.protocol.game.outgoing.info.util.getOrThrow
import net.rsprot.protocol.game.outgoing.info.util.isEmpty
import net.rsprot.protocol.game.outgoing.info.util.safeReleaseOrThrow
import net.rsprot.protocol.game.outgoing.map.RebuildLoginV2
import net.rsprot.protocol.game.outgoing.map.RebuildNormalV3
import net.rsprot.protocol.game.outgoing.map.RebuildRegionV2
import net.rsprot.protocol.game.outgoing.map.RebuildWorldEntityV2
import net.rsprot.protocol.game.outgoing.map.util.RebuildRegionZone
import net.rsprot.protocol.game.outgoing.map.util.ReferenceZone
import net.rsprot.protocol.game.outgoing.zone.header.UpdateZoneFullFollowsV2
import net.rsprot.protocol.game.outgoing.zone.header.UpdateZonePartialFollowsV2
import net.rsprot.protocol.game.outgoing.zone.payload.LocAnim
import net.rsprot.protocol.game.outgoing.zone.payload.LocDel
import net.rsprot.protocol.game.outgoing.zone.payload.MapAnim
import net.rsprot.protocol.message.OutgoingGameMessage
import org.rsmod.api.player.output.locAddChangePacket
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.game.client.ClientCycle
import org.rsmod.game.entity.Player
import org.rsmod.game.region.Region
import org.rsmod.game.region.zone.RegionZoneCopy
import org.rsmod.game.worldentity.DeckEvent
import org.rsmod.game.worldentity.DeckLoc
import org.rsmod.game.worldentity.DeckLocChange
import org.rsmod.game.worldentity.WorldEntity
import org.rsmod.game.worldentity.WorldEntityList
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

class RspCycle(
    private val session: Session<Player>,
    private val infos: Infos,
    private val regions: RegionRegistry,
    private val worldEntities: WorldEntityList = WorldEntityList(),
) : ClientCycle {
    private val avatar = RspAvatarSync(infos)

    private var knownBuildArea: CoordGrid = CoordGrid.NULL

    /** Set by [forceSceneRebuild]; cleared once [rebuildArea] has acted on it. */
    private var pendingSceneRebuild: Boolean = false

    private var knownRegionUid: Int? = null

    private var cachedRegionZoneProvider: RebuildRegionV2.RebuildRegionZoneProvider? = null

    /** Per world entity shown, how many of its deck loc changes this client has been sent. */
    private val sentDeckChanges = HashMap<Int, Int>()

    /** Per world entity shown, how many of its deck events this client has been sent. */
    private val sentDeckEvents = HashMap<Int, Int>()

    private val playerInfo
        get() = infos.playerInfo

    private val worldArea: Int
        get() = -1

    fun init(player: Player) {
        avatar.updateCoords(player)
        player.queueRebuildLogin()
    }

    override fun forceSceneRebuild() {
        // A flag, not a cleared `knownBuildArea`: `NULL` there means "login rebuild already sent".
        pendingSceneRebuild = true
        knownRegionUid = null
        cachedRegionZoneProvider = null
    }

    private fun Player.queueRebuildLogin() {
        val rebuild = RebuildLoginV2(x shr 3, z shr 3, worldArea, playerInfo)
        session.queue(rebuild)
    }

    override fun update(player: Player) {
        avatar.updateMovement(player)
        player.rebuildArea()
        avatar.updateExtendedInfo(player)
    }

    override fun flush(player: Player) {
        val infoPackets = infos.getPackets()
        val rootPackets = infoPackets.rootWorldInfoPackets

        session.queue(rootPackets.activeWorld)
        session.queue(rootPackets.npcUpdateOrigin)
        session.queuePacketResult(rootPackets.worldEntityInfo)
        session.queuePacketResult(rootPackets.playerInfo)
        session.queueNpcInfoPacket(rootPackets.npcInfo)

        for (world in infoPackets.activeWorlds) {
            session.queue(world.activeWorld)
            val entity = worldEntities[world.worldId]
            if (world.added) {
                entity?.let(::rebuildWorldEntity)
            } else if (entity != null) {
                sendDeckChanges(entity)
            }
            session.queue(world.npcUpdateOrigin)
            session.queueNpcInfoPacket(world.npcInfo)
            if (world.added) {
                entity?.let(::sendDeckZones)
            }
        }

        session.queue(rootPackets.activeWorld)
    }

    override fun release() {
        val infoPackets = infos.getPackets()
        val rootPackets = infoPackets.rootWorldInfoPackets

        releasePacketResult(rootPackets.worldEntityInfo)
        releasePacketResult(rootPackets.playerInfo)
        releaseNpcInfoPacket(rootPackets.npcInfo)
        for (world in infoPackets.activeWorlds) {
            releaseNpcInfoPacket(world.npcInfo)
        }
    }

    private fun <T : OutgoingGameMessage> Session<Player>.queuePacketResult(
        result: PacketResult<T>
    ) {
        queue(result.getOrThrow())
    }

    private fun Session<Player>.queueNpcInfoPacket(result: PacketResult<NpcInfoPacket>) {
        if (result.isEmpty()) {
            result.safeReleaseOrThrow()
            return
        }
        queuePacketResult(result)
    }

    private fun <T : OutgoingGameMessage> releasePacketResult(result: PacketResult<T>) {
        result.getOrThrow().safeRelease()
    }

    private fun releaseNpcInfoPacket(result: PacketResult<NpcInfoPacket>) {
        if (result.isEmpty()) {
            result.safeReleaseOrThrow()
            return
        }
        result.getOrThrow().safeRelease()
    }

    private fun Player.rebuildArea() {
        val staleBuildArea = pendingSceneRebuild || knownBuildArea != buildArea
        val recalcBuildArea = staleBuildArea && buildArea != CoordGrid.NULL
        if (recalcBuildArea) {
            val zone = ZoneKey.from(buildArea)
            val area = BuildArea(zone.x, zone.z)
            infos.updateRootBuildArea(area)
        }

        val forceRegionRebuild =
            regionRebuildPending && regionUid != null && knownBuildArea != CoordGrid.NULL
        if (forceRegionRebuild) {
            knownRegionUid = null
            cachedRegionZoneProvider = null
        }

        if (!recalcBuildArea && !forceRegionRebuild) {
            return
        }
        pendingSceneRebuild = false

        // Skip log-in rebuild as RebuildLogin is already sent, unless a login script moved the
        // player into a region: the client then needs the region's rebuild on the same tick.
        if (knownBuildArea == CoordGrid.NULL) {
            knownBuildArea = buildArea
            if (regionUid == null) {
                return
            }
        }

        if (regionUid == null) {
            val root = rootCoords
            val rebuild = RebuildNormalV3(root.x shr 3, root.z shr 3, worldArea)
            knownBuildArea = buildArea
            knownRegionUid = null
            cachedRegionZoneProvider = null
            session.queue(rebuild)
            return
        }

        val region = regions[coords]

        // The player's region uid should be reassigned every cycle before calling this function,
        // as such we should expect the region to always be valid at this point.
        checkNotNull(region) { "Unexpected invalid region: uid=$regionUid, coords=$coords" }

        // TODO: When implementing `net` module properly, figure out what the best way would be to
        //  "invalidate" the `cachedRebuildRegion` if the region is somehow altered. This can
        //  happen in regions such as the Gauntlet. (If we decide to keep this as a cached value
        //  as opposed to reconstructing it every time)
        if (regionUid != knownRegionUid) {
            cachedRegionZoneProvider = createRegionZoneProvider(region)
            knownRegionUid = regionUid
        }

        val zoneProvider = cachedRegionZoneProvider ?: createRegionZoneProvider(region)
        val rebuild = RebuildRegionV2(x shr 3, z shr 3, true, zoneProvider)
        knownBuildArea = buildArea
        cachedRegionZoneProvider = zoneProvider
        session.queue(rebuild)
    }

    /** Builds the deck scene of a world entity freshly added to the player's view. */
    private fun rebuildWorldEntity(entity: WorldEntity) {
        val base = entity.deckSouthWest
        val baseZone = ZoneKey.from(base)
        val provider =
            RebuildWorldEntityV2.RebuildWorldEntityZoneProvider { zoneX, zoneZ, level ->
                val relative = ZoneKey(zoneX - baseZone.x, zoneZ - baseZone.z, level)
                entity.templateZones[relative]?.let { normal ->
                    RebuildRegionZone(
                        zoneX = normal.x,
                        zoneZ = normal.z,
                        level = normal.level,
                        rotation = 0,
                    )
                }
            }
        val rebuild =
            RebuildWorldEntityV2(base.x, base.z, entity.zoneWidth, entity.zoneLength, provider)
        session.queue(rebuild)
    }

    /**
     * Resets every zone of a deck, empty ones too, and sends the locs on each. Live sends these
     * after the deck's npc info on the tick the deck is built.
     */
    private fun sendDeckZones(entity: WorldEntity) {
        val byZone = entity.deckLocs.groupBy { ZoneKey(it.x shr 3, it.z shr 3, it.level) }
        for (zone in entity.deckZones()) {
            session.queue(UpdateZoneFullFollowsV2(zone.x * ZONE_LENGTH, zone.z * ZONE_LENGTH, zone.level))
            for (loc in byZone[zone].orEmpty()) {
                session.queue(loc.addPacket())
            }
        }
        sentDeckChanges[entity.index] = entity.deckChangeCount
        sentDeckEvents[entity.index] = entity.deckEventCount
    }

    /** Sends a deck already built the locs added to it or taken off it since. */
    private fun sendDeckChanges(entity: WorldEntity) {
        sendDeckLocChanges(entity)
        sendDeckEvents(entity)
    }

    /** Sends a deck already built the animations shown on it since. */
    private fun sendDeckEvents(entity: WorldEntity) {
        val sent = sentDeckEvents[entity.index] ?: entity.deckEventCount
        if (sent >= entity.deckEventCount) {
            sentDeckEvents[entity.index] = entity.deckEventCount
            return
        }
        for (event in entity.deckEventsFrom(sent)) {
            val (x, z, level) =
                when (event) {
                    is DeckEvent.LocAnim -> Triple(event.loc.x, event.loc.z, event.loc.level)
                    is DeckEvent.MapAnim -> Triple(event.x, event.z, event.level)
                }
            session.queue(UpdateZonePartialFollowsV2((x shr 3) * ZONE_LENGTH, (z shr 3) * ZONE_LENGTH, level))
            when (event) {
                is DeckEvent.LocAnim ->
                    session.queue(LocAnim(event.seq, x and 7, z and 7, event.loc.shape, event.loc.angle))
                is DeckEvent.MapAnim ->
                    session.queue(MapAnim(event.spotanim, event.delay, event.height, x and 7, z and 7))
            }
        }
        sentDeckEvents[entity.index] = entity.deckEventCount
    }

    private fun sendDeckLocChanges(entity: WorldEntity) {
        val sent = sentDeckChanges[entity.index] ?: 0
        if (sent >= entity.deckChangeCount) {
            return
        }
        val changes = entity.deckChangesFrom(sent)
        if (changes == null) {
            sendDeckZones(entity)
            return
        }
        for (change in changes) {
            val loc =
                when (change) {
                    is DeckLocChange.Add -> change.loc
                    is DeckLocChange.Remove -> change.loc
                }
            val zoneX = (loc.x shr 3) * ZONE_LENGTH
            val zoneZ = (loc.z shr 3) * ZONE_LENGTH
            session.queue(UpdateZonePartialFollowsV2(zoneX, zoneZ, loc.level))
            when (change) {
                is DeckLocChange.Add -> session.queue(loc.addPacket())
                is DeckLocChange.Remove ->
                    session.queue(LocDel(loc.x and 7, loc.z and 7, loc.shape, loc.angle))
            }
        }
        sentDeckChanges[entity.index] = entity.deckChangeCount
    }

    private fun DeckLoc.addPacket() =
        locAddChangePacket(CoordGrid(x, z, level), id, shape, angle, opFlags.toByte())

    private fun createRegionZoneProvider(region: Region): RebuildRegionV2.RebuildRegionZoneProvider {
        val regionZones = region.toZoneList()
        val rebuildZones = regionZones.associateWith { zone ->
            val copyZone = regions[zone]
            if (copyZone == RegionZoneCopy.NULL) {
                return@associateWith null
            }
            ReferenceZone(copyZone.packed)
        }
        val zoneProvider = RebuildRegionV2.RebuildRegionZoneProvider { zoneX, zoneZ, level ->
            rebuildZones[ZoneKey(zoneX, zoneZ, level)]?.let { ref ->
                RebuildRegionZone(zoneX = ref.zoneX, zoneZ = ref.zoneZ, level = ref.level, rotation = ref.rotation)
            }
        }
        return zoneProvider
    }
}

private const val ZONE_LENGTH = 8
