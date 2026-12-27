package org.rsmod.content.minigames.shadesofmortton

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.craftingLvl
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onGameStartup
import org.rsmod.api.script.onNpcKilled
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onPlayerTimer
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.repairStart by intVarp("varp.temple_repair_start")

class TempleWalls
@Inject
constructor(
    private val temple: FlamtaerTemple,
    private val forms: ShadeForms,
    private val locs: LocRepository,
    private val random: GameRandom,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onGameStartup { raiseWalls() }
        for (wall in listOf(WALL, CORNER)) {
            onOpLoc1(wall) { startRepairs(it.loc) }
            onOpLoc3(wall) { keepRepairing(it.loc) }
        }
        onPlayerTimer(FlamtaerTemple.TIMER) { temple.beat(player) }
        onNpcKilled {
            if (isHero && forms.isShade(npc) && temple.isWorking(player)) {
                temple.addSanctity(player, KILL_SANCTITY)
            }
        }
    }

    private fun raiseWalls() {
        for ((rubble, wall, places) in WALLS) {
            val rubbleType = locType(rubble)
            val wallType = locType(wall)
            for (coords in places) {
                val loc = locs.findExact(coords, rubbleType) ?: continue
                locs.change(loc, wallType, Int.MAX_VALUE)
            }
        }
    }

    private fun ProtectedAccess.startRepairs(wall: BoundLocInfo) {
        if (!canRepair()) {
            // UNVERIFIED: the wiki has the requirements, but no recording shows how they are refused.
            mes(constants.dm_default)
            return
        }
        temple.join(player)
        player.repairStart = mapClock
        anim("seq.human_pickuptable")
        opLoc3(wall)
    }

    private fun ProtectedAccess.keepRepairing(wall: BoundLocInfo) {
        val elapsed = mapClock - player.repairStart
        if (elapsed > LAST_REPAIR_TICK + 1) {
            resetAnim()
            return
        }
        anim("seq.human_pickuptable")
        val repairs = elapsed % REPAIR_TICKS == FIRST_REPAIR_TICK && elapsed <= LAST_REPAIR_TICK
        if (repairs && !repair()) {
            resetAnim()
            return
        }
        opLoc3(wall)
    }

    private fun ProtectedAccess.canRepair(): Boolean =
        player.craftingLvl >= REPAIR_LEVEL &&
            HAMMERS.any { it in inv || it in worn } &&
            (player.templeResources > 0 || hasMaterials())

    /** Returns false once there is nothing left to build with. */
    private fun ProtectedAccess.repair(): Boolean {
        // UNVERIFIED: 84 recorded tries failed 17 times, all of them with the Flamtaer hammer.
        if (random.of(maxExclusive = FAIL_CHANCE) == 0) {
            return player.templeResources > 0 || hasMaterials()
        }
        if (player.templeResources <= MAX_RESOURCES - SET_RESOURCES && useMaterials()) {
            player.templeResources += SET_RESOURCES
        }
        val level = player.craftingLvl + if (FLAMTAER_HAMMER in inv) FLAMTAER_HAMMER_BOOST else 0
        val cost =
            random.of(0, level / 2).coerceAtLeast(MIN_COST).coerceAtMost(player.templeResources)
        player.templeResources -= cost
        temple.addSanctity(player, cost * SANCTITY_PER_RESOURCE)
        statAdvance("stat.crafting", cost / 2.0)
        return player.templeResources > 0 || hasMaterials()
    }

    private fun ProtectedAccess.hasMaterials(): Boolean =
        BEAMS.any { it in inv } && BRICK in inv && inv.count(PASTE) >= PASTE_PER_SET

    private fun ProtectedAccess.useMaterials(): Boolean {
        val beam = BEAMS.firstOrNull { it in inv } ?: return false
        return player
            .invTransaction(inv) {
                val target = select(inv)
                delete(target, beam.asRSCM(RSCMType.OBJ), 1)
                delete(target, BRICK.asRSCM(RSCMType.OBJ), 1)
                delete(target, PASTE.asRSCM(RSCMType.OBJ), PASTE_PER_SET)
            }
            .success
    }

    private data class Wall(val rubble: String, val whole: String, val places: List<CoordGrid>)

    private companion object {
        const val WALL = "loc.templewall_10"
        const val CORNER = "loc.templewallcorner_10"
        const val FLAMTAER_HAMMER = "obj.flamtaer_hammer"
        const val BRICK = "obj.limestonebrick"
        const val PASTE = "obj.swamppaste"

        val HAMMERS =
            listOf(
                FLAMTAER_HAMMER,
                "obj.hammer",
                "obj.imcando_hammer",
                "obj.imcando_hammer_offhand",
            )
        val BEAMS = listOf("obj.timberbeam", "obj.woodplank")

        const val REPAIR_LEVEL = 20
        const val FLAMTAER_HAMMER_BOOST = 40
        const val REPAIR_TICKS = 4
        const val FIRST_REPAIR_TICK = 3
        const val LAST_REPAIR_TICK = 99
        const val FAIL_CHANCE = 5
        const val MIN_COST = 7
        const val PASTE_PER_SET = 5
        const val SET_RESOURCES = 5 * FlamtaerTemple.RESOURCE_PERCENT
        const val MAX_RESOURCES = 100 * FlamtaerTemple.RESOURCE_PERCENT
        const val SANCTITY_PER_RESOURCE = FlamtaerTemple.PERCENT / 28
        const val KILL_SANCTITY = 2 * FlamtaerTemple.PERCENT

        val WALLS =
            listOf(
                Wall(
                    rubble = "loc.templewall_base",
                    whole = WALL,
                    places =
                        listOf(
                            CoordGrid(3504, 3315),
                            CoordGrid(3504, 3316),
                            CoordGrid(3504, 3317),
                            CoordGrid(3505, 3314),
                            CoordGrid(3505, 3318),
                            CoordGrid(3506, 3318),
                            CoordGrid(3507, 3314),
                            CoordGrid(3507, 3318),
                            CoordGrid(3508, 3315),
                            CoordGrid(3508, 3316),
                            CoordGrid(3508, 3317),
                        ),
                ),
                Wall(
                    rubble = "loc.templewallcorner_base",
                    whole = CORNER,
                    places =
                        listOf(
                            CoordGrid(3504, 3314),
                            CoordGrid(3504, 3318),
                            CoordGrid(3508, 3314),
                            CoordGrid(3508, 3318),
                        ),
                ),
            )
    }
}
