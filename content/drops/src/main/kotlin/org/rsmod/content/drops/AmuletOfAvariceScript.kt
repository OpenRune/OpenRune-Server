package org.rsmod.content.drops

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.events.PlayerLootEvents
import org.rsmod.api.script.onPlayerLootPrepare
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Everything killed in the Revenant Caves drops its items noted while the amulet is worn. */
class AmuletOfAvariceScript @Inject constructor(private val areas: AreaChecker) : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLootPrepare { noteItems() }
    }

    private fun PlayerLootEvents.Prepare.noteItems() {
        val npc = (source as? LootSource.Npc)?.npc ?: return
        if ("obj.wild_cave_amulet" !in player.worn || !areas.inArea("area.revenant_caves", npc.coords)) {
            return
        }
        for (loot in items) {
            val type = ServerCacheManager.getItem(loot.item.asRSCM(RSCMType.OBJ)) ?: continue
            if (type.canCert) {
                loot.item = ServerCacheManager.getItem(type.certlink)?.internalName ?: continue
            }
        }
    }
}
