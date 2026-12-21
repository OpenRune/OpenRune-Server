package org.rsmod.api.player.cinematic

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.aconverted.interf.IfSubType
import net.rsprot.protocol.game.outgoing.misc.client.HideLocOps
import net.rsprot.protocol.game.outgoing.misc.client.HideNpcOps
import net.rsprot.protocol.game.outgoing.misc.client.HideObjOps
import net.rsprot.protocol.game.outgoing.misc.client.MinimapToggle
import org.rsmod.api.player.output.Camera
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.ClientScripts.ccDeleteAll
import org.rsmod.api.player.output.ClientScripts.settingsSetDrawDistance
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenFullOverlay
import org.rsmod.api.player.ui.ifOpenSub
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.ui.ifSetHide
import org.rsmod.api.player.ui.ifSetText
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.enumVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player

public object Cinematic {
    private var Player.drawDistanceOverride by boolVarBit("varbit.draw_distance_max_override")
    private var Player.camMode by enumVarBit<CameraMode>("varbit.fov_clamp")
    private var Player.minimap by enumVarBit<MinimapState>("varbit.minimap_state")
    private var Player.hideTop by boolVarBit("varbit.cutscene_status")
    private var Player.hideHud by boolVarBit("varbit.gravestone_tli_hide")
    private var Player.acceptAid by boolVarBit("varbit.option_acceptaid")
    private var Player.acceptAidRestore by boolVarBit("varbit.accept_aid_restore")
    private var Player.showExtraHealthBar by intVarp("varp.hpbar_hud_show_extra_bar")

    public fun setCameraMode(player: Player, mode: CameraMode) {
        player.camMode = mode
    }

    public fun setHideToplevel(player: Player, hide: Boolean) {
        player.hideTop = hide
    }

    public fun clearHealthHud(player: Player) {
        player.showExtraHealthBar = 0
        player.ifSetHide("component.hpbar_hud:hp", hide = true)
        ccDeleteAll(player, "component.hpbar_hud:container")
    }

    public fun setHideHealthHud(player: Player, hide: Boolean) {
        player.hideHud = hide
    }

    public fun disableAcceptAid(player: Player) {
        player.acceptAidRestore = player.acceptAid
        player.acceptAid = false
    }

    public fun restoreAcceptAid(player: Player) {
        player.acceptAid = player.acceptAidRestore
        player.acceptAidRestore = false
    }

    public fun setMinimapState(player: Player, state: MinimapState, sync: Boolean = true) {
        player.minimap = state
        if (sync) {
            player.client.write(MinimapToggle(state.varValue))
        }
    }

    public fun syncMinimapState(player: Player) {
        val state = player.minimap
        player.client.write(MinimapToggle(state.varValue))
    }

    public fun setHideEntityOps(player: Player, hide: Boolean) {
        player.client.write(HideNpcOps(hide))
        player.client.write(HideLocOps(hide))
        player.client.write(HideObjOps(hide))
    }

    public fun fadeOverlay(
        player: Player,
        startColour: Int,
        startTransparency: Int,
        endColour: Int,
        endTransparency: Int,
        clientDuration: Int,
        eventBus: EventBus,
    ) {
        player.ifSetText("component.fade_overlay:message", "")
        player.ifOpenFullOverlay("interface.fade_overlay", eventBus)
        player.runClientScript(
            948,
            startColour,
            startTransparency,
            endColour,
            endTransparency,
            clientDuration,
        )
    }

    public fun closeFadeOverlay(player: Player, eventBus: EventBus) {
        player.ifCloseOverlay("interface.fade_overlay", eventBus)
    }

    // TODO: Add and publish events for these toplevel tab functions instead to allow for any
    //  "gameframe" plugin script control over what is closed and re-opened.

    public fun closeToplevelTabs(player: Player, eventBus: EventBus) {
        player.ifCloseOverlay("interface.orbs", eventBus)
        player.ifCloseOverlay("interface.xp_drops", eventBus)
        player.ifCloseOverlay("interface.combat_interface", eventBus)
        player.ifCloseOverlay("interface.stats", eventBus)
        player.ifCloseOverlay("interface.side_journal", eventBus)
        player.ifCloseOverlay("interface.inventory", eventBus)
        player.ifCloseOverlay("interface.wornitems", eventBus)
        player.ifCloseOverlay("interface.prayerbook", eventBus)
        player.ifCloseOverlay("interface.magic_spellbook", eventBus)
        player.ifCloseOverlay("interface.friends", eventBus)
        player.ifCloseOverlay("interface.account", eventBus)
        player.ifCloseOverlay("interface.settings_side", eventBus)
        player.ifCloseOverlay("interface.emote", eventBus)
        player.ifCloseOverlay("interface.music", eventBus)
    }

    public fun closeToplevelTabsLenient(
        player: Player,
        eventBus: EventBus,
        syncDrawDistance: Boolean = false,
    ) {
        player.openOrbs(eventBus)
        player.ifCloseOverlay("interface.xp_drops", eventBus)
        if (syncDrawDistance) {
            syncDrawDistance(player)
        }
        player.closeTab("interface.combat_interface", SIDE_COMBAT, eventBus)
        player.closeTab("interface.stats", SIDE_STATS, eventBus)
        player.closeTab("interface.side_journal", SIDE_JOURNAL, eventBus)
        player.closeTab("interface.inventory", SIDE_INVENTORY, eventBus)
        player.closeTab("interface.wornitems", SIDE_WORNITEMS, eventBus)
        player.closeTab("interface.prayerbook", SIDE_PRAYERBOOK, eventBus)
        player.closeTab("interface.magic_spellbook", SIDE_MAGIC_SPELLBOOK, eventBus)
        player.openTab("interface.friends", SIDE_FRIENDS, eventBus) {
            accountInfoUpdate()
        }
        player.openTab("interface.account", SIDE_ACCOUNT, eventBus)
        player.closeTab("interface.settings_side", SIDE_SETTINGS, eventBus)
        player.closeTab("interface.emote", SIDE_EMOTE, eventBus)
        player.openTab("interface.music", SIDE_MUSIC, eventBus) {
            setMusicTabEvents()
            runClientScript(MUSIC_NOW_PLAYING_TEXT)
        }
        player.runClientScript(HIGHLIGHTING_OFF)
    }

    public fun openTopLevelTabs(
        player: Player,
        eventBus: EventBus,
        syncDrawDistance: Boolean = false,
        resetCamera: Boolean = false,
    ) {
        player.openOrbs(eventBus)
        player.ifOpenSub(
            "interface.xp_drops",
            "component.toplevel_osrs_stretch:xp_drops",
            IfSubType.Overlay,
            eventBus,
        )
        if (syncDrawDistance) {
            syncDrawDistance(player)
        }
        if (resetCamera) {
            Camera.camUnlock(player, unlock = false)
            Camera.camReset(player)
        }

        player.openTab("interface.combat_interface", SIDE_COMBAT, eventBus)
        ClientScripts.playerMember(player)

        player.openTab("interface.stats", SIDE_STATS, eventBus)
        player.openTab("interface.side_journal", SIDE_JOURNAL, eventBus) {
            ClientScripts.playerMember(player)
        }
        player.openTab("interface.inventory", SIDE_INVENTORY, eventBus)
        player.openTab("interface.wornitems", SIDE_WORNITEMS, eventBus)
        player.openTab("interface.prayerbook", SIDE_PRAYERBOOK, eventBus)
        player.openTab("interface.magic_spellbook", SIDE_MAGIC_SPELLBOOK, eventBus)
        player.openTab("interface.friends", SIDE_FRIENDS, eventBus) {
            accountInfoUpdate()
        }
        player.openTab("interface.account", SIDE_ACCOUNT, eventBus)
        player.openTab("interface.logout", SIDE_LOGOUT, eventBus)
        player.openTab("interface.settings_side", SIDE_SETTINGS, eventBus)
        player.openTab("interface.emote", SIDE_EMOTE, eventBus)
        player.openTab("interface.music", SIDE_MUSIC, eventBus) {
            setMusicTabEvents()
            runClientScript(MUSIC_NOW_PLAYING_TEXT)
        }
        player.runClientScript(HIGHLIGHTING_ON)
    }

    private fun Player.openOrbs(eventBus: EventBus) {
        ifOpenSub(
            "interface.orbs",
            "component.toplevel_osrs_stretch:orbs",
            IfSubType.Overlay,
            eventBus,
        )
    }

    private fun Player.accountInfoUpdate() {
        runClientScript(
            ACCOUNT_INFO_UPDATE,
            charArrayOf('i', 'b', 'b'),
            listOf(0, 0, 0),
        )
    }

    private fun Player.closeTab(interf: String, side: Int, eventBus: EventBus) {
        ifCloseOverlay(interf, eventBus)
        setStoneEvents(side, active = false)
    }

    private fun Player.openTab(
        interf: String,
        side: Int,
        eventBus: EventBus,
        beforePublish: (Player.() -> Unit)? = null,
    ) {
        val target = "component.toplevel_osrs_stretch:${tabTarget(interf)}"
        ifOpenSub(interf, target, IfSubType.Overlay, eventBus) {
            setStoneEvents(side, active = true)
            beforePublish?.invoke(this)
        }
    }

    private fun tabTarget(interf: String): String =
        when (interf) {
            "interface.combat_interface" -> "side0"
            "interface.stats" -> "side1"
            "interface.side_journal" -> "side2"
            "interface.inventory" -> "side3"
            "interface.wornitems" -> "side4"
            "interface.prayerbook" -> "side5"
            "interface.magic_spellbook" -> "side6"
            "interface.account" -> "side8"
            "interface.friends" -> "side9"
            "interface.logout" -> "side10"
            "interface.settings_side" -> "side11"
            "interface.emote" -> "side12"
            "interface.music" -> "side13"
            else -> error("Unknown top-level tab interface: $interf")
        }

    private fun Player.setStoneEvents(side: Int, active: Boolean) {
        val count = if (active) STONE_EVENT_COUNTS.getValue(side) else 0
        ifSetEvents(
            "component.toplevel_osrs_stretch:stone$side",
            -1..-1,
            *STONE_EVENTS.take(count).toTypedArray(),
        )
    }

    private fun Player.setMusicTabEvents() {
        ifSetEvents(
            "component.music:jukebox",
            0..852,
            IfEvent.Op1,
            IfEvent.Op2,
            IfEvent.Op3,
            IfEvent.Op4,
            IfEvent.Op5,
        )
        ifSetEvents("component.music:dropdown_content", 0..7, IfEvent.Op1)
    }

    private const val ACCOUNT_INFO_UPDATE = 2498
    private const val MUSIC_NOW_PLAYING_TEXT = 3932
    private const val HIGHLIGHTING_OFF = 5485
    private const val HIGHLIGHTING_ON = 5487

    private const val SIDE_COMBAT = 0
    private const val SIDE_STATS = 1
    private const val SIDE_JOURNAL = 2
    private const val SIDE_INVENTORY = 3
    private const val SIDE_WORNITEMS = 4
    private const val SIDE_PRAYERBOOK = 5
    private const val SIDE_MAGIC_SPELLBOOK = 6
    private const val SIDE_ACCOUNT = 8
    private const val SIDE_FRIENDS = 9
    private const val SIDE_LOGOUT = 10
    private const val SIDE_SETTINGS = 11
    private const val SIDE_EMOTE = 12
    private const val SIDE_MUSIC = 13

    private val STONE_EVENTS = listOf(
        IfEvent.Op1,
        IfEvent.Op2,
        IfEvent.Op3,
        IfEvent.Op4,
        IfEvent.Op5,
        IfEvent.Op6,
    )

    private val STONE_EVENT_COUNTS = mapOf(
        SIDE_COMBAT to 1,
        SIDE_STATS to 1,
        SIDE_JOURNAL to 6,
        SIDE_INVENTORY to 1,
        SIDE_WORNITEMS to 1,
        SIDE_PRAYERBOOK to 2,
        SIDE_MAGIC_SPELLBOOK to 2,
        SIDE_ACCOUNT to 4,
        SIDE_FRIENDS to 2,
        SIDE_LOGOUT to 2,
        SIDE_SETTINGS to 4,
        SIDE_EMOTE to 1,
        SIDE_MUSIC to 1,
    )

    public fun setMaxDrawDistance(player: Player, enabled: Boolean) {
        player.drawDistanceOverride = enabled
    }

    public fun syncDrawDistance(player: Player) {
        settingsSetDrawDistance(player)
    }
}
