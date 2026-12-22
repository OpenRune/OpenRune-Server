package org.rsmod.content.areas.city.varrock.npcs

import jakarta.inject.Inject
import org.rsmod.api.invtx.invTakeFee
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.other.pets.cats.CatCare
import org.rsmod.content.other.pets.cats.CatColour
import org.rsmod.content.other.pets.cats.CatStage
import org.rsmod.content.other.pets.cats.Cats
import org.rsmod.content.other.pets.cats.catMedalGiven
import org.rsmod.content.other.pets.cats.catRatsCaught
import org.rsmod.content.other.pets.storesAnyObj
import org.rsmod.content.quest.area.varrock.gertrudescat.GertrudesCatQuest
import org.rsmod.content.quest.area.varrock.gertrudescat.GertrudesCatQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.varrock.gertrudescat.GertrudesCatQuest.Companion.STAGE_KITTEN_RETURNED
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Gertrude
@Inject
constructor(private val care: CatCare, private val gertrudesCat: GertrudesCatQuest) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(GERTRUDE) { talk(it.npc) }
        onOpNpc3(GERTRUDE) { quickBuy(it.npc) }
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) =
        startDialogue(npc) {
            if (with(gertrudesCat) { gertrudeDialogue() }) {
                return@startDialogue
            }
            if (gertrudesCat.stage(player) == STAGE_KITTEN_RETURNED) {
                finishQuest()
                return@startDialogue
            }
            if (medalDue(player)) {
                medal()
                return@startDialogue
            }
            chatPlayer(happy, "Hello again.")
            chatNpc(quiz, "Did you ever get to talk to those ratcatchers I told you about?")
            chatPlayer(neutral, "Yes, they were... interesting...")
            chatNpc(happy, "Well, my dear. Is there anything I can do for you?")
            when (choice2("Do you have any more kittens?", 1, "I'll be off. See you another time.", 2)) {
                1 -> askForKitten()
                2 -> chatPlayer(neutral, "I'll be off. See you another time.")
            }
        }

    private suspend fun Dialogue.finishQuest() {
        chatPlayer(happy, "Hello Gertrude. Fluffs has run off home with her kitten.")
        chatNpc(
            happy,
            "You're back! Thank you! Thank you! Fluffs just came home! I think she was just upset " +
                "because she couldn't find her kitten.",
        )
        if (access.inv.freeSpace() < REWARD_SLOTS) {
            chatNpc(
                neutral,
                "I've got something for you, but you'll need $REWARD_SLOTS free spaces in your " +
                    "pack first. Come straight back!",
            )
            return
        }
        mesbox("Gertrude gives you a hug.")
        chatNpc(happy, "If you hadn't found her kitten it would have died out there!")
        chatPlayer(happy, "That's okay, I like to do my bit.")
        chatNpc(
            neutral,
            "I don't know how to thank you. I have no real material possessions. I do have " +
                "kittens, though! I can only really look after one.",
        )
        chatPlayer(happy, "Well, if it needs a home...")
        chatNpc(
            neutral,
            "I would sell it to my cousin in West Ardougne. I hear there's a rat epidemic there. " +
                "But it's too far.",
        )
        chatNpc(happy, "Here you go. Look after her, and thank you again!")
        chatNpc(
            neutral,
            "Oh, by the way: the kitten can live in your backpack, but to make it grow you must " +
                "take it out and feed and stroke it often.",
        )
        val picked = pickColour()
        val colour = picked ?: access.randomColour()
        val kitten = Cats.of(CatStage.Kitten, colour).obj
        objbox(kitten, "Gertrude gives you a kitten.")
        mesbox("...and some food!")
        if (!rewardQuest(kitten)) {
            chatNpc(neutral, "You'll need $REWARD_SLOTS free spaces in your pack. Come straight back!")
        } else if (picked != null) {
            publishColour()
        }
    }

    private fun Dialogue.rewardQuest(kitten: String): Boolean {
        val inv = access.inv
        if (inv.freeSpace() < REWARD_SLOTS) {
            return false
        }
        val raisingAnother = hasYoungCat(player)
        if (!gertrudesCat.quest.setQuestStage(access, STAGE_COMPLETE, listOf(InvObj(kitten)))) {
            return false
        }
        if (!raisingAnother) {
            care.resetKitten(player)
        }
        return true
    }

    private suspend fun Dialogue.medal() {
        chatPlayer(happy, "Hello again Gertrude!")
        chatNpc(happy, "Well, hello adventurer! How are you?")
        chatPlayer(happy, "My cat has caught 100 rats!")
        if (access.inv.isFull()) {
            chatNpc(happy, "Well well! You are good with cats! I'd give you a little present if you had space to take it.")
            chatPlayer(happy, "That's very kind of you - I'll come back again when I've got more space.")
            return
        }
        chatNpc(happy, "Well well! You are good with cats! Here, I have a little present for you...")
        objbox(MEDAL, "Gertrude shows you a small medal.")
        chatPlayer(happy, "Hey, thanks Gertrude.")
        access.invAdd(access.inv, MEDAL, 1)
        player.catMedalGiven = true
    }

    private suspend fun Dialogue.askForKitten() {
        chatPlayer(quiz, "Do you have any more kittens?")
        if (hasYoungCat(player)) {
            chatNpc(
                neutral,
                "Aren't you still raising that other kitten? Only once it's fully grown and it no longer " +
                    "needs your attention will I let you have another kitten.",
            )
            return
        }
        chatNpc(happy, "Indeed I have. They are 100 coins each, do you want one?")
        if (access.invTotal(access.inv, COINS) < PRICE) {
            chatPlayer(sad, "Oops, looks like I'm a bit short. I'll have to come back later.")
            return
        }
        val option =
            choice3(
                "Yes please.",
                1,
                "No thanks.",
                2,
                if (wearingCharos(player)) CHARM_PICK_OPTION else PICK_OPTION,
                3,
            )
        when (option) {
            1 -> {
                chatPlayer(happy, "Yes please.")
                chatNpc(happy, "Okay then, here you go.")
                chatPlayer(happy, "Thanks.")
                if (access.giveKitten(access.randomColour())) {
                    mesbox("Gertrude gives you another kitten.")
                }
            }
            2 -> chatPlayer(neutral, "No thanks, I've paid that boy enough already.")
            3 -> {
                chatPlayer(happy, "I'm quite fussy over cats - can I pick my own?")
                chatNpc(happy, "Well okay, but they're all just as cuddly as each other.")
                val colour = pickColour() ?: return
                if (access.giveKitten(colour)) {
                    publishColour()
                    mesbox("Gertrude gives you another kitten.")
                }
            }
        }
    }

    private suspend fun ProtectedAccess.quickBuy(npc: Npc) {
        if (!gertrudesCat.quest.isQuestCompleted(player)) {
            return
        }
        player.faceNpc(npc)
        if (hasYoungCat(player)) {
            startDialogue(npc) {
                chatNpc(
                    neutral,
                    "Aren't you still raising that other kitten? Only once it's fully grown and it no " +
                        "longer needs your attention will I let you have another kitten.",
                )
            }
            return
        }
        if (invTotal(inv, COINS) < PRICE) {
            startDialogue(npc) { chatNpc(neutral, "I'll want 100 coins for a kitten.") }
            return
        }
        startDialogue(npc) {
            val colour = pickColour() ?: return@startDialogue
            if (access.giveKitten(colour)) {
                publishColour()
                mesbox("Gertrude gives you another kitten.")
            }
        }
    }

    private fun Dialogue.publishColour() {
        access.publish(PlayerActivityEvent(player, "kitten_colour"))
    }

    private suspend fun Dialogue.pickColour(): CatColour? {
        val colours = CatColour.natural
        val selection = access.menu(PICK_TITLE, *colours.map { it.name }.toTypedArray())
        access.ifClose()
        return colours.getOrNull(selection)
    }

    private fun ProtectedAccess.randomColour(): CatColour = CatColour.natural[random.of(CatColour.natural.size)]

    private fun ProtectedAccess.giveKitten(colour: CatColour): Boolean {
        if (inv.isFull()) {
            mes("You don't have enough inventory space.")
            return false
        }
        if (!player.invTakeFee(PRICE)) {
            return false
        }
        invAdd(inv, Cats.of(CatStage.Kitten, colour).obj, 1)
        care.resetKitten(player)
        return true
    }

    private fun wearingCharos(player: Player): Boolean = CHAROS in player.worn

    private fun medalDue(player: Player): Boolean =
        !player.catMedalGiven && player.catRatsCaught >= MEDAL_RATS && hasYoungCat(player)

    private fun hasYoungCat(player: Player): Boolean =
        ownsStage(player, CatStage.Kitten) || ownsStage(player, CatStage.Cat)

    private fun ownsStage(player: Player, stage: CatStage): Boolean =
        care.following(player)?.stage === stage || player.storesAnyObj(Cats.objsOf(stage))

    private companion object {
        const val GERTRUDE = "npc.gertrude"
        const val COINS = "obj.coins"
        const val CHAROS = "obj.ring_of_charos_unlocked"
        const val PICK_OPTION = "I'm quite fussy over cats - can I pick my own?"
        const val CHARM_PICK_OPTION = "[Charm] $PICK_OPTION"
        const val MEDAL = "obj.felinemedal"
        const val PRICE = 100
        const val MEDAL_RATS = 100
        const val PICK_TITLE = "Pick a kitten"
        const val REWARD_SLOTS = 3
    }
}
