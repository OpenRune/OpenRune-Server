package org.rsmod.content.areas.misc.tutorialisland

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.account.character.main.CharacterAccountRepository
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.db.DatabaseConnection
import org.rsmod.api.db.gateway.GameDbManager
import org.rsmod.api.db.gateway.model.GameDbResult
import org.rsmod.api.db.gateway.model.fold
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.events.PlayerTimerEvent
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.input.StringDialogInput
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.ClientScripts.toplevelSidebuttonSwitch
import org.rsmod.api.player.output.clearMapFlag
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.ui.ifCloseSub
import org.rsmod.api.player.ui.ifOpenFullOverlay
import org.rsmod.api.player.ui.ifOpenMainModal
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.ui.ifResendModal
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.ui.ifSetHide
import org.rsmod.api.player.ui.ifSetPosition
import org.rsmod.api.player.ui.ifSetText
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfToplevelButton
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.script.onVarChanged
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.api.table.MusicRow
import org.rsmod.content.quest.manager.Quest
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.Appearance
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class TutorialEntry
@Inject
constructor(
    private val protectedAccess: ProtectedAccessLauncher,
    private val guide: TutorialGuide,
    private val rules: TutorialRules,
    private val exit: TutorialExit,
    private val design: TutorialDesign,
    private val eventBus: EventBus,
    private val playerList: PlayerList,
    private val db: GameDbManager,
    private val characterRepository: CharacterAccountRepository,
    private val musicPlayer: MusicPlayer,
    private val config: ServerConfig,
) : PluginScript() {

    private var Player.newAccount by boolVarBit("varbit.new_player_account")

    override fun ScriptContext.startup() {
        onEvent<SessionStateEvent.PrepareLogin> { prepareLogin() }
        onPlayerLogin { login() }
        onEvent<StringDialogInput> { lookupName() }
        onIfModalButton("component.tutorial_displayname:name") {
            if (player.tutorialStage == TutorialStage.START) {
                player.configureNameInput()
            }
        }
        onIfModalButton("component.tutorial_displayname:set_name") { setName() }
        onIfModalButton("component.tutorial_displayname:suggestion1") { selectSuggestion(0) }
        onIfModalButton("component.tutorial_displayname:suggestion2") { selectSuggestion(1) }
        onIfModalButton("component.tutorial_displayname:suggestion3") { selectSuggestion(2) }
        onIfModalButton("component.player_design:gender_male") { setBodyType(0, 0) }
        onIfModalButton("component.player_design:gender_female") { setBodyType(1, 1) }
        onIfModalButton("component.player_design:pronouns_buttons") { selectPronouns(it.comsub) }
        for (part in DESIGN_PARTS) {
            onIfModalButton("component.player_design:${part}_left") {
                design.cycle(player, part, -1)
                soundSynth("synth.interface_select1")
            }
            onIfModalButton("component.player_design:${part}_right") {
                design.cycle(player, part, 1)
                soundSynth("synth.interface_select1")
            }
        }
        onIfModalButton("component.player_design:confirm") {
            soundSynth("synth.interface_select1")
            confirmDesign(closed = false)
        }
        onIfClose("interface.player_design") {
            protectedAccess.launch(player) { confirmDesign(closed = true) }
        }
        onIfClose("interface.tutorial_player_experience") { closeExperience(player) }
        onTabOpened("stone11", TutorialStage.SETTINGS_REQUESTED, TutorialStage.SETTINGS_OPENED)
        onTabOpened("stone1", TutorialStage.SHRIMP_CAUGHT, TutorialStage.SKILLS_VIEWED)
        onIfToplevelButton("component.toplevel_osrs_stretch:stone2") {
            if (op != IfButtonOp.Op1) {
                return@onIfToplevelButton
            }
            when {
                player.tutorialStage == TutorialStage.QUEST_GUIDE_TALKED -> {
                    guide.advance(player, TutorialStage.QUEST_LIST_OPENED)
                    toplevelSidebuttonSwitch(player, 2)
                }
                player.tutorialStage == TutorialStage.LEFT_ISLAND &&
                    player.adventurePaths == 1 ->
                    protectedAccess.launch(player) { with(exit) { calloutJon() } }
            }
        }
        onTabOpened("stone4", TutorialStage.DAGGER_EQUIP_TASK, TutorialStage.WORN_OPENED)
        onTabOpened("stone8", TutorialStage.ACCOUNT_GUIDE_TALKED, TutorialStage.ACCOUNT_MENU_OPENED)
        onTabOpened("stone5", TutorialStage.PRAYER_GUIDE_TALKED, TutorialStage.PRAYER_BOOK_OPENED)
        onTabOpened("stone6", TutorialStage.MAGIC_GUIDE_TALKED, TutorialStage.MAGIC_BOOK_OPENED)
        onIfToplevelButton("component.toplevel_osrs_stretch:stone3") {
            if (player.tutorialStage == TutorialStage.NET_GIVEN) {
                guide.advance(player, TutorialStage.INVENTORY_VIEWED)
            }
        }
        onIfToplevelButton("component.toplevel_osrs_stretch:stone0") {
            if (player.tutorialStage == TutorialStage.SWORD_EQUIPPED) {
                guide.advance(player, TutorialStage.COMBAT_TAB_OPENED)
            }
        }
        onVarChanged("varp.option_run") {
            if (player.tutorialStage == TutorialStage.QUEST_HOUSE_ENTERED &&
                !player.tutorialRunToggled
            ) {
                player.tutorialRunToggled = true
                guide.show(player, player.tutorialStage)
            }
        }
        onPlayerSoftTimer(TUTORIAL_TIMER) { tick() }
    }

    private fun ScriptContext.onTabOpened(
        stone: String,
        stage: Int,
        next: Int,
    ) {
        onIfToplevelButton("component.toplevel_osrs_stretch:$stone") {
            if (player.tutorialStage == stage) {
                guide.advance(player, next)
            }
        }
    }

    private fun reconcileInterfaces(player: Player) {
        val stage = player.tutorialStage
        val open =
            when (stage) {
                TutorialStage.WORN_OPENED ->
                    player.ui.containsModal("interface.equipment") ||
                        player.ui.containsModal("interface.equipment_side")
                TutorialStage.MINING_GUIDE_BAR -> player.ui.containsModal("interface.smithing")
                TutorialStage.LADDER_UP ->
                    player.ui.containsOverlay("interface.bankside") ||
                        player.ui.containsModal("interface.bankmain")
                else -> return
            }
        if (player.tutorialInterfaceStage != stage) {
            player.tutorialInterfaceStage = stage
            player.tutorialInterfaceWasOpen = open
            return
        }
        if (player.tutorialInterfaceWasOpen) {
            if (!open) {
                player.tutorialInterfaceWasOpen = false
            }
            return
        }
        if (!open) {
            return
        }
        when (stage) {
            TutorialStage.WORN_OPENED -> {
                player.tutorialCombatLogin = 1
                guide.advance(player, TutorialStage.EQUIPMENT_STATS_OPENED)
            }
            TutorialStage.MINING_GUIDE_BAR -> {
                guide.advance(player, TutorialStage.ANVIL_OPENED)
                guide.showSmithingMenuOpened(player)
                TutorialHighlights.smithingDagger(player)
            }
            TutorialStage.LADDER_UP -> guide.advance(player, TutorialStage.BANK_OPENED)
        }
    }

    private fun SessionStateEvent.PrepareLogin.prepareLogin() {
        val startTutorial =
            player.newAccount &&
                player.tutorialStage == 0 &&
                config.gameplay.tutorialIslandStart
        if (player.inTutorial || startTutorial) {
            TutorialTabs.selectQuestTab(player)
        }
        if (!startTutorial) {
            return
        }
        player.coords = TutorialCoords.START
        player.tutorialStage = TutorialStage.START
        player.displayNameStatus = 1
        player.comStance = 0
        player.bound = true
    }

    private fun SessionStateEvent.Login.login() {
        if (player.newAccount &&
            player.tutorialStage == 0 &&
            !config.gameplay.tutorialIslandStart
        ) {
            protectedAccess.launch(player) { with(exit) { completeOnCreation() } }
            return
        }
        if (player.inTutorial) {
            player.musicUnlockTextSuppressed = true
            musicPlayer.initializeSession(player)
            val inDungeon =
                player.tutorialStage >= TutorialStage.LADDER_DOWN &&
                    player.tutorialStage < TutorialStage.LADDER_UP
            val track = if (inDungeon) "dbrow.music_scape_cave" else "dbrow.music_newbie_melody"
            musicPlayer.unlockAndPlay(player, MusicRow.getRow(track))
        }
        TutorialTabs.sync(player, eventBus)
        if (!player.inTutorial) {
            return
        }
        seedTutorialBank(player)
        if (player.tutorialStage <= TutorialStage.START) {
            player.bound = true
            player.hasDisplayNameTransmitter = false
            if (player.displayNameStatus < 5) {
                player.beginName()
            } else {
                player.beginDesign()
            }
        } else {
            player.hasDisplayNameTransmitter = true
            player.resumeTutorial()
        }
    }

    private fun Player.resumeTutorial() {
        ifOpenFullOverlay("interface.tutorial_overlay", eventBus)
        ifSetHide("component.tutorial_overlay:noclick", true)
        guide.apply(this, tutorialStage)
        softTimer(TUTORIAL_TIMER, 1)
    }

    private fun Player.beginDesign() {
        protectedAccess.launch(this) {
            if (player.tutorialStage > TutorialStage.START) {
                return@launch
            }
            player.ifOpenFullOverlay("interface.tutorial_overlay", eventBus)
            player.ifSetHide("component.tutorial_overlay:noclick", false)
            player.ifSetHide("component.tutorial_overlay:hint_layer", true)
            openDesign()
        }
    }

    private fun seedTutorialBank(player: Player) {
        if (player.tutorialStage >= TutorialStage.BANK_OPENED) {
            return
        }
        val bank = player.invMap.getOrPut("inv.bank")
        if (bank.count(TutorialObj.COINS) == 0) {
            player.invAdd(bank, TutorialObj.COINS, 25)
        }
    }

    private fun Player.beginName() {
        protectedAccess.launch(this) {
            if (player.tutorialStage > TutorialStage.START) {
                return@launch
            }
            player.ifOpenFullOverlay("interface.tutorial_overlay", eventBus)
            player.ifSetHide("component.tutorial_overlay:noclick", false)
            player.ifSetHide("component.tutorial_overlay:hint_layer", true)
            mesOverlay(
                "<col=0000ff>Setting your name</col><br>Before you get started, you'll need to " +
                    "set a display name. Please use the open interface to set one.",
            )
            ifOpenMainModal("interface.tutorial_displayname")
            player.ifSetText(
                "component.tutorial_displayname:status",
                "Please look up a name to see whether it is available.",
            )
            player.configureNameInput()
            player.softTimer(TUTORIAL_TIMER, 1)
        }
    }

    private fun Player.configureNameInput() {
        runClientScript(
            NAME_ALLOW_INPUT,
            NAME_LOOK_UP.asRSCM(RSCMType.COMPONENT),
            NAME_SET.asRSCM(RSCMType.COMPONENT),
            NAME_TEXT.asRSCM(RSCMType.COMPONENT),
            NAME_HIGHLIGHT.asRSCM(RSCMType.COMPONENT),
            NAME_INPUT.asRSCM(RSCMType.COMPONENT),
            1,
        )
    }

    @OptIn(InternalApi::class)
    private fun StringDialogInput.lookupName() {
        if (player.tutorialStage != TutorialStage.START) {
            return
        }
        val name = text.trim()
        player.attr[CANDIDATE_NAME] = name
        player.displayNameStatus = 2
        val token = (player.tutorialNameLookupToken + 1) and NAME_TOKEN_MASK
        player.tutorialNameLookupToken = token
        player.runClientScript(
            NAME_PUSH_NAME,
            NAME_LOOK_UP.asRSCM(RSCMType.COMPONENT),
            NAME_SET.asRSCM(RSCMType.COMPONENT),
            NAME_TEXT.asRSCM(RSCMType.COMPONENT),
            NAME_HIGHLIGHT.asRSCM(RSCMType.COMPONENT),
            NAME_INPUT.asRSCM(RSCMType.COMPONENT),
            name,
        )
        protectedAccess.launchLenient(player) {
            delay(NAME_LOOKUP_DELAY_TICKS)
            if (player.tutorialStage != TutorialStage.START ||
                player.tutorialNameLookupToken != token ||
                !player.ui.containsModal("interface.tutorial_displayname")
            ) {
                return@launchLenient
            }
            if (!validName(name)) {
                sendNameStatus(player, name, available = false, invalid = true)
                return@launchLenient
            }
            val onlineTaken =
                playerList.any { it !== player && it.displayName.equals(name, ignoreCase = true) }
            if (onlineTaken) {
                sendNameStatus(player, name, available = false)
                return@launchLenient
            }
            val uid = player.uid
            val characterId = player.characterId
            db.request(
                request = { connection: DatabaseConnection ->
                    GameDbResult.Ok(
                        characterRepository.isDisplayNameTaken(connection, name, characterId)
                    )
                },
                response = { result ->
                    val current = uid.resolve(playerList) ?: return@request
                    if (current.tutorialStage != TutorialStage.START ||
                        current.tutorialNameLookupToken != token ||
                        !current.ui.containsModal("interface.tutorial_displayname")
                    ) {
                        return@request
                    }
                    result.fold(
                        onOk = { taken -> sendNameStatus(current, name, available = !taken) },
                        onErr = {
                            current.displayNameStatus = 1
                            current.ifSetText(
                                "component.tutorial_displayname:status",
                                "Unable to check that display name right now. Please try again.",
                            )
                        },
                    )
                },
            )
        }
    }

    private fun sendNameStatus(
        player: Player,
        name: String,
        available: Boolean,
        invalid: Boolean = false,
    ) {
        if (invalid) {
            player.displayNameStatus = 1
            player.ifSetText(
                "component.tutorial_displayname:status",
                "Sorry, the display name <col=ffffff>$name</col> is <col=ff0000>not valid</col>.",
            )
            return
        }
        if (available) {
            player.displayNameStatus = 4
            player.ifSetText(
                "component.tutorial_displayname:status",
                "Great! The display name <col=ffffff>$name</col> is <col=00ff00>available</col>!" +
                    "<br>You may set this name now, or enter another to look up.",
            )
            player.ifSetHide("component.tutorial_displayname:suggestions", true)
            player.ifSetPosition("component.tutorial_displayname:status", 0, 131)
            return
        }
        player.displayNameStatus = 1
        val shortText =
            "Sorry, the display name <col=ffffff>$name</col> is <col=ff0000>not available</col>."
        player.ifSetText("component.tutorial_displayname:status", shortText)
        player.ifSetText(
            "component.tutorial_displayname:status",
            "$shortText<br>Try clicking one of our suggestions, instead:",
        )
        player.ifSetHide("component.tutorial_displayname:suggestions", false)
        val suggestions = suggestions(player, name)
        player.attr[SUGGESTIONS] = suggestions
        player.ifSetText("component.tutorial_displayname:suggestion1", suggestions[0])
        player.ifSetText("component.tutorial_displayname:suggestion2", suggestions[1])
        player.ifSetText("component.tutorial_displayname:suggestion3", suggestions[2])
        player.ifSetPosition("component.tutorial_displayname:status", 0, 118)
    }

    private fun ProtectedAccess.selectSuggestion(index: Int) {
        val suggestions = player.attr[SUGGESTIONS] ?: return
        player.attr[CANDIDATE_NAME] = suggestions.getOrNull(index) ?: return
        player.displayNameStatus = 4
        setName()
    }

    @OptIn(InternalApi::class)
    private fun ProtectedAccess.setName() {
        if (player.tutorialStage != TutorialStage.START) {
            return
        }
        val name = player.attr[CANDIDATE_NAME]
        if (name == null || player.displayNameStatus != 4) {
            player.ifSetText("component.tutorial_displayname:status", "Please look up a name first.")
            return
        }
        if (!validName(name)) {
            player.ifSetText("component.tutorial_displayname:status", "Please look up a name first.")
            return
        }
        if (playerList.any { it !== player && it.displayName.equals(name, ignoreCase = true) }) {
            player.ifSetText("component.tutorial_displayname:status", "That name is not available.")
            return
        }
        val token = (player.tutorialNameLookupToken + 1) and NAME_TOKEN_MASK
        player.tutorialNameLookupToken = token
        val uid = player.uid
        val characterId = player.characterId
        db.request(
            request = { connection: DatabaseConnection ->
                GameDbResult.Ok(
                    characterRepository.assignDisplayNameIfAvailable(connection, name, characterId)
                )
            },
            response = { result ->
                val current = uid.resolve(playerList) ?: return@request
                if (current.tutorialStage != TutorialStage.START ||
                    current.tutorialNameLookupToken != token ||
                    current.attr[CANDIDATE_NAME] != name ||
                    current.displayNameStatus != 4
                ) {
                    return@request
                }
                result.fold(
                    onOk = { assigned ->
                        if (!assigned) {
                            current.ifSetText(
                                "component.tutorial_displayname:status",
                                "That name is not available.",
                            )
                            return@request
                        }
                        protectedAccess.launchLenient(current) { confirmSetName(name) }
                    },
                    onErr = {
                        current.ifSetText(
                            "component.tutorial_displayname:status",
                            "Unable to check that display name right now. Please try again.",
                        )
                    },
                )
            },
        )
    }

    private suspend fun ProtectedAccess.confirmSetName(name: String) {
        if (player.tutorialStage != TutorialStage.START) {
            return
        }
        player.displayName = name
        player.displayNameStatus = 5
        player.ifSetText("component.tutorial_displayname:status", "Requesting...")
        delay(NAME_CONFIRM_FIRST_DELAY_TICKS)
        if (player.tutorialStage != TutorialStage.START) {
            return
        }
        player.displayNameChangedThisSession = true
        player.runClientScript(NAME_SET_COMPLETE)
        soundSynth("synth.found_gem")
        player.ifSetHide("component.tutorial_overlay:noclick", true)
        delay(NAME_CONFIRM_SECOND_DELAY_TICKS)
        if (player.tutorialStage != TutorialStage.START) {
            return
        }
        player.hasDisplayNameTransmitter = true
        ifCloseSub("interface.tutorial_displayname")
        player.ifOpenFullOverlay("interface.tutorial_overlay", eventBus)
        player.ifSetHide("component.tutorial_overlay:noclick", true)
        player.attr.remove(CANDIDATE_NAME)
        player.attr.remove(SUGGESTIONS)
        openDesign()
    }

    private suspend fun ProtectedAccess.openDesign() {
        player.playerDesignBodyType = player.appearance.bodyType
        player.transmitPronouns = player.appearance.pronoun
        player.ifSetHide("component.tutorial_overlay:noclick", false)
        mesOverlay(
            "<col=0000ff>Setting your appearance</col><br>Before you get started, you'll need to " +
                "set the appearance of your character. Please use the open interface to set " +
                "your appearance.",
        )
        ifOpenMainModal("interface.player_design")
        player.ifSetEvents(
            "component.player_design:pronouns_buttons",
            1..3,
            IfEvent.Op1,
        )
    }

    private fun ProtectedAccess.setBodyType(bodyType: Int, pronoun: Int) {
        design.setGender(player, bodyType, pronoun)
        soundSynth("synth.interface_select1")
    }

    private fun ProtectedAccess.selectPronouns(option: Int) {
        val pronoun =
            (option - 1).coerceIn(Appearance.PRONOUN_HE, Appearance.PRONOUN_THEY)
        player.transmitPronouns = pronoun
        player.appearance.pronoun = pronoun
        soundSynth("synth.interface_select1")
    }

    private suspend fun ProtectedAccess.confirmDesign(closed: Boolean) {
        if (player.tutorialStage != TutorialStage.START || player.tutorialDesignDone) {
            return
        }
        player.tutorialDesignDone = true
        player.appearance.bodyType = player.playerDesignBodyType
        player.appearance.pronoun = player.transmitPronouns
        if (!closed && player.ui.containsModal("interface.player_design")) {
            ifCloseSub("interface.player_design")
        }
        player.ifSetHide("component.tutorial_overlay:noclick", true)
        mesOverlay(
            "<col=0000ff>Past Experience</col><br>Before you get started, please use the open " +
                "interface to select your experience with Old School RuneScape.",
        )
        player.tutorialExperienceChosen = false
        ifOpenMainModal("interface.tutorial_player_experience")
        player.ifSetEvents(
            "component.tutorial_player_experience:content",
            0..3,
            IfEvent.PauseButton,
        )
        player.ifSetHide("component.tutorial_overlay:noclick", false)
        while (true) {
            val input = coroutine.pause(ResumePauseButtonInput::class)
            if (player.tutorialStage != TutorialStage.START) {
                return
            }
            if (!input.isComponentType("component.tutorial_player_experience:content")) {
                continue
            }
            val experience = TutorialExperience.fromSlot(input.subcomponent) ?: continue
            player.tutorialExperience = experience
            player.tutorialExperienceChosen = true
            break
        }
        if (player.tutorialStage != TutorialStage.START) {
            return
        }
        player.bound = false
        player.ifSetHide("component.tutorial_overlay:noclick", true)
        guide.advance(player, TutorialStage.EXPERIENCE_SELECTED)
        if (player.ui.containsModal("interface.tutorial_player_experience")) {
            ifCloseSub("interface.tutorial_player_experience")
        }
        player.softTimer(TUTORIAL_TIMER, 1)
    }

    private fun closeExperience(player: Player) {
        if (player.tutorialStage != TutorialStage.START || player.tutorialExperienceChosen) {
            return
        }
        player.bound = false
        player.ifSetHide("component.tutorial_overlay:noclick", true)
        guide.advance(player, TutorialStage.EXPERIENCE_SELECTED)
        player.softTimer(TUTORIAL_TIMER, 1)
    }

    private fun PlayerTimerEvent.Soft.tick() {
        if (!player.inTutorial) {
            return
        }
        ensureCreationState(player)
        guide.refreshCombatArrow(player)
        reconcileInterfaces(player)
        rules.nextStage(player)?.let { next ->
            guide.advance(player, next)
            when (next) {
                TutorialStage.DAGGER_SMITHED -> TutorialHighlights.clearSmithingDagger(player)
                TutorialStage.DAGGER_EQUIPPED -> TutorialHighlights.clearItems(player)
                TutorialStage.SWORD_EQUIPPED -> {
                    player.comStance = 1
                    TutorialHighlights.clearItems(player)
                }
            }
        }
        if (player.tutorialStage == TutorialStage.WIND_STRIKE_RESOLVED) {
            protectedAccess.launch(player) {
                val quest = Quest.get("quest_learningtheropes")
                if (quest != null && !quest.isQuestCompleted(player)) {
                    quest.completeQuest(this)
                }
                TutorialHighlights.clearWindStrike(player)
                guide.advance(player, TutorialStage.COMPLETE)
            }
        }
        player.softTimer(TUTORIAL_TIMER, 1)
    }

    private fun ensureCreationState(player: Player) {
        if (player.tutorialStage != TutorialStage.START) {
            return
        }
        player.bound = true
        val blockedWalk = player.routeDestination.isNotEmpty() || player.routeRequest != null
        if (blockedWalk) {
            player.routeRequest = null
            player.routeDestination.clear()
            player.clearMapFlag()
        }
        if (player.displayNameStatus < 5) {
            player.hasDisplayNameTransmitter = false
            if (blockedWalk && player.ifResendModal("interface.tutorial_displayname")) {
                player.displayNameStatus = 1
                player.configureNameInput()
                player.ifSetText(
                    "component.tutorial_displayname:status",
                    "Please look up a name to see whether it is available.",
                )
                return
            }
            if (player.ui.containsModal("interface.tutorial_displayname")) {
                return
            }
            player.displayNameStatus = 1
            player.ifOpenMainModal("interface.tutorial_displayname", eventBus)
            player.configureNameInput()
            player.ifSetText(
                "component.tutorial_displayname:status",
                "Please look up a name to see whether it is available.",
            )
            return
        }
        if (!blockedWalk) {
            return
        }
        if (player.ui.containsModal("interface.player_design")) {
            player.ifResendModal("interface.player_design")
            player.ifSetEvents("component.player_design:pronouns_buttons", 1..3, IfEvent.Op1)
        } else if (player.ui.containsModal("interface.tutorial_player_experience")) {
            player.ifResendModal("interface.tutorial_player_experience")
            player.ifSetEvents(
                "component.tutorial_player_experience:content",
                0..3,
                IfEvent.PauseButton,
            )
        }
    }

    private fun ProtectedAccess.mesOverlay(text: String) {
        player.openMesOverlay()
        player.chatoverlayAllowMesOverlap = 1
        player.runClientScript(MESOVERLAY, text)
    }

    private fun Player.openMesOverlay() {
        ifOpenOverlay("interface.mesoverlay", "component.chatbox:chatoverlay", eventBus)
    }

    private fun validName(name: String): Boolean {
        if (name.length !in 1..12) {
            return false
        }
        if (name != name.trim()) {
            return false
        }
        return name.all { it.isLetterOrDigit() || it == ' ' } && !name.contains("  ")
    }

    private fun suggestions(player: Player, name: String): List<String> {
        val result = mutableListOf<String>()
        val taken =
            playerList
                .filter { it !== player }
                .map { it.displayName.lowercase() }
                .toSet()
        var attempts = 0
        while (result.size < 3 && attempts < 200) {
            attempts++
            val candidate = randomSuggestion()
            if (!validName(candidate)) {
                continue
            }
            if (candidate.lowercase() in taken ||
                result.any { it.equals(candidate, ignoreCase = true) }
            ) {
                continue
            }
            result += candidate
        }
        while (result.size < 3) {
            val base = name.filter { it.isLetterOrDigit() }.take(7).ifBlank { "Adventurer" }
            val candidate = (base + randomDigits(4)).take(12)
            if (result.none { it.equals(candidate, ignoreCase = true) }) {
                result += candidate
            }
        }
        return result
    }

    private fun randomSuggestion(): String {
        val word = SUGGESTION_WORDS.random()
        val digits = randomDigits(2 + SUGGESTION_RANDOM.nextInt(2))
        return when (SUGGESTION_RANDOM.nextInt(3)) {
            0 -> (randomDigits(2) + word).take(12)
            1 -> (word + digits).take(12)
            else -> (randomDigits(1) + word + digits).take(12)
        }
    }

    private fun randomDigits(count: Int): String =
        buildString(count) { repeat(count) { append(SUGGESTION_RANDOM.nextInt(10)) } }

    private companion object {
        private const val TUTORIAL_TIMER = "timer.tutorial_island"
        private val SUGGESTION_RANDOM = kotlin.random.Random.Default
        private val SUGGESTION_WORDS =
            listOf(
                "armsmith",
                "Huntblast",
                "devoid",
                "Brightpath",
                "Stormblade",
                "Frostward",
                "Shadowfox",
                "Wildfire",
                "Ironvale",
                "Swiftbow",
                "Moonstone",
                "Oakheart",
            )
        private val MESOVERLAY =
            "clientscript.[clientscript,mesoverlay]".asRSCM(RSCMType.CLIENTSCRIPT)
        private val DESIGN_PARTS =
            listOf(
                "head",
                "jaw",
                "torso",
                "arms",
                "hands",
                "legs",
                "feet",
                "hair",
                "torso_col",
                "legs_col",
                "feet_col",
                "skin",
            )
        private const val NAME_LOOKUP_DELAY_TICKS = 2
        private const val NAME_CONFIRM_FIRST_DELAY_TICKS = 4
        private const val NAME_CONFIRM_SECOND_DELAY_TICKS = 1
        private const val NAME_TOKEN_MASK = 0xFF
        private val CANDIDATE_NAME = AttributeKey<String>(temp = true)
        private val SUGGESTIONS = AttributeKey<List<String>>(temp = true)
        private val NAME_ALLOW_INPUT =
            "clientscript.[clientscript,tutorial_displayname_allow_input]".asRSCM(RSCMType.CLIENTSCRIPT)
        private val NAME_PUSH_NAME =
            "clientscript.[clientscript,tutorial_displayname_push_name]".asRSCM(RSCMType.CLIENTSCRIPT)
        private val NAME_SET_COMPLETE =
            "clientscript.[clientscript,script4145]".asRSCM(RSCMType.CLIENTSCRIPT)
        private const val NAME_LOOK_UP = "component.tutorial_displayname:look_up_name"
        private const val NAME_SET = "component.tutorial_displayname:set_name"
        private const val NAME_TEXT = "component.tutorial_displayname:name_text"
        private const val NAME_HIGHLIGHT = "component.tutorial_displayname:name_highlight"
        private const val NAME_INPUT = "component.tutorial_displayname:name"
    }
}
