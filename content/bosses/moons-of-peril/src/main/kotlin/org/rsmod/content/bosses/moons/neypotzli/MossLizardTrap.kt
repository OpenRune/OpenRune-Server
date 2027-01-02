package org.rsmod.content.bosses.moons.neypotzli

import dev.openrune.types.MoveRestrict
import jakarta.inject.Inject
import java.util.Collections
import java.util.IdentityHashMap
import kotlin.math.abs
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.bosses.moons.MoonsFights.Companion.set
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocShape
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The rope traps in the Earthbound Cavern. A rope strung between two neighbouring rocks sets one of
 * three traps. Rustling a bush sends out up to three moss lizards, each past a trap of its own, and
 * those whose trap is not set get away. Each trap is a multiloc on the player's own varbit, so a set
 * trap is only ever seen by the player who set it.
 */
class MossLizardTrap
@Inject
constructor(
    private val hooks: Set<@JvmSuppressWildcards NeypotzliHook>,
    private val npcRepo: NpcRepository,
    private val objRepo: ObjRepository,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val worldQueues: WorldQueueList,
) : PluginScript() {
    private val springing: MutableSet<Player> = Collections.newSetFromMap(IdentityHashMap())

    override fun ScriptContext.startup() {
        onOpLoc1("loc.pmoon_lizard_rock") { tieRope(it.loc.coords) }
        onOpLoc1("loc.pmoon_lizard_bush") { rustle(it.loc.coords) }
        onPlayerLogin {
            for (varbit in TRAP_VARBITS) {
                if (player.vars[varbit] != 0) player.set(varbit, 0)
            }
        }
        onPlayerLogout { springing -= player }
    }

    private suspend fun ProtectedAccess.tieRope(rock: CoordGrid) {
        val site = SITES.firstOrNull { rock in it.rocks } ?: return
        if (!mayTrap()) return
        if (inv.count("obj.rope") == 0) {
            mes("You need some rope to set a trap here.")
            return
        }
        if (TRAP_VARBITS.all { vars[it] != 0 }) {
            mes("You already have a trap set up.")
            return
        }
        anim(HANDLE_SEQ)
        val rocks = SITES.flatMap { it.rocks }
        val previous = rocks.getOrNull(vars[FIRST_ROCK] - 1)
        player.set(FIRST_ROCK, rocks.indexOf(rock) + 1)
        val trap = site.trapBetween(previous, rock)
        if (trap != null && vars[TRAP_VARBITS[trap]] == 0) {
            player.set(TRAP_VARBITS[trap], TRAP_SET)
            soundSynth("synth.varlamore_pm_lizard_trap_place_01")
            mes("You finish setting up the trap.")
        }
        soundSynth("synth.bane_attach_rope")
        mes("You set up the first half of the trap.")
    }

    private suspend fun ProtectedAccess.rustle(bush: CoordGrid) {
        val site = SITES.firstOrNull { bush in it.bushes } ?: return
        if (!mayTrap() || player in springing) return
        if (TRAP_VARBITS.none { vars[it] == TRAP_SET }) {
            mes("You should set up a trap before you scare the lizards out.")
            return
        }
        springing += player
        anim(HANDLE_SEQ)
        soundSynth("synth.varlamore_pm_rustle_bush_01")
        val pack = 1 + (1 until TRAP_VARBITS.size).takeWhile { player.rollsExtra(random, "stat.hunter") }.size
        if (pack == 2) mes("Your hunting knowledge allows you to spook another lizard!")
        if (pack > 2) mes("Your hunting knowledge allows you to spook more lizards!")

        val hunter = player
        val traps = TRAP_VARBITS.indices.toMutableList()
        repeat(pack) { nth ->
            val trap = traps.removeAt(random.of(traps.size))
            val run = LizardRun(bush, site.traps[trap], site.exitFrom(bush))
            worldQueues.add(SPOOK_DELAY + nth) { release(hunter, trap, run) }
        }
        worldQueues.add(SPOOK_DELAY + pack + LONGEST_RUN) { springing -= hunter }
    }

    private suspend fun ProtectedAccess.mayTrap(): Boolean {
        if (!neypotzliOpen(hooks)) return false
        if (statBase("stat.hunter") < HUNTER_LEVEL) {
            mes("You need a Hunter level of $HUNTER_LEVEL to trap moss lizards.")
            return false
        }
        return true
    }

    private fun release(hunter: Player, trap: Int, run: LizardRun) {
        val lizard = Npc("npc.moss_lizard", run.bush)
        npcRepo.add(lizard, LIZARD_LIFESPAN)
        lizard.noneMode()
        lizard.defaultMoveSpeed = MoveSpeed.Run
        hunter.soundSynth("synth.lizard_hit")
        worldQueues.add(1) { lizard.walk(run.toTrap, MoveRestrict.NoClip) }
        worldQueues.add(run.ticksToTrap + 1) {
            if (hunter in springing && hunter.vars[TRAP_VARBITS[trap]] == TRAP_SET) {
                worldRepo.soundArea(run.exit, "synth.varlamore_pm_lizard_trap_close_01", radius = SOUND_RADIUS)
                worldQueues.add(SPRING_DELAY) { spring(hunter, trap, run, lizard) }
            } else {
                lizard.walk(run.toExit, MoveRestrict.NoClip)
                worldQueues.add(run.ticksToExit) { remove(lizard) }
            }
        }
    }

    private fun spring(hunter: Player, trap: Int, run: LizardRun, lizard: Npc) {
        lizard.anim("seq.moss_lizard_trapped")
        worldRepo.soundArea(run.exit, "synth.lizard_death", radius = SOUND_RADIUS)
        locRepo.findExact(run.trap, LocShape.CentrepieceStraight)?.let {
            worldRepo.locAnim(it, "seq.pmoon_lizard_trap_trigger")
        }
        if (hunter in springing) hunter.set(TRAP_VARBITS[trap], TRAP_SPRUNG)
        worldQueues.add(1) {
            remove(lizard)
            if (hunter !in springing) return@add
            hunter.set(TRAP_VARBITS[trap], 0)
            objRepo.add("obj.raw_lizard", run.trap, CATCH_LIFESPAN, hunter, reveal = CATCH_LIFESPAN)
            TrainingXpSource.note(hunter, "hunter:moss_lizard")
            hunter.statAdvance("stat.hunter", neypotzliXp(hunter.statBase("stat.hunter"), CATCH_XP))
        }
    }

    private fun remove(lizard: Npc) {
        if (lizard.isSlotAssigned) npcRepo.del(lizard, Int.MAX_VALUE)
    }

    /** The way a lizard takes from [bush] over [trap] to [exit], in front of the opposite bush. */
    internal class LizardRun(val bush: CoordGrid, val trap: CoordGrid, val exit: CoordGrid) {
        private val dz = if (exit.z > bush.z) 1 else -1
        private val centre = trap.x == bush.x

        val toTrap =
            listOf(bush.translateZ(dz), CoordGrid(trap.x, bush.z + APPROACH * dz), trap).distinct()
        val toExit = listOf(CoordGrid(trap.x, exit.z - APPROACH_EXIT * dz), exit).filter { it != trap }
        val ticksToTrap = (abs(trap.z - bush.z) + 1) / 2
        val ticksToExit = (abs(exit.z - trap.z) + 1) / 2 + if (centre) 0 else 1
    }

    private class TrapSite(
        val rocks: List<CoordGrid>,
        val traps: List<CoordGrid>,
        val bushes: List<CoordGrid>,
    ) {
        fun trapBetween(first: CoordGrid?, second: CoordGrid): Int? {
            val from = rocks.indexOf(first)
            val to = rocks.indexOf(second)
            return if (from >= 0 && abs(from - to) == 1) minOf(from, to) else null
        }

        fun exitFrom(bush: CoordGrid): CoordGrid {
            val opposite = bushes.first { it != bush }
            return opposite.translateZ(if (opposite.z > bush.z) -1 else 1)
        }
    }

    private companion object {
        private const val FIRST_ROCK = "varp.pmoon_trap_first_rock"
        private const val TRAP_SET = 1
        private const val TRAP_SPRUNG = 2
        private const val HUNTER_LEVEL = 20
        private const val HANDLE_SEQ = "seq.human_pickuptable_walkmerge"
        private const val SPOOK_DELAY = 2
        private const val SPRING_DELAY = 2
        private const val LONGEST_RUN = 7
        private const val APPROACH = 3
        private const val APPROACH_EXIT = 2
        private const val SOUND_RADIUS = 8
        private const val LIZARD_LIFESPAN = 50
        private const val CATCH_LIFESPAN = 100
        private const val CATCH_XP = 90

        private val TRAP_VARBITS =
            listOf(
                "varbit.pmoon_lizard_trap_set_1",
                "varbit.pmoon_lizard_trap_set_2",
                "varbit.pmoon_lizard_trap_set_3",
            )

        /** Trap `n` hangs between rocks `n` and `n + 1` of its site. */
        private val SITES =
            listOf(
                TrapSite(
                    rocks =
                        listOf(
                            CoordGrid(1377, 9682),
                            CoordGrid(1379, 9680),
                            CoordGrid(1381, 9680),
                            CoordGrid(1383, 9678),
                        ),
                    traps =
                        listOf(CoordGrid(1378, 9681), CoordGrid(1380, 9680), CoordGrid(1382, 9679)),
                    bushes = listOf(CoordGrid(1380, 9676), CoordGrid(1380, 9684)),
                ),
                TrapSite(
                    rocks =
                        listOf(
                            CoordGrid(1388, 9709),
                            CoordGrid(1390, 9707),
                            CoordGrid(1392, 9707),
                            CoordGrid(1394, 9705),
                        ),
                    traps =
                        listOf(CoordGrid(1389, 9708), CoordGrid(1391, 9707), CoordGrid(1393, 9706)),
                    bushes = listOf(CoordGrid(1391, 9703), CoordGrid(1391, 9711)),
                ),
            )
    }
}
