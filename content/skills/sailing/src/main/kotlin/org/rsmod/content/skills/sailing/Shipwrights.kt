package org.rsmod.content.skills.sailing

import jakarta.inject.Singleton
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.entity.Player

/**
 * The checks every shipwright makes before helping, and their words, from the OSRS Wiki's
 * shipwright transcripts (Transcript:Shipwright Sarah, Transcript:Shipwright Sam): nothing before
 * Pandemonium, no buying, customising or recovering at a port the player hasn't the Sailing level
 * to dock at, and nothing to customise, recover or destroy without a boat.
 */
public object Shipwrights {
    private const val PANDEMONIUM = "quest_pandemonium"
    private const val SAILING = "stat.sailing"
    private const val NOT_YET = "You need to complete the Pandemonium quest to fully access the Sailing skill."

    public fun hasCompletedPandemonium(player: Player): Boolean = SailingQuests.completed(player, PANDEMONIUM)

    /** Whether the player may use the shipwright's services at [port]: its docking level. */
    public fun mayUseDocks(access: ProtectedAccess, port: SailingPort): Boolean = access.stat(SAILING) >= port.level

    public fun ownsBoats(player: Player): Boolean = PlayerBoats.all(player).isNotEmpty()

    /** A service at a port whose level the player lacks; [verb] is "buy", "customise" or "recover". */
    public suspend fun Dialogue.noPermission(port: SailingPort, verb: String) {
        chatNpc(neutral, "I'm afraid I can't help you with that as you don't have permission to use the docks here.")
        mesbox("You need a Sailing level of ${port.level} to $verb a boat here.")
    }

    public suspend fun Dialogue.noBoats() {
        chatNpc(neutral, "I'm afraid you don't seem to own any boats.")
    }

    /** Buy-boat, Customise-boat or Recover-boat before Pandemonium (Transcript:Shipwright Sam). */
    public suspend fun Dialogue.cantHelpYet() {
        chatNpc(neutral, "I'm afraid I can't help you with that at the moment. You'll have to come back later.")
        mesbox(NOT_YET)
    }

    /** Talk-to before Pandemonium (Transcript:Shipwright Sam). */
    public suspend fun Dialogue.beforePandemonium() {
        chatNpc(happy, "Greetings! What can I do for you?")
        chatPlayer(quiz, "Hello there. What do you do around here?")
        chatNpc(neutral, "I'm a shipwright. I supply boats of all kinds to anyone with the money to afford them.")
        chatPlayer(quiz, "Interesting... Would I be able to buy one?")
        chatNpc(sad, "Sorry, but I don't have any ready for sale right now. I'm sure I will soon, so keep checking back.")
        chatPlayer(neutral, "Okay, fair enough.")
        mesbox(NOT_YET)
    }
}

/**
 * The shipyard's way in, for a shipwright's conversation: the shipyard sets it when it starts, and
 * "I'd like to customise a boat." runs it once the shipwright has answered.
 */
@Singleton
public class ShipyardEntrance {
    /** Chooses a boat moored at the port and takes the player to the shipyard with it. */
    public var customise: (suspend ProtectedAccess.(SailingPort) -> Unit)? = null
}
