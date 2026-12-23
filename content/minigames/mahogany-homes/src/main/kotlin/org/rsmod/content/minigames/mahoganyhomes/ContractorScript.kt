package org.rsmod.content.minigames.mahoganyhomes

import org.rsmod.api.player.back
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpc5
import org.rsmod.api.script.onOpNpcU
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ContractorScript : PluginScript() {
    override fun ScriptContext.startup() {
        for (contractor in listOf(AMY, MARLO, ELLIE, ANGELO)) {
            onOpNpc3(contractor) { startDialogue(it.npc) { contractOption(repeatTier = false) } }
            onOpNpc4(contractor) { startDialogue(it.npc) { contractOption(repeatTier = true) } }
        }
        onOpNpc1(AMY) {
            startDialogue(it.npc) { if (player.joinedCompany) amy() else amyIntroduction() }
        }
        onOpNpc5(AMY) { openRewardShop() }
        for (assistant in listOf(ELLIE, ANGELO)) {
            onOpNpc1(assistant) { startDialogue(it.npc) { assistant() } }
        }
        for (plank in ContractData.tiers.map { it.plank }) {
            onOpNpcU(AMY, plank.gameval) { startDialogue(it.npc) { amyOnItem(PLANK_REPLY) } }
        }
        for ((item, reply) in AMY_REPLIES) {
            onOpNpcU(AMY, item) { startDialogue(it.npc) { amyOnItem(reply) } }
        }
    }

    private suspend fun Dialogue.contractOption(repeatTier: Boolean) {
        when {
            !player.joinedCompany -> return
            player.contractActive -> currentContract()
            repeatTier -> repeatContract()
            else -> chooseContract()
        }
    }

    private suspend fun Dialogue.amyIntroduction() {
        chatNpc(happy, "Hey I'm Amy, how may I help you?")
        chatPlayer(quiz, "What do you do here?")
        chatNpc(happy, "I'm the founder of Mahogany Homes, Gielinor's first Construction company!")
        chatNpc(
            happy,
            "We've currently got branches in Falador, Varrock, Hosidius and Ardougne.",
        )
        chatPlayer(quiz, "So people contact you for help with their homes?")
        chatNpc(
            happy,
            "Yep! They'll get in contact if they want assistance, whether it's fixing parts of " +
                "their house or requesting nicer furniture, and then we will go and help them out.",
        )
        chatPlayer(
            happy,
            "That sounds quite enjoyable and satisfying to do, are you hiring at all?",
        )
        chatNpc(
            happy,
            "If you have the supplies, I can tell you where one of our clients is that needs some " +
                "work doing.",
        )
        chatNpc(
            happy,
            "I'll keep track of the work you do as well and give you some points for our company " +
                "reward shop.",
        )
        chatNpc(
            happy,
            "Also there are assistants in Varrock, Ardougne, and Hosidius that can give you work, " +
                "if Falador is inconvienent for you.",
        )
        chatNpc(
            happy,
            "The clients that I would offer you to go help could be in any of those cities, it " +
                "might be a bit of a journey to get there!",
        )
        player.joinedCompany = true
        if (choice2(ASK_FOR_CONTRACT, true, THANKS, false)) {
            requestContract()
        } else {
            chatPlayer(happy, THANKS)
        }
    }

    // UNVERIFIED: from the wiki; no recording talks to Amy after joining.
    private suspend fun Dialogue.amy() {
        chatNpc(happy, "Hey I'm Amy, how may I help you?")
        val contract = if (player.contractActive) "What's my current contract?" else ASK_FOR_CONTRACT
        val hasCape = SKILLCAPES.any { player.back.isType(it) }
        val choice =
            if (hasCape) {
                choice5(contract, 1, SEE_SHOP, 2, ASK_COMPANY, 3, ASK_CAPE, 4, NEVER_MIND, 5)
            } else {
                choice4(contract, 1, SEE_SHOP, 2, ASK_COMPANY, 3, NEVER_MIND, 5)
            }
        when (choice) {
            1 -> if (player.contractActive) currentContract() else requestContract()
            2 -> access.openRewardShop()
            3 -> amyCompany()
            4 -> amyCape()
            else -> chatPlayer(neutral, NEVER_MIND)
        }
    }

    private suspend fun Dialogue.amyCompany() {
        chatPlayer(quiz, ASK_COMPANY)
        chatNpc(happy, "Pretty good, we've only opened up recently and already have 12 clients!")
        chatNpc(
            happy,
            "These clients are quite indecisive about what they want their houses to look like " +
                "though, I'm not complaining.",
        )
        if (player.contractsCompleted > 0) {
            chatPlayer(
                quiz,
                "Yeah I've noticed that they seem to keep breaking hatstands all the time too, " +
                    "I'm not sure how easy it is to break a hatstand...",
            )
            chatNpc(quiz, "Very bizarre.")
        }
        chatPlayer(happy, "I'm glad you're doing well!")
        chatNpc(happy, "Thanks.")
    }

    private suspend fun Dialogue.amyCape() {
        chatPlayer(quiz, "Why don't you have a construction cape if you're a master builder?")
        chatNpc(quiz, "Well why do you have one?")
        chatPlayer(happy, "The teleports on it are really handy.")
        chatNpc(
            quiz,
            "Why would a cape for construction use magic? That seems a bit illogical doesn't it?",
        )
        chatNpc(neutral, "We are people of hard work, not ones that rely on wizardry!")
        chatPlayer(neutral, "I suppose you're right.")
    }

    // UNVERIFIED: from the wiki; no recording uses an item on Amy.
    private suspend fun Dialogue.amyOnItem(reply: String) {
        chatNpc(happy, reply)
    }

    // UNVERIFIED: from the wiki; no recording talks to Ellie or Angelo.
    private suspend fun Dialogue.assistant() {
        when {
            !player.joinedCompany -> recruitment()
            player.contractActive -> currentContract()
            else -> requestContract()
        }
    }

    private suspend fun Dialogue.recruitment() {
        chatNpc(happy, "Hey, how can I help you?")
        chatPlayer(quiz, "What do you do here?")
        chatNpc(
            happy,
            "This is one of the branches for Mahogany Homes, Gielinor's first construction company.",
        )
        chatPlayer(quiz, "Oh wow, how can I get involved?")
        chatNpc(
            happy,
            "If you go see Amy in the Falador branch, she'll fill you in. Her office is just east " +
                "of the Estate Agent in Falador.",
        )
        chatPlayer(happy, "Nice, thank you.")
    }

    private companion object {
        const val AMY = "npc.con_contractor"
        const val MARLO = "npc.con_contractor_varrock"
        const val ELLIE = "npc.con_contractor_ardougne"
        const val ANGELO = "npc.con_contractor_hosidius"

        const val THANKS = "Thanks for the information."
        const val SEE_SHOP = "Could I see the reward shop?"
        const val ASK_COMPANY = "How is the company doing?"
        const val ASK_CAPE = "Why don't you have a construction cape?"
        const val NEVER_MIND = "Nothing, never mind."

        const val PLANK_REPLY = "That's a plank, you'll need a lot of those."
        const val AMYS_SAW_REPLY = "Oh you have have one of my saws, I hope you enjoy it!"

        val AMY_REPLIES =
            mapOf(
                "obj.poh_saw" to "That's a saw It's pretty useful.",
                "obj.eyeglo_crystal_saw" to
                    "That's a fascinating looking saw, it looks like it would break though.",
                "obj.wearable_saw" to AMYS_SAW_REPLY,
                "obj.wearable_saw_offhand" to AMYS_SAW_REPLY,
                "obj.hammer" to "That's a hammer. It's pretty useful.",
            )

        val SKILLCAPES =
            listOf("obj.skillcape_construction", "obj.skillcape_construction_trimmed")
    }
}
