package org.rsmod.content.minigames.gotr

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenFullOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.queue.WorldQueueList

/** The clocks count down in ticks; a negative one hides its timer. */
internal data class RiftStatus(
    val power: Int = 0,
    val needed: Int,
    val shortcut: Int = 0,
    val elemental: Int = 0,
    val catalytic: Int = 0,
    val guardians: Int,
    val portalClock: Int = -1,
    val shortcutClock: Int = -1,
    val showsEnergy: Boolean = true,
)

class RiftHud
@Inject
constructor(private val eventBus: EventBus, private val worldQueues: WorldQueueList) {
    internal fun open(player: Player) {
        player.ifOpenOverlay(HUD, HUD_TARGET, eventBus)
    }

    internal fun close(player: Player) {
        player.ifCloseOverlay(HUD, eventBus)
    }

    internal fun update(player: Player, status: RiftStatus) {
        player.runClientScript(
            HUD_UPDATE.asRSCM(RSCMType.CLIENTSCRIPT),
            if (status.showsEnergy) player.elementalEnergy else 0,
            if (status.showsEnergy) player.catalyticEnergy else 0,
            status.power,
            status.needed,
            status.shortcut,
            status.elemental,
            status.catalytic,
            status.guardians,
            RiftBattle.MAX_GUARDIANS,
            status.portalClock,
            status.shortcutClock,
        )
    }

    /** The portal's colours take the place of the heads-up display until [endPortalEffect]. */
    internal fun startPortalEffect(player: Player, model: Int, colour: Int) {
        if (player.portalEffectsOff) return
        close(player)
        player.ifOpenFullOverlay(PORTAL_EFFECT, eventBus)
        player.runClientScript(PORTAL_EFFECT_START.asRSCM(RSCMType.CLIENTSCRIPT), model, colour)
    }

    internal fun endPortalEffect(player: Player) {
        if (player.portalEffectsOff) return
        player.runClientScript(PORTAL_EFFECT_END.asRSCM(RSCMType.CLIENTSCRIPT))
        worldQueues.add(1) {
            if (player.isSlotAssigned) {
                player.ifCloseOverlay(PORTAL_EFFECT, eventBus)
                if (player.isInRift) open(player)
            }
        }
    }

    private companion object {
        const val HUD = "interface.gotr_hud"
        const val HUD_TARGET = "component.toplevel_osrs_stretch:overlay_hud"
        const val HUD_UPDATE = "clientscript.[clientscript,gotr_hud_update]"
        const val PORTAL_EFFECT = "interface.gotr_overlay"
        const val PORTAL_EFFECT_START = "clientscript.[clientscript,script5984]"
        const val PORTAL_EFFECT_END = "clientscript.[clientscript,script5985]"
    }
}
