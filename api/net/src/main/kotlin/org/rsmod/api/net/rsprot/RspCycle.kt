package org.rsmod.api.net.rsprot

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
import net.rsprot.protocol.message.OutgoingGameMessage
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.game.client.ClientCycle
import org.rsmod.game.entity.Player
import org.rsmod.game.region.Region
import org.rsmod.game.region.zone.RegionZoneCopy
import org.rsmod.game.worldentity.WorldEntity
import org.rsmod.game.worldentity.WorldEntityList
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

class RspCycle(
    private val client: RspClient,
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

    private val decks = DeckSync(client::write)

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
        client.write(rebuild)
    }

    override fun update(player: Player) {
        avatar.updateMovement(player)
        player.rebuildArea()
        avatar.updateExtendedInfo(player)
    }

    override fun flush(player: Player) {
        val infoPackets = infos.getPackets()
        val rootPackets = infoPackets.rootWorldInfoPackets

        client.write(rootPackets.activeWorld)
        client.write(rootPackets.npcUpdateOrigin)
        client.queuePacketResult(rootPackets.worldEntityInfo)
        client.queuePacketResult(rootPackets.playerInfo)
        client.queueNpcInfoPacket(rootPackets.npcInfo)

        decks.flush(
            removed = infoPackets.removedWorldIndices,
            worlds = infoPackets.activeWorlds,
            entityOf = { worldEntities[it.worldId] },
            isAdded = { it.added },
            activate = { client.write(it.activeWorld) },
            rebuild = { world, entity ->
                client.write(world.npcUpdateOrigin)
                rebuildWorldEntity(entity)
                client.queueNpcInfoPacket(world.npcInfo)
            },
            refresh = { world ->
                client.write(world.npcUpdateOrigin)
                client.queueNpcInfoPacket(world.npcInfo)
            },
        )

        client.write(rootPackets.activeWorld)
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

    private fun <T : OutgoingGameMessage> RspClient.queuePacketResult(result: PacketResult<T>) {
        write(result.getOrThrow())
    }

    private fun RspClient.queueNpcInfoPacket(result: PacketResult<NpcInfoPacket>) {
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

        val scene = sceneBuildArea
        if (scene != null) {
            val zoneProvider = createSceneZoneProvider(scene.zones)
            val rebuild =
                RebuildRegionV2(scene.center.x, scene.center.z, scene.reload, zoneProvider)
            knownBuildArea = buildArea
            knownRegionUid = regionUid
            cachedRegionZoneProvider = null
            client.write(rebuild)
            return
        }

        if (regionUid == null) {
            val root = rootCoords
            val rebuild = RebuildNormalV3(root.x shr 3, root.z shr 3, worldArea)
            knownBuildArea = buildArea
            knownRegionUid = null
            cachedRegionZoneProvider = null
            client.write(rebuild)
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
        client.write(rebuild)
    }

    private fun createSceneZoneProvider(
        zones: Map<ZoneKey, RegionZoneCopy>,
    ): RebuildRegionV2.RebuildRegionZoneProvider {
        val references =
            zones.mapValues { (_, copyZone) ->
                val reference = ReferenceZone(copyZone.packed)
                RebuildRegionZone(
                    zoneX = reference.zoneX,
                    zoneZ = reference.zoneZ,
                    level = reference.level,
                    rotation = reference.rotation,
                )
            }
        return RebuildRegionV2.RebuildRegionZoneProvider { zoneX, zoneZ, level ->
            references[ZoneKey(zoneX, zoneZ, level)]
        }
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
        client.write(rebuild)
    }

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
