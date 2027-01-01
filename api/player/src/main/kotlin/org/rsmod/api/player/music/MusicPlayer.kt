package org.rsmod.api.player.music

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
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

    private var Player.currentTrack by intVarp("varp.music_current_track")
    private var Player.musicPlaylist by intVarp("varp.music_playlist")
    private var Player.unlockMessageDisabled by boolVarBit("varbit.music_unlock_text_toggle")
    private var Player.unlockMessagesSuppressed by
        boolVarBit("varbit.music_unlock_text_suppressed")
    private var Player.tutorialStage by intVarp("varp.tutorial")

    private var Player.currentTrackRow by intVarp("varp.music_current_track")
    private var Player.lastTrackRow by intVarp("varp.music_last_track")
    private var Player.overrideTrackRow by intVarp("varp.music_override_track")

    public fun initializeSession(player: Player) {
        if (player.currentTrackRow == 0) {
            player.currentTrackRow = NO_TRACK_ROW
        }
        if (player.lastTrackRow == 0) {
            player.lastTrackRow = NO_TRACK_ROW
        }
        if (player.overrideTrackRow == 0) {
            player.overrideTrackRow = NO_TRACK_ROW
        }
    }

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
        val currMusicId = player.currMusicId

        // Attempting to play music that is already playing does not restart the midi.
        if (currMusicId == music.id) {
            return
        }
        player.musicClocks = 0
        player.musicDuration = music.duration
        player.currentTrackRow = music.rowId
        player.overrideTrackRow = NO_TRACK_ROW
        player.currMusicId = music.id
        player.currentTrack = music.rowId

        val fadeSpeed = if (currMusicId == 0) 0 else MUSIC_PLAY_FADE
        player.midiSong(music.midi, fadeOutSpeed = fadeSpeed, fadeInDelay = fadeSpeed)
        refreshNowPlaying(player)
    }

    public fun resume(player: Player) {
        val music = repo.forId(player.currMusicId)
        if (music == null) {
            stop(player)
            refreshNowPlaying(player)
            return
        }
        player.currMusicId = 0 // Sends the midi song without fading.
        play(player, music)
    }

    public fun stop(player: Player) {
        val currentRow = player.currentTrackRow
        if (currentRow != NO_TRACK_ROW) {
            player.lastTrackRow = currentRow
            player.currentTrackRow = NO_TRACK_ROW
        }
        player.lastMusicId = player.currMusicId
        player.currMusicId = 0
        player.currentTrack = NO_TRACK
        player.musicClocks = 0
        player.musicDuration = 0
        player.midiSong("midi.silence", fadeOutSpeed = MUSIC_END_FADE)
        if (player.playMode == MusicPlayMode.Manual) {
            refreshNowPlaying(player)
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

    /** The client reads the track's name and menu options from `varp.music_current_track`. */
    public fun refreshNowPlaying(player: Player) {
        player.runClientScript(NOW_PLAYING_SCRIPT.asRSCM(RSCMType.CLIENTSCRIPT))
    }

    private fun Player.sendUnlockMessage(music: Music) {
        if (unlockMessageDisabled ||
            unlockMessagesSuppressed ||
            tutorialStage in TUTORIAL_START until TUTORIAL_LEFT_ISLAND
        ) {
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
                    refreshNowPlaying(player)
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
        player.musicPlaylist = 0
        when (player.areaMode) {
            MusicAreaMode.Modern -> {
                val modernMusic = repo.getModernArea(area)
                if (modernMusic != null) {
                    player.currMusicArea = area.asRSCM(RSCMType.AREA) + 1
                    unlockAndPlayShuffled(player, modernMusic)
                }
            }
            // Note: When entering a modern area with classic music mode, it does _not_ unlock
            // the modern tracks.
            MusicAreaMode.Classic -> {
                val classicMusic = repo.getClassicArea(area)
                if (classicMusic != null) {
                    player.currMusicArea = area.asRSCM(RSCMType.AREA) + 1
                    unlockAndPlay(player, classicMusic)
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
        val playingAreaTrack = isPlayingAreaTrack(player, area)
        player.currMusicArea = 0
        player.musicPlaylist = 0
        if (player.playMode == MusicPlayMode.Area && playingAreaTrack) {
            stop(player)
            refreshNowPlaying(player)
        }
    }

    private fun isPlayingAreaTrack(player: Player, area: String): Boolean {
        val current = repo.forId(player.currMusicId) ?: return false
        return when (player.areaMode) {
            MusicAreaMode.Modern -> repo.getModernArea(area)?.any { it.id == current.id } == true
            MusicAreaMode.Classic -> repo.getClassicArea(area)?.id == current.id
        }
    }

    public companion object {
        public const val MUSIC_PLAY_FADE: Int = 60
        public const val MUSIC_END_FADE: Int = 20
        private const val NO_TRACK = -1
        private const val NOW_PLAYING_SCRIPT =
            "clientscript.[clientscript,music_now_playing_text]"
        private const val NO_TRACK_ROW: Int = -1
        private const val TUTORIAL_START: Int = 1
        private const val TUTORIAL_LEFT_ISLAND: Int = 1000
    }
}
