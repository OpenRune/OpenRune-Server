package org.rsmod.content.bosses.vardorvis

import jakarta.inject.Inject
import org.rsmod.api.config.refs.BaseParams
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.plugin.module.PluginModule

public class VardorvisModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcDeathKillHook>(VardorvisAwakenedKillHook::class.java)
        addSetBinding<PlayerDeathHook>(VardorvisDeathHook::class.java)
    }
}

public class VardorvisAwakenedKillHook
@Inject
constructor(private val npcRepo: NpcRepository, private val worldQueues: WorldQueueList) :
    NpcDeathKillHook {
    override val priority: Int = 10

    override fun onKill(context: NpcDeathKillContext) {
        if (context.npc.vars["varn.skip_killcount"] != 1) return
        if (!context.npc.isType("npc.vardorvis")) return
        // He does not come back, but the instance still has to time this kill.
        worldQueues.add(1) { npcRepo.del(context.npc, Int.MAX_VALUE) }
        val varp = context.npc.paramOrNull(BaseParams.killcount_varp_awakened) ?: return
        val count = context.hero.vars[varp] + 1
        VarPlayerIntMapSetter.set(context.hero, varp, count)
        context.hero.mes("Your Vardorvis (Awakened) kill count is: <col=ff0000>$count</col>.")
    }
}
