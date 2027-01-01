package org.rsmod.content.skills.construction.games

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import kotlin.random.Random
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.HouseSession
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.rooms.PohLocResolver
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

class TreasureHunt
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val npcRepo: NpcRepository,
    private val prizeChest: PrizeChest,
    private val playerList: PlayerList,
    private val collision: CollisionFlagMap,
    private val locRepo: LocRepository,
) : PluginScript() {

    private class Round(
        val session: HouseSession,
        val houseCoords: CoordGrid,
        val fairyCoords: CoordGrid,
        val participants: MutableMap<PlayerUid, Int> = mutableMapOf(),
        var fairy: Npc? = null,
    )

    private val rounds = HashMap<HouseSession, Round>()

    override fun ScriptContext.startup() {
        for (locName in CHEST_LOCS) {
            val id = PohLocResolver.requireLocId(locName, op = 1, action = "Activate fairy house")
            onProtectedEvent<LocEvents.Op1>(id) { startHunt(it.loc.coords) }
        }
        onOpHeld1(STONE) { searchStone() }
        onOpNpc1(FAIRY) { findFairy(it.npc) }
        onPlayerLogout { leaveCleanup(player) }
        onPlayerLogin { stripStone(player) }
        pohInstance.addLeaveListener { leaveCleanup(it) }
        pohInstance.addCloseListener { rounds[it]?.let(::endRound) }
    }

    private fun leaveCleanup(player: Player) {
        rounds.values.toList().forEach { dropParticipant(it, player) }
        stripStone(player)
    }

    private fun stripStone(player: Player) {
        val held = player.inv.count(STONE)
        if (held > 0) player.invDel(player.inv, STONE, held)
    }

    private suspend fun ProtectedAccess.startHunt(houseCoords: CoordGrid) {
        val session = pohInstance.sessionOf(player)
        if (session == null) {
            mes("You can only play treasure hunt inside a house.")
            return
        }
        if (player.uid != session.owner) {
            mes("Only the house owner can start the treasure hunt.")
            return
        }
        if (rounds[session] != null) {
            mes("A treasure hunt is already in progress.")
            return
        }
        val fairyCoords = randomWalkableTile(session.region, player.coords)
        val round = Round(session, houseCoords, fairyCoords)
        for (uid in session.occupants) {
            val target = uid.resolve(playerList) ?: continue
            target.invAdd(target.inv, STONE, 1)
            round.participants[uid] = -1
            if (uid != player.uid) {
                target.mes(
                    "A treasure fairy has hidden somewhere in the house! Use your stone to find her."
                )
            }
        }
        rounds[session] = round
        swapHouseLoc(houseCoords, FAIRY_HOUSE_OPEN)
        mes("A treasure fairy has hidden somewhere in the house! Use your stone to find her.")
        with(prizeChest) { offerPrize(PrizeGame.TreasureHunt) }
    }

    private fun ProtectedAccess.searchStone() {
        val round = pohInstance.sessionOf(player)?.let(rounds::get)
        if (round == null || player.uid !in round.participants) {
            mes("Nothing interesting happens.")
            return
        }
        val dist = player.coords.chebyshevDistance(round.fairyCoords)
        val last = round.participants[player.uid] ?: -1
        if (dist <= REVEAL_RANGE && round.fairy == null) {
            spawnFairy(round)
            mes("The treasure fairy appears right beside you!")
        }
        mes(stoneFeedback(dist, last))
        round.participants[player.uid] = dist
    }

    private fun ProtectedAccess.findFairy(npc: Npc) {
        val round = rounds.values.firstOrNull { it.fairy === npc } ?: return
        mes("You catch the treasure fairy! She rewards you for finding her.")
        prizeChest.award(player, PrizeGame.TreasureHunt)
        endRound(round)
    }

    private fun spawnFairy(round: Round) {
        val npcId = RSCM.getRSCM(FAIRY)
        val npcType = ServerCacheManager.getNpc(npcId) ?: return
        val npc = Npc(npcType, round.fairyCoords)
        npcRepo.add(npc, duration = Int.MAX_VALUE)
        npc.respawns = false
        npc.mode = NpcMode.None
        round.fairy = npc
    }

    private fun endRound(round: Round) {
        prizeChest.endOffer(round.session, PrizeGame.TreasureHunt)
        round.fairy?.let { npcRepo.del(it, duration = Int.MAX_VALUE) }
        round.fairy = null
        for (uid in round.participants.keys) {
            uid.resolve(playerList)?.let(::stripStone)
        }
        swapHouseLoc(round.houseCoords, FAIRY_HOUSE_CLOSED)
        rounds.remove(round.session)
    }

    private fun swapHouseLoc(coords: CoordGrid, targetLocName: String) {
        val closedId = RSCM.getRSCM(FAIRY_HOUSE_CLOSED)
        val openId = RSCM.getRSCM(FAIRY_HOUSE_OPEN)
        val existing =
            locRepo.findAll(coords).firstOrNull { it.id == closedId || it.id == openId } ?: return
        locRepo.del(existing, Int.MAX_VALUE)
        locRepo.add(coords, targetLocName, Int.MAX_VALUE, existing.angle, existing.shape)
    }

    private fun dropParticipant(round: Round, player: Player) {
        if (round.participants.remove(player.uid) == null) return
        stripStone(player)
        if (round.participants.isEmpty()) {
            endRound(round)
        }
    }

    private fun randomWalkableTile(region: Region, fallback: CoordGrid): CoordGrid {
        val walkable = ArrayList<CoordGrid>()
        for (x in region.southWest.x until region.northEast.x) {
            for (z in region.southWest.z until region.northEast.z) {
                if ((collision[x, z, 0] and CollisionFlag.BLOCK_WALK) == 0) {
                    walkable.add(CoordGrid(x, z, 0))
                }
            }
        }
        if (walkable.isEmpty()) return fallback
        val far = walkable.filter { it.chebyshevDistance(fallback) > HOT_RANGE }
        val pool = far.ifEmpty { walkable }
        return pool[Random.nextInt(pool.size)]
    }

    private fun stoneFeedback(dist: Int, last: Int): String =
        when {
            dist <= HOT_RANGE -> "The stone is hot! The treasure fairy is very close."
            last < 0 -> "You sense the fairy's presence somewhere in the house..."
            dist < last -> "The stone grows warmer."
            dist > last -> "The stone grows colder."
            else -> "The stone's warmth doesn't change."
        }

    private companion object {
        const val STONE = "obj.poh_treasure_hunt_stone"
        const val FAIRY = "npc.poh_treasure_hunt_fairy"
        const val HOT_RANGE = 3
        const val REVEAL_RANGE = 1
        const val FAIRY_HOUSE_CLOSED = "loc.poh_fairy_house"
        const val FAIRY_HOUSE_OPEN = "loc.poh_fairy_house_open"
        val CHEST_LOCS = listOf(FAIRY_HOUSE_CLOSED, FAIRY_HOUSE_OPEN)
    }
}
