package org.rsmod.content.minigames.tearsofguthix

import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onGameStartup
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class TearsOfGuthixScript
@Inject
constructor(private val streams: TearStreams, private val run: TearsRun) : PluginScript() {
    override fun ScriptContext.startup() {
        TearsVisits.load()
        onGameStartup { streams.start() }
        onEvent<GameLifecycle.LateCycle> { streams.advance() }

        onOpLoc1("loc.tog_weepingwall") { run.collectFrom(this, it.loc) }
        onPlayerSoftTimer(TearsRun.TIME_TIMER) { run.passTime(player) }
        onPlayerSoftTimer(TearsRun.COLLECT_TIMER) { run.collectTear(player) }
        onPlayerSoftTimer(TearsRun.STEP_TIMER) { run.leaveWallAfterStep(player) }
        onPlayerQueue(TearsRun.TIME_UP_QUEUE) { run.leave(this) }
    }
}
