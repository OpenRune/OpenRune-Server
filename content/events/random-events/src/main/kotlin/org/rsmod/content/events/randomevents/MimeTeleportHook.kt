package org.rsmod.content.events.randomevents

import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.player.hook.PlayerTeleportValidateHook
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.game.entity.Player
import org.rsmod.plugin.module.PluginModule

class MimeTeleportHook @Inject constructor(private val rooms: EventVisits) :
    PlayerTeleportValidateHook {
    override fun validate(player: Player, type: TeleportType, areaChecker: AreaChecker): String? =
        DENIAL.takeIf { rooms.roomOf(player)?.event == MimeRandomEvent.EVENT }

    companion object {
        const val DENIAL = "I need to finish my performance!"
    }
}

/** Teleporting out would leave the room running, with its items in the player's inventory. */
class EventRoomTeleportHook
@Inject
constructor(private val visits: EventVisits, private val rooms: EventRooms) :
    PlayerTeleportValidateHook {
    override fun validate(player: Player, type: TeleportType, areaChecker: AreaChecker): String? =
        DENIAL.takeIf {
            rooms.room(player)?.kind in ROOMS || visits.roomOf(player)?.event in VISITS
        }

    companion object {
        const val DENIAL = "You didn't come here to do that!"
        private val ROOMS =
            setOf(EvilBobRandomEvent.KIND, MazeRandomEvent.KIND, SurpriseExamRandomEvent.KIND)
        private val VISITS =
            setOf(
                FrogRandomEvent.EVENT,
                ForesterRandomEvent.EVENT,
                GravediggerRandomEvent.EVENT,
            )
    }
}

class MimeModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerTeleportValidateHook>(MimeTeleportHook::class.java)
        addSetBinding<PlayerTeleportValidateHook>(EventRoomTeleportHook::class.java)
    }
}
