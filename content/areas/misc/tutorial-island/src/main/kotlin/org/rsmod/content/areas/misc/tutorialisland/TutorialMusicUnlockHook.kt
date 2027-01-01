package org.rsmod.content.areas.misc.tutorialisland

import jakarta.inject.Inject
import org.rsmod.api.music.Music
import org.rsmod.api.player.hook.MusicUnlockMessageHook
import org.rsmod.game.entity.Player

internal class TutorialMusicUnlockHook @Inject constructor() : MusicUnlockMessageHook {
    override fun suppress(player: Player, music: Music): Boolean =
        player.inTutorial || player.musicUnlockTextSuppressed
}
