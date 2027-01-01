package org.rsmod.api.player.hook

import org.rsmod.api.music.Music
import org.rsmod.game.entity.Player

public fun interface MusicUnlockMessageHook {
    public fun suppress(player: Player, music: Music): Boolean
}
