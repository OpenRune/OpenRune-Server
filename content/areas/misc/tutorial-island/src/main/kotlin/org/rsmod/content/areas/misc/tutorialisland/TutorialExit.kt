package org.rsmod.content.areas.misc.tutorialisland

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.BaseMesAnims
import org.rsmod.api.player.output.Camera
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.UpdateRun
import org.rsmod.api.player.output.clearMapFlag
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.ifClose
import org.rsmod.api.player.ui.ifCloseSub
import org.rsmod.api.player.ui.ifSetHide
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.table.TutorialCompletionKitRow
import org.rsmod.content.quest.manager.Quest
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.map.zone.ZoneKey

internal class TutorialExit
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val eventBus: EventBus,
) {

    suspend fun ProtectedAccess.complete() {
        if (player.tutorialStage != TutorialStage.READY_TO_LEAVE) {
            return
        }
        val kit = prepareExitKit() ?: return
        val quest = Quest.get("quest_learningtheropes")
        if (quest != null && !quest.isQuestCompleted(player)) {
            quest.completeQuest(this)
        }
        player.applyCompletedState()
        val calloutJon = player.canCalloutJon()
        val wasBound = player.bound
        if (calloutJon) {
            player.routeDestination.clear()
            player.clearMapFlag()
            player.bound = true
        }
        try {
            delay(KIT_DELAY_TICKS)
            var granted = player.grantTutorialExitKit(kit)
            if (!granted && player.clearTutorialExitInventory(player.invMap.getOrPut("inv.bank"))) {
                granted = player.grantTutorialExitKit(kit)
            }
            if (granted) {
                player.tutorialFreeStuffCheck = 1
            } else {
                player.mes("You don't have enough inventory space to hold that item.")
                return
            }
            if (calloutJon) {
                delay(JON_CALLOUT_DELAY_TICKS - KIT_DELAY_TICKS)
                calloutJon()
            }
        } finally {
            if (calloutJon) {
                player.bound = wasBound
            }
        }
    }

    suspend fun ProtectedAccess.completeOnCreation() {
        if (player.tutorialStage != 0) {
            return
        }
        val kit = prepareExitKit() ?: return
        val quest = Quest.get("quest_learningtheropes")
        if (quest != null && !quest.isQuestCompleted(player)) {
            player.tutorialStage = TutorialStage.COMPLETE - 1
            quest.commitCompletion(this)
        }
        player.applyCompletedState()
        if (player.grantTutorialExitKit(kit)) {
            player.tutorialFreeStuffCheck = 1
        } else {
            player.mes("You don't have enough inventory space to hold that item.")
        }
    }

    private fun ProtectedAccess.prepareExitKit(): List<Pair<Int, Int>>? {
        val kit = completionKit()
        if (!player.canFitTutorialExitKit(kit)) {
            player.mes("You don't have enough inventory space to hold that item.")
            return null
        }
        val bank = player.invMap.getOrPut("inv.bank")
        if (!player.clearTutorialExitInventory(bank)) {
            player.mes("You don't have enough inventory space to hold that item.")
            return null
        }
        return kit
    }

    private fun Player.applyCompletedState() {
        tutorialSanity = 100
        tutorialStage = TutorialStage.LEFT_ISLAND
        tutorialHotkey0 = 22
        tutorialMobileMinimenuIcon = 1
        tutorialMagicFilterBlockLackLevel = 0
        tutorialBankShowIncinerator = 1
        tutorialLevelUpChatboxList = 1
        chatoverlayAllowMesOverlap = 0
        combatWeaponCategory = 0
        comStance = 1
        TutorialTabs.unlockAll(this, eventBus)
        hasDisplayNameTransmitter = true
        runEnergy = 10_000
        UpdateRun.energy(this, 10_000)
        mes("Welcome to Old School RuneScape.", ChatType.Welcome)
        usedHomeTeleport = 1
        ifClose(eventBus)
        ifCloseSub("interface.tutorial_overlay", eventBus)
        ifCloseSub("interface.mesoverlay", eventBus)
        TutorialHighlights.clearAll(this)
        Camera.camReset(this)
        flashSide = 0
        ifSetHide("component.tutorial_overlay:hint_layer", true)
        runClientScript(TUTORIAL_END)
    }

    suspend fun ProtectedAccess.calloutJon() {
        if (!player.canCalloutJon()) {
            return
        }
        val jon =
            npcRepo.findAll(ZoneKey.from(player.coords), 2).firstOrNull {
                it.visType.internalName in AP_GUIDES || it.type.internalName in AP_GUIDES
            } ?: return
        player.tutorialJonCalloutShown = true
        chatNpcSpecificNp(
            title = npcVisType(jon).name,
            type = AP_GUIDE_ACTIVE_NPC,
            mesanim = BaseMesAnims.neutral,
            text = "Hey ${player.displayName}! Come over here.",
        )
        player.clearSoftTimer(AP_GUIDE_CALLOUT_TIMER)
        player.softTimer(AP_GUIDE_CALLOUT_TIMER, AP_GUIDE_CALLOUT_TICKS)
    }

    private fun Player.canCalloutJon(): Boolean =
        tutorialStage == TutorialStage.LEFT_ISLAND &&
            adventurePaths == ADVENTURE_PATHS_PARTICIPATING &&
            vars["varbit.ap_guide_tutorial"] == 0 &&
            !tutorialJonCalloutShown

    private fun completionKit(): List<Pair<Int, Int>> =
        TutorialCompletionKitRow.all().sortedBy { it.slot }.map { it.item.id to it.count }

    private companion object {
        private const val ADVENTURE_PATHS_PARTICIPATING = 1
        private const val KIT_DELAY_TICKS = 2
        private const val JON_CALLOUT_DELAY_TICKS = 3
        private const val AP_GUIDE_CALLOUT_TIMER = "timer.ap_guide_callout"
        private const val AP_GUIDE_CALLOUT_TICKS = 5
        private const val AP_GUIDE_ACTIVE_NPC = "npc.ap_guide_active"
        private val AP_GUIDES =
            setOf("npc.ap_guide_parent", "npc.ap_guide_active", "npc.ap_guide_opt_out")
        private val TUTORIAL_END =
            "clientscript.[clientscript,tutorial_end]".asRSCM(RSCMType.CLIENTSCRIPT)
    }
}
