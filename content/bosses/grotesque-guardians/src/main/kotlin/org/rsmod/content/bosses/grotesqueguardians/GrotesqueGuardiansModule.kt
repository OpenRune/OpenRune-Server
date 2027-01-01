package org.rsmod.content.bosses.grotesqueguardians

import jakarta.inject.Inject
import org.rsmod.api.config.refs.BaseParams
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.death.PlayerDeathHook
import org.rsmod.api.death.PlayerDeathPreDropHook
import org.rsmod.api.player.output.mes
import org.rsmod.content.other.gravestones.RetrievalService
import org.rsmod.plugin.module.PluginModule

internal class GrotesqueGuardiansModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackValidateHook>(DawnFlightHook::class.java)
        addSetBinding<NpcDeathKillHook>(GuardiansKillMessage::class.java)
        addSetBinding<PlayerDeathHook>(RoofDeathHook::class.java)
        addSetBinding<PlayerDeathPreDropHook>(MagicalChestRetrieval::class.java)
        addSetBinding<RetrievalService>(MagicalChestRetrieval::class.java)
    }
}

/** Names the pair instead of Dusk alone, once the generic hook has counted the kill. */
internal class GuardiansKillMessage @Inject constructor() : NpcDeathKillHook {
    override val priority: Int = 9

    override fun onKill(context: NpcDeathKillContext) {
        if (!context.npc.isDusk) return
        val varp = context.npc.paramOrNull(BaseParams.killcount_varp) ?: return
        val count = context.hero.vars[varp]
        context.hero.mes("Your Grotesque Guardians kill count is: <col=ff0000>$count</col>.")
    }
}
