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
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/** A crewmate aboard: their crew slot, their ship NPC and the job they hold there. */
public class CrewMember(public var slot: Int, public val crew: Crewmate, public val npc: Npc, public var position: Int)

/**
 * as many as the boat holds, onto the boarding tile as their ship NPCs, and lists them on the
 * sidepanel. Idle crewmates walk the deck and say a line now and then. Leaving takes them off;
 * disembarking at a dock leaves the first slot's crewmate waiting on the docks while the player
 * is ashore. A crewmate cleared from the crew at sea leaves the deck when crew management closes,
 * and one put in a sailing slot there comes aboard.
 */
@Singleton
public class CrewDeck @Inject constructor(private val npcRepo: NpcRepository, public val boats: SailingBoats) {
    /** Crewmates taken off the crew at sea, still on deck until crew management closes. */
    private val leaving = HashMap<Boat, MutableList<CrewMember>>()

    /** The first slot's crewmate waiting on the docks for each player ashore. */
    private val docked = HashMap<Player, Npc>()

    public var random: Random = Random

    /** The crewmate waiting on the docks for [player], if one is. */
    public fun dockedCrew(player: Player): Npc? = docked[player]

    /** The ids of the crew aboard the boat [player] owns and stands on, this trip. */
    public fun aboardIds(player: Player): Set<Int> = ownBoatAboard(player)?.crewSailed ?: emptySet()

    public fun boarded(player: Player, boat: Boat) {
        val capacity = Crew.capacity(boat.type)
        if (Crew.members(player).size > capacity) {
            player.spam(Crew.TOO_MANY)
        }
        player.setVarbit(Crew.VARBIT_ON_DOCK, 0)
        undock(player)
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
        player.setVarbit(Crew.VARBIT_ON_DOCK, waiting)
        undock(player)
        if (waiting != 0) {
            dock(player)
        }
        Crew.refreshVisibility(player)
    }

    public fun logout(player: Player) {
        undock(player)
    }

    /** The dock form stands where the player came ashore; its varbit shows them their crewmate. */
    private fun dock(player: Player) {
        val type = ServerCacheManager.getNpc(Crew.NPC_ON_DOCK.asRSCM(RSCMType.NPC)) ?: return
        val npc = Npc(type, player.coords)
        npc.mode = NpcMode.None
        npcRepo.add(npc, Int.MAX_VALUE)
        docked[player] = npc
    }

    private fun undock(player: Player) {
        docked.remove(player)?.let(::remove)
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

    private companion object {
        /** An idle crewmate steps somewhere new about once in 8 ticks. */
        const val WANDER_ONE_IN = 8
        const val WANDER_RANGE = 3

        /** Idle chatter: about a line every 220 ticks. */
        const val CHATTER_ONE_IN = 220
    }
}
