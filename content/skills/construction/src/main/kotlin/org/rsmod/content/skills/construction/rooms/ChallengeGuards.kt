package org.rsmod.content.skills.construction.rooms

import jakarta.inject.Inject
import org.rsmod.api.enums.PohEnums
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.content.skills.construction.HouseSession
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player

/** The guards of a house. They are scenery until challenge mode wakes them. */
internal class ChallengeGuards
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val npcList: NpcList,
) {
    private val guards =
        PohEnums.poh_guard_npcs.filterValuesNotNull().associate { (statue, npc) ->
            statue.id to npc
        }

    fun wake(host: Player, session: HouseSession) {
        PohInstance.forEachRoom(host) { level, cellX, cellZ, _, _ ->
            val zone = pohInstance.cellZoneOf(host, level, cellX, cellZ) ?: return@forEachRoom
            for (statue in locRepo.findAll(zone).toList()) {
                val type = guards[statue.id] ?: continue
                locRepo.del(statue, Int.MAX_VALUE)
                val npc = Npc(type, statue.coords)
                npcRepo.add(npc, Int.MAX_VALUE)
                session.guards[npc.uid] = statue
            }
        }
    }

    fun dismiss(session: HouseSession) {
        for ((guard, statue) in session.guards) {
            guard.resolve(npcList)?.let { npcRepo.del(it, Int.MAX_VALUE) }
            locRepo.add(statue, Int.MAX_VALUE)
        }
        session.guards.clear()
    }
}
