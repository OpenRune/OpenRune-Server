package org.rsmod.content.quest.area.asgarnia.icemountain

import jakarta.inject.Inject
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.cinematic.MinimapState
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.scene.SceneMontage
import org.rsmod.api.player.scene.SceneSession
import org.rsmod.api.player.scene.SceneView
import org.rsmod.api.player.scene.SceneWindow
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.Direction
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * The private map copies behind every cutscene and the guardian fight. A player has at most one,
 * nobody else can reach it, and only its owner finishing, leaving or logging out releases it.
 */
class BimScenes
@Inject
constructor(
    private val regionRepo: RegionRepository,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val collision: CollisionFlagMap,
) {
    private val sets = HashMap<Long, BimSet>()

    operator fun get(player: Player): BimSet? = player.uuid?.let(sets::get)

    fun ofGuardian(npc: Npc): BimSet? = sets.values.firstOrNull { it.guardian === npc }

    /** [exit] is where the player ends up if they log out before the scene puts them back. */
    fun open(player: Player, template: RegionTemplate, exit: CoordGrid): BimSet? =
        register(player, template, exit, montage = false)

    fun open(player: Player, montage: SceneMontage, exit: CoordGrid): BimSet? =
        register(player, montage.template, exit, montage = true)

    private fun register(
        player: Player,
        template: RegionTemplate,
        exit: CoordGrid,
        montage: Boolean,
    ): BimSet? {
        val uuid = player.uuid ?: return null
        close(player)
        val region = regionRepo.add(template) ?: return null
        regionRepo.protect(region)
        val session = if (montage) SceneSession(player, region) else null
        val set = BimSet(player, region, exit, session, npcRepo, locRepo, collision)
        sets[uuid] = set
        player.bimReturnTile = exit.packed
        return set
    }

    fun close(player: Player) {
        if (release(player)) {
            player.bimReturnTile = 0
        }
    }

    /** Keeps the return tile, so that [restoreLogin] can put the player back on the real map. */
    fun logout(player: Player) {
        release(player)
    }

    private fun release(player: Player): Boolean {
        val set = player.uuid?.let(sets::remove) ?: return false
        set.strike()
        regionRepo.unprotect(set.region)
        return true
    }

    /** Ends a fight whose owner got out by any other way than the ruins exit. */
    fun closeIfLeft(player: Player) {
        val set = get(player) ?: return
        if (set.entered) {
            close(player)
        }
    }

    fun restoreLogin(player: Player) {
        release(player)
        val tile = player.bimReturnTile
        if (tile == 0) {
            return
        }
        player.bimReturnTile = 0
        player.coords = CoordGrid(tile)
        Cinematic.setHideToplevel(player, hide = false)
        VarPlayerIntMapSetter.set(player, "varbit.minimap_state", MinimapState.Normal.varValue)
    }
}

/** One player's private map copy. Every coordinate it takes or looks up is a real map tile. */
class BimSet(
    val player: Player,
    val region: Region,
    private val exit: CoordGrid,
    private val session: SceneSession?,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val collision: CollisionFlagMap,
) {
    private val cast = mutableListOf<Npc>()

    var entered = false
        private set

    var guardian: Npc? = null

    operator fun get(tile: CoordGrid): CoordGrid = session?.get(tile) ?: region.normal[tile]

    fun ProtectedAccess.enter(tile: CoordGrid, facing: CoordGrid? = null) {
        telejump(this@BimSet[tile], TeleportType.Exempt)
        entered = true
        facing?.let { face(it) }
    }

    fun ProtectedAccess.show(window: SceneWindow, view: SceneView, tile: CoordGrid) {
        checkNotNull(session).show(window, view)
        enter(tile)
    }

    fun ProtectedAccess.pan(window: SceneWindow, view: SceneView) {
        checkNotNull(session).show(window, view)
    }

    fun ProtectedAccess.face(tile: CoordGrid) {
        faceSquare(this@BimSet[tile])
    }

    fun ProtectedAccess.travel(speed: MoveSpeed, tiles: List<CoordGrid>) {
        walk(this@BimSet[tiles.first()])
        player.forcedRoute = true
        player.routeDestination.addAll(tiles.drop(1).map { this@BimSet[it] })
        player.moveSpeed = speed
    }

    fun ProtectedAccess.cut(camera: BimCamera) {
        moveCamera(camera.eye, camera.eyeHeight, SNAP)
        lookCamera(camera.look, camera.lookHeight, SNAP)
    }

    fun ProtectedAccess.moveCamera(tile: CoordGrid, height: Int, rate: Int, rate2: Int = rate) {
        camMoveToV3(this@BimSet[tile], height, rate, rate2)
    }

    fun ProtectedAccess.lookCamera(tile: CoordGrid, height: Int, rate: Int, rate2: Int = rate) {
        camLookAtV3(this@BimSet[tile], height, rate, rate2)
    }

    fun cast(
        type: String,
        tile: CoordGrid,
        facing: CoordGrid? = null,
        direction: Direction? = null,
    ): Npc {
        val npc = Npc(type, this[tile])
        direction?.let { npc.respawnDir = it }
        npcRepo.add(npc, Int.MAX_VALUE)
        npc.noneMode()
        facing?.let { npc.look(it) }
        cast += npc
        return npc
    }

    fun dismiss(vararg npcs: Npc) {
        for (npc in npcs) {
            if (cast.remove(npc) && npc.isSlotAssigned) {
                npcRepo.del(npc, Int.MAX_VALUE)
            }
        }
    }

    fun strikeCast() {
        dismiss(*cast.toTypedArray())
    }

    fun strike() {
        strikeCast()
        guardian = null
        session?.close()
    }

    fun Npc.look(tile: CoordGrid) {
        faceSquare(this@BimSet[tile])
    }

    fun Npc.follow(tiles: List<CoordGrid>) {
        walk(tiles.map { this@BimSet[it] })
    }

    fun Npc.jump(tile: CoordGrid) {
        PathingEntityCommon.telejump(this, collision, this@BimSet[tile])
    }

    fun place(
        loc: String,
        tile: CoordGrid,
        angle: LocAngle = LocAngle.West,
        shape: LocShape = LocShape.CentrepieceStraight,
    ) {
        locRepo.add(this[tile], loc, Int.MAX_VALUE, angle, shape)
    }

    fun clear(tile: CoordGrid, shape: LocShape = LocShape.CentrepieceStraight) {
        locRepo.findExact(this[tile], shape)?.let { locRepo.del(it, Int.MAX_VALUE) }
    }

    /**
     * Runs a cutscene in this copy. A scene that is cut short gives the player their screen back
     * and puts them down on the exit tile; without that they would be stuck in the copy.
     */
    suspend fun ProtectedAccess.perform(scenes: BimScenes, scene: suspend BimSet.() -> Unit) {
        var finished = false
        try {
            this@BimSet.scene()
            finished = true
        } finally {
            player.forcedRoute = false
            if (!finished && scenes[player] === this@BimSet) {
                showHud()
                resetTransmog()
                rebuildAppearance()
                closeFadeOverlayNow()
                telejump(exit, TeleportType.Exempt)
                scenes.close(player)
                player.delay = player.processedMapClock
            }
        }
    }

    /** Steps out of the copy onto the real map and lets go of it, all on one tick. */
    fun ProtectedAccess.leave(scenes: BimScenes, tile: CoordGrid) {
        telejump(tile, TeleportType.Exempt)
        scenes.close(player)
        showHud()
    }

    private companion object {
        const val SNAP = 232
    }
}

class BimCamera(
    val eye: CoordGrid,
    val eyeHeight: Int,
    val look: CoordGrid,
    val lookHeight: Int,
)

internal fun ProtectedAccess.hideHud() {
    hideTopLevel()
    minimapHideMap()
    camShakeResetAll()
    closeTopLevelTabsLenient()
}

internal fun ProtectedAccess.showHud() {
    showTopLevel()
    minimapReset()
    camShakeResetAll()
    camReset()
    openTopLevelTabs()
}

internal fun ProtectedAccess.fadeOut(clientDuration: Int = SLOW_FADE, colour: Int = BLACK) {
    fadeOverlay(colour, CLEAR, colour, OPAQUE, clientDuration)
}

internal fun ProtectedAccess.fadeIn(clientDuration: Int = SLOW_FADE, colour: Int = BLACK) {
    fadeOverlay(colour, OPAQUE, colour, CLEAR, clientDuration)
}

internal fun ProtectedAccess.emptyBox() {
    mesboxNp(" ")
}

internal fun ProtectedAccess.shake(random: Int, axis: CamShakeAxis = CamShakeAxis.LEFT_RIGHT) {
    camShake(axis, random, amplitude = 0, rate = 0)
}

const val SLOW_FADE = 50

const val QUICK_FADE = 15

const val WHITE = 0xFFFFFF

private const val BLACK = 0

private const val CLEAR = 255

private const val OPAQUE = 0
