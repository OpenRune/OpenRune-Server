package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.table.PyramidPlunderRoomRow
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player

@Singleton
class PlunderRuns
@Inject
constructor(
    private val eventBus: EventBus,
    private val doors: PlunderDoors,
    private val monsters: PlunderMonsters,
) {
    fun ProtectedAccess.start() {
        doors.shuffleTombDoors()
        player.plunderTicks = 0
        player.plunderedBefore = true
        enterRoom(PlunderRooms.first)
        player.ifOpenOverlay(OVERLAY, OVERLAY_TARGET, eventBus)
        player.softTimer(TIMER, FIRST_COUNT_TICKS)
    }

    fun ProtectedAccess.enterRoom(room: PyramidPlunderRoomRow) {
        monsters.despawn(player)
        player.prepareRoom(room)
        telejump(room.entry, TeleportType.Exempt)
    }

    fun ProtectedAccess.leave() {
        end(player)
        telejump(PlunderRooms.OUTSIDE, TeleportType.Exempt)
    }

    /** Ends the run wherever the player is, without moving them. */
    fun end(player: Player) {
        if (!player.isPlundering) return
        monsters.despawn(player)
        player.clearPlunder()
        player.clearSoftTimer(TIMER)
        player.ifCloseOverlay(OVERLAY, eventBus)
    }

    /**
     * The overlay's bar runs by itself but restarts from the varbit whenever its varp is sent,
     * which every door, chest and sarcophagus does, so the count has to be right on every tick.
     */
    fun tick(player: Player) {
        if (!player.isPlundering) {
            player.clearSoftTimer(TIMER)
            return
        }
        if (player.plunderTicks == 0) player.softTimer(TIMER, 1)
        player.plunderTicks++
        if (player.plunderTicks >= RUN_TICKS) {
            player.clearSoftTimer(TIMER)
            player.mes("Your time is up...", ChatType.Spam)
            player.strongQueue(TIME_UP_QUEUE, 1)
        }
    }

    companion object {
        const val TIMER = "timer.pyramid_plunder"
        const val TIME_UP_QUEUE = "queue.pyramid_plunder_time_up"
        const val RUN_TICKS = 500
        private const val FIRST_COUNT_TICKS = 2
        private const val OVERLAY = "interface.ntk_overlay"
        private const val OVERLAY_TARGET = "component.toplevel_osrs_stretch:overlay_hud"
    }
}
