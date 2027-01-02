package org.rsmod.content.areas.wilderness.ferox

import jakarta.inject.Inject
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.invtx.invTakeFee
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.spam
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FeroxResidents @Inject constructor(private val objRepo: ObjRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.wildy_hub_guard") { startDialogue(it.npc) { sigismund() } }
        onOpNpc1("npc.wildy_hub_acolyte1") { startDialogue(it.npc) { acolyte() } }
        onOpNpc1("npc.wildy_hub_acolyte2") { startDialogue(it.npc) { acolyte() } }
        onOpNpc1("npc.wildy_hub_acolyte3") { startDialogue(it.npc) { acolyte() } }
        onOpNpc1("npc.clanwars_nun") { startDialogue(it.npc) { scarophia() } }
        onOpNpc1("npc.wildy_hub_pub_owner") { startDialogue(it.npc) { camarst() } }
        onOpNpc1("npc.br_host") {
            startDialogue(it.npc) {
                chatNpc(sad, "I'm afraid you can't take part in Last Man Standing on this world.")
            }
        }
    }

    private suspend fun Dialogue.sigismund() {
        chatPlayer(neutral, "Hello!")
        chatNpc(neutral, "Can I help you?")
        chatPlayer(quiz, "I was just curious as to what you do around here.")
        chatNpc(neutral, "I protect other travellers from monsters, both animal and human kind.")
        chatPlayer(quiz, "Human? Can't say I've seen many human shaped monsters in the Wilderness.")
        chatNpc(sad, "When you've been in the Wilderness as long as I have, you learn that not all monsters show themselves on the outside.")
        chatPlayer(quiz, "Uhm... alright then, I'll leave you to your duties.")
        chatNpc(sad, "Watch yourself out there, it can be hard to tell friend from foe in these lands.")
    }

    private suspend fun Dialogue.acolyte() {
        when (access.random.of(maxExclusive = 3)) {
            0 -> askAboutTheHunt()
            1 -> {
                chatPlayer(neutral, "You're a lot calmer than the other Zamorakian followers I've come across in the Wilderness.")
                chatNpc(neutral, "We only search for answers.")
                chatPlayer(neutral, "Don't think you'll find much in these ruins.")
                chatNpc(neutral, "Be that as it may, it is our duty to honour our god and hunt for knowledge.")
            }
            else -> {
                chatNpc(neutral, "All power to the almighty Zamorak.")
                chatPlayer(quiz, "I take you're with the others dressed in red.")
                chatNpc(neutral, "We are here in service of the only true god.")
            }
        }
        chatPlayer(neutral, "I'll leave you to it then.")
    }

    private suspend fun Dialogue.askAboutTheHunt() {
        chatPlayer(quiz, "What brings you all the way out into the Wilderness?")
        chatNpc(neutral, "The hunt.")
        chatPlayer(worried, "Oh... you partake in that?")
        chatNpc(neutral, "Not the hunt for other beings! The hunt for knowledge.")
        chatPlayer(quiz, "Knowledge? Can't say I've seen much of that around here. In case you didn't notice, it's all ruins.")
        chatNpc(neutral, "Maybe for someone like you, but to us followers of Zamorak, there's relics of his mighty power everywhere.")
        chatPlayer(quiz, "Isn't it a little dangerous to be looking for knowledge out here?")
        chatNpc(neutral, "That doesn't bother us. Our lord will protect us, we hunt in service of him.")
    }

    private suspend fun Dialogue.scarophia() {
        chatNpc(happy, "Welcome to my little chapel. Can I help you?")
        var answered: ChapelTopic? = null
        while (true) {
            answered =
                when (answered) {
                    null ->
                        choice3(
                            WHY_HERE, ChapelTopic.Why,
                            WHOSE_SISTER, ChapelTopic.Sister,
                            FINE_THANKS, null,
                            title = CHAPEL_TITLE,
                        )
                    ChapelTopic.Why ->
                        choice2(WHOSE_SISTER, ChapelTopic.Sister, FINE_THANKS, null, CHAPEL_TITLE)
                    ChapelTopic.Sister ->
                        choice2(WHY_HERE, ChapelTopic.Why, FINE_THANKS, null, CHAPEL_TITLE)
                }
            when (answered) {
                null -> {
                    chatPlayer(happy, FINE_THANKS)
                    return
                }
                ChapelTopic.Why -> {
                    chatPlayer(quiz, WHY_HERE)
                    chatNpc(happy, "I founded the chapel so that fighters could come and pray before battle. A fighter who ignores their spiritual needs may as well have stabbed themselves in the foot.")
                    chatNpc(shifty, "People keep claiming they're not interested in religion, but as soon as they're under attack they're yelling for 'Protect from Melee'. Sad, really.")
                    chatNpc(quiz, "So is there something I can do for you?")
                }
                ChapelTopic.Sister -> {
                    chatPlayer(quiz, WHOSE_SISTER)
                    chatNpc(bored, "Ahahahahahaha, very funny!<br>With jokes like that, you should become a banker.")
                    chatNpc(sad, "But no I am a sister to the broken and down trodden, I heard talk of this enclave being built and knew that my skills could be put to good use.")
                    chatNpc(neutral, "I've found a worthy cause here running my little chapel, so I'm happy enough. Now, can I help you with something?")
                }
            }
        }
    }

    private suspend fun Dialogue.camarst() {
        chatNpc(happy, "Welcome my friend to the Old Nite! What can I do for you?")
        val choice =
            choice3(
                "Got anything strong to drink?", 1,
                "Your pub looks a bit rough.", 2,
                "Just browsing...", 3,
            )
        when (choice) {
            1 -> buyBeer()
            2 -> {
                chatPlayer(neutral, "Your pub looks a bit rough.")
                chatNpc(happy, "It's all part of the aesthetic! Adventurers who've just returned from the fight of their lives don't want a fancy la-de-da establishment like you'd find down south.")
                chatNpc(happy, "They want somewhere to relax and have some hearty ale.")
                chatPlayer(quiz, "And that's what you offer with your broken tables and glass covered floors?")
                chatNpc(happy, "Aye it is, because here at the Old Nite, your safety is our lowest priority!")
            }
            3 -> chatPlayer(neutral, "Just browsing...")
        }
    }

    private suspend fun Dialogue.buyBeer() {
        chatPlayer(quiz, "Got anything strong to drink?")
        chatNpc(happy, "Of course I do! I can offer you a big tasty beer, yours for only two coins.")
        if (player.inv.count("obj.coins") < BEER_PRICE) {
            // UNVERIFIED: his answer to this comes from the wiki.
            chatPlayer(sad, "Oh dear, I don't seem to have enough money.")
            chatNpc(happy, "No worries, there's a bank just around the corner if you want to grab some coin.")
            return
        }
        chatPlayer(happy, "Sure, I'll take a beer.")
        if (player.invTakeFee(BEER_PRICE)) {
            player.invAddOrDrop(objRepo, "obj.beer")
            player.spam("You buy a pint of beer.")
        }
    }

    private enum class ChapelTopic {
        Why,
        Sister,
    }

    private companion object {
        const val BEER_PRICE = 2

        const val CHAPEL_TITLE = "What would you like to say?"
        const val WHY_HERE = "Why are you here?"
        const val WHOSE_SISTER = "So whose sister are you?"
        const val FINE_THANKS = "I'm fine, thanks."
    }
}
