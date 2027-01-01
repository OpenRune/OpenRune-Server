package org.rsmod.content.skills.construction.rooms

import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import org.rsmod.api.enums.PohEnums
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onNpcHit
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpc5
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.construction.ConstructionDummyKindRow
import org.rsmod.content.skills.construction.HouseSession
import org.rsmod.content.skills.construction.PohDummyKinds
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
        for ((furniture, dummy) in PohEnums.poh_combat_dummies.filterValuesNotNull()) {
            val id = PohLocResolver.requireLocId(furniture, op = 1, action = "Attach")
            onProtectedEvent<LocEvents.Op1>(id) { attach(it.loc, dummy) }
            onOpNpc3(dummy.gameval) { detach(it.npc) }
            onOpNpc4(dummy.gameval) { mes("You should detach the sand bag first.") }
            onOpNpc5(dummy.gameval) { mes("You need to be in building mode to do that.") }
            onNpcHit(dummy) { this.npc.hitpoints = this.npc.baseHitpointsLvl }
        }
        for (kind in PohDummyKinds.kinds) {
            onOpLoc4(kind.loc) { swap(it.loc) }
        }
        pohInstance.addCloseListener(attached::remove)
    }

    private fun ProtectedAccess.attach(loc: BoundLocInfo, type: NpcServerType) {
        if (player.pohBuildingMode) {
            mes("You cannot set up the combat dummy in building mode.")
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
        anim("seq.human_pickuptable")
        soundSynth("synth.equip_ranged")
        mes("You attach the sand bag.")
    }

    private fun ProtectedAccess.detach(dummy: Npc) {
        val session = pohInstance.sessionOf(player) ?: return
        val furniture = attached[session]?.remove(dummy.coords) ?: return
        npcRepo.del(dummy, duration = Int.MAX_VALUE)
        locRepo.add(furniture, Int.MAX_VALUE)
    }

    private suspend fun ProtectedAccess.swap(loc: BoundLocInfo) {
        if (!pohInstance.isOwner(player)) {
            // UNVERIFIED: wording for guests
            mes("Only the house owner can do that.")
            return
        }
        val choices =
            PohDummyKinds.kinds.map { kind ->
                if (PohDummyKinds.isUnlocked(player, kind)) return@map kind.label
                val cost = PohDummyKinds.costOf(kind)
                "${kind.label}<br><col=800000>Cost: $cost to unlock</str></col>"
            }
        val picked = menu("Pick a dummy", hotkeys = true, choices)
        ifClose()
        val kind = PohDummyKinds.kinds.getOrNull(picked) ?: return
        if (!PohDummyKinds.isUnlocked(player, kind) && !payFor(kind)) {
            mes("You will need ${PohDummyKinds.costOf(kind)} to unlock: ${kind.label}.")
            return
        }
        PohDummyKinds.show(player, kind)
        locRepo.change(loc, kind.loc, Int.MAX_VALUE)
    }

    private fun ProtectedAccess.payFor(kind: ConstructionDummyKindRow): Boolean {
        val count = kind.costCount ?: return false
        if (kind.cost.none { invDel(inv, it.internalName, count).success }) return false
        PohDummyKinds.unlock(player, kind)
        return true
    }

    private companion object {
        /** Melee, ranged and magic, one bit each. */
        const val ALL_STYLES = 7
    }
}
