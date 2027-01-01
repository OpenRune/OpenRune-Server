package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onCommand
import org.rsmod.api.script.onEvent
import org.rsmod.api.table.MusicRow
import org.rsmod.api.table.hunter.HunterCropCirclesRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.loc.LocLayerConstants

@Singleton
class CropCircles
@Inject
constructor(
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val npcList: NpcList,
    private val worldRepo: WorldRepository,
    private val collision: CollisionFlagMap,
    private val random: GameRandom,
    private val playerList: PlayerList,
    private val areas: AreaChecker,
    private val music: MusicPlayer,
) : PluginScript() {
    private var tick = 0
    private var first = 0
    private var drawer = NpcUid.NULL
    private val songAfterAreas = mutableSetOf<PlayerUid>()

    // UNVERIFIED: that the gate is asleep between a circle's end and the next one's first corner (the wiki has only the words)
    val current: CoordGrid?
        get() = if (tick % STAY_TICKS < END_TICK) centre else null

    private val centre: CoordGrid
        get() = ROW.fields[(first + tick / STAY_TICKS) % ROW.fields.size].t0

    override fun ScriptContext.startup() {
        // UNVERIFIED: which field comes first after a server's start (guess)
        first = random.of(ROW.fields.size)
        onEvent<GameLifecycle.LateCycle> {
            process(tick % STAY_TICKS)
            tick++
            playSongAfterAreas()
        }
        // UNVERIFIED: the bounds of 12 fields no recording walks through, and the uncrossed sides of the others (guess)
        // UNVERIFIED: that the song plays on for one who is still there when the circle goes (guess)
        for (field in ROW.fields) {
            onArea(field.t2) { if (field.t0 == current) songAfterAreas += player.uid }
            onAreaExit(field.t2) { leave(player) }
        }
        onArea(ZANARIS_FIELD) { songAfterAreas += player.uid }
        onAreaExit(ZANARIS_FIELD) { leave(player) }
        onCommand("cropcircle") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Move the crop circle to the nearest field, drawn"
            cheat { moveTo(ROW.fields.indices.minBy { ROW.fields[it].t0.chebyshevDistance(player.coords) }) }
        }
    }

    // UNVERIFIED: the number of each field but the one south of Varrock (guess)
    fun entered(circle: CoordGrid): Int = ROW.fields.first { it.t0 == circle }.t1

    fun centre(entered: Int): CoordGrid? = ROW.fields.firstOrNull { it.t1 == entered }?.t0

    private fun process(phase: Int) {
        when {
            phase == 0 -> arrive()
            phase in FIRST_STEP_TICK..LAST_STEP_TICK -> step(phase / SIDE_TICKS - 1, phase % SIDE_TICKS)
            phase == DRAWN_TICK -> appear()
        }
    }

    private fun moveTo(field: Int) {
        drawer.resolve(npcList)?.let { npcRepo.del(it, Int.MAX_VALUE) }
        if (ROW.fields[field].t0 != centre) circle().forEach { locRepo.del(it, Int.MAX_VALUE) }
        first = field
        tick = DRAWN_TICK
        playSong()
    }

    private fun arrive() {
        val npc = Npc(DRAWER, corner(0))
        npc.mode = NpcMode.None
        npcRepo.add(npc, DRAWN_TICK)
        drawer = npc.uid
        puff()
        playSong()
    }

    private fun playSong() {
        val area = ROW.fields.first { it.t0 == centre }.t2
        for (player in playerList) {
            if (areas.inArea(area, player.coords)) music.enterPlace(player, SONG)
        }
    }

    private fun playSongAfterAreas() {
        for (uid in songAfterAreas) {
            uid.resolve(playerList)?.let { music.enterPlace(it, SONG) }
        }
        songAfterAreas.clear()
    }

    private fun leave(player: Player) {
        songAfterAreas -= player.uid
        music.exitPlace(player, SONG)
    }

    private fun step(side: Int, step: Int) {
        val npc = drawer.resolve(npcList) ?: return
        val from = corner(side)
        val to = corner(side + 1)
        when (step) {
            0 -> {
                npc.teleport(collision, CoordGrid((from.x + to.x) / 2, (from.z + to.z) / 2, from.level))
                worldRepo.soundArea(from, PUSH_SYNTH, delay = PUSH_SOUND_DELAY, radius = SOUND_RADIUS)
            }
            1 -> npc.teleport(collision, to)
        }
    }

    private fun appear() {
        for (loc in circle()) {
            locRepo.findPendingRespawn(loc.coords, loc.layer)?.let { locRepo.add(it, Int.MAX_VALUE) }
            locRepo.add(loc, END_TICK - DRAWN_TICK)
        }
        puff()
    }

    private fun circle(): List<LocInfo> =
        ROW.locs.map { (type, dx, dz, angle) ->
            val entity = LocEntity(type.id, LocShape.CentrepieceStraight.id, angle)
            LocInfo(LocLayerConstants.of(entity.shape), centre.translate(dx, dz), entity)
        }

    private fun puff() {
        val spotanim = SpotanimType(ImplingSpawns.SMOKE_PUFF.asRSCM(RSCMType.SPOTANIM))
        worldRepo.spotanimMap(spotanim, corner(0), ImplingSpawns.SMOKE_HEIGHT)
        worldRepo.soundArea(corner(0), ImplingSpawns.SMOKE_SYNTH, radius = SOUND_RADIUS)
    }

    private fun corner(side: Int): CoordGrid =
        when (side % 4) {
            0 -> centre.translate(-1, -1)
            1 -> centre.translate(1, -1)
            2 -> centre.translate(1, 1)
            else -> centre.translate(-1, 1)
        }

    private companion object {
        val ROW = HunterCropCirclesRow.getRow("dbrow.hunter_crop_circles")
        val SONG = MusicRow.getRow("dbrow.music_impetuous_clue")

        const val ZANARIS_FIELD = "area.hunter_crop_circle_zanaris"
        const val DRAWER = "npc.ii_impling_circle_drawer"
        const val PUSH_SYNTH = "synth.ii_push_thru_wheat"
        const val PUSH_SOUND_DELAY = 10
        const val SOUND_RADIUS = 10

        const val STAY_TICKS = 1500
        const val SIDE_TICKS = 3
        const val FIRST_STEP_TICK = 3
        const val LAST_STEP_TICK = 37
        const val DRAWN_TICK = 39
        const val END_TICK = 1498
    }
}
