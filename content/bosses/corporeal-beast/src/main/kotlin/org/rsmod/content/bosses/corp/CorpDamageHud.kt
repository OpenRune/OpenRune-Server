package org.rsmod.content.bosses.corp

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player

@Singleton
class CorpDamageHud @Inject constructor(private val eventBus: EventBus) {
    fun open(player: Player) {
        reset(player)
        player.ifOpenOverlay(Corp.HUD, Corp.HUD_TARGET, eventBus)
    }

    fun close(player: Player) {
        player.ifCloseOverlay(Corp.HUD, eventBus)
    }

    fun reset(players: Collection<Player>) {
        for (player in players) {
            reset(player)
        }
    }

    fun reset(player: Player) {
        VarPlayerIntMapSetter.set(player, Corp.DAMAGE_VARBIT, 0)
    }

    fun addDamage(player: Player, damage: Int) {
        if (damage <= 0) return
        val current = player.vars[Corp.DAMAGE_VARBIT]
        VarPlayerIntMapSetter.set(player, Corp.DAMAGE_VARBIT, current + damage)
    }
}
