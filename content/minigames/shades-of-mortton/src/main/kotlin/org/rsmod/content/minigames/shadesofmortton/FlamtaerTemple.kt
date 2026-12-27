package org.rsmod.content.minigames.shadesofmortton

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ObjectServerType
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.map.CoordGrid

private var Player.exactSanctity by intVarp("varp.temple_exact_sanctity")
private var Player.beats by intVarp("varp.temple_beats")

private var Player.repairedShown by intVarp("varp.temple_repaired_p")
private var Player.resourcesShown by intVarp("varp.temple_resources_p")
private var Player.sanctityShown by intVarp("varp.temple_sanctity_p")

internal var Player.templeResources by intVarBit("varbit.temple_resources")

internal fun locType(loc: String): ObjectServerType =
    checkNotNull(ServerCacheManager.getObject(loc.asRSCM(RSCMType.LOC)))

/** Keeps the sanctity of everyone who works on the temple, and the status in their corner. */
class FlamtaerTemple
@Inject
constructor(private val players: PlayerList, private val eventBus: EventBus) {
    private val timerId by lazy { TIMER.asRSCM(RSCMType.TIMER).toShort() }

    @OptIn(InternalApi::class)
    fun join(player: Player) {
        if (!player.ui.containsOverlay(STATUS)) {
            player.ifOpenOverlay(STATUS, "component.toplevel_osrs_stretch:overlay_hud", eventBus)
        }
        if (player.timerMap[timerId] == null) {
            player.beats = 0
            player.timer(TIMER, 1)
        }
    }

    fun beat(player: Player) {
        player.timer(TIMER, BEAT_TICKS)
        if (!isNear(player.coords)) {
            player.ifCloseOverlay(STATUS, eventBus)
        }
        if (isWorking(player)) {
            showStatus(player)
        }
        if (player.beats > 0 && player.beats % DECAY_BEATS == 0) {
            player.exactSanctity = maxOf(0, player.exactSanctity - PERCENT)
        }
        player.beats++
        if (!isWorking(player) && player.exactSanctity == 0) {
            player.clearTimer(TIMER)
        }
    }

    fun isWorking(player: Player): Boolean = player.ui.containsOverlay(STATUS)

    fun sanctity(player: Player): Int = player.exactSanctity / PERCENT

    fun mayLightAltar(player: Player): Boolean = player.exactSanctity > 0

    fun addSanctity(player: Player, amount: Int) {
        if (amount > 0 && !mayLightAltar(player)) {
            player.mes("You are now allowed to light the holy fire altar.")
        }
        player.exactSanctity = (player.exactSanctity + amount).coerceIn(0, 100 * PERCENT)
    }

    fun announce(text: String) {
        for (player in players) {
            if (isWorking(player)) {
                player.mes(text, ChatType.Spam)
            }
        }
    }

    private fun showStatus(player: Player) {
        // UNVERIFIED: the temple was whole in every recording. How it crumbles under the shades
        // and rises from rubble is unknown, so here it always stands.
        if (player.repairedShown != 100) {
            player.repairedShown = 100
        }
        val resources = (player.templeResources + RESOURCE_PERCENT - 1) / RESOURCE_PERCENT
        if (player.resourcesShown != resources) {
            player.resourcesShown = resources
        }
        val sanctity = sanctity(player)
        if (player.sanctityShown != sanctity) {
            player.sanctityShown = sanctity
        }
    }

    companion object {
        const val TIMER = "timer.flamtaer_temple"

        /** Sanctity is kept in steps of 1/280 percent, which makes every recorded change whole. */
        const val PERCENT = 280
        const val RESOURCE_PERCENT = 160

        private const val STATUS = "interface.flamtaer_status"
        private const val BEAT_TICKS = 4
        private const val DECAY_BEATS = 25

        // UNVERIFIED: the status was seen to stay 1 tile and to close 9 tiles south of the walls.
        private const val STATUS_DISTANCE = 6

        private const val WEST = 3504
        private const val EAST = 3508
        private const val SOUTH = 3314
        private const val NORTH = 3318

        fun isNear(coords: CoordGrid): Boolean = distanceTo(coords) <= STATUS_DISTANCE

        /** How many tiles [coords] is outside the walls, zero or less for the walls themselves. */
        fun distanceTo(coords: CoordGrid): Int =
            if (coords.level != 0) {
                Int.MAX_VALUE
            } else {
                maxOf(WEST - coords.x, coords.x - EAST, SOUTH - coords.z, coords.z - NORTH)
            }
    }
}
