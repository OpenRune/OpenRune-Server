package org.rsmod.content.skills.sailing.crew

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.PlayerBoats
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.SailingPort
import org.rsmod.content.skills.sailing.SailingPorts
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList

/** A crewmate aboard: their crew slot, their ship NPC and the job they hold there. */
public class CrewMember(public var slot: Int, public val crew: Crewmate, public val npc: Npc, public var position: Int)

/**
 * as many as the boat holds, onto the boarding tile as their ship NPCs, and lists them on the
 * sidepanel. Idle crewmates walk the deck and say a line now and then. Leaving takes them off;
 * disembarking at a dock leaves the first slot's crewmate waiting on that dock: the pier's
 * map-spawned dock NPC shows them through [Crew.VARBIT_ON_DOCK] while the player is near it, and
 * no other pier does. A crewmate cleared from the crew at sea leaves the deck when crew management closes,
 * and one put in a sailing slot there comes aboard.
 */
@Singleton
public class CrewDeck
@Inject
constructor(
    private val npcRepo: NpcRepository,
    public val boats: SailingBoats,
    private val players: PlayerList,
) {
    /** Crewmates taken off the crew at sea, still on deck until crew management closes. */
    private val leaving = HashMap<Boat, MutableList<CrewMember>>()

    public var random: Random = Random

    private var dockCycle = 0

    /** The ids of the crew aboard the boat [player] owns and stands on, this trip. */
    public fun aboardIds(player: Player): Set<Int> = ownBoatAboard(player)?.crewSailed ?: emptySet()

    public fun boarded(player: Player, boat: Boat) {
        val capacity = Crew.capacity(boat.type)
        if (Crew.members(player).size > capacity) {
            player.spam(Crew.TOO_MANY)
        }
        setDockWaiting(player, 0, null)
        for ((slot, crew) in Crew.sailing(player, capacity)) {
            boat.crew += spawn(player, boat, slot, crew)
        }
        boat.crewSailed += boat.crew.map { it.crew.id }
        sendSidepanel(player, boat)
        Crew.refreshVisibility(player, boat.crewSailed)
    }

    /** The boat has gone: its crew go with it, the first slot's crewmate to the docks if it was left there. */
    public fun left(player: Player, boat: Boat, disembarked: Boolean) {
        for (member in boat.crew + leaving.remove(boat).orEmpty()) {
            remove(member.npc)
        }
        boat.crew.clear()
        boat.crewSailed.clear()
        clearSidepanel(player)
        val waiting = if (disembarked) Crew.slot(player, 0) else 0
        val port = PlayerBoats.get(player, boat.slot)?.portId?.let(SailingPorts::byPortId)
        setDockWaiting(player, waiting, port)
        Crew.refreshVisibility(player)
    }

    private fun setDockWaiting(player: Player, crew: Int, port: SailingPort?) {
        val packed = if (crew == 0 || port == null) 0 else dockWaiting(crew, port.portId)
        VarPlayerIntMapSetter.set(player, Crew.VARP_DOCK_WAITING, packed)
        showDock(player)
    }

    /** Shows the waiting crewmate on the pier where the boat was left while the player is near it, and on no other. */
    public fun showDock(player: Player) {
        val crew = waitingCrew(player)
        val port = waitingPort(player)
        val near =
            port != null &&
                player.worldEntity == null &&
                port.landing.level == player.coords.level &&
                port.landing.chebyshevDistance(player.coords) <= DOCK_VIEW_RANGE
        val shown = if (near) crew else 0
        if (player.vars[Crew.VARBIT_ON_DOCK] != shown) {
            player.setVarbit(Crew.VARBIT_ON_DOCK, shown)
        }
    }

    /**
     * Crew management changed the crew while the player sails: those no longer in the sailing
     * slots stop and leave the sidepanel at once, and (with [closed]) the deck; those newly in
     * them come aboard on the boarding tile.
     */
    public fun crewChanged(player: Player, closed: Boolean) {
        val boat = ownBoatAboard(player) ?: return
        val sailing = Crew.sailing(player, Crew.capacity(boat.type))
        val staying = ArrayList<CrewMember>()
        for (member in boat.crew) {
            val slot = sailing.firstOrNull { it.second == member.crew }?.first
            if (slot == null) {
                leaving.getOrPut(boat) { ArrayList() } += member
                continue
            }
            if (slot != member.slot) {
                member.slot = slot
                member.position = player.vars[Crew.positionVarbit(slot)]
            }
            staying += member
        }
        boat.crew.clear()
        boat.crew += staying
        if (closed) {
            settle(player, boat, sailing)
        }
        boat.crew.sortBy { it.slot }
        sendSidepanel(player, boat)
        Crew.refreshVisibility(player, boat.crewSailed)
    }

    private fun settle(player: Player, boat: Boat, sailing: List<Pair<Int, Crewmate>>) {
        val left = leaving.remove(boat).orEmpty().toMutableList()
        for ((slot, crew) in sailing) {
            if (boat.crew.any { it.crew == crew }) {
                continue
            }
            // Cleared and assigned again before the interface closed: still on deck, they stay.
            val back = left.firstOrNull { it.crew == crew }
            if (back != null) {
                left -= back
                back.slot = slot
                back.position = player.vars[Crew.positionVarbit(slot)]
                boat.crew += back
            } else {
                boat.crew += spawn(player, boat, slot, crew)
            }
        }
        for (member in left) {
            remove(member.npc)
        }
        boat.crewSailed += boat.crew.map { it.crew.id }
    }

    /** Idle crewmates step somewhere near on deck and say something now and then. */
    public fun tick() {
        if (++dockCycle % DOCK_CHECK_CYCLES == 0) {
            for (player in players) {
                if (player.vars[Crew.VARP_DOCK_WAITING] != 0 || player.vars[Crew.VARBIT_ON_DOCK] != 0) {
                    showDock(player)
                }
            }
        }
        for (boat in boats.all) {
            for (member in boat.crew) {
                if (member.position != Crew.POSITION_IDLE) {
                    continue
                }
                if (random.nextInt(CHATTER_ONE_IN) == 0) {
                    CrewLines.pick(member.crew, CrewLine.Idle, random)?.let(member.npc::say)
                }
                if (member.npc.routeDestination.isNotEmpty() || random.nextInt(WANDER_ONE_IN) != 0) {
                    continue
                }
                val here = member.npc.coords
                val near =
                    boat.type.walkable.map(boat::deck).filter {
                        it != here && max(abs(it.x - here.x), abs(it.z - here.z)) <= WANDER_RANGE
                    }
                if (near.isNotEmpty()) {
                    member.npc.walk(near[random.nextInt(near.size)])
                }
            }
        }
    }

    private fun spawn(player: Player, boat: Boat, slot: Int, crew: Crewmate): CrewMember {
        val type = checkNotNull(ServerCacheManager.getNpc(crew.shipNpc.asRSCM(RSCMType.NPC)))
        val npc = Npc(type, boat.deck(boat.type.boardingTile))
        npc.mode = NpcMode.None
        npcRepo.add(npc, Int.MAX_VALUE)
        return CrewMember(slot, crew, npc, player.vars[Crew.positionVarbit(slot)])
    }

    private fun remove(npc: Npc) {
        if (npc.isSlotAssigned) {
            npcRepo.del(npc, Int.MAX_VALUE)
        }
    }

    private fun sendSidepanel(player: Player, boat: Boat) {
        for (slot in 0 until Crew.MAX_SLOTS) {
            val member = boat.crew.firstOrNull { it.slot == slot }
            player.setVarbit(Crew.sidepanelVarbit(slot), member?.crew?.id ?: 0)
            player.setVarbit(Crew.sidepanelPositionVarbit(slot), member?.position ?: 0)
        }
    }

    private fun clearSidepanel(player: Player) {
        for (slot in 0 until Crew.MAX_SLOTS) {
            player.setVarbit(Crew.sidepanelVarbit(slot), 0)
            player.setVarbit(Crew.sidepanelPositionVarbit(slot), 0)
        }
    }

    private fun ownBoatAboard(player: Player): Boat? =
        boats.boatAboard(player)?.takeIf { it.owner === player && !it.inShipyard }

    public companion object {
        /** An idle crewmate steps somewhere new about once in 8 ticks. */
        private const val WANDER_ONE_IN = 8
        private const val WANDER_RANGE = 3

        /** Idle chatter: about a line every 220 ticks. */
        private const val CHATTER_ONE_IN = 220

        private const val DOCK_CHECK_CYCLES = 2
        private const val DOCK_VIEW_RANGE = 15
        private const val PORT_SHIFT = 8
        private const val CREW_MASK = (1 shl PORT_SHIFT) - 1

        internal fun dockWaiting(crew: Int, portId: Int): Int = (portId shl PORT_SHIFT) or crew

        /** The port where the crewmate waits with the boat, or null. */
        public fun waitingPort(player: Player): SailingPort? =
            SailingPorts.byPortId(player.vars[Crew.VARP_DOCK_WAITING] shr PORT_SHIFT).takeIf { waitingCrew(player) != 0 }

        /** The crewmate waiting with the boat left at a dock, or 0. */
        public fun waitingCrew(player: Player): Int = player.vars[Crew.VARP_DOCK_WAITING] and CREW_MASK
    }
}
