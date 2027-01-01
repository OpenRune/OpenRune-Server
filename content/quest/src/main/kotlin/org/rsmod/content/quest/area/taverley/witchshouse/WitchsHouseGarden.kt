package org.rsmod.content.quest.area.taverley.witchshouse

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import kotlin.math.abs
import kotlin.math.sign
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.route.RayCastValidator
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.BALL
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.DOOR_KEY
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.SHED_KEY
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.STAGE_DIARY_READ
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.STAGE_DOOR_UNLOCKED
import org.rsmod.content.quest.area.taverley.witchshouse.WitchsHouseQuest.Companion.STAGE_STARTED
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Nora T. Hagg's back garden: her patrol, the fountain and the shed door. */
class WitchsHouseGarden
@Inject
constructor(
    private val quest: WitchsHouseQuest,
    private val experiment: WitchsExperiment,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val playerList: PlayerList,
    private val rayCast: RayCastValidator,
    private val worldQueues: WorldQueueList,
    private val mapClock: MapClock,
) : PluginScript() {
    private var Player.shedUnlocked by boolVarBit("varbit.witchs_house_shed_unlocked")

    override fun ScriptContext.startup() {
        onOpLoc2("loc.witchfountain") { checkFountain() }
        onOpLoc1("loc.witchsheddoor") { shedDoor(usedKey = false) }
        onOpLocU("loc.witchsheddoor", SHED_KEY) { shedDoor(usedKey = true) }
        onAiTimer(NORA) { patrol(npc) }
        onPlayerQueue(CAUGHT_QUEUE) { thrownOut() }
    }

    private fun inQuest(player: Player): Boolean =
        quest.stage(player) in STAGE_STARTED until STAGE_COMPLETE

    private suspend fun ProtectedAccess.checkFountain() {
        arriveDelay()
        faceSquare(FOUNTAIN)
        if (quest.stage(player) !in STAGE_DOOR_UNLOCKED until STAGE_COMPLETE) {
            mes("You search the fountain but find nothing.")
            return
        }
        if (SHED_KEY in player.inv) {
            objbox(
                SHED_KEY,
                KEY_ZOOM,
                "You already have the key that was in the secret compartment in this fountain.",
            )
            return
        }
        if (invAdd(player.inv, SHED_KEY).failure) {
            mes("You don't have enough inventory space.")
            return
        }
        objbox(
            SHED_KEY,
            KEY_ZOOM,
            "You search for the secret compartment mentioned in the diary. Inside it you find a " +
                "small key. You take the key.",
        )
    }

    private suspend fun ProtectedAccess.shedDoor(usedKey: Boolean) {
        arriveDelay()
        if (player.coords.x >= SHED_DOOR.x) {
            openShed()
            crossTo(SHED_DOOR, SHED_OUTSIDE)
            return
        }
        if (usedKey && inQuest(player)) {
            player.shedUnlocked = true
        }
        if (!player.shedUnlocked) {
            mes("The shed door is locked.")
            return
        }
        if (playerList.any { it !== player && inShed(it.coords) }) {
            startDialogue {
                chatPlayer(neutral, "I'd better not go in there yet... I think I can hear someone inside!")
            }
            return
        }
        openShed()
        crossTo(SHED_OUTSIDE, SHED_DOOR)
        experiment.enterShed(this)
    }

    private fun ProtectedAccess.openShed() {
        soundSynth("synth.door_open")
        locRepo.openPassage(SHED_DOOR, LocAngle.West, SHED_OUTSIDE, LocAngle.North, SHED_LEAF)
    }

    private fun patrol(nora: Npc) {
        nora.aiTimer(nora.type.timer)
        val target = patrolX(mapClock.cycle + 1)
        val dir = (target - nora.coords.x).sign.takeIf { it != 0 } ?: patrolDirection(mapClock.cycle)
        val next = CoordGrid(nora.coords.x + dir, PATROL_Z, nora.coords.level)
        if (nora.coords.x != target) {
            nora.walk(next)
        }
        val seen =
            playerList.firstOrNull { player ->
                inGarden(player.coords) &&
                    inQuest(player) &&
                    CAUGHT_QUEUE !in player.queueList &&
                    sees(nora, dir, player)
            } ?: return
        catch(nora, seen)
    }

    private fun sees(nora: Npc, dir: Int, player: Player): Boolean {
        val dx = player.coords.x - nora.coords.x
        if (dx != 0 && dx.sign != dir) {
            return false
        }
        if (abs(dx) > SIGHT_RANGE || abs(player.coords.z - nora.coords.z) > SIGHT_RANGE) {
            return false
        }
        return rayCast.hasLineOfSight(nora.coords, player.coords)
    }

    private fun catch(nora: Npc, player: Player) {
        nora.aiTimer(CATCH_PAUSE)
        nora.facePlayer(player)
        nora.say("Stop! Thief!")
        player.strongQueue(CAUGHT_QUEUE, 1)
        worldQueues.add(SPELL_DELAY) {
            nora.say("Klarata... Sepptento... Valkan!")
            nora.spotanim("spotanim.curse_casting", delay = 0, height = CAST_HEIGHT, slot = 0)
            if (player.isSlotAssigned) {
                curse(nora, player)
            }
        }
        worldQueues.add(CATCH_PAUSE) { nora.resetFaceEntity() }
    }

    private fun curse(nora: Npc, player: Player) {
        val travel = SpotanimType("spotanim.curse_travel".asRSCM(RSCMType.SPOTANIM))
        val flight =
            worldRepo.projAnim(nora, player, travel, "projanim.witchs_house_nora_curse")
        val impact = flight.clientCycles
        player.spotanim("spotanim.curse_impact", delay = impact, height = IMPACT_HEIGHT)
        worldRepo.soundArea(nora, "synth.curse_cast_and_fire", radius = SOUND_RADIUS)
        worldRepo.soundArea(player, "synth.curse_hit", delay = impact, radius = SOUND_RADIUS)
    }

    private suspend fun ProtectedAccess.thrownOut() {
        delay(EJECT_DELAY)
        telejump(THROWN_OUT)
        for (item in listOf(BALL, SHED_KEY, DOOR_KEY)) {
            val count = invTotal(player.inv, item)
            if (count > 0) {
                invDel(player.inv, item, count)
            }
        }
        player.shedUnlocked = false
        if (quest.stage(player) == STAGE_DOOR_UNLOCKED) {
            quest.setStage(this, STAGE_DIARY_READ)
        }
    }

    companion object {
        const val SHED_X = 2934
        const val SHED_EAST_X = 2937
        const val SHED_SOUTH_Z = 3459
        const val SHED_NORTH_Z = 3467

        fun inShed(coords: CoordGrid): Boolean =
            coords.level == 0 && coords.x in SHED_X..SHED_EAST_X && coords.z in SHED_SOUTH_Z..SHED_NORTH_Z

        /** Nora walks x 2904 to 2930 and back, one tile a tick (52-tick cycle in the captures). */
        fun patrolX(cycle: Int): Int {
            val phase = Math.floorMod(cycle, PATROL_PERIOD)
            val half = PATROL_PERIOD / 2
            return PATROL_WEST_X + if (phase <= half) phase else PATROL_PERIOD - phase
        }

        private fun patrolDirection(cycle: Int): Int =
            if (Math.floorMod(cycle, PATROL_PERIOD) < PATROL_PERIOD / 2) 1 else -1

        private fun inGarden(coords: CoordGrid): Boolean {
            if (coords.level != 0) return false
            val (x, z) = coords.x to coords.z
            return (x in 2900..2933 && z in 3459..3465) ||
                (x in 2908..2933 && z in 3466..3467) ||
                (x in 2908..2912 && z in 3467..3475)
        }

        private const val NORA = "npc.nora_t_hagg"
        private const val CAUGHT_QUEUE = "queue.witchs_house_caught"
        private const val SHED_LEAF = "loc.inactivepoordoor"
        private const val KEY_ZOOM = 400
        private const val PATROL_WEST_X = 2904
        private const val PATROL_PERIOD = 52
        private const val PATROL_Z = 3463
        private const val SIGHT_RANGE = 8
        private const val SPELL_DELAY = 2
        private const val EJECT_DELAY = 6
        private const val CATCH_PAUSE = EJECT_DELAY + 1
        private const val CAST_HEIGHT = 92
        private const val IMPACT_HEIGHT = 124
        private const val SOUND_RADIUS = 10

        private val FOUNTAIN = CoordGrid(2909, 3470, 0)
        private val SHED_DOOR = CoordGrid(SHED_X, 3463, 0)
        private val SHED_OUTSIDE = CoordGrid(SHED_X - 1, 3463, 0)
        private val THROWN_OUT = CoordGrid(2929, 3456, 0)
    }
}
