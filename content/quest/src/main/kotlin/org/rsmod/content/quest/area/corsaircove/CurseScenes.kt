package org.rsmod.content.quest.area.corsaircove

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.cinematic.CameraMode
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.cinematic.MinimapState
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.midiSong
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.map.Direction
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * The private map copies behind the flashbacks and the fight with Ithoi. A player has at most one,
 * nobody else can reach it, and only its owner finishing, leaving or logging out releases it.
 */
class CurseScenes
@Inject
constructor(
    private val regionRepo: RegionRepository,
    private val npcRepo: NpcRepository,
    private val objRepo: ObjRepository,
    private val worldQueues: WorldQueueList,
    private val collision: CollisionFlagMap,
    private val music: MusicPlayer,
) {
    private val sets = HashMap<Long, CurseSet>()

    operator fun get(player: Player): CurseSet? = player.uuid?.let(sets::get)

    fun ofNpc(npc: Npc): CurseSet? = sets.values.firstOrNull { npc in it }

    /** [exit] is where the player ends up if they drop out before the scene puts them back. */
    fun open(player: Player, template: RegionTemplate, exit: CoordGrid): CurseSet? {
        val uuid = player.uuid ?: return null
        close(player)
        val region = regionRepo.add(template) ?: return null
        regionRepo.protect(region)
        val set = CurseSet(player, region, npcRepo, collision)
        sets[uuid] = set
        player.curseReturnTile = exit.packed
        return set
    }

    fun close(player: Player) {
        release(player)
        player.curseReturnTile = 0
    }

    /** Keeps the return tile, so that [restoreLogin] can put the player back on the real map. */
    fun logout(player: Player) {
        release(player)
    }

    private fun release(player: Player) {
        val set = player.uuid?.let(sets::remove) ?: return
        set.strike()
        clearObjs(set.region)
        worldQueues.add(STRAY_AMMO_TICKS) {
            clearObjs(set.region)
            regionRepo.unprotect(set.region)
        }
    }

    private fun clearObjs(region: Region) {
        for (zone in region.toZoneList()) {
            for (obj in objRepo.findAll(zone).toList()) {
                objRepo.del(obj, Int.MAX_VALUE)
            }
        }
    }

    fun closeIfLeft(player: Player) {
        val set = get(player) ?: return
        if (set.entered) {
            close(player)
        }
    }

    fun restoreLogin(player: Player) {
        release(player)
        if (player.curseStage == CurseStage.DRIFTWOOD_BURNING) {
            player.curseStage = CurseStage.ITHOI_CHALLENGED
        }
        val tile = player.curseReturnTile
        if (tile == 0) {
            return
        }
        player.curseReturnTile = 0
        player.coords = CoordGrid(tile)
        lockView(player, locked = false)
        Cinematic.setHideToplevel(player, hide = false)
        VarPlayerIntMapSetter.set(player, "varbit.minimap_state", MinimapState.Normal.varValue)
    }

    /**
     * Runs a cutscene in a copy of [template].
     *
     * @return `false` if there was no room for the copy, in which case nothing has happened.
     */
    suspend fun ProtectedAccess.perform(
        template: RegionTemplate,
        exit: CoordGrid,
        scene: suspend CurseSet.() -> Unit,
    ): Boolean {
        val set = open(player, template, exit) ?: return false
        visit(exit) { set.scene() }
        return true
    }

    /**
     * Runs a cutscene away from [exit]. One that is cut short gives the player their screen back
     * and puts them down on [exit]; without that they would be stuck wherever it had taken them.
     */
    suspend fun ProtectedAccess.visit(exit: CoordGrid, scene: suspend () -> Unit) {
        player.curseReturnTile = exit.packed
        var finished = false
        try {
            scene()
            finished = true
        } finally {
            if (!finished && player.curseReturnTile != 0) {
                bringBack(exit)
                closeFadeOverlayNow()
                player.delay = player.processedMapClock
            }
        }
    }

    /** Ends a cutscene: back on the real map, with the copy released and the screen restored. */
    fun ProtectedAccess.bringBack(tile: CoordGrid) {
        leave(tile)
        player.npcViewDistance = null
        showHud()
    }

    /** Steps out of the copy and lets go of it on one tick, before anyone else can be given it. */
    fun ProtectedAccess.leave(tile: CoordGrid) {
        telejump(tile, TeleportType.Exempt)
        close(player)
    }

    /** Gives the music and screen back even if the player walks away from the last box. */
    suspend fun ProtectedAccess.restoringMusic(scene: suspend () -> Unit) {
        try {
            scene()
        } finally {
            closeFadeOverlayNow()
            music.resume(player)
        }
    }

    private companion object {
        /** Shots in the air when a copy is let go still drop their ammunition into it. */
        const val STRAY_AMMO_TICKS = 10
    }
}

/** One player's private map copy. Every coordinate it takes or looks up is a real map tile. */
class CurseSet(
    val player: Player,
    val region: Region,
    private val npcRepo: NpcRepository,
    private val collision: CollisionFlagMap,
) {
    private val cast = mutableListOf<Npc>()

    var entered = false
        private set

    operator fun get(tile: CoordGrid): CoordGrid = region.normal[tile]

    operator fun contains(npc: Npc): Boolean = cast.any { it === npc }

    fun ProtectedAccess.enter(tile: CoordGrid, facing: CoordGrid? = null) {
        enterCopy(this@CurseSet[tile])
        facing?.let { faceSquare(this@CurseSet[it]) }
    }

    fun ProtectedAccess.enterCopy(tile: CoordGrid) {
        telejump(tile, TeleportType.Exempt)
        entered = true
    }

    fun ProtectedAccess.cut(camera: CurseCamera) {
        with(camera) {
            camMoveToV3(this@CurseSet[eye], eyeHeight, SNAP, SNAP_EASE)
            camLookAtV3(this@CurseSet[look], lookHeight, SNAP, SNAP_EASE)
        }
    }

    fun ProtectedAccess.moveCamera(tile: CoordGrid, height: Int, rate: Int = 1) {
        camMoveToV3(this@CurseSet[tile], height, rate, rate)
    }

    fun cast(type: String, tile: CoordGrid, direction: Direction): Npc =
        castInCopy(type, this[tile], direction)

    fun castInCopy(type: String, tile: CoordGrid, direction: Direction): Npc {
        val npc = Npc(type, tile)
        npc.respawnDir = direction
        npcRepo.add(npc, Int.MAX_VALUE)
        npc.noneMode()
        cast += npc
        return npc
    }

    fun strike() {
        for (npc in cast) {
            if (npc.isSlotAssigned) {
                npcRepo.del(npc, Int.MAX_VALUE)
            }
        }
        cast.clear()
    }

    fun dismiss(npc: Npc) {
        if (cast.remove(npc) && npc.isSlotAssigned) {
            npcRepo.del(npc, Int.MAX_VALUE)
        }
    }

    fun Npc.look(tile: CoordGrid) {
        faceSquare(this@CurseSet[tile])
    }

    fun Npc.stroll(tile: CoordGrid) {
        walk(this@CurseSet[tile])
    }

    fun Npc.step(tile: CoordGrid) {
        teleport(collision, this@CurseSet[tile])
    }

    fun Npc.jump(tile: CoordGrid) {
        PathingEntityCommon.telejump(this, collision, this@CurseSet[tile])
    }

    fun Npc.become(type: String) {
        transmog(checkNotNull(ServerCacheManager.getNpc(type)) { type }, Int.MAX_VALUE)
    }

    private companion object {
        const val SNAP = 232
        const val SNAP_EASE = 100
    }
}

class CurseCamera(
    val eye: CoordGrid,
    val eyeHeight: Int,
    val look: CoordGrid,
    val lookHeight: Int,
)

/** Every scene is framed for one zoom level; at the player's own, the ogre can be out of view. */
private fun lockView(player: Player, locked: Boolean) {
    Cinematic.setCameraMode(player, if (locked) CameraMode.Close else CameraMode.Normal)
    Cinematic.setMaxDrawDistance(player, enabled = locked)
}

internal fun ProtectedAccess.hideHud() {
    lockView(player, locked = true)
    hideTopLevel()
    hideEntityOps()
    minimapHideMap()
    camShakeResetAll()
    closeTopLevelTabsLenient()
    syncDrawDistance()
}

/** Scenes that show the player's own surroundings are watched by an invisible player. */
internal fun ProtectedAccess.vanish() {
    transmog("npc.desert_treasure_invisible_npc")
}

internal fun ProtectedAccess.showHud() {
    resetTransmog()
    lockView(player, locked = false)
    showTopLevel()
    showEntityOps()
    minimapReset()
    camShakeResetAll()
    camReset()
    openTopLevelTabs()
    syncDrawDistance()
}

internal fun ProtectedAccess.fadeOut(clientDuration: Int = SLOW_FADE) {
    fadeOverlay(BLACK, CLEAR, BLACK, OPAQUE, clientDuration)
}

internal fun ProtectedAccess.fadeIn(clientDuration: Int = SLOW_FADE) {
    fadeOverlay(BLACK, OPAQUE, BLACK, CLEAR, clientDuration)
}

internal fun ProtectedAccess.blackOut() {
    fadeOverlay(BLACK, OPAQUE, BLACK, OPAQUE, 0)
}

internal fun ProtectedAccess.emptyBox() {
    mesboxNp(" ")
}

internal fun ProtectedAccess.hushMusic() {
    player.midiSong("midi.silence", fadeOutSpeed = MUSIC_FADE)
}

internal fun ProtectedAccess.jingle(jingle: String) {
    midiSong("midi.silence")
    midiJingle(jingle)
}

internal const val QUICK_FADE = 15

private const val SLOW_FADE = 50

private const val MUSIC_FADE = 50

private const val BLACK = 0

private const val CLEAR = 255

private const val OPAQUE = 0
