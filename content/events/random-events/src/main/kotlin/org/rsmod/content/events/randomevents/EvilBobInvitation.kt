package org.rsmod.content.events.randomevents

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/** Evil Bob fetches players for his island as well as for the prison of Prison Pete. */
abstract class EvilBobInvitation(key: String, npc: String, events: RandomEvents) :
    RandomEvent(key, npc, null, events) {
    final override val speaksWhenDone: Boolean
        get() = false

    override fun callouts(name: String): List<String> =
        listOf("Mew!", "Yowl!", "Meeeow!", "Meeeeow!")

    override fun ignoredLine(): String = "Meeeeowby laaaater..."

    override fun partingLine(player: Player): String = "Evil Bob is no longer interested in you."

    override fun strangerLine(owner: Player): String =
        "Evil Bob doesn't seem interested in you."

    protected suspend fun ProtectedAccess.follow(npc: Npc, question: String): Boolean {
        var accepted = false
        startDialogue(npc) {
            chatNpc(happy, question)
            accepted =
                choice2(
                    "Yes, that seems like a good idea.",
                    true,
                    "No, leave the cat alone.",
                    false,
                    title = "Follow the scary cat?",
                )
        }
        if (!accepted) mes("You leave the cat alone, and the cat leaves you alone.")
        return accepted
    }
}
