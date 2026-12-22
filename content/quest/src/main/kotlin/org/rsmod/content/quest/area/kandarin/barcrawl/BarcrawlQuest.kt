package org.rsmod.content.quest.area.kandarin.barcrawl

import org.rsmod.api.config.constants
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.JournalState
import org.rsmod.content.quest.manager.QuestJournalRegistry
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class BarcrawlQuest :
    QuestScript(
        questKey = BARCRAWL_QUEST,
        questVarp = "varp.scorpcatcher_secondary",
        rewards = rewards {},
        completedQuestItemDisplay = ItemRewardDisplay(BARCRAWL_CARD),
        questVarbit = PROGRESS_VARBIT,
    ) {
    private var Player.smashVials by boolVarBit("varbit.auto_smash_vials")
    private var Player.miniquestsCompleted by intVarBit("varbit.miniquests_completed_count")

    override fun ScriptContext.init() {
        onOpNpc1(GUARD) { startDialogue(it.npc) { talkToGuard() } }
        onOpNpc3(GUARD) { startDialogue(it.npc) { toggleVials() } }
        onOpHeld1(BARCRAWL_CARD) { readCard() }
        for (bar in BarcrawlBar.entries) {
            for (staff in bar.staff) {
                onOpNpcU(staff, BARCRAWL_CARD) { showCard(it.npc, bar) }
            }
        }
    }

    override fun subTitle(): String =
        "talking to the <col=800000>barbarian guards</col> outside the " +
            "<col=800000>Barbarian Outpost</col>."

    // UNVERIFIED: no recording opens this journal, so its wording is a plain summary.
    override fun questLog(player: ProtectedAccess): String =
        questJournal(player) {
            description(
                "The <red>barbarian guard</red> will let me into the <red>Barbarian Outpost</red> " +
                    "once every bar on my <red>barcrawl card</red> has signed it."
            )
            for (bar in BarcrawlBar.entries) {
                if (bar.hasSigned(access.player)) strike(bar.title) else line("<red>${bar.title}</red>")
            }
        }

    override fun completedLog(player: ProtectedAccess): String =
        completionJournal(player) {
            line("I drank my way through every bar on Alfred Grimhand's Barcrawl.")
            line("The barbarian guards let me into the Barbarian Outpost.")
        }

    internal suspend fun Dialogue.talkToGuard() {
        when {
            player.barcrawl == BARCRAWL_COMPLETE -> offerVialSmashing()
            player.isOnBarcrawl() -> checkProgress()
            else -> askToEnter()
        }
    }

    private suspend fun Dialogue.askToEnter() {
        chatNpc(neutral, "Oi, whaddya want?")
        if (!choice2("I want to come through this gate.", true, "I want some money.", false)) {
            chatPlayer(neutral, "I want some money.")
            chatNpc(neutral, "Do I look like a bank to you?")
            return
        }
        chatPlayer(neutral, "I want to come through this gate.")
        chatNpc(neutral, "Barbarians only. Are you a barbarian? You don't look like one.")
        val barbarian =
            choice2(
                "Hmm, yep you've got me there.",
                false,
                "Looks can be deceiving, I am in fact a barbarian.",
                true,
            )
        if (!barbarian) {
            chatPlayer(neutral, "Hmm, yep you've got me there.")
            return
        }
        chatPlayer(shifty, "Looks can be deceiving, I am in fact a barbarian.")
        if (player.inv.isFull()) {
            chatNpc(neutral, "Are you, now? Free up some space so you can carry something, and we'll see how barbarian you really are.")
            return
        }
        chatNpc(shifty, "If you're a barbarian you need to be able to drink like one. We barbarians like a good drink.")
        chatNpc(happy, "I have the perfect challenge for you... The Alfred Grimhand Barcrawl! First completed by Alfred Grimhand.")
        if (!handOverCard()) return
        chatNpc(neutral, "Take that card to each of the bars named on it. The bartenders will know what it means. We're kinda well known.")
        chatNpc(neutral, "They'll give you their strongest drink and sign your card. When you've done all that, we'll be happy to let you in.")
    }

    private suspend fun Dialogue.checkProgress() {
        chatNpc(quiz, "So, how's the Barcrawl coming along?")
        when {
            BARCRAWL_CARD in player.inv ->
                if (player.hasFullBarcrawlCard()) handInCard() else notFinished()
            BARCRAWL_CARD in access.bank -> {
                chatPlayer(neutral, "Not too bad. I've got my barcrawl card stored somewhere for safe-keeping.")
                chatNpc(neutral, "You need to take it with you when you're going on a barcrawl.")
            }
            else -> {
                chatPlayer(sad, "I've lost my barcrawl card...")
                chatNpc(neutral, "What are you like? You're gonna have to start all over now.")
                handOverCard()
            }
        }
    }

    private suspend fun Dialogue.notFinished() {
        chatPlayer(neutral, "I haven't finished it yet.")
        chatNpc(neutral, "Well come back when you have, you lightweight.")
    }

    private suspend fun Dialogue.handOverCard(): Boolean {
        if (access.invAdd(access.inv, BARCRAWL_CARD).failure) return false
        player.barcrawl = BARCRAWL_STARTED
        VarPlayerIntMapSetter.set(player, PROGRESS_VARBIT, BARCRAWL_STARTED)
        objbox(BARCRAWL_CARD, "The guard hands you a Barcrawl card.")
        return true
    }

    private suspend fun Dialogue.handInCard() {
        chatPlayer(confused, "I tink I jusht 'bout done dem all... but I losht count...")
        if (access.invDel(access.inv, BARCRAWL_CARD).failure) return
        player.barcrawl = BARCRAWL_COMPLETE
        VarPlayerIntMapSetter.set(player, PROGRESS_VARBIT, BARCRAWL_COMPLETE)
        player.miniquestsCompleted++
        objbox(BARCRAWL_CARD, "You give the card to the barbarian.")
        chatNpc(happy, "Yep that seems fine, you can come in now. I never learned to read, but you look like you've drunk plenty. Also, one more thing...")
        chatNpc(happy, "Since you drink like a barbarian, I can show you how to smash your vials when you finish them. Do you want to do that?")
        chooseVialSmashing()
    }

    private suspend fun Dialogue.offerVialSmashing() {
        if (!player.smashVials) {
            chatNpc(happy, "'Ello friend. Do you want me to show you how to smash your vials when you finish drinking them?")
            chooseVialSmashing()
            return
        }
        chatNpc(happy, "'Ello friend. I see you're drinking like a barbarian - do you want to stop smashing your vials when you finish them?")
        if (
            choice2(
                "Yes please, I want to stop smashing my vials.",
                true,
                "No thank you, I like smashing them.",
                false,
            )
        ) {
            chatPlayer(happy, "Yes please, I want to stop smashing my vials.")
            toggleVials()
        } else {
            chatPlayer(happy, "No thank you, I like smashing them.")
            chatNpc(happy, "That's a proper barbarian spirit, that is.")
        }
    }

    private suspend fun Dialogue.chooseVialSmashing() {
        if (
            choice2(
                "Yes please, I want to smash my vials.",
                true,
                "No thank you, I'd rather keep my vials.",
                false,
            )
        ) {
            chatPlayer(happy, "Yes please, I want to smash my vials.")
            toggleVials()
        } else {
            chatPlayer(neutral, "No thank you, I'd rather keep my vials.")
        }
    }

    // UNVERIFIED: the "Toggle-vials" option is unrecorded; it gives the same reply as talking does.
    private suspend fun Dialogue.toggleVials() {
        player.smashVials = !player.smashVials
        if (player.smashVials) {
            chatNpc(happy, "It's all part of drinking like a barbarian! Okay, you will now smash your vials as you drink your potions.")
        } else {
            chatNpc(happy, "You're a funny sort of barbarian! But okay, you will no longer smash your vials as you drink your potions.")
        }
    }

    // UNVERIFIED: only the reply for a full card is known; an unfinished card opens the journal.
    private fun ProtectedAccess.readCard() {
        if (player.hasFullBarcrawlCard()) {
            mes("You are too drunk to be able to read the barcrawl card.")
        } else {
            QuestJournalRegistry.openJournal(this, quest, JournalState.LOG)
        }
    }

    private suspend fun ProtectedAccess.showCard(npc: Npc, bar: BarcrawlBar) {
        if (player.canOrderBarcrawlDrink(bar)) {
            startDialogue(npc) { orderBarcrawlDrink(bar) }
        } else {
            mes(constants.dm_default)
        }
    }

    internal companion object {
        const val GUARD = "npc.barbguard1"
        private const val PROGRESS_VARBIT = "varbit.barcrawl_progress"
    }
}
