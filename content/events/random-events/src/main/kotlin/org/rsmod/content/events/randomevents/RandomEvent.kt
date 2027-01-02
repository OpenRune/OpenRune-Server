package org.rsmod.content.events.randomevents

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

    open fun canStart(player: Player): Boolean = true

    open fun greeting(name: String): String = "Hello, $name!"

    open fun callouts(name: String): List<String> = listOf("Hello, $name?", "Ehem... $name?")

    open fun ignoredLine(): String = "Maybe later."

    open val addressesWithTitle: Boolean
        get() = false

    abstract suspend fun ProtectedAccess.interact(npc: Npc)

    open fun ScriptContext.eventStartup() {}

    final override fun ScriptContext.startup() {
        events.register(this@RandomEvent)
        for (type in npcs) {
            onOpNpc1(type) { with(events) { talk(this@RandomEvent, it.npc) } }
            onOpNpc5(type) { with(events) { dismiss(it.npc) } }
        }
        eventStartup()
    }
}
