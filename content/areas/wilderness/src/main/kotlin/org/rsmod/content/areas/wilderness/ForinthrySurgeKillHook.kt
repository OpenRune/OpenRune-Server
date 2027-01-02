package org.rsmod.content.areas.wilderness

import jakarta.inject.Inject
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook

public class ForinthrySurgeKillHook @Inject constructor() : NpcDeathKillHook {
    override val priority: Int = 1

    override fun onKill(context: NpcDeathKillContext) {
        if (context.npc.visType.gameval == "npc.wild_cave_superior") {
            context.hero.grantForinthrySurge()
        }
    }
}
