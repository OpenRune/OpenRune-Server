package org.rsmod.content.skills.sailing.scripts

import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.script.onEvent
import org.rsmod.content.skills.sailing.hazards.SeaHazards
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The hazardous waters bite every boat sailing them without protection, each tick. */
class SeaHazardsScript @Inject constructor(private val hazards: SeaHazards) : PluginScript() {
    override fun ScriptContext.startup() {
        onEvent<GameLifecycle.StartCycle> { hazards.tick() }
    }
}
