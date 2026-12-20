package org.rsmod.content.skills.sailing.scripts

import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.skills.sailing.BoatBoarded
import org.rsmod.content.skills.sailing.BoatLeft
import org.rsmod.content.skills.sailing.crew.CrewDeck
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The crew aboard: brought on with the boat, taken off with it, and wandering the deck between. */
class CrewDeckScript @Inject constructor(private val deck: CrewDeck) : PluginScript() {
    override fun ScriptContext.startup() {
        onEvent<BoatBoarded> { deck.boarded(player, boat) }
        onEvent<BoatLeft> { deck.left(player, boat, disembarked) }
        onEvent<GameLifecycle.StartCycle> { deck.tick() }
        onPlayerLogout { deck.logout(player) }
    }
}
