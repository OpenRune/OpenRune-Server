package org.rsmod.content.interfaces.worldmap

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.script.onWorldMapClick
import org.rsmod.content.interfaces.gameframe.script.GameframeScript.Companion.resolveGameframeMove
import org.rsmod.content.interfaces.gameframe.script.gameframeTopLevel
import org.rsmod.content.interfaces.gameframe.script.gameframes
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private const val MAP_INTERFACE = "interface.worldmap"
private const val POSITION_TIMER = "timer.worldmap_position"
private const val POSITION_INTERVAL = 3

private var Player.lastMapPosition by intVarp("varp.worldmap_last_position")

fun Player.openWorldMapOverlay(eventBus: EventBus) {
    sendWorldMapPosition()
    ifOpenOverlay(MAP_INTERFACE, eventBus)
    softTimer(POSITION_TIMER, POSITION_INTERVAL)
}

private fun Player.worldMapCoords(): CoordGrid = worldEntity?.coords ?: coords

private fun Player.sendWorldMapPosition() {
    val mapCoords = worldMapCoords()
    if (worldEntity == null) {
        ClientScripts.worldMapTransmitData(this)
    } else {
        runClientScript(
            "clientscript.[clientscript,worldmap_transmitdata]".asRSCM(RSCMType.CLIENTSCRIPT),
            mapCoords.packed,
        )
    }
    lastMapPosition = mapCoords.packed
}

class WorldMapScript @Inject constructor(
    private val eventBus: EventBus
) : PluginScript() {

    private var Player.isFullScreenMap by boolVarBit("varbit.fullscreen_worldmap")
    private var Player.orbsMinimized by boolVarBit("varbit.minimap_toggle")
    private var Player.osmMinimapMinimized by boolVarBit("varbit.osm_minimap_toggle")

    private val synthSound = "synth.interface_select1"

    private val worldMapOrb = "component.orbs:worldmap"
    private val worldMapClose = "component.worldmap:close"

    private val fullscreenTopLevel = "interface.toplevel_display"

    private val mobileControl = "component.toplevel_osm:control"
    private val mobilePaneRedirect = "enum.mobile_pane_redirect"
    private val scriptToplevelResize = 904

    override fun ScriptContext.startup() {
        onPlayerLogin {
            player.orbsMinimized = false
        }
        onIfOverlayButton(worldMapOrb) { player.openMap(it.op) }
        onIfOverlayButton("component.orbs_nomap:worldmap") { player.openMap(it.op) }
        onIfOverlayButton("component.orbs_osm:worldmap") { player.openMap(it.op) }
        onIfOverlayButton("component.orbs_osm_nomap:worldmap") { player.openMap(it.op) }

        onIfOverlayButton(worldMapClose) { player.closeMap() }
        onIfClose(MAP_INTERFACE) { player.clearSoftTimer(POSITION_TIMER) }
        onPlayerSoftTimer(POSITION_TIMER) {
            val coords = player.worldMapCoords()
            val aboard = player.worldEntity != null
            if (
                coords.packed != player.lastMapPosition &&
                    (aboard || !RegionRegistry.inWorkingArea(coords))
            ) {
                player.sendWorldMapPosition()
            }
        }
        onWorldMapClick(Rights.ADMINISTRATOR) {
            if (player.worldEntity == null) {
                telejump(it.coord, TeleportType.Exempt)
            }
        }
    }

    private fun Player.openMap(option: IfButtonOp) {
        if (ui.contains(MAP_INTERFACE)) return

        soundSynth(synthSound)

        when (option) {
            IfButtonOp.Op2 -> openWorldMapOverlay(eventBus)
            // Mobile has no fullscreen map toplevel, so its "open" op reuses the overlay.
            IfButtonOp.Op3 -> if (ui.clientPlatform.isMobile) openWorldMapOverlay(eventBus) else openFullscreen()
            IfButtonOp.Op4 -> if (ui.clientPlatform.isMobile) toggleMobileMinimap() else toggleMinimap()
            else -> error("Invalid option on world map: $option")
        }
    }

    private fun Player.toggleMinimap() {
        val orbs = if (orbsMinimized) "interface.orbs" else "interface.orbs_nomap"
        ifOpenOverlay(orbs, "component.toplevel_osrs_stretch:orbs", eventBus)
        orbsMinimized = !orbsMinimized
    }

    private fun Player.toggleMobileMinimap() {
        osmMinimapMinimized = !osmMinimapMinimized
        val orbs = if (osmMinimapMinimized) "interface.orbs_osm_nomap" else "interface.orbs_osm"
        ifOpenOverlay(orbs, "component.toplevel_osrs_stretch:orbs", eventBus)
        runClientScript(
            scriptToplevelResize,
            mobileControl.asRSCM(RSCMType.COMPONENT),
            mobilePaneRedirect.asRSCM(RSCMType.ENUM),
        )
    }

    private fun Player.closeMap() {
        if (isFullScreenMap) {
            moveGameframe(toFullscreen = false)
            isFullScreenMap = false
            anim("seq.qip_watchtower_stop_reading_scroll")
        }
        ifCloseOverlay(MAP_INTERFACE, eventBus)
    }

    private fun Player.openFullscreen() {
        anim("seq.qip_watchtower_read_scroll")
        openWorldMapOverlay(eventBus)
        moveGameframe(toFullscreen = true)
        isFullScreenMap = true
    }

    private fun Player.moveGameframe(toFullscreen: Boolean) {
        val fullscreen = gameframes.values.first { it.topLevel == fullscreenTopLevel }
        val normal = gameframes.getValue(gameframeTopLevel)

        val (from, to) = if (toFullscreen) {
            normal to fullscreen
        } else {
            fullscreen to normal
        }

        val move = resolveGameframeMove(from = from, dest = to)
        softQueue("queue.fullscreen_map", 1, move)

        delay(2)
    }
}
