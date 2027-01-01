package org.rsmod.content.minigames.stealingvaluables

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.table.StealingValuablesHouseRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

enum class HousePhase {
    Occupied,
    Vacant,
    OwnerReturning,
}

/** One house at a time stands empty: its owner locks up, takes a stroll and comes back. */
@Singleton
class HouseCycle
@Inject
constructor(
    private val houses: Houses,
    private val npcs: NpcList,
    private val players: PlayerList,
    private val locRepo: LocRepository,
    private val routes: RouteFactory,
    private val collision: CollisionFlagMap,
    private val worldQueues: WorldQueueList,
    private val random: GameRandom,
) {
    lateinit var house: StealingValuablesHouseRow
        private set

    var phase = HousePhase.Occupied
        private set

    fun start(first: StealingValuablesHouseRow = random.pick(houses.all)) {
        house = first
        phase = HousePhase.Occupied
        houses.all.forEach { placeDoor(it, OPEN_DOOR, it.doorOpenAngle) }
        after(DEPARTURE_DELAY) { depart() }
    }

    // UNVERIFIED: how close the owner has to be.
    fun isOwnerNear(): Boolean = find(house.ownerGameval)?.isWithin(DOORSTEP_RANGE) == true

    private fun depart() {
        val owner = find(house.ownerGameval)
        if (owner == null) {
            after(DEPARTURE_DELAY) { depart() }
            return
        }
        owner.noneMode()
        owner.say(house.farewell)
        after(1) {
            owner.travel(house.outside, onStep = { say(house.farewell) }) { lockUp() }
        }
    }

    private fun Npc.lockUp() {
        faceSquare(house.door)
        anim(TURN_KEY)
        placeDoor(house, LOCKED_DOOR, house.doorLockedAngle)
        phase = HousePhase.Vacant
        for (player in players) {
            if (houses.isInside(house, player.coords)) {
                player.strongQueue(ESCORT_QUEUE, 1, house.outside)
            }
        }
        after(3) { travel(house.stroll) { stroll() } }
        after(STROLL_TICKS) { comeHome() }
    }

    private fun Npc.stroll() {
        spawnCoords = house.stroll
        defaultMode()
        after(random.of(PONDER_TICKS)) { ponder() }
    }

    private fun Npc.ponder() {
        val strolling = phase == HousePhase.Vacant && spawnCoords == house.stroll
        if (!strolling || mode != defaultMode) return
        anim("seq.emote_think")
        after(random.of(PONDER_TICKS)) { ponder() }
    }

    private fun Npc.comeHome() {
        noneMode()
        travel(house.outside, onStep = { if (isWithin(WHISTLE_RANGE)) warnBurglars() }) {
            warnBurglars()
            unlock()
        }
    }

    private fun warnBurglars() {
        if (phase == HousePhase.OwnerReturning) return
        phase = HousePhase.OwnerReturning
        find(house.lookoutGameval)?.say("*Whistle*")
        for (burglar in burglars(house)) {
            burglar.mes(OWNER_SPOTTED)
            burglar.soundSynth("synth.whistle")
        }
    }

    private fun Npc.unlock() {
        faceSquare(house.door)
        anim("seq.human_grind")
        say("Now where did I put my keys...")
        after(5) {
            anim(TURN_KEY)
            say("Ah, there they are!")
        }
        after(10) { openUp() }
    }

    private fun Npc.openUp() {
        val home = house
        placeDoor(home, OPEN_DOOR, home.doorOpenAngle)
        house = random.pick(houses.all.filter { it.number != home.number })
        phase = HousePhase.Occupied
        after(1) { telejump(collision, home.hallway) }
        after(2) { walk(home.home) }
        after(3) { lookAround(home) }
        after(DEPARTURE_DELAY) { depart() }
    }

    private fun Npc.lookAround(home: StealingValuablesHouseRow) {
        spawnCoords = home.home
        if (burglars(home).isEmpty()) {
            after(1) {
                anim("seq.emote_think")
                say(random.pick(SUSPICIONS))
                defaultMode()
            }
            return
        }
        say(random.pick(SURPRISES))
        after(3) {
            anim("seq.emote_angry")
            say(random.pick(CALLS_FOR_HELP))
            burglars(home).forEach { it.strongQueue(CAUGHT_QUEUE, 1, home.outside) }
            defaultMode()
        }
    }

    private fun burglars(house: StealingValuablesHouseRow): List<Player> =
        players.filter { it.brokeIn && houses.isInside(house, it.coords) }

    private fun placeDoor(house: StealingValuablesHouseRow, door: String, angle: Int) {
        // The door of the map comes back with its collision when the one in front of it goes.
        repeat(2) {
            val old = locRepo.findExact(house.door, LocShape.WallStraight) ?: return@repeat
            locRepo.del(old, Int.MAX_VALUE)
        }
        locRepo.add(house.door, door, Int.MAX_VALUE, LocAngle[angle], LocShape.WallStraight)
    }

    private fun Npc.travel(
        dest: CoordGrid,
        onStep: Npc.() -> Unit = {},
        onArrival: Npc.() -> Unit,
    ) {
        walk(routes.create(avatar, dest).map { CoordGrid(it.x, it.z, it.level) })
        follow(dest, MAX_TRAVEL_TICKS, onStep, onArrival)
    }

    private fun Npc.follow(
        dest: CoordGrid,
        ticks: Int,
        onStep: Npc.() -> Unit,
        onArrival: Npc.() -> Unit,
    ) {
        after(1) {
            when {
                coords == dest -> onArrival()
                ticks == 0 -> {
                    telejump(collision, dest)
                    onArrival()
                }
                else -> {
                    onStep()
                    follow(dest, ticks - 1, onStep, onArrival)
                }
            }
        }
    }

    private fun Npc.isWithin(range: Int): Boolean =
        coords.chebyshevDistance(house.outside) <= range

    private fun find(npc: String): Npc? = npcs.firstOrNull { it.type.gameval == npc }

    private fun after(ticks: Int, action: () -> Unit) = worldQueues.add(ticks, action)

    companion object {
        const val ESCORT_QUEUE = "queue.stealing_valuables_escort"
        const val CAUGHT_QUEUE = "queue.stealing_valuables_caught"
        const val LOCKED_DOOR = "loc.varlamore_thieving_house_door_locked"
        const val OPEN_DOOR = "loc.varlamore_thieving_house_door_open"
        const val TURN_KEY = "seq.human_picklock_cagedoor_alt"

        const val DEPARTURE_DELAY = 9
        const val STROLL_TICKS = 280
        const val MAX_TRAVEL_TICKS = 40
        const val DOORSTEP_RANGE = 4
        const val WHISTLE_RANGE = 5
        val PONDER_TICKS = 10..35

        const val OWNER_SPOTTED =
            "<col=ff289d>You hear someone outside spot the homeowner coming back!"
        val SUSPICIONS =
            listOf(
                "It smells funny in here...",
                "There's mud all over the floor!",
                "Something isn't right here...",
            )
        val SURPRISES = listOf("How did you get in here?", "What are you doing here?")
        val CALLS_FOR_HELP = listOf("Guards! Guards!", "Help! Thieves!")
    }
}
