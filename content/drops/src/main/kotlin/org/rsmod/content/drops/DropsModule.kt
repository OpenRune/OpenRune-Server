package org.rsmod.content.drops

import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.droptable.DropRateBoosts
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.NpcKillExtraDrops
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.content.slayer.core.MortimerAssignment
import org.rsmod.plugin.module.PluginModule

public class DropsModule : PluginModule() {
    override fun bind() {
        DropRateBoosts.clueScrollBoostPercent = { player, args ->
            MortimerAssignment.clueDropRateBoostPercent(player, args[KillRollContext.npc]) +
                player.vars[CLUE_RATE_PERCENT_VARP]
        }
        bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
        newSetBinding<NpcKillExtraDrops>()
        addSetBinding<NpcKillExtraDrops>(CatacombsDrops::class.java)
        addSetBinding<NpcKillExtraDrops>(RevenantDrops::class.java)
        addSetBinding<NpcKillExtraDrops>(WildernessSlayerDrops::class.java)
        addSetBinding<NpcDeathKillHook>(NpcDropTableKillHook::class.java)
    }

    private companion object {
        const val CLUE_RATE_PERCENT_VARP = "varp.clue_drop_rate_percent"
    }
}
