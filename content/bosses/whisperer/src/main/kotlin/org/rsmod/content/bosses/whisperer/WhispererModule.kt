package org.rsmod.content.bosses.whisperer

import jakarta.inject.Inject
import org.rsmod.api.config.refs.BaseParams
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.plugin.module.PluginModule

public class WhispererModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcDeathKillHook>(WhispererAwakenedKillHook::class.java)
    }
}

internal class WhispererAwakenedKillHook @Inject constructor() : NpcDeathKillHook {
    override val priority: Int = 10

    override fun onKill(context: NpcDeathKillContext) {
        if (!context.npc.isType("npc.whisperer_spawn")) return
        if (context.npc.vars[WhispererVarns.AWAKENED] != 1) return
        val varp = context.npc.paramOrNull(BaseParams.killcount_varp_awakened) ?: return
        val count = context.hero.vars[varp] + 1
        VarPlayerIntMapSetter.set(context.hero, varp, count)
        context.hero.mes("Your Whisperer (Awakened) kill count is: <col=ff0000>$count</col>.")
    }
}
