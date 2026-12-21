package org.rsmod.content.skills.construction.servants

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.concurrent.ConcurrentHashMap
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.map.CoordGrid

@Singleton
class ServantNpc
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val npcList: NpcList,
    private val mapClock: MapClock,
) {
    private val activeNpcs = ConcurrentHashMap<Int, Long>()

    private var Player.servantTypeVarbit: Int by intVarBit("varbit.poh_servant_type")

    fun getState(player: Player): ServantState? {
        try {
            val raw = player.attr[ServantState.ATTR] ?: return null
            if (raw is ServantState) return raw
            @Suppress("UNCHECKED_CAST")
            return deserializeState(player, raw as Any)
        } catch (_: ClassCastException) {
            // Persisted data incompatible — clear it
            player.attr.remove(ServantState.ATTR)
            return null
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun deserializeState(player: Player, raw: Any): ServantState? {
        try {
            val map = raw as Map<String, Any?>
            val typeName = map["type"] as? String ?: return null
            val type = ServantType.entries.firstOrNull { it.name == typeName } ?: return null
            val phaseName = map["phase"] as? String ?: "Idle"
            val phase = ServantState.Phase.entries.firstOrNull { it.name == phaseName } ?: ServantState.Phase.Idle
            val tripsUntilPay = (map["tripsUntilPay"] as? Number)?.toInt() ?: ServantState.TRIPS_PER_PAYMENT
            val returnTick = (map["returnTick"] as? Number)?.toInt() ?: 0
            val heldRaw = map["heldItems"] as? List<*> ?: emptyList<Any>()
            val heldItems = heldRaw.mapNotNull { entry ->
                if (entry is List<*> && entry.size == 2) {
                    val objId = (entry[0] as? Number)?.toInt() ?: return@mapNotNull null
                    val count = (entry[1] as? Number)?.toInt() ?: return@mapNotNull null
                    objId to count
                } else null
            }.toMutableList()
            val state = ServantState(type, phase, tripsUntilPay, heldItems, returnTick)
            player.attr[ServantState.ATTR] = state
            return state
        } catch (_: Exception) {
            return null
        }
    }

    fun setState(player: Player, state: ServantState) {
        player.attr[ServantState.ATTR] = state
    }

    fun getServantNpc(player: Player): Npc? {
        val packed = activeNpcs[player.slotId] ?: return null
        return NpcUid(packed.toInt()).resolve(npcList)
    }

    fun spawnServant(player: Player, coords: CoordGrid) {
        val state = getState(player) ?: return
        if (state.phase == ServantState.Phase.Fetching) return

        val existing = getServantNpc(player)
        if (existing != null) return

        val npcId = RSCM.getRSCM(state.type.npcName)
        val npcType = ServerCacheManager.getNpc(npcId) ?: return

        val npc = Npc(npcType, coords)
        npcRepo.add(npc, duration = Int.MAX_VALUE)
        npc.respawns = false
        npc.facePlayer(player)
        npc.mode = NpcMode.PlayerFollow
        npc.showAllOps()

        activeNpcs[player.slotId] = npc.uid.packed.toLong()
    }

    fun despawnServant(player: Player) {
        val npc = getServantNpc(player)
        if (npc != null) {
            npcRepo.del(npc, duration = Int.MAX_VALUE)
        }
        activeNpcs.remove(player.slotId)
    }

    fun callToPlayer(player: Player) {
        despawnServant(player)
        spawnServant(player, player.coords)
    }

    fun checkReturn(player: Player): Boolean {
        val state = getState(player) ?: return false
        if (state.phase != ServantState.Phase.Fetching) return false
        if (mapClock < state.returnTick) return false

        state.phase = ServantState.Phase.AwaitingPickup
        setState(player, state)

        val region = player.coords
        spawnServant(player, region)
        return true
    }

    fun sendOnTrip(player: Player, items: List<Pair<Int, Int>>) {
        val state = getState(player) ?: return
        state.heldItems = items.toMutableList()
        state.phase = ServantState.Phase.Fetching
        state.returnTick = mapClock + state.type.tripTicks
        setState(player, state)
        despawnServant(player)
        player.softTimer(SERVANT_RETURN_TIMER, state.type.tripTicks)
    }

    companion object {
        const val SERVANT_RETURN_TIMER = "timer.poh_servant_return"
    }

    fun hireServant(player: Player, type: ServantType) {
        val state = ServantState(type = type)
        setState(player, state)
        VarPlayerIntMapSetter.set(player, "varbit.poh_servant_type", type.ordinal + 1)
    }

    fun fireServant(player: Player) {
        despawnServant(player)
        player.attr.remove(ServantState.ATTR)
        VarPlayerIntMapSetter.set(player, "varbit.poh_servant_type", 0)
    }
}
