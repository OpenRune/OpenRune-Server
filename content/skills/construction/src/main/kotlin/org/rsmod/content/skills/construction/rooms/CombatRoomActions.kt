package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import org.rsmod.api.combat.manager.PlayerAttackManager
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onNpcHit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.FurnitureRow
import org.rsmod.content.skills.construction.PohDefinitions
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CombatRoomActions
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val attackManager: PlayerAttackManager,
) : PluginScript() {

    private val dummies = HashMap<CoordGrid, Npc>()
    private val dummyTypeIds = HashSet<Int>()

    override fun ScriptContext.startup() {
        for ((furnitureName, npcName) in DUMMY_NPC_CANDIDATES) {
            val npcTypeId = runCatching { RSCM.getRSCM(npcName) }.getOrNull() ?: continue
            val type = ServerCacheManager.getNpc(npcTypeId) ?: continue
            dummyTypeIds.add(npcTypeId)

            for (row in FurnitureRow.all()) {
                if (row.name != furnitureName) continue
                val builtLoc = PohDefinitions.resolveBuiltLoc(row) ?: continue
                onProtectedEvent<LocEvents.Op1>(builtLoc.id) { hitDummy(it.loc.coords, npcTypeId) }
            }

            onOpNpc1(npcName) { attackManager.continueCombat(player, it.npc) }
            onApNpc1(npcName) { attackManager.continueCombat(player, it.npc) }
            onNpcHit(type) { keepDummyAlive(npc) }
        }
    }

    private fun ProtectedAccess.hitDummy(coords: CoordGrid, npcTypeId: Int) {
        val dummy = dummies[coords] ?: spawnDummy(coords, npcTypeId)
        if (dummy == null) {
            mes("You cannot use this right now.")
            return
        }
        attackManager.continueCombat(player, dummy)
    }

    private fun spawnDummy(coords: CoordGrid, npcTypeId: Int): Npc? {
        val type = ServerCacheManager.getNpc(npcTypeId) ?: return null
        val npc = Npc(type, coords)
        npc.mode = NpcMode.None
        npc.respawns = false
        npc.ignoreCombatInteractions = true
        npc.combatXpMultiplier = 0
        npc.baseHitpointsLvl = DUMMY_HP
        npc.hitpoints = DUMMY_HP
        npcRepo.add(npc, duration = Int.MAX_VALUE)
        dummies[coords] = npc
        return npc
    }

    private fun keepDummyAlive(npc: Npc) {
        if (npc.id !in dummyTypeIds) return
        npc.hitpoints = npc.baseHitpointsLvl
    }

    private companion object {
        const val DUMMY_HP = 5000

        val DUMMY_NPC_CANDIDATES = mapOf(
            "combat_dummy" to "npc.poh_combat_dummy_npc",
            "undead_combat_dummy" to "npc.poh_combat_dummy_undeadslayer_npc",
            "ornate_undead_combat_dummy" to "npc.poh_combat_dummy_upgraded_undeadslayer_npc",
        )
    }
}
