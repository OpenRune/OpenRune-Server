package org.rsmod.content.quest.area.kandarin.treegnomevillage

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.shops.Shops
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.ORB
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_FIND_WARLORD
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_ORB_FOUND
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_WARLORD_DEAD
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The gnomes of the village who have something to say about the orbs. */
// UNVERIFIED: the chat expressions of lines no recording reaches, here and elsewhere (guess).
class TreeGnomeVillagers
@Inject
constructor(private val quest: TreeGnomeVillageQuest, private val shops: Shops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.remsai") { startDialogue(it.npc) { remsai() } }
        onOpNpc1("npc.lostgnome") { startDialogue(it.npc) { kalron() } }
        onOpNpc1("npc.localgnome") { startDialogue(it.npc) { localGnome() } }
        onOpNpc1("npc.chantergnome") { startDialogue(it.npc) { localGnome() } }
        onOpNpc1("npc.gnome_tortoise_commander") { startDialogue(it.npc) { schepbur() } }
        onOpNpc1(BOLKOY) { startDialogue(it.npc) { bolkoy(it.npc) } }
        onOpNpc3(BOLKOY) { player.openShop(it.npc) }
    }

    private suspend fun Dialogue.remsai() {
        when (quest.stage(player)) {
            0 -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(happy, "Well done, well done. Not many find their way in here.")
                chatNpc(
                    happy,
                    "I'm Remsai, a tree gnome. We live in this maze for our protection. Have " +
                        "a look around and enjoy.",
                )
            }
            STAGE_ORB_FOUND -> {
                chatPlayer(happy, "Hello Remsai.")
                chatNpc(quiz, "Hello, did you find the orb?")
                if (ORB in player.inv) {
                    chatPlayer(happy, "I have it here.")
                    chatNpc(happy, "You're our saviour.")
                } else {
                    chatPlayer(sad, "No, I'm afraid not.")
                    chatNpc(sad, "Please, we must have the orb if we are to survive.")
                }
            }
            STAGE_FIND_WARLORD -> {
                chatPlayer(quiz, "Are you ok?")
                chatNpc(
                    sad,
                    "Khazard's men came. Without the orb we were defenceless. They killed " +
                        "many and then took our last hope, the other orbs.",
                )
                chatNpc(
                    sad,
                    "Now surely we're all doomed. Without them the spirit tree is useless.",
                )
            }
            STAGE_WARLORD_DEAD -> {
                chatPlayer(happy, "I've returned.")
                chatNpc(
                    happy,
                    "You're back, well done brave adventurer. Now the orbs are safe we can " +
                        "perform the ritual for the spirit tree. We can live in peace once again.",
                )
            }
            STAGE_COMPLETE -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(happy, "Hi there traveller.  You're a legend around these parts.")
                chatPlayer(happy, "Thanks Remsai.")
            }
            else -> {
                chatNpc(sad, "Oh my, oh my!")
                chatPlayer(quiz, "What's wrong?")
                chatNpc(sad, "The orb, they have the orb. It must be returned or we're doomed.")
            }
        }
    }

    private suspend fun Dialogue.kalron() {
        when (quest.stage(player)) {
            0 -> {
                chatPlayer(happy, "Hello.")
                chatNpc(
                    sad,
                    "Gotta find a way out. We built this maze for protection but I can't get " +
                        "used to it. I'm always getting lost.",
                )
            }
            STAGE_COMPLETE -> {
                chatPlayer(happy, "Hello there, you look lost.")
                chatNpc(angry, "Are you trying to be funny?")
                chatPlayer(neutral, "No.")
                chatNpc(bored, "Hmmm.")
            }
            STAGE_FIND_WARLORD -> {
                chatPlayer(neutral, "Hello there.")
                chatNpc(
                    sad,
                    "Oh my, oh my, the village has been pillaged and I'm still lost. Oh dear.",
                )
            }
            STAGE_WARLORD_DEAD -> {
                chatPlayer(happy, "Hello little man.")
                chatNpc(sad, "Hello. I hope they come out and find me soon. It's getting cold.")
            }
            else -> {
                chatPlayer(happy, "Hello, how are you?")
                chatNpc(
                    sad,
                    "Oh my. I'll never find my way back before Khazard's men come and hunt " +
                        "me down.",
                )
            }
        }
    }

    private suspend fun Dialogue.localGnome() {
        when (quest.stage(player)) {
            STAGE_ORB_FOUND -> {
                chatPlayer(happy, "Hello little man.")
                chatNpc(happy, "Little man stronger than big man. Hee hee, lardi dee, lardi da.")
            }
            STAGE_FIND_WARLORD -> {
                chatPlayer(neutral, "Hi.")
                chatNpc(
                    happy,
                    "Must save the orbs and kill the Khazard warlord. That will be fun, hee " +
                        "hee.",
                )
            }
            STAGE_WARLORD_DEAD -> {
                chatPlayer(happy, "Hello gnome.")
                chatNpc(
                    happy,
                    "Soon we're gonna have the sacred ceremony and boy am I going to party. " +
                        "Lock up your daughters. Hee hee.",
                )
            }
            STAGE_COMPLETE -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(happy, "You're the best!")
                chatPlayer(happy, "Thanks.")
                chatNpc(happy, "Well I'm better. Hee hee.")
            }
            // UNVERIFIED: the gnomes keep singing until the first orb is found (guess).
            else -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(happy, "Lardi dee, lardi da.")
                chatPlayer(quiz, "Are you alright?")
                chatNpc(
                    happy,
                    "Hee hee, lardi da, lardi dee.<br><col=ffffff>(The gnome appears to be " +
                        "singing.)",
                )
            }
        }
    }

    private suspend fun Dialogue.bolkoy(npc: Npc) {
        when (quest.stage(player)) {
            STAGE_ORB_FOUND -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(happy, "Amazing, you recovered the orb.")
                chatNpc(happy, "Well I am impressed. Would you like to buy something?")
            }
            STAGE_FIND_WARLORD -> {
                chatPlayer(neutral, "Hi.")
                chatNpc(
                    sad,
                    "Oh, hello there. Have you heard? They took the other orbs, it's " +
                        "terrible. I suppose the show must go on.",
                )
                chatNpc(quiz, "Would you like to buy something?")
            }
            STAGE_WARLORD_DEAD -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(
                    happy,
                    "Hello there. You're that hero who saved the orbs. Soon we will perform " +
                        "the ritual and the village will be safe again.",
                )
                chatNpc(quiz, "Anyway, would you like anything from my shop?")
            }
            STAGE_COMPLETE -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(
                    happy,
                    "Welcome, welcome. It's good to see you again. The village is much safer " +
                        "now you have returned the orbs.",
                )
                chatNpc(
                    quiz,
                    "By the way, I'm the village shop keeper. Would you like to buy " +
                        "something?",
                )
            }
            // UNVERIFIED: Bolkoy greets a stranger until the first orb is found (guess).
            else -> {
                chatPlayer(neutral, "Hello there.")
                chatNpc(happy, "Hello stranger, new to these parts?")
                chatNpc(
                    happy,
                    "I'm Bolkoy by the way. I'm the village shopkeeper. Would you like to " +
                        "buy something?",
                )
            }
        }
        if (choice2("What have you got?", true, "No thank you.", false)) {
            chatPlayer(quiz, "What have you got?")
            chatNpc(happy, "Take a look.")
            player.openShop(npc)
        } else {
            chatPlayer(neutral, "No thank you.")
            chatNpc(neutral, "Ok, maybe later.")
        }
    }

    private suspend fun Dialogue.schepbur() {
        chatNpc(angry, "Move into position lads! eh? Who are you and what do you want?")
        chatPlayer(quiz, "Who are you then?")
        chatNpc(
            neutral,
            "Lieutenant Shepbur, commanding officer of the new Armoured Tortoise Regiment.",
        )
        chatPlayer(neutral, "There's only two tortoises here, that's hardly a regiment.")
        chatNpc(
            happy,
            "This is just the beginning! Gnome breeders and trainers are already working to " +
                "expand the number of units.  Soon we'll have hundreds of these beauties, nay " +
                "thousands! And they will not only carry mages and",
        )
        chatNpc(
            happy,
            "archers but other fiendish weapons of destruction of gnome devising. An army of " +
                "giant tortoises will march upon this battlefield and rain the fire of our wrath " +
                "upon all our enemies! Nothing will be able to stop us!",
        )
        chatPlayer(confused, "Oooookayy...... I'll leave you to it then....")
    }

    private fun Player.openShop(npc: Npc) {
        shops.open(this, npc, "Bolkoy's Village Shop", "inv.gnomeshop")
    }

    private companion object {
        const val BOLKOY = "npc.treevillage_shopkeeper1"
    }
}
