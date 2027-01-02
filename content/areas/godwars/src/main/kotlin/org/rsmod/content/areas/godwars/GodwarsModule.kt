package org.rsmod.content.areas.godwars

import dev.openrune.ServerCacheManager
import dev.openrune.types.varp.bits
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.enums.NamedEnums.nex_prison_essence
import org.rsmod.api.npc.aggression.NpcAggressionHook
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player
import org.rsmod.plugin.module.PluginModule
import org.rsmod.utils.bits.bitMask

public class GodwarsModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcDeathKillHook>(GodwarsKillCountHook::class.java)
        addSetBinding<NpcAggressionHook>(GodwarsAggression::class.java)
    }
}

internal class GodwarsKillCountHook @Inject constructor(private val areas: AreaChecker) :
    NpcDeathKillHook {
    override fun onKill(context: NpcDeathKillContext) {
        val player = context.hero
        val npc = context.npc
        val essence = nex_prison_essence[npc.visType]
        if (essence != null) {
            player.increment("varbit.godwars_counter_zaros", essence)
            return
        }
        if (!areas.inArea("area.godwars_dungeon", player.coords)) return
        GodwarsFaction.load()
        val faction = GodwarsFaction.ALL.firstOrNull { it.includes(npc) } ?: return
        player.increment(faction.killCounter, 1)
    }

    private fun Player.increment(varbit: String, amount: Int) {
        val next = vars[varbit] + amount
        val type = ServerCacheManager.getVarbit(varbit)
        val max = type?.bits?.bitMask ?: Int.MAX_VALUE.toLong()
        VarPlayerIntMapSetter.set(this, varbit, next.coerceAtMost(max.toInt()))
    }
}
