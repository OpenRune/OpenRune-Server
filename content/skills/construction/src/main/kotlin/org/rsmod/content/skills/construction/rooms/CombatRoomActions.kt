package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onNpcHit
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc5
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.HouseSession
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.content.skills.construction.delBuilt
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CombatRoomActions
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
) : PluginScript() {
    /** The furniture that made way for each attached dummy. */
    private val attached = HashMap<HouseSession, MutableMap<CoordGrid, LocInfo>>()

    override fun ScriptContext.startup() {
        for ((furniture, npc) in DUMMIES) {
            val id = PohLocResolver.requireLocId(furniture, op = 1, action = "Attach")
            val type = checkNotNull(ServerCacheManager.getNpc(npc.asRSCM(RSCMType.NPC)))
            onProtectedEvent<LocEvents.Op1>(id) { attach(it.loc, type) }
            onOpNpc3(npc) { detach(it.npc) }
            onOpNpc5(npc) { mes("You need to be in building mode to do that.") }
            onNpcHit(type) { this.npc.hitpoints = this.npc.baseHitpointsLvl }
        }
        pohInstance.addCloseListener(attached::remove)
    }

    private fun ProtectedAccess.attach(loc: BoundLocInfo, type: NpcServerType) {
        if (player.pohBuildingMode) {
            mes("You can't do this in building mode.")
            return
        }
        val session = pohInstance.sessionOf(player) ?: return
        val furniture = LocInfo(loc.layer, loc.coords, loc.entity)
        attached.getOrPut(session) { mutableMapOf() }[loc.coords] = furniture
        locRepo.delBuilt(furniture, Int.MAX_VALUE)

        val dummy = Npc(type, loc.coords)
        dummy.mode = NpcMode.None
        dummy.respawns = false
        dummy.ignoreCombatInteractions = true
        dummy.vars["varn.forced_max_hit_styles"] = ALL_STYLES
        npcRepo.add(dummy, duration = Int.MAX_VALUE)
        dummy.combatXpMultiplier = 0
    }

    private fun ProtectedAccess.detach(dummy: Npc) {
        val session = pohInstance.sessionOf(player) ?: return
        val furniture = attached[session]?.remove(dummy.coords) ?: return
        npcRepo.del(dummy, duration = Int.MAX_VALUE)
        locRepo.add(furniture, Int.MAX_VALUE)
    }

    private companion object {
        /** Melee, ranged and magic, one bit each. */
        const val ALL_STYLES = 7

        val DUMMIES =
            listOf(
                "loc.poh_combat_dummy" to "npc.poh_combat_dummy_npc",
                "loc.poh_combat_dummy_undeadslayer" to "npc.poh_combat_dummy_undeadslayer_npc",
                "loc.poh_combat_dummy_upgraded_1_undead" to
                    "npc.poh_combat_dummy_upgraded_undeadslayer_npc",
            )
    }
}
