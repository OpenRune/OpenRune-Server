package org.rsmod.content.areas.wilderness.ferox

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Fits the Claws of Callisto to Viggora's chainmace for a fee. */
class AndrosMai : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(ANDROS_MAI) { startDialogue(it.npc) { talk() } }
        val andros = checkNotNull(ServerCacheManager.getNpc(ANDROS_MAI)) { ANDROS_MAI }
        onOpNpcU(andros, item(CHAINMACE)) { startDialogue(it.npc) { showChainmace() } }
        onOpNpcU(andros, item(CLAWS)) { startDialogue(it.npc) { showClaws() } }
        onOpNpcU(andros, item("obj.wbr_venenatis_fang")) { startDialogue(it.npc) { showFangs() } }
        onOpNpcU(andros, item("obj.wbr_vetion_skull")) { startDialogue(it.npc) { showSkull() } }
    }

    private fun item(symbol: String) = checkNotNull(ServerCacheManager.getItem(symbol)) { symbol }

    private suspend fun Dialogue.talk() {
        val hasChainmace = CHAINMACE in player.inv
        if (!hasChainmace && CLAWS !in player.inv) {
            discussVetion()
            return
        }
        val asksAboutItem =
            choice2("You look ready for combat.", false, "Ask about rare item.", true)
        when {
            !asksAboutItem -> discussVetion()
            hasChainmace -> showChainmace()
            else -> showClaws()
        }
    }

    private suspend fun Dialogue.discussVetion() {
        chatPlayer(neutral, "Well met, fellow adventurer.")
        chatNpc(angry, "Adventurer? I am no mere Adventurer, I am Andros Mai, brother of the Holy Order of Saradomin. You would do well to greet me with respect.")
        chatPlayer(quiz, "Andros Mai? Sorry, but I can't say I've heard of you I'm afraid.")
        chatNpc(neutral, "I wouldn't have expected someone of your... stature to know of me.")
        chatNpc(quiz, "Tell me, what do you know of the vile Vet'ion?")
        if (player.vars["varp.total_vetion_kills"] > 0) {
            chatPlayer(neutral, "We've crossed swords in the past, I can't say I'm too keen to do it again though.")
            chatNpc(shocked, "You challenged him and came out unscathed? Impossible.")
            chatPlayer(neutral, "I'm stronger than I look.")
            chatPlayer(quiz, "But why do you ask? What do you want with Vet'ion?")
        } else {
            // UNVERIFIED: from the wiki.
            chatPlayer(neutral, "Nothing, but I have a feeling you're about to fill me in.")
        }
        chatNpc(neutral, "Vet'ion was a devout follower of the heretical god Zamorak. It is the will of my order and my duty as a follower of the true god Saradomin to end his tyranny.")
        chatNpc(neutral, "After many years in my order's libraries, I stumbled upon an old tome which mentioned Vet'ion's final resting place, which I believe to be his source of power.")
        chatNpc(angry, "His very existence is an insult to my lord Saradomin and I will not suffer it to exist any longer.")
        chatPlayer(quiz, "Then why are you waiting here? Seems to me that you don't want to face Vet'ion.")
        chatNpc(angry, "I have no fear of Vet'ion!")
        chatNpc(angry, "I am merely meditating and preparing for the battle. I need to focus my mind before going out to find his resting place.")
        chatPlayer(neutral, "It's okay, sometimes I pretend to be busy when there's something I don't want to do, too.")
        chatNpc(angry, "This conversation is over! Leave me before I lose my temper.")
    }

    private suspend fun Dialogue.showChainmace() {
        chatPlayer(quiz, "Hey. Do you know anything about this?")
        objbox(CHAINMACE, "You show the chainmace to Andros Mai.")
        chatNpc(angry, "By Saradomin! That's a Zamorakian made chainmace you have there!")
        chatPlayer(neutral, "And? Do you know anything about it?")
        chatNpc(angry, "I know melee weapons in general. Well enough to know most of them can be upgraded.")
        chatNpc(neutral, "Perhaps with something sharp to give it more impact as it swings around.")
        if (CLAWS !in player.inv) {
            return
        }
        chatPlayer(neutral, "Perhaps I could use this?")
        objbox(CLAWS, "You show the Claws of callisto to Andros Mai.")
        chatNpc(neutral, "Yes. Those look like they could be attached to the weapon.")
        chatPlayer(quiz, "Could you combine them?")
        negotiate()
    }

    private suspend fun Dialogue.showClaws() {
        chatPlayer(quiz, "Hey. Do you know anything about this?")
        objbox(CLAWS, "You show the claws to Andros Mai.")
        chatNpc(neutral, "They look like powerful claws. You could probably attach them to a weapon to make the weapon stronger.")
        if (CHAINMACE !in player.inv) {
            return
        }
        chatPlayer(neutral, "A weapon like this?")
        objbox(CHAINMACE, "You show the chainmace to Andros Mai.")
        chatNpc(angry, "By Saradomin! That's a Zamorakian made chainmace you have there!")
        chatPlayer(neutral, "But it could be done? You could combine them?")
        negotiate()
    }

    private suspend fun Dialogue.negotiate() {
        chatNpc(angry, "While I could, I'd really not like to.")
        chatPlayer(quiz, "Surely you could consider it... For the right price?")
        chatNpc(neutral, "...")
        chatNpc(neutral, "Money has been tight lately...")
        chatNpc(neutral, "And my supplies are running low...")
        chatNpc(neutral, "Fine. But I want 500,000 coins for that. No less.")
        val pays =
            choice2(
                "Yes",
                true,
                "No",
                false,
                title = "Pay 500,000 coins to combine the claws and chainmace?",
            )
        when {
            !pays -> chatPlayer(neutral, "No thanks.")
            player.inv.count(COINS) < FEE -> {
                chatPlayer(neutral, "I don't have the money for that.")
                chatNpc(neutral, "Feel free to come back when you do.")
            }
            player.combine() -> {
                // UNVERIFIED: both lines come from the wiki.
                objbox(URSINE, "Andros Mai combines the items and gives you the Ursine chainmace (u).")
                chatNpc(neutral, "There we go! All done.")
            }
        }
    }

    internal fun Player.combine(): Boolean =
        invTransaction(inv) {
                val carried = select(inv)
                delete(carried, COINS.asRSCM(RSCMType.OBJ), count = FEE)
                delete(carried, CHAINMACE.asRSCM(RSCMType.OBJ), count = 1)
                delete(carried, CLAWS.asRSCM(RSCMType.OBJ), count = 1)
                add(carried, URSINE.asRSCM(RSCMType.OBJ), count = 1)
            }
            .success

    private suspend fun Dialogue.showFangs() {
        chatPlayer(quiz, "Hey. Do you know anything about this?")
        objbox("obj.wbr_venenatis_fang", "You show the fangs to Andros Mai.")
        chatNpc(neutral, "No. I'm afraid not. They just look like fangs.")
        chatPlayer(sad, "Fangs indeed. Rather useless it seems.")
        chatNpc(neutral, "Perhaps not. I've seen that Derse Venator guy over there handle similar items. Perhaps he knows more.")
        chatPlayer(neutral, "Thanks!")
    }

    private suspend fun Dialogue.showSkull() {
        chatPlayer(quiz, "Hey. Do you know anything about this?")
        objbox("obj.wbr_vetion_skull", "You show the skull to Andros Mai.")
        chatNpc(angry, "That's him! The vile Vet'Ion. I should like to smash this skull!")
        chatPlayer(quiz, "Wait! It seems to still contain some magic. Surely we can use it?")
        chatNpc(angry, "The only thing his skull would be useful for is Zamorakian heresy. I won't stand for it!")
        chatPlayer(neutral, "Is there really nothing you can do to help me with this?")
        chatNpc(neutral, "Do you see Phabelle over there? Despite her questionable morals, she's my friend.")
        chatNpc(neutral, "She's good with magic and may know how to take advantage of the powers in that skull.")
        chatPlayer(neutral, "Thanks!")
    }

    private companion object {
        const val ANDROS_MAI = "npc.wildy_skeleton_hunter"
        const val CHAINMACE = "obj.wild_cave_chainmace_uncharged"
        const val CLAWS = "obj.wbr_callisto_claws"
        const val URSINE = "obj.wild_cave_ursine_uncharged"
        const val COINS = "obj.coins"
        const val FEE = 500_000
    }
}
