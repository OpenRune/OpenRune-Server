package org.rsmod.content.areas.godwars

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.instances.InstanceAttributes
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.events.InstancePlayerJoinUnboundEvent
import org.rsmod.api.instances.events.InstancePlayerLeaveUnboundEvent
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.table.InstanceSettingsRow
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GodwarsOverlayScript
@Inject
constructor(
    private val eventBus: EventBus,
    private val instances: InstanceManager,
    private val areas: AreaChecker,
) : PluginScript() {
    /**
     * The overlay's client script hides the killcount layer unless the player stands in the
     * dungeon's map squares. Boss rooms are on dynamic map, so this flag stands in for that check.
     */
    private var Player.inBossInstance by boolVarBit("varbit.godwars_instance")

    override fun ScriptContext.startup() {
        val bossKeys =
            BOSS_INSTANCE_ROWS.mapTo(mutableSetOf()) { InstanceSettingsRow.getRow(it).key }
        val essenceCounters = ESSENCE_COUNTERS.map { key ->
            checkNotNull(ServerCacheManager.getVarbit(key.asRSCM(RSCMType.VARBIT)))
        }

        fun clearEssence(player: Player) {
            for (counter in essenceCounters) {
                if (player.vars[counter] != 0) {
                    VarPlayerIntMapSetter.set(player, counter, 0)
                }
            }
        }

        onArea(DUNGEON) {
            player.ifOpenOverlay(
                "interface.godwars_overlay",
                "component.toplevel_osrs_stretch:overlay_hud",
                eventBus,
            )
            val sessionKey = instances.sessionForPlayer(player)?.key
            player.inBossInstance = sessionKey != null && sessionKey in bossKeys
        }

        onAreaExit(DUNGEON) {
            player.ifCloseOverlay("interface.godwars_overlay", eventBus)
            if (!player.pendingLogout && !player.forceDisconnect) {
                clearEssence(player)
            }
        }

        onPlayerLogout {
            if (essenceCounters.none { player.vars[it] != 0 }) return@onPlayerLogout

            // A pending logout can force an area exit before a queued death moves the player.
            val coords = player.coords
            val logoutCoords =
                if (RegionRegistry.inWorkingArea(coords)) {
                    player.attr[InstanceAttributes.LOGIN_EXIT_COORD]?.let(::CoordGrid) ?: coords
                } else {
                    coords
                }
            if (!areas.inArea(DUNGEON, logoutCoords)) {
                clearEssence(player)
            }
        }

        onEvent<InstancePlayerJoinUnboundEvent> {
            if (key in bossKeys) {
                player.inBossInstance = true
            }
        }

        onEvent<InstancePlayerLeaveUnboundEvent> {
            if (key in bossKeys) {
                player.inBossInstance = false
            }
        }
    }

    private companion object {
        const val DUNGEON = "area.godwars_dungeon"

        val ESSENCE_COUNTERS =
            listOf(
                "varbit.godwars_counter_bandos",
                "varbit.godwars_counter_armadyl",
                "varbit.godwars_counter_saradomin",
                "varbit.godwars_counter_zamorak",
                "varbit.godwars_counter_zaros",
            )

        val BOSS_INSTANCE_ROWS =
            listOf(
                "dbrow.instance_graardor",
                "dbrow.instance_kreearra",
                "dbrow.instance_zilyana",
                "dbrow.instance_kril",
            )
    }
}
