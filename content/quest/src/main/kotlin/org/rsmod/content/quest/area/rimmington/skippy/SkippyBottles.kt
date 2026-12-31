package org.rsmod.content.quest.area.rimmington.skippy

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ProjAnimType
import jakarta.inject.Inject
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.game.entity.Npc
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SkippyBottles
@Inject
constructor(private val random: GameRandom, private val world: WorldRepository) : PluginScript() {
    private lateinit var flight: ProjAnimType

    override fun ScriptContext.startup() {
        flight = checkNotNull(ServerCacheManager.getProjectile("projanim.skippy_bottle"))
        onAiTimer("npc.multi_skippy") { npc.throwBottle() }
    }

    private fun Npc.throwBottle() {
        anim("seq.human_stake2")
        spotanim("spotanim.vial_launch", height = 96)
        say(random.pick(SHOUTS))
        val bottle = "spotanim.vial_travel".asRSCM(RSCMType.SPOTANIM)
        world.projAnim(ProjAnim.fromNpcToCoord(this, BROKEN_GLASS, bottle, flight))
    }

    private companion object {
        val BROKEN_GLASS = CoordGrid(2981, 3190)

        val SHOUTS =
            listOf(
                "I'll get you, I'll get you all!",
                "They're coming out of the walls!",
                "Take this!",
                "The horror...The horror...",
                "Mudskippers, thousands of them!",
                "I've got a bottle with your name on it!",
            )
    }
}
