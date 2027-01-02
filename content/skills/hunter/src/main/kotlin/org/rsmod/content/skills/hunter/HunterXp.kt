package org.rsmod.content.skills.hunter

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.game.entity.Player

internal fun ProtectedAccess.noteHunterXp(target: String) {
    TrainingXpSource.note(player, "hunter:$target")
}

internal fun Player.noteHunterXp(target: String) {
    TrainingXpSource.note(this, "hunter:$target")
}
