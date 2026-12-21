package org.rsmod.api.player.music

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.music.Music
import org.rsmod.api.music.MusicRepository
import org.rsmod.api.player.chatMesColorTag
import org.rsmod.api.player.midiSong
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.enumVarBit
import org.rsmod.api.player.vars.enumVarp
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.random.GameRandom
import org.rsmod.api.table.MusicRow
import org.rsmod.game.entity.Player

private val PENDING_AREA_EXIT = AttributeKey<Boolean>("music_pending_area_exit")

private val PENDING_MAP_SQUARE_REFRESH = AttributeKey<Boolean>("music_pending_map_square_refresh")

private val CUTSCENE_STOPPED = AttributeKey<Boolean>("music_cutscene_stopped")

private val CUTSCENE_RESTORED_CLOCK = AttributeKey<Int>("music_cutscene_restored_clock")

public class MusicPlayer
@Inject
internal constructor(private val random: GameRandom, private val repo: MusicRepository) {
    private var Player.playMode by enumVarp<MusicPlayMode>("varp.musicplay")
    private val Player.areaMode by enumVarBit<MusicAreaMode>("varbit.music_area_mode")
    private var Player.selectedPlaylist by intVarBit("varbit.music_current_playlist")
    private val Player.keepPlaylistOnModeChange by
        boolVarBit("varbit.dont_update_music_on_playlist_change")
    private val Player.masterVolume by intVarBit("varbit.option_master_volume_desktop")
    private val Player.musicVolume by intVarBit("varbit.option_music_desktop")

    private var Player.lastMusicId by intVarBit("varbit.music_last_id")
    private var Player.currMusicId by intVarBit("varbit.music_curr_id")
    private var Player.currMusicArea by intVarBit("varbit.music_curr_area")

    private var Player.musicClocks by intVarBit("varbit.music_curr_clocks")
    private var Player.musicDuration by intVarBit("varbit.music_curr_duration")

    private var Player.musicPlaylist by intVarp("varp.music_playlist")
    private var Player.currentTrackRow by intVarp("varp.music_current_track")
    private var Player.unlockMessageDisabled by boolVarBit("varbit.music_unlock_text_toggle")

    public fun unlockAndPlay(player: Player, musicRow: MusicRow) {
        val music = getUnlockableOrThrow(musicRow)
        unlockAndPlay(player, music)
    }

    private fun unlockAndPlay(player: Player, music: Music) {
        unlock(player, music)
        play(player, music)
    }

    public fun enable(player: Player) {
        val current = repo.forId(player.currMusicId)
        if (current != null) {
            player.currMusicId = 0
            play(player, current)
            return
        }

        val previous = repo.forId(player.lastMusicId)
        if (previous != null) {
            play(player, previous)
        } else {
            playNext(player)
        }
    }

    public fun play(player: Player, musicRow: MusicRow) {
        val music = getOrThrow(musicRow)
        play(player, music)
    }

    private fun play(player: Player, music: Music) {
        player.attr.remove(PENDING_AREA_EXIT)
        player.attr.remove(CUTSCENE_STOPPED)
        val currMusicId = player.currMusicId

        val alreadyPlaying = currMusicId == music.id
        if (!alreadyPlaying) {
            player.currMusicId = music.id
            player.currentTrackRow = music.rowId
        }
        player.musicClocks = 0
        player.musicDuration = music.duration

        val fadeSpeed = if (currMusicId == 0) 0 else MUSIC_PLAY_FADE
        player.midiSong(music.midi, fadeOutSpeed = fadeSpeed, fadeInDelay = fadeSpeed)
        player.runClientScript(MUSIC_NOW_PLAYING_SCRIPT)
    }

    public fun resume(player: Player) {
        val music = repo.forId(player.currMusicId)
        if (music == null) {
            stop(player)
            setEmptyMusicText(player)
            return
        }
        player.currMusicId = 0 // Sends the midi song without fading.
        play(player, music)
    }

    public fun stop(player: Player) {
        player.attr.remove(PENDING_AREA_EXIT)
        player.attr.remove(CUTSCENE_RESTORED_CLOCK)
        player.lastMusicId = player.currMusicId
        player.currMusicId = 0
        player.musicClocks = 0
        player.musicDuration = 0
        player.currentTrackRow = NO_TRACK_ROW
        player.midiSong("midi.silence", fadeOutSpeed = MUSIC_END_FADE)
        if (player.playMode == MusicPlayMode.Manual) {
            setEmptyMusicText(player)
        }
    }

    public fun stopForCutscene(player: Player, fadeOutSpeed: Int) {
        player.attr.remove(PENDING_AREA_EXIT)
        player.attr.remove(PENDING_MAP_SQUARE_REFRESH)
        player.attr.remove(CUTSCENE_RESTORED_CLOCK)
        player.attr[CUTSCENE_STOPPED] = true
        player.lastMusicId = player.currMusicId
        player.currMusicId = 0
        player.musicClocks = 0
        player.musicDuration = 0
        player.currentTrackRow = NO_TRACK_ROW
        player.midiSong("midi.silence", fadeOutSpeed = fadeOutSpeed)
        player.runClientScript(MUSIC_NOW_PLAYING_SCRIPT)
    }

    public fun restoreAfterCutscene(player: Player) {
        if (player.attr[CUTSCENE_STOPPED] != true) {
            return
        }
        player.attr.remove(CUTSCENE_STOPPED)
        player.attr[CUTSCENE_RESTORED_CLOCK] = player.currentMapClock
        if (isMuted(player)) {
            return
        }
        if (player.playMode == MusicPlayMode.Area && player.currMusicArea != 0) {
            playNextArea(player)
        } else {
            playNext(player)
        }
    }

    public fun unlock(player: Player, musicRow: MusicRow) {
        val music = getUnlockableOrThrow(musicRow)
        unlock(player, music)
    }

    private fun unlock(player: Player, music: Music) {
        val varp = music.unlockVarp ?: error("Music cannot be unlocked: '${music.displayName}'")
        if (hasUnlocked(player, music)) {
            return
        }
        val unlockValue = player.vars[varp] or music.unlockBitflag
        player.sendUnlockMessage(music)
        VarPlayerIntMapSetter.set(player, varp, unlockValue)
    }

    public fun hasUnlocked(player: Player, musicRow: MusicRow): Boolean {
        val music = getOrThrow(musicRow)
        return hasUnlocked(player, music)
    }

    private fun hasUnlocked(player: Player, music: Music): Boolean {
        val varp = music.unlockVarp ?: return false
        val unlockedValue = player.vars[varp] and music.unlockBitflag
        return unlockedValue != 0
    }

    private fun setEmptyMusicText(player: Player) {
        player.runClientScript(MUSIC_NOW_PLAYING_SCRIPT)
    }

    private fun Player.sendUnlockMessage(music: Music) {
        if (unlockMessageDisabled) {
            return
        }
        val color = chatMesColorTag(opaque = "e00a19", transparent = "ff3045")
        mes("You have unlocked a new music track: $color${music.displayName}")
    }

    private fun getUnlockableOrThrow(row: MusicRow): Music {
        val music = getOrThrow(row)
        if (music.unlockVarp == null) {
            error("This music can be played but not unlocked: '${music.displayName}'")
        }
        return music
    }

    private fun getOrThrow(row: MusicRow): Music {
        return repo.forRow(row) ?: error("DbRow is not a valid music row: '${row.rowId}'")
    }

    public fun isMuted(player: Player): Boolean {
        return player.masterVolume == 0 || player.musicVolume == 0
    }

    public fun selectPlayMode(player: Player, mode: MusicPlayMode) {
        player.playMode = mode
        val leavePlaylist = mode == MusicPlayMode.Area && !player.keepPlaylistOnModeChange
        if (leavePlaylist && player.selectedPlaylist != 0) {
            player.selectedPlaylist = 0
        }
    }

    public fun playNextIfIdle(player: Player) {
        if (player.isCutsceneSuppressed()) {
            return
        }
        if (player.currMusicId == 0 && !isMuted(player)) {
            playNext(player)
        }
    }

    public fun skip(player: Player) {
        if (player.playMode == MusicPlayMode.Random && !isMuted(player)) {
            playNextRandom(player)
        }
    }

    public fun playNext(player: Player) {
        if (player.isCutsceneSuppressed()) {
            return
        }
        when (player.playMode) {
            MusicPlayMode.Area -> playNextArea(player)
            MusicPlayMode.Random -> playNextRandom(player)
            MusicPlayMode.Manual -> {}
        }
    }

    private fun playNextArea(player: Player) {
        if (player.currMusicArea == 0) {
            return
        }
        val area = RSCM.getReverseMapping(RSCMType.AREA, player.currMusicArea - 1)
        when (player.areaMode) {
            MusicAreaMode.Modern -> {
                val modernMusic = repo.getModernArea(area)
                if (modernMusic != null) {
                    // TODO(emulation): Does this unlock all tracks if they haven't already? Or
                    //  only the shuffled track that is selected to play? Will need to enter an
                    //  area with 3+ music tracks in classic mode, then switch to modern and wait
                    //  for the classic track to complete and see if the rest unlock all in one go
                    //  or one at a time as they play.
                    playShuffled(player, modernMusic)
                }
            }
            MusicAreaMode.Classic -> {
                val classicMusic = repo.getClassicArea(area)
                if (classicMusic != null && player.lastMusicId != classicMusic.id) {
                    unlockAndPlay(player, classicMusic)
                } else {
                    setEmptyMusicText(player)
                }
            }
        }
    }

    private fun playNextRandom(player: Player) {
        val unlocked =
            repo.getAll().filter { hasUnlocked(player, it) && it.id != player.currMusicId }
        val next = random.pickOrNull(unlocked) ?: return
        play(player, next)
    }

    public fun enterArea(player: Player, area: String) {
        val suppressed = player.isCutsceneSuppressed()
        if (!suppressed) {
            player.musicPlaylist = 0
        }
        when (player.areaMode) {
            MusicAreaMode.Modern -> {
                val modernMusic = repo.getModernArea(area)
                if (modernMusic != null) {
                    player.currMusicArea = area.asRSCM(RSCMType.AREA) + 1
                    if (suppressed) {
                        for (music in modernMusic) {
                            unlock(player, music)
                        }
                    } else {
                        unlockAndPlayShuffled(player, modernMusic)
                    }
                }
            }
            // Note: When entering a modern area with classic music mode, it does _not_ unlock
            // the modern tracks.
            MusicAreaMode.Classic -> {
                val classicMusic = repo.getClassicArea(area)
                if (classicMusic != null) {
                    player.currMusicArea = area.asRSCM(RSCMType.AREA) + 1
                    if (suppressed) {
                        unlock(player, classicMusic)
                    } else {
                        unlockAndPlay(player, classicMusic)
                    }
                }
            }
        }
    }

    private fun unlockAndPlayShuffled(player: Player, musicList: List<Music>) {
        for (music in musicList) {
            unlock(player, music)
        }
        if (player.playMode == MusicPlayMode.Area) {
            playShuffled(player, musicList)
        }
    }

    // Note: This uses a seeded random "music playlist" to keep a shuffled list of music tracks
    // when using the modern music area mode. This playlist will always keep the first music track
    // the same and shuffle the rest.
    private fun playShuffled(player: Player, musicList: List<Music>) {
        if (player.musicPlaylist == 0) {
            player.musicPlaylist = MusicPlaylist.create(random).packed
        }
        val playlist = MusicPlaylist(player.musicPlaylist)
        val music = playlist.getShuffledTrack(musicList)
        unlockAndPlay(player, music)

        val next = playlist.nextPosition(musicList.size)
        player.musicPlaylist = next.packed
    }

    public fun exitArea(player: Player, area: String) {
        if (player.currMusicArea != area.asRSCM(RSCMType.AREA) + 1) {
            return
        }
        val suppressed = player.isCutsceneSuppressed()
        player.currMusicArea = 0
        if (!suppressed) {
            player.musicPlaylist = 0
        }
        if (!suppressed && player.playMode == MusicPlayMode.Area && player.currMusicId != 0) {
            player.attr[PENDING_AREA_EXIT] = true
        }
    }

    /**
     * Resolves an area departure after a chance for an incoming area hook to claim the transition.
     * Returns `true` while queued hooks may still replace the current track.
     */
    public fun syncAreaExit(player: Player): Boolean {
        if (player.attr[PENDING_AREA_EXIT] != true) {
            return false
        }
        if (player.engineQueueList.isNotEmpty) {
            return true
        }
        player.attr.remove(PENDING_AREA_EXIT)
        if (player.playMode != MusicPlayMode.Area || player.currMusicArea != 0) {
            return false
        }
        stop(player)
        return false
    }

    public fun onMapSquareChange(player: Player) {
        if (player.isCutsceneSuppressed()) {
            return
        }
        if (player.currMusicId == 0) {
            return
        }
        player.attr[PENDING_MAP_SQUARE_REFRESH] = true
        syncMapSquareRefresh(player)
    }

    public fun syncMapSquareRefresh(player: Player): Boolean {
        if (player.attr[PENDING_MAP_SQUARE_REFRESH] != true) {
            return false
        }
        if (player.isCutsceneSuppressed()) {
            player.attr.remove(PENDING_MAP_SQUARE_REFRESH)
            return false
        }
        if (player.isAccessProtected) {
            return true
        }
        player.attr.remove(PENDING_MAP_SQUARE_REFRESH)
        if (player.playMode != MusicPlayMode.Area || player.currMusicId == 0) {
            return false
        }
        if (isMuted(player)) {
            return false
        }
        val music = repo.forId(player.currMusicId) ?: return false
        play(player, music)
        return true
    }

    private fun Player.isCutsceneSuppressed(): Boolean =
        attr[CUTSCENE_STOPPED] == true || attr[CUTSCENE_RESTORED_CLOCK] == currentMapClock

    public companion object {
        public const val MUSIC_PLAY_FADE: Int = 60
        public const val MUSIC_END_FADE: Int = 20
        private const val MUSIC_NOW_PLAYING_SCRIPT: Int = 3932
        private const val NO_TRACK_ROW: Int = -1
    }
}
