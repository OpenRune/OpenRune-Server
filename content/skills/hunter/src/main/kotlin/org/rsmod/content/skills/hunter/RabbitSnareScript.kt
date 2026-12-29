package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import kotlin.math.abs
import kotlin.math.max
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.table.hunter.HunterRabbitSnareRow
import org.rsmod.api.utils.skills.SkillingSuccessRate
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class RabbitSnareScript
@Inject
constructor(
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val random: GameRandom,
    private val traps: HunterTrapScript,
) : PluginScript() {
    private val holeId: Int = HOLE.asRSCM(RSCMType.LOC)
    private val emptyHoleId: Int = EMPTY_HOLE.asRSCM(RSCMType.LOC)

    override fun ScriptContext.startup() {
        onOpLoc1(HOLE) { flush(it.loc) }
    }

    private suspend fun ProtectedAccess.flush(hole: BoundLocInfo) {
        if (stat(HUNTER) < LEVEL) {
            mes("You need a Hunter level of at least $LEVEL to catch rabbits.")
            return
        }
        if (FERRET !in inv) {
            mes("I'm too big to get in there to scare the rabbits out myself.")
            return
        }
        if (!QuestRequirements.hasReached(player, EAGLES_PEAK, HunterTrapScript.EAGLES_PEAK_PROGRESS, EAGLES_PEAK_COMPLETE)) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need to have completed Eagles' Peak to hunt rabbits.")
            return
        }
        faceSquare(hole.coords)
        anim(FLUSH_SEQ)
        delay(FLUSH_TICKS)
        val holes = holesNear(hole.coords)
        // UNVERIFIED: a rabbit flees into an empty hole but never leaves one (guess)
        val exit = holes.filter { it.id == holeId }.randomOrNull() ?: return
        val start = exit.coords
        val destination = holes.map { it.coords }.filter { it != start }.randomOrNull() ?: return
        locRepo.add(start, EMPTY_HOLE, EMPTY_TICKS, exit.angle, exit.shape)
        // UNVERIFIED: the rabbit runs in a straight line between the holes (guess)
        val path = line(start, destination)
        val kind = traps.kinds().firstOrNull { it.item == SNARE }
        val snare =
            path.firstNotNullOfOrNull { tile ->
                traps.trapAt(tile)?.takeIf { it.owner == player.uid && it.kind === kind && it.state == HunterTrapScript.TrapState.Set }
            }
        val end = snare?.coords ?: destination
        val travelCycles = TRAVEL_STEP * distance(start, end)
        worldRepo.projAnim(
            ProjAnim(TRAVEL_SPOTANIM.asRSCM(RSCMType.SPOTANIM), 0, 0, 0, travelCycles, 0, 0, 0, 0, start, end)
        )
        val keep = random.of(256) < (SkillingSuccessRate.successRate(FERRET_LOW, FERRET_HIGH, stat(HUNTER).coerceIn(1, 99), 99) * 256).toInt()
        // UNVERIFIED: the wording (guess)
        if (!keep && invDel(inv, FERRET).success) mes("Your ferret runs away.", ChatType.Spam)
        if (snare == null || kind == null) return
        delay((travelCycles + 29) / 30)
        val creature = kind.creatures.firstOrNull() ?: return
        // UNVERIFIED: which of its two locs shows the catch, and that it makes no sound (guess)
        val mirrored = end.x < start.x || end.z < start.z
        if (!traps.catchWithoutLure(snare, creature, creature.trappingLocs[if (mirrored) 1 else 0])) return
        // UNVERIFIED: which of the three capture animations plays (guess: any)
        worldRepo.locAnim(snare.loc, CAPTURE_SEQS[random.of(CAPTURE_SEQS.size)])
    }

    private fun holesNear(from: CoordGrid): List<LocInfo> {
        val zone = ZoneKey.from(from)
        return (-HOLE_ZONES..HOLE_ZONES)
            .flatMap { dx -> (-HOLE_ZONES..HOLE_ZONES).map { dz -> ZoneKey(zone.x + dx, zone.z + dz, zone.level) } }
            .flatMap { locRepo.findAll(it) }
            .filter { (it.id == holeId || it.id == emptyHoleId) && distance(it.coords, from) <= HOLE_RANGE }
    }

    private fun line(from: CoordGrid, to: CoordGrid): List<CoordGrid> {
        val steps = distance(from, to)
        if (steps == 0) return emptyList()
        return (1 until steps).map { i ->
            CoordGrid(
                from.x + Math.round((to.x - from.x) * i / steps.toDouble()).toInt(),
                from.z + Math.round((to.z - from.z) * i / steps.toDouble()).toInt(),
                from.level,
            )
        }
    }

    private fun distance(a: CoordGrid, b: CoordGrid): Int = max(abs(a.x - b.x), abs(a.z - b.z))

    private fun <T> List<T>.randomOrNull(): T? = if (isEmpty()) null else this[random.of(size)]

    private companion object {
        const val HUNTER = "stat.hunter"
        const val HOLE = "loc.hunting_rabbit_launcher1"
        const val EMPTY_HOLE = "loc.hunting_rabbit_launcher_empty"
        const val FERRET = "obj.hunting_ferret"
        const val SNARE = "obj.hunting_snare"
        const val EAGLES_PEAK = "quest_eaglespeak"
        const val EAGLES_PEAK_COMPLETE = 40

        // UNVERIFIED: the animation of a flush (guess)
        const val FLUSH_SEQ = "seq.human_pickupfloor"
        const val TRAVEL_SPOTANIM = "spotanim.hunting_rabbit_travel"
        val CAPTURE_SEQS =
            listOf(
                "seq.hunting_snare_capture_rabbit0",
                "seq.hunting_snare_capture_rabbit1",
                "seq.hunting_snare_capture_rabbit2",
            )
        private val RULES = HunterRabbitSnareRow.getRow("dbrow.hunter_rabbit_snare")
        val LEVEL: Int get() = RULES.level

        // UNVERIFIED: the ticks before the rabbit runs (guess)
        const val FLUSH_TICKS = 1
        val EMPTY_TICKS: Int get() = RULES.emptyTicks

        // UNVERIFIED: how near the holes are (guess)
        const val HOLE_RANGE = 12
        const val HOLE_ZONES = 2

        // UNVERIFIED: how fast the rabbit runs (guess)
        const val TRAVEL_STEP = 15
        val FERRET_LOW: Int get() = RULES.ferretLow
        val FERRET_HIGH: Int get() = RULES.ferretHigh
    }
}
