package org.rsmod.content.minigames.pyramidplunder

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Buys what was plundered from the Tomb of Kings or taken off the top of the Agility Pyramid. */
class SimonTempletonScript @Inject constructor(private val sceptres: SceptreCharges) :
    PluginScript() {
    private var Player.metSimon by boolVarBit("varbit.agility_pyramid_simon_named")
    private var Player.offeredJob by boolVarBit("varbit.agility_pyramid_simon_job")
    private var Player.soldPyramidTop by boolVarBit("varbit.agility_pyramid_simon_job_done")
    private val Player.easyDesertDiary by boolVarBit("varbit.desert_diary_easy_complete")

    override fun ScriptContext.startup() {
        onOpNpc1(SIMON) { startDialogue(it.npc) { talk() } }
        onOpNpcU(SIMON) { startDialogue(it.npc) { show(it.objType) } }
    }

    private suspend fun Dialogue.talk() {
        when {
            !player.metSimon -> introduction()
            artefacts().isNotEmpty() -> offerArtefacts()
            player.soldPyramidTop -> {
                chatNpc(happy, "G'day, mate. Got any new pyramid artefacts for me?")
                if (PYRAMID_TOP in player.inv) offerPyramidTops() else nothingNew()
            }
            else -> {
                chatPlayer(happy, "Hello, Simon.")
                chatNpc(happy, "G'day, ${player.displayName}.")
                chatPlayer(quiz, "How's it going?")
                chatNpc(happy, "Not bad, mate, not bad at all. Got any artefacts for me?")
                if (PYRAMID_TOP in player.inv) offerPyramidTops() else nothingYet()
            }
        }
    }

    private suspend fun Dialogue.show(obj: ItemServerType) {
        when {
            obj.internalName == PYRAMID_TOP -> sellPyramidTops()
            SceptreCharges.SCEPTRES.any(obj::isType) -> {
                chatPlayer(quiz, "I have some interesting artefacts I'd like you to look at.")
                laughAtSceptre()
                chatNpc(neutral, "Suit yerself..")
            }
            PlunderArtefacts.objs.any(obj::isType) -> sellOne(obj)
            else -> access.mes("Nothing interesting happens.")
        }
    }

    private suspend fun Dialogue.introduction() {
        chatPlayer(happy, "Hello.")
        chatNpc(happy, "G'day, mate. I'm Simon - Simon Templeton. Who are you?")
        chatPlayer(
            quiz,
            "I'm ${player.displayName}. What are you doing all the way out here?",
        )
        chatNpc(
            neutral,
            "I've been contracted to retrieve artefacts from the top of this magnificent pyramid.",
        )
        chatPlayer(quiz, "So, why are you down here and not up there then?")
        chatNpc(
            sad,
            "Well, it's me back - an old injury I picked up in Sophanem has come back to haunt " +
                "me. I was working for the Museum of Varrock, and the gold I had been given " +
                "wasn't enough to pay for the carpet rides, let",
        )
        chatNpc(
            sad,
            "alone any decent equipment. But that was a long time ago... I can't even lift a " +
                "chisel right now. There's no way I can climb all the way up there.",
        )
        chatPlayer(quiz, "How on earth did you get down the cliff face, then?")
        chatNpc(
            sad,
            "That's what set off the injury. I was fine before I scrabbled down that pesky " +
                "slope. I think it will be a while before I can climb back up again; I must be " +
                "getting old.",
        )
        chatNpc(
            quiz,
            "Hang on a second... You look like you're pretty agile and up for a challenge. How " +
                "about you retrieve it for me?",
        )
        chatNpc(
            happy,
            "I'll tell you what, I'll give you $PYRAMID_TOP_PRICE coins for every artefact you " +
                "get for me.",
        )
        chatPlayer(neutral, "I'll see what I can do.")
        chatNpc(happy, "Good on ya, mate!")
        player.metSimon = true
        player.offeredJob = true
    }

    private suspend fun Dialogue.nothingYet() {
        chatPlayer(sad, "No, I haven't.")
        chatNpc(
            neutral,
            "Try harder, mate! It won't be long till some other critter turns up and snatches " +
                "them out from under your eyes.",
        )
        chatPlayer(neutral, "I will, goodbye.")
        chatNpc(happy, "Bye, cobber.")
    }

    private suspend fun Dialogue.nothingNew() {
        chatPlayer(sad, "No, I haven't.")
        chatNpc(neutral, "Well, keep my offer in mind if you do find one.")
        chatPlayer(neutral, "I will. Goodbye, Simon.")
        chatNpc(happy, "Bye, mate.")
    }

    private suspend fun Dialogue.offerPyramidTops() {
        val several = player.inv.count(PYRAMID_TOP) > 1
        val them = if (several) "them" else "it"
        if (choice2("Sell $them.", true, "Keep $them.", false)) {
            sellPyramidTops()
            return
        }
        val some = if (several) "some" else "one"
        chatPlayer(neutral, "I have $some, but I want to keep $them for now.")
        chatNpc(neutral, "Careful, mate, people might come looking for a thing like that!")
        chatPlayer(neutral, "Thanks for the advice, but I'll hang onto it for now.")
        chatNpc(happy, "Bye, cobber.")
    }

    private suspend fun Dialogue.sellPyramidTops() {
        val tops = player.inv.count(PYRAMID_TOP)
        val price = tops * PYRAMID_TOP_PRICE
        val type = checkNotNull(ServerCacheManager.getItem(PYRAMID_TOP))
        if (!sell(listOf(ArtefactStack(type, tops, PYRAMID_TOP_PRICE)))) return
        player.soldPyramidTop = true
        objbox(PYRAMID_TOP, "You hand over the artefact(s) and Simon hands you $price coins.")
        chatNpc(
            happy,
            "Ripper! Thanks a bundle, mate! Thanks to you I can fulfill me contract. You're a " +
                "true blue! The boss will be pleased.",
        )
        chatPlayer(
            quiz,
            "Glad I was able to help... but who is your boss? I thought you worked for the museum?",
        )
        chatNpc(
            neutral,
            "Mind your own bizzo, mate. But if you get any more, you know where I am!",
        )
    }

    private suspend fun Dialogue.offerArtefacts() {
        chatPlayer(quiz, "I have some interesting artefacts I'd like you to look at.")
        chatNpc(happy, "Bonzer! Let's have a Butcher's mate.")
        chatNpc(happy, "Do you want to flog the lot of 'em?")
        val selling =
            choice2(
                "Yes, show me the money.",
                true,
                "No, let me think about it.",
                false,
                title = "Do you want to sell all your artefacts?",
            )
        if (!selling) {
            chatPlayer(neutral, "No, let me think about it.")
            chatNpc(
                neutral,
                "No probs mate. Just give me the items you want to sell and we can do them one " +
                    "by one.",
            )
            return
        }
        chatPlayer(happy, "Yes, show me the money.")
        if (player.inv.objs.any(sceptres::isSceptre) && !sellTheRest()) return
        if (sell(artefacts())) {
            chatNpc(happy, "Fair Dinkum mate, Bonzer doing business with you mate.")
        }
    }

    private suspend fun Dialogue.sellTheRest(): Boolean {
        laughAtSceptre()
        chatNpc(quiz, "Suit yerself.. You wanna sell the other artefacts you have?")
        val selling =
            choice2(
                "Yes, as long as I get a decent price for them.",
                true,
                "Nah, I've changed my mind.",
                false,
                title = "Sell other artefacts?",
            )
        chatPlayer(
            neutral,
            if (selling) "Yes, as long as I get a decent price for them."
            else "Nah, I've changed my mind.",
        )
        return selling
    }

    private suspend fun Dialogue.laughAtSceptre() {
        chatNpc(
            neutral,
            "You sellin' me this gold coloured stick thing. Looks fake to me. I'll give you 100 " +
                "gold for it.",
        )
        chatPlayer(
            shocked,
            "What! This is a genuine pharaoh's sceptre - made out of solid gold and finely " +
                "jewelled with precious gems by the finest craftsmen in the area.",
        )
        chatNpc(
            laugh,
            "Strewth! I can tell a pile of croc when I hear it! You've got the patter mate, but " +
                "I'm no mug. That's a fake.",
        )
        chatPlayer(angry, "It has magical powers!")
        chatNpc(
            laugh,
            "Oh, magical powers ... yeah, yeah, yeah. Heard it all before mate. I'll give you a " +
                "100 gold, or some 'magic beans'. Take it or leave it.",
        )
        chatPlayer(angry, "I don't think so! I'll find someone who'll give me what it's worth.")
    }

    private suspend fun Dialogue.sellOne(obj: ItemServerType) {
        if (!player.metSimon) {
            chatNpc(
                happy,
                "That's a nice looking artefact you got there mate. Gimme a chat and lemme " +
                    "explain what these are all about first!",
            )
            return
        }
        chatNpc(quiz, "You wanna sell that mate?")
        if (!choice2("Yes, show me the money.", true, "No, I think I'll keep it.", false)) {
            chatPlayer(neutral, "No, I think I'll keep it.")
            return
        }
        chatPlayer(happy, "Yes, show me the money.")
        val artefact = PlunderArtefacts.carried(player.inv, noted = false).find { it.obj == obj }
        if (artefact != null && sell(listOf(ArtefactStack(obj, 1, artefact.price)))) {
            chatNpc(happy, "Cheers mate!")
        }
    }

    /** Simon only takes notes, and only for the lot, from those who did the easy Desert Diary. */
    private fun Dialogue.artefacts(): List<ArtefactStack> =
        PlunderArtefacts.carried(player.inv, noted = player.easyDesertDiary)

    private fun Dialogue.sell(stacks: List<ArtefactStack>): Boolean {
        val price = stacks.sumOf { it.count.toLong() * it.price }
        val sold =
            price <= Int.MAX_VALUE &&
                player
                    .invTransaction(player.inv) {
                        val inv = select(player.inv)
                        deleteAll(inv, stacks)
                        add(inv, COINS.asRSCM(RSCMType.OBJ), price.toInt())
                    }
                    .success
        if (!sold) access.mes("You don't have enough inventory space.")
        return sold
    }

    private companion object {
        const val SIMON = "npc.agility_pyramid_simon"
        const val COINS = "obj.coins"
        const val PYRAMID_TOP = "obj.agility_pyramid_gold_pyramid"
        const val PYRAMID_TOP_PRICE = 10_000
    }
}
