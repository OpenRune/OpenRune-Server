package org.rsmod.api.player

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.MidiType
import net.rsprot.protocol.game.outgoing.sound.MidiJingle
import net.rsprot.protocol.game.outgoing.sound.MidiSongV2
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.game.entity.Player

public var Player.musicClocks: Int by intVarBit("varbit.music_curr_clocks")

/** @see [MidiJingle] */
public fun Player.midiJingle(jingle: String, lengthMillis: Int = 0) {
    musicClocks = 0 // Client restarts music when a jingle is played.
    client.write(MidiJingle(jingle.asRSCM(RSCMType.JINGLE), lengthMillis))
}

/** @see [MidiSongV2] */
public fun Player.midiSong(
    midi: String,
    fadeOutDelay: Int = 0,
    fadeOutSpeed: Int = 0,
    fadeInDelay: Int = 0,
    fadeInSpeed: Int = 0,
) {
    client.write(MidiSongV2(midi.asRSCM(RSCMType.MIDI), fadeOutDelay, fadeOutSpeed, fadeInDelay, fadeInSpeed))
}

public fun Player.midiSong(
    midi: MidiType,
    fadeOutDelay: Int = 0,
    fadeOutSpeed: Int = 0,
    fadeInDelay: Int = 0,
    fadeInSpeed: Int = 0,
) {
    client.write(MidiSongV2(midi.id, fadeOutDelay, fadeOutSpeed, fadeInDelay, fadeInSpeed))
}

/** Plays a captured midi id directly; prefer the named overloads for cache-referenced tracks. */
public fun Player.midiSong(
    midiId: Int,
    fadeOutDelay: Int = 0,
    fadeOutSpeed: Int = 0,
    fadeInDelay: Int = 0,
    fadeInSpeed: Int = 0,
) {
    client.write(MidiSongV2(midiId, fadeOutDelay, fadeOutSpeed, fadeInDelay, fadeInSpeed))
}
