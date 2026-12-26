package org.rsmod.content.raids.cox.raid

import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.raids.cox.layout.CoxRoomType
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.flag.CollisionFlag

/**
 * Inside the chambers (tsps `Raid.ChambersOfXeric.js`): the party tab, the steps out, passages
 * between rooms, and the holes and ropes between floors.
 */
class CoxRaidScript @Inject constructor(private val raids: CoxRaids) : PluginScript() {
    override fun ScriptContext.startup() {
        onIfOverlayButton(CoxRaids.SIDEPANEL_REFRESH) { raids.of(player)?.let { raids.refreshTab(it, player) } }
        onIfOverlayButton(CoxRaids.SIDEPANEL_START) { startRaid() }
        onOpLoc1("loc.raids_exit_steps") { climbSteps() }
        onOpLoc1("loc.raids_doorway") { enterPassage(it.loc) }
        for (hole in HOLES) onOpLoc1(hole) { enterHole(it.loc) }
        onOpLoc1("loc.raids_ascentto3") { climbRope() }
        onPlayerLogin { raids.login(player) }
        onPlayerLogout { raids.logout(player) }
    }

    private suspend fun ProtectedAccess.startRaid() {
        val raid = raids.of(player) ?: return
        if (raid.stage != CoxStage.Waiting) return
        if (!raid.party.isLeader(player)) {
            mes("Only the party leader can begin the raid.")
            return
        }
        val begin =
            choice2(
                "Begin the raid.",
                true,
                "Don't begin the raid yet.",
                false,
                title = "No-one may join the party after the raid begins.",
            )
        if (begin && raids.of(player) === raid) raids.start(raid)
    }

    /** rsprox captures: "You won't be able to re-enter." */
    private suspend fun ProtectedAccess.climbSteps() {
        val raid = raids.inside(player) ?: return
        val leave = choice2("Leave.", true, "Stay.", false, title = "You won't be able to re-enter.")
        if (leave && raids.of(player) === raid) raids.leave(player)
    }

    /** Through a passage to its far side, if the room lets the raider on. */
    private suspend fun ProtectedAccess.enterPassage(loc: BoundLocInfo) {
        val raid = raids.inside(player) ?: return
        val refusal = raids.roomOf(raid, player)?.passRefusal(player)
        if (refusal != null) {
            if (raid.party.isLeader(player) && raid.stage == CoxStage.Waiting) {
                player.soundSynth(WRONG_SOUND)
            }
            mesbox(refusal)
            return
        }
        val here = player.coords
        val at = loc.coords
        val to =
            if (loc.angleId == 1 || loc.angleId == 3) {
                CoordGrid(here.x, if (here.z > at.z) at.z - 1 else at.z + PASSAGE_DEPTH, here.level)
            } else {
                CoordGrid(if (here.x < at.x) at.x + PASSAGE_DEPTH else at.x - 1, here.z, here.level)
            }
        faceLoc(loc)
        delay(PASSAGE_TICKS)
        if (player.coords == here && raids.inside(player) === raid) {
            PathingEntityCommon.telejump(player, raids.deps.collision, to)
        }
    }

    /** Down a floor's end hole: to the next floor's start, or the Great Olm's chamber. */
    private suspend fun ProtectedAccess.enterHole(loc: BoundLocInfo) {
        val raid = raids.inside(player) ?: return
        val room = raids.roomOf(raid, player) ?: return
        val record = room.record ?: return
        if (record.type != CoxRoomType.FloorEndDownstairs) return
        val bound = record.bound ?: return
        faceLoc(loc)
        delay(PASSAGE_TICKS)
        climb(raid, CLIMB_DOWN, bound)
    }

    /** Up the rope at a floor's start: back to the end of the floor above. */
    private fun ProtectedAccess.climbRope() {
        val raid = raids.inside(player) ?: return
        val room = raids.roomOf(raid, player) ?: return
        val record = room.record ?: return
        if (record.type != CoxRoomType.FloorStartUpstairs) return
        val bound = record.bound ?: return
        climb(raid, CLIMB_UP, bound)
    }

    private fun ProtectedAccess.climb(raid: CoxRaid, seq: String, local: CoordGrid) {
        if (raids.inside(player) !== raid) return
        anim(seq)
        val target = landing(raids.world(raid, local))
        raids.fadeMove(player) { PathingEntityCommon.telejump(player, raids.deps.collision, target) }
    }

    /** The bound tile, or the nearest open tile within three of it. */
    private fun landing(tile: CoordGrid): CoordGrid {
        if (open(tile)) return tile
        for (radius in 1..LANDING_RADIUS) {
            for (dx in -radius..radius) {
                for (dz in -radius..radius) {
                    val candidate = CoordGrid(tile.x + dx, tile.z + dz, tile.level)
                    if (open(candidate)) return candidate
                }
            }
        }
        return tile
    }

    private fun open(tile: CoordGrid): Boolean =
        raids.deps.collision[tile.x, tile.z, tile.level] and
            (CollisionFlag.BLOCK_WALK or CollisionFlag.LOC) == 0

    private companion object {
        val HOLES = listOf("loc.raids_descentto2", "loc.raids_bossentrance")
        const val CLIMB_DOWN = "seq.human_pickupfloor"
        const val CLIMB_UP = "seq.human_reachforladder"
        const val WRONG_SOUND = "synth.pillory_wrong"
        const val PASSAGE_TICKS = 2
        const val PASSAGE_DEPTH = 3
        const val LANDING_RADIUS = 3
    }
}
