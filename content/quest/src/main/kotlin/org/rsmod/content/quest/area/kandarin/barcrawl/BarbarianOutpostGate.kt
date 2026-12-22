package org.rsmod.content.quest.area.kandarin.barcrawl

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BarbarianOutpostGate
@Inject
constructor(
    private val barcrawl: BarcrawlQuest,
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(LEFT_GATE) { open() }
        onOpLoc1(RIGHT_GATE) { open() }
    }

    private suspend fun ProtectedAccess.open() {
        arriveDelay()
        if (coords.x > GATE_X || QuestRequirements.hasCompleted(player, BARCRAWL_QUEST)) {
            passThrough()
            return
        }
        // UNVERIFIED: nobody was recorded trying the gate before finishing the barcrawl.
        val guard = nearestGuard() ?: return
        startDialogue(guard) { with(barcrawl) { talkToGuard() } }
    }

    private fun ProtectedAccess.nearestGuard(): Npc? =
        npcRepo
            .findAll(ZoneKey.from(coords), GUARD_ZONE_RADIUS)
            .filter { it.type.gameval == BarcrawlQuest.GUARD }
            .minByOrNull { it.coords.chebyshevDistance(coords) }

    private suspend fun ProtectedAccess.passThrough() {
        val entering = coords.x <= GATE_X
        val z = coords.z.coerceIn(GATE_MIN_Z, GATE_MAX_Z)
        val approach = CoordGrid(if (entering) GATE_X else GATE_X + 1, z, 0)
        if (coords != approach) {
            playerWalkWithMinDelay(approach)
        }
        swingOpen()
        forcedWalk(CoordGrid(if (entering) GATE_X + 1 else GATE_X, z, 0), 1)
    }

    private fun ProtectedAccess.swingOpen() {
        for (z in GATE_MIN_Z..GATE_MAX_Z) {
            locRepo.findExact(CoordGrid(GATE_X, z, 0), LocShape.WallStraight)?.let {
                locRepo.del(it, GATE_OPEN_TICKS)
                locRepo.add(it.coords, CLOSED_GATE_SPACE, GATE_OPEN_TICKS, it.angle, it.shape)
            }
        }
        locRepo.add(
            CoordGrid(GATE_X + 1, GATE_MIN_Z, 0),
            OPEN_RIGHT_GATE,
            GATE_OPEN_TICKS,
            LocAngle.South,
            LocShape.WallStraight,
        )
        locRepo.add(
            CoordGrid(GATE_X + 1, GATE_MAX_Z, 0),
            OPEN_LEFT_GATE,
            GATE_OPEN_TICKS,
            LocAngle.North,
            LocShape.WallStraight,
        )
        soundSynth("synth.iron_door_open")
    }

    private companion object {
        const val LEFT_GATE = "loc.barbariangatel"
        const val RIGHT_GATE = "loc.barbariangater"
        const val OPEN_LEFT_GATE = "loc.inacmetalgateopenl"
        const val OPEN_RIGHT_GATE = "loc.inacmetalgateopenr"
        const val CLOSED_GATE_SPACE = "loc.inviswall"
        const val GATE_X = 2545
        const val GATE_MIN_Z = 3569
        const val GATE_MAX_Z = 3570
        const val GATE_OPEN_TICKS = 2
        const val GUARD_ZONE_RADIUS = 2
    }
}
