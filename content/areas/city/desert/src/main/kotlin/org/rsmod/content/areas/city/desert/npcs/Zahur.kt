package org.rsmod.content.areas.city.desert.npcs

import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpc5
import org.rsmod.content.skills.herblore.decanting.DecantingService
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Zahur @Inject constructor(private val decanting: DecantingService) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(ZAHUR) { startDialogue(it.npc) { talk(it.npc) } }
        onOpNpc3(ZAHUR) { decant(it.npc, it.subop) }
        onOpNpc4(ZAHUR) { startDialogue(it.npc) { offerCleaning() } }
        onOpNpc5(ZAHUR) { makeUnfinished(it.npc) }
    }

    private suspend fun ProtectedAccess.decant(npc: Npc, subop: Int) {
        if (subop == DECANT_COCONUT_MILK) {
            // UNVERIFIED: no recording of the coconut milk service exists yet.
            mes(constants.dm_default)
            return
        }
        startDialogue(npc) { with(decanting) { decantPotions(npc) } }
    }

    private suspend fun Dialogue.talk(npc: Npc) {
        if (player.metZahur) {
            chatNpc(happy, "Hello again. Do you need anything?")
        } else {
            chatNpc(
                happy,
                "Hi there. Do you need anything? I can clean herbs for a fee of 200 coins per " +
                    "herb. I can clean all of your herbs at once, or I can do individual herbs " +
                    "if you show them to me.",
            )
            player.metZahur = true
            chatNpc(
                happy,
                "I can also decant your potion vials to into different doses, or coconut milk " +
                    "into vials. That service is free so long as you have the empty vials " +
                    "needed. If not, it's just a few coins.",
            )
        }
        while (true) {
            when (chooseTopic()) {
                Topic.Clean -> return cleanHerbs()
                Topic.Decant -> return with(decanting) { decantPotions(npc) }
                Topic.WhyPay -> {
                    chatPlayer(quiz, "Why would I pay for you to clean herbs?")
                    chatNpc(
                        neutral,
                        "Many of my customers wish to sell the herbs which they can't clean to " +
                            "other adventurers. They might hope for a better price by doing this.",
                    )
                }
                Topic.Kid -> {
                    chatPlayer(quiz, "Who's that kid outside your shop?")
                    chatNpc(
                        neutral,
                        "I do not know where he came from. He came to Nardah recently, and said " +
                            "his business might help my customers, so I let him have some space " +
                            "out there.",
                    )
                    chatNpc(
                        neutral,
                        "He seems very lost in the world, but I hope his work will be a success " +
                            "for him.",
                    )
                    chatNpc(
                        quiz,
                        "Now, would you like me to clean your herbs or combine your potions?",
                    )
                }
                Topic.Leave -> return chatPlayer(neutral, "Maybe another time.")
            }
        }
    }

    private suspend fun Dialogue.chooseTopic(): Topic =
        choice5(
            "Please clean all my herbs.",
            Topic.Clean,
            "Please decant my potions.",
            Topic.Decant,
            "Why would I pay for you to clean herbs?",
            Topic.WhyPay,
            "Who's that kid outside your shop?",
            Topic.Kid,
            "Maybe another time.",
            Topic.Leave,
        )

    private suspend fun Dialogue.offerCleaning() {
        if (!ZahurHerbs.canPay(player)) {
            return askForPayment()
        }
        val accepted =
            choice2(
                "Yes",
                true,
                "No",
                false,
                title = "Clean all your herbs at ${ZahurHerbs.FEE} coins each?",
            )
        if (accepted) {
            cleanHerbs()
        }
    }

    private suspend fun Dialogue.cleanHerbs() {
        if (!ZahurHerbs.canPay(player)) {
            return askForPayment()
        }
        when (ZahurHerbs.clean(player, includeNoted = player.desertHardDiary)) {
            ZahurHerbs.Result.Done -> chatNpc(happy, "There, all done.")
            ZahurHerbs.Result.ShortOfSpace ->
                access.mes("You don't have enough inventory space.")
            ZahurHerbs.Result.Nothing ->
                if (JUNGLE_HERBS.any { it in player.inv }) {
                    chatNpc(
                        sad,
                        "I didn't find anything that I could clean. Unfortunately I'm not very " +
                            "good at cleaning jungle herbs.",
                    )
                } else {
                    chatNpc(sad, "I didn't find anything that I could clean.")
                }
        }
    }

    private suspend fun Dialogue.askForPayment() {
        chatNpc(neutral, "I'll want ${ZahurHerbs.FEE} coins to clean each herb.")
    }

    private suspend fun ProtectedAccess.makeUnfinished(npc: Npc) {
        val refusal =
            when {
                !player.desertHardDiary && HERBLORE_CAPES.none { it in player.worn } ->
                    "Sorry, as you are not a veteran explorer of the desert lands, and you do " +
                        "not look like a master herbalist, I will not offer this service to you."
                !ZahurHerbs.hasBase(player) ->
                    "You need to bring along a base for me to make unfinished potions with."
                !ZahurHerbs.canPay(player) ->
                    "I don't offer this service for free or at a discount. You'll need at " +
                        "least ${ZahurHerbs.FEE} coins."
                else ->
                    when (ZahurHerbs.makeUnfinished(player)) {
                        ZahurHerbs.Result.Nothing -> "You don't have anything for me to combine."
                        ZahurHerbs.Result.ShortOfSpace ->
                            return mes("You don't have enough inventory space.")
                        ZahurHerbs.Result.Done -> return
                    }
            }
        startDialogue(npc) { chatNpc(sad, refusal) }
    }

    private enum class Topic {
        Clean,
        Decant,
        WhyPay,
        Kid,
        Leave,
    }

    private companion object {
        const val ZAHUR = "npc.elid_herbalist"
        const val DECANT_COCONUT_MILK = 2

        val HERBLORE_CAPES = listOf("obj.skillcape_herblore", "obj.skillcape_herblore_trimmed")
        val JUNGLE_HERBS =
            listOf(
                "obj.unidentified_ardrigal",
                "obj.unidentified_rogues_purse",
                "obj.unidentified_sito_foil",
                "obj.unidentified_snake_weed",
                "obj.unidentified_volencia_moss",
            )

        var Player.metZahur: Boolean by boolVarBit("varbit.met_zahur")
        val Player.desertHardDiary: Boolean by boolVarBit("varbit.desert_diary_hard_complete")
    }
}
