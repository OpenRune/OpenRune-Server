package org.rsmod.content.interfaces.gameframe.script

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.ui.ifOpenTop
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.resyncVar
import org.rsmod.api.script.advanced.onIfMoveSub
import org.rsmod.api.script.advanced.onIfMoveTop
import org.rsmod.api.script.onPlayerInit
import org.rsmod.api.script.onPlayerSoftQueueWithArgs
import org.rsmod.content.interfaces.gameframe.Gameframe
import org.rsmod.content.interfaces.gameframe.GameframeLoader
import org.rsmod.content.interfaces.gameframe.GameframeMove
import org.rsmod.content.interfaces.gameframe.moveGameframe
import org.rsmod.content.interfaces.gameframe.openGameframe
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

var Player.gameframeTopLevel by intVarBit("varbit.gameframe_toplevel")
private var Player.stoneArrangements by boolVarBit("varbit.resizable_stone_arrangement")
private var Player.simulateMobile by boolVarBit("varbit.osm_simulate")
private var Player.hideMobileHotkeys by boolVarBit("varbit.osm_hide_hotkeys")
lateinit var gameframes: Map<Int, Gameframe>

private val STONE_EVENTS = listOf(IfEvent.Op1, IfEvent.Op2, IfEvent.Op3, IfEvent.Op4, IfEvent.Op5, IfEvent.Op6)

class GameframeScript
@Inject
internal constructor(
    private val eventBus: EventBus,
    private val loader: GameframeLoader,
    private val worldQueues: WorldQueueList,
) : PluginScript() {

    private lateinit var moveEvents: List<MoveEvent>
    private lateinit var stoneOps: Map<String, Int>
    private lateinit var default: Gameframe
    private var mobile: Gameframe? = null
    private var Player.orbsMinimized by boolVarBit("varbit.minimap_toggle")

    override fun ScriptContext.startup() {
        loadAll()

        onPlayerInit { player.openLoginGameframe() }

        for ((topLevel, gameframe) in gameframes) {
            if (!gameframe.isGameplay) continue
            val type = ServerCacheManager.getInterface(topLevel) ?: error("Unable to get Interface")
            onIfMoveTop(type) { player.queueGameframeMove(gameframe) }
        }

        for ((target, event) in moveEvents) {
            onIfMoveSub(target) { player.sendStoneEvents(event) }
        }
        onIfMoveSub("component.toplevel_osrs_stretch:xp_drops") { player.moveXpDrops() }

        onIfMoveSub("component.toplevel_osrs_stretch:ui_highlights") {
            ClientScripts.buffBarLayoutRedraw(player)
        }

        onPlayerSoftQueueWithArgs("queue.client_mode") { player.changeGameframe(args) }
        onPlayerSoftQueueWithArgs("queue.fullscreen_map") { player.changeGameframe(args) }
    }

    private fun Player.openLoginGameframe() {
        simulateMobile = ui.clientPlatform.isMobile
        if (ui.clientPlatform.isMobile) {
            hideMobileHotkeys = false
        }
        val mobileFrame = mobile.takeIf { ui.clientPlatform.isMobile }
        if (mobileFrame != null) {
            openAndTrackGameframe(mobileFrame)
            sendAllStoneEvents()
            return
        }

        val gameframe = gameframes[gameframeTopLevel]
        if (
            gameframe != null &&
                !gameframe.mobile &&
                gameframe.isGameplay &&
                gameframe.resizable == ui.frameResizable
        ) {
            if (gameframe.resizable) {
                stoneArrangements = gameframe.stoneArrangement
            }
            ifOpenTop(gameframe.topLevel)
            openGameframe(gameframe, eventBus)
            sendAllStoneEvents()
            return
        }
        val fallback = selectFallback(ui.frameResizable, stoneArrangements) ?: default
        openAndTrackGameframe(fallback)
        sendAllStoneEvents()
    }

    private fun Player.openAndTrackGameframe(gameframe: Gameframe) {
        ui.frameResizable = gameframe.resizable
        gameframeTopLevel = gameframe.topLevel.asRSCM(RSCMType.INTERFACE)
        stoneArrangements = gameframe.stoneArrangement
        ifOpenTop(gameframe.topLevel)
        openGameframe(gameframe, eventBus)
    }

    public fun Player.queueGameframeMove(gameframe: Gameframe) {
        val settingsClientMode = ui.frameResizable != gameframe.resizable
        if (settingsClientMode) {
            runClientScript(3998, gameframe.clientMode)
        }
        val previous = gameframes.getValue(gameframeTopLevel)
        gameframeTopLevel = gameframe.topLevel.asRSCM(RSCMType.INTERFACE)
        ui.frameResizable = gameframe.resizable

        val queueDelay = if (settingsClientMode) 2 else 1
        val gameframeMove = resolveGameframeMove(from = previous, dest = gameframe)
        softQueue("queue.client_mode", queueDelay, gameframeMove)
    }

    private fun Player.sendAllStoneEvents() {
        for ((_, stone) in moveEvents) {
            sendStoneEvents(stone)
        }
    }

    private fun Player.sendStoneEvents(stone: String) {
        val ops = stoneOps[stone] ?: error("Missing enum.toplevel_stone_ops entry: $stone")
        ifSetEvents(stone, -1..-1, *STONE_EVENTS.take(ops).toTypedArray())
    }

    /** Mobile has its own orb layout, and a separate variant again for the minimised minimap. */
    private fun Player.orbsInterface(minimized: Boolean): String =
        when {
            ui.clientPlatform.isMobile && minimized -> "interface.orbs_osm_nomap"
            ui.clientPlatform.isMobile -> "interface.orbs_osm"
            minimized -> "interface.orbs_nomap"
            else -> "interface.orbs"
        }

    private fun Player.moveXpDrops() {
        ifOpenOverlay(orbsInterface(minimized = false), "component.toplevel_osrs_stretch:orbs", eventBus)
    }

    companion object {
        fun Player.resolveGameframeMove(from: Gameframe, dest: Gameframe): GameframeMove {
            val intermediate = resolveIntermediate(from, dest)
            return GameframeMove(from = from, dest = dest, intermediate = intermediate)
        }

        /*
         * This is required for emulation purposes and might also be required for an edge case within
         * the client/cs2. This can be seen when going from a fixed gameframe to a resizable one.
         * If the `resizable_stone_arrangement` has to be changed to match the target gameframe, the
         * client will receive two `if_opentop` + `if_movesub` sequences. One going from the current
         * gameframe toplevel to a gameframe toplevel that matches the current stone arrangement var
         * and is resizable, followed by a second `if_opentop` + `if_movesub` group going from this
         * intermediate gameframe to the original target gameframe.
         */
        private fun Player.resolveIntermediate(from: Gameframe, dest: Gameframe): Gameframe? {
            val requiresIntermediate =
                dest.resizable && !from.resizable && stoneArrangements != dest.stoneArrangement
            if (!requiresIntermediate) {
                return null
            }
            return gameframes.values.first {
                !it.mobile && it.hasFlags(resizable = true, stoneArrangements)
            }
        }

        private fun Gameframe.hasFlags(resizable: Boolean, stoneArrangements: Boolean): Boolean {
            return isGameplay && this.resizable == resizable && this.stoneArrangement == stoneArrangements
        }
    }

    public fun Player.changeGameframe(move: GameframeMove) {
        val (from, dest, intermediate) = move
        if (dest.resizable && from.isGameplay && dest.isGameplay) {
            stoneArrangements = dest.stoneArrangement
        }
        resyncVar("varp.chat_filter_assist")
        resyncVar("varp.settings_tracking")

        val sameGameframe = from.topLevel == dest.topLevel
        if (!sameGameframe) {
            if (intermediate != null) {
                moveGameframe(from, intermediate, eventBus)
                moveGameframe(intermediate, dest, eventBus)
            } else {
                moveGameframe(from, dest, eventBus)
            }
            val player = this
            worldQueues.add(1) {
                if (player.isSlotAssigned) {
                    ClientScripts.buffBarLayoutRedraw(player)
                }
            }
        }

        this.ifOpenOverlay(orbsInterface(orbsMinimized && dest.resizable), "component.toplevel_osrs_stretch:orbs", eventBus)
        Cinematic.syncMinimapState(this)
    }

    private fun selectFallback(resizable: Boolean, stoneArrangements: Boolean): Gameframe? {
        val desktop = gameframes.values.filterNot(Gameframe::mobile)
        val priority = desktop.firstOrNull { it.hasFlags(resizable, stoneArrangements) }
        if (priority != null) {
            return priority
        }
        return desktop.firstOrNull { it.isGameplay && it.resizable == resizable }
    }

    private fun loadAll() {
        gameframes = loader.loadGameframes()
        moveEvents = loader.loadMoveEvents().mapMoveEvents()
        stoneOps = loader.loadStoneOps()
        default = selectDefault(gameframes.values)
        mobile = gameframes.values.firstOrNull(Gameframe::mobile)
    }

    private fun Map<String, String>.mapMoveEvents(): List<MoveEvent> {
        return map { MoveEvent(it.key, it.value) }
    }

    private fun selectDefault(from: Iterable<Gameframe>): Gameframe {
        return from.single(Gameframe::isDefault)
    }

    private data class MoveEvent(val target: String, val event: String)
}
