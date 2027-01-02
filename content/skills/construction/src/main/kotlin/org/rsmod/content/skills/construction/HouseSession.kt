package org.rsmod.content.skills.construction

import org.rsmod.content.skills.construction.games.PrizeGame
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid

enum class ChallengeMode {
    Guards,
    PlayersAndGuards,
}

class HouseSession(val owner: PlayerUid, val region: Region) {
    val occupants: MutableSet<PlayerUid> = mutableSetOf()

    /** Who won a game in this house and has not drawn the prize yet. */
    val prizeWinners: MutableSet<PlayerUid> = mutableSetOf()

    /** The game the host offers the prize for. */
    var prizeGame: PrizeGame? = null

    var challenge: ChallengeMode? = null

    val guards: MutableMap<NpcUid, LocInfo> = mutableMapOf()

    val undecidedCages: MutableSet<CoordGrid> = mutableSetOf()

    /** When each dungeon door was last moved by hand, by the tile of its first leaf. */
    val doorSwings: MutableMap<CoordGrid, Int> = mutableMapOf()

    /** When the host can put coins into the prize chest again. */
    var nextPrizeDeposit: Int = 0
}

/**
 * Who is in which house. Everything is kept by [PlayerUid], because the slot of a player who logs
 * out goes to the next one who logs in.
 */
internal class HouseSessions(private val release: (Region) -> Unit) {
    private val byOwner = HashMap<PlayerUid, HouseSession>()
    private val byOccupant = HashMap<PlayerUid, HouseSession>()

    val leaveListeners = mutableListOf<(Player) -> Unit>()
    val closeListeners = mutableListOf<(HouseSession) -> Unit>()

    fun of(player: Player): HouseSession? = byOccupant[player.uid]

    fun hostedBy(owner: Player): HouseSession? = byOwner[owner.uid]

    /** Opens a new house for [owner], in place of the one they had open. */
    fun open(owner: Player, region: Region): HouseSession {
        hostedBy(owner)?.let { old ->
            old.occupants.forEach(byOccupant::remove)
            close(old)
        }
        val session = HouseSession(owner.uid, region)
        byOwner[owner.uid] = session
        join(session, owner)
        return session
    }

    fun join(session: HouseSession, player: Player) {
        if (of(player) !== session) leave(player)
        session.occupants += player.uid
        byOccupant[player.uid] = session
    }

    fun leave(player: Player) {
        val session = of(player) ?: return
        leaveListeners.forEach { it(player) }
        byOccupant.remove(player.uid)
        session.occupants -= player.uid
        if (session.occupants.isEmpty()) close(session)
    }

    /** Takes [owner] out and gives up their house. Returns it if guests are still inside. */
    fun endHosting(owner: Player): HouseSession? {
        leave(owner)
        return byOwner.remove(owner.uid)
    }

    private fun close(session: HouseSession) {
        byOwner.remove(session.owner, session)
        closeListeners.forEach { it(session) }
        release(session.region)
    }
}
