package org.rsmod.content.events.randomevents

import dev.openrune.types.MesAnimType
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc5
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

abstract class RandomEvent(
    val key: String,
    val npc: String,
    val underwaterNpc: String?,
    private val events: RandomEvents,
) : PluginScript() {
    val npcs: List<String>
        get() = listOfNotNull(npc, underwaterNpc)

    open val spawnsBesidePlayer: Boolean
        get() = true

    /** Whether the npc waits for the end of the dialogue before it leaves. */
    open val staysDuringTalk: Boolean
        get() = false

    open val waveAnim: String
        get() = "seq.emote_wave"

    open val arriveSound: String
        get() = "synth.genie_appear"

    open fun canStart(player: Player): Boolean = true

    open fun greeting(name: String): String = callouts(name).first()

    open fun callouts(name: String): List<String> = listOf("Hello, $name?", "Ehem... $name?")

    open fun greeting(owner: Player): String = greeting(owner.displayName)

    open fun callouts(owner: Player): List<String> = callouts(owner.displayName)

    open fun ignoredLine(): String = "Maybe later."

    /** What the npc says to [player] once it has nothing more to do for them. */
    open fun partingLine(player: Player): String = "Goodbye."

    /** What the npc says to somebody other than its [owner]. */
    open fun strangerLine(owner: Player): String =
        "Sorry, I'm trying to speak to someone else, but ${events.pronoun(owner)} seems to be " +
            "ignoring me."

    /** Whether the npc speaks [partingLine] and [strangerLine], or the game tells them. */
    open val speaksWhenDone: Boolean
        get() = true

    abstract suspend fun ProtectedAccess.interact(npc: Npc)

    open fun ScriptContext.eventStartup() {}

    /** Has [npc] put its [question], and the player speak the answer they pick. */
    protected suspend fun ProtectedAccess.invite(
        npc: Npc,
        question: String,
        accept: String,
        decline: String,
        mood: Dialogue.() -> MesAnimType = { happy },
    ): Boolean {
        var accepted = false
        startDialogue(npc) {
            chatNpc(mood(), question)
            accepted = choice2(accept, true, decline, false, title = INVITE_TITLE)
            chatPlayer(if (accepted) happy else neutral, if (accepted) accept else decline)
        }
        return accepted
    }

    final override fun ScriptContext.startup() {
        events.register(this@RandomEvent)
        for (type in npcs) {
            onOpNpc1(type) { with(events) { talk(this@RandomEvent, it.npc) } }
            onOpNpc5(type) { with(events) { dismiss(it.npc) } }
        }
        eventStartup()
    }

    private companion object {
        const val INVITE_TITLE = "What would you like to say?"
    }
}
