package org.rsmod.content.events.randomevents

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.cinematic.MinimapState
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.Camera
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.MusicRow
import org.rsmod.game.entity.Player
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The sound, camera, minimap and music a player gets for the time they spend in an event room. */
@Singleton
class EventScenes
@Inject
constructor(private val music: MusicPlayer, private val worldQueues: WorldQueueList) :
    PluginScript() {
    class Scene(
        val music: String,
        val hidesMinimap: Boolean = false,
        val puffsOnReturn: Boolean = false,
    )

    /** A scene in progress, with the track that has to come back afterwards. */
    class Showing(val scene: Scene, val previousTrack: Int) {
        var ended = false
    }

    private val tracks = HashMap<String, MusicRow>()

    override fun ScriptContext.startup() {
        for (scene in ROOMS.values + VISITS.values) {
            tracks[scene.music] = MusicRow.getRow(scene.music)
        }
    }

    fun enterRoom(player: Player, kind: String): Showing? = ROOMS[kind]?.let { enter(player, it) }

    fun enterVisit(player: Player, event: Int): Showing? = VISITS[event]?.let { enter(player, it) }

    private fun enter(player: Player, scene: Scene): Showing {
        player.soundSynth(PUFF_SOUND)
        Camera.camReset(player)
        val minimap = if (scene.hidesMinimap) MinimapState.MinimapHidden else MinimapState.Normal
        Cinematic.setMinimapState(player, minimap)
        val showing = Showing(scene, player.vars[CURRENT_TRACK])
        val track = tracks[scene.music] ?: return showing
        worldQueues.add(MUSIC_DELAY) { if (!showing.ended) play(player, track) }
        return showing
    }

    private fun play(player: Player, track: MusicRow) {
        if (track.variable.isEmpty()) {
            music.play(player, track)
        } else {
            music.unlockAndPlay(player, track)
        }
    }

    fun leave(player: Player, showing: Showing) {
        end(player, showing)
        Camera.camReset(player)
        if (showing.scene.puffsOnReturn) player.soundSynth(PUFF_SOUND)
        if (showing.scene.music in tracks) music.resume(player)
    }

    /** Restores what is saved with the player; a client that is gone needs no music or camera. */
    fun end(player: Player, showing: Showing) {
        showing.ended = true
        Cinematic.setMinimapState(player, MinimapState.Normal)
        VarPlayerIntMapSetter.set(player, CURRENT_TRACK, showing.previousTrack)
    }

    companion object {
        private const val PUFF_SOUND = "synth.smokepuff"
        private const val CURRENT_TRACK = "varbit.music_curr_id"
        private const val MUSIC_DELAY = 2
        private val ROOMS =
            mapOf(
                BeekeeperRandomEvent.KIND to Scene("dbrow.music_horizon", hidesMinimap = true),
                QuizMasterRandomEvent.KIND to Scene("dbrow.music_the_quizmaster"),
                PilloryRandomEvent.KIND to Scene("dbrow.music_big_chords"),
                MazeRandomEvent.KIND to Scene("dbrow.music_time_out"),
                SurpriseExamRandomEvent.KIND to Scene("dbrow.music_schools_out"),
                PrisonPeteRandomEvent.KIND to Scene("dbrow.music_in_the_clink"),
                EvilBobRandomEvent.KIND to Scene("dbrow.music_evil_bobs_island"),
            )
        private val VISITS =
            mapOf(
                FrogRandomEvent.EVENT to Scene("dbrow.music_frogland"),
                ForesterRandomEvent.EVENT to Scene("dbrow.music_pheasant_peasant"),
                DrillDemonRandomEvent.EVENT to Scene("dbrow.music_corporal_punishment"),
                MimeRandomEvent.EVENT to Scene("dbrow.music_artistry", puffsOnReturn = true),
                GravediggerRandomEvent.EVENT to Scene("dbrow.music_spooky"),
            )
    }
}
