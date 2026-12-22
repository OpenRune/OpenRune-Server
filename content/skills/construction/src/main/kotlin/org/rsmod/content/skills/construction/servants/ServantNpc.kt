package org.rsmod.content.skills.construction.servants

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.concurrent.ConcurrentHashMap
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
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

    private var Player.servantPayVarbit: Int by intVarBit("varbit.poh_servant_pay")

    /** Where a servant's fetched items wait. Permanent, so a logout mid-trip cannot eat them. */
    fun heldInv(player: Player): Inventory = player.invMap.getOrPut("inv.poh_servant_inv")

    /**
     * Rebuilds the servant from the vars and inventory that actually persist. Only the trip in
     * progress is session state, so a player who logs out mid-trip finds the servant waiting with
     * the goods rather than losing both.
     */
    fun getState(player: Player): ServantState? {
        player.attr[ServantState.ATTR]?.let { return it }
        val typeId = player.servantTypeVarbit
        if (typeId <= 0) return null
        val type = ServantType.fromOrdinal(typeId - 1) ?: return null
        val tripsUntilPay = player.servantPayVarbit.takeIf { it > 0 } ?: ServantState.TRIPS_PER_PAYMENT
        val phase =
            if (heldInv(player).isNotEmpty()) {
                ServantState.Phase.AwaitingPickup
            } else {
                ServantState.Phase.Idle
            }
        val state = ServantState(type, phase, tripsUntilPay)
        player.attr[ServantState.ATTR] = state
        return state
    }

    fun setState(player: Player, state: ServantState) {
        player.attr[ServantState.ATTR] = state
        player.servantTypeVarbit = state.type.ordinal + 1
        player.servantPayVarbit = state.tripsUntilPay.coerceIn(0, SERVANT_PAY_MAX)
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
        val held = heldInv(player)
        for ((objId, count) in items) {
            player.invAdd(held, objId, count)
        }
        state.phase = ServantState.Phase.Fetching
        state.returnTick = mapClock + state.type.tripTicks
        setState(player, state)
        despawnServant(player)
        player.softTimer(SERVANT_RETURN_TIMER, state.type.tripTicks)
    }

    companion object {
        const val SERVANT_RETURN_TIMER = "timer.poh_servant_return"

        /** `varbit.poh_servant_pay` is six bits wide. */
        private const val SERVANT_PAY_MAX = 63
    }

    fun hireServant(player: Player, type: ServantType) {
        setState(player, ServantState(type = type))
    }

    fun fireServant(player: Player) {
        despawnServant(player)
        player.attr.remove(ServantState.ATTR)
        player.servantTypeVarbit = 0
        player.servantPayVarbit = 0
    }
}
