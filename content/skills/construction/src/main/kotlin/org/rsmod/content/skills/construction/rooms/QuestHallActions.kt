package org.rsmod.content.skills.construction.rooms

import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class QuestHallActions : PluginScript() {

    override fun ScriptContext.startup() {
        for (id in PohLocResolver.requireLocIds("poh_trophy_amuletofglory", op = 1, action = "Rub amulet")) {
            onProtectedEvent<LocEvents.Op1>(id) { rubTeleport(EDGEVILLE) }
            onProtectedEvent<LocEvents.Op2>(id) { rubTeleport(KARAMJA) }
            onProtectedEvent<LocEvents.Op3>(id) { rubTeleport(DRAYNOR) }
            onProtectedEvent<LocEvents.Op4>(id) { rubTeleport(AL_KHARID) }
        }
        val trophyCape =
            PohLocResolver.requireLocId("loc.poh_trophy_mythical_cape", op = 1, action = "Teleport")
        onProtectedEvent<LocEvents.Op1>(trophyCape) { rubTeleport(MYTHS_GUILD) }
        val mountedCape =
            PohLocResolver.requireLocId("loc.poh_mounted_mythicalcape", op = 2, action = "Teleport")
        onProtectedEvent<LocEvents.Op2>(mountedCape) { rubTeleport(MYTHS_GUILD) }
    }

    private suspend fun ProtectedAccess.rubTeleport(dest: CoordGrid) {
        anim("seq.human_castteleport")
        delay(3)
        telejump(dest)
    }

    private companion object {
        val EDGEVILLE = CoordGrid(3087, 3496, 0)
        val KARAMJA = CoordGrid(2918, 3176, 0)
        val DRAYNOR = CoordGrid(3105, 3251, 0)
        val AL_KHARID = CoordGrid(3293, 3162, 0)
        val MYTHS_GUILD = CoordGrid(2457, 2856, 0)
    }
}
