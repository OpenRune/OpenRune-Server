package org.rsmod.api.player.dialogue

/**
 * Something a player can bring up with an npc whose usual menu lives in another module.
 *
 * [talk] starts with the player's question and returns how the player says goodbye in the menu that
 * follows, or `null` when the conversation is over.
 */
public class DialogueTopic(
    public val question: String,
    public val talk: suspend Dialogue.() -> String?,
)
