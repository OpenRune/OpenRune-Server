package org.rsmod.content.quest.area.kandarin.monksfriend

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerCoordsChanged
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.quest.area.kandarin.monksfriend.MonksFriendQuest.Companion.STAGE_BLANKET
import org.rsmod.content.quest.area.kandarin.monksfriend.MonksFriendQuest.Companion.STAGE_COMPLETE
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class MonksFriendCave
@Inject
constructor(private val quest: MonksFriendQuest, private val locRepo: LocRepository) :
    PluginScript() {
    private val viewers = mutableSetOf<PlayerUid>()

    override fun ScriptContext.startup() {
        onPlayerLogin { syncLadder(player) }
        onPlayerLogout { leave(player) }
        onPlayerCoordsChanged { syncLadder(player) }
        onOpLoc1("loc.ladder_outside_to_underground") { climb(descending = true) }
    }

    private fun syncLadder(player: Player) {
        if (shouldReveal(player)) {
            val entered = viewers.add(player.uid)
            showLadder()
            if (entered) {
                player.mes("A ladder mysteriously appears.")
            }
            return
        }
        leave(player)
    }

    private fun leave(player: Player) {
        viewers.remove(player.uid)
        if (viewers.isEmpty()) {
            hideLadder()
        }
    }

    private fun showLadder() {
        hideLadder(OLD_SURFACE_TILE)
        if (locRepo.findLoc(SURFACE_TILE, "loc.ladder_outside_to_underground")) {
            return
        }
        locRepo.add(
            SURFACE_TILE,
            "loc.ladder_outside_to_underground",
            Int.MAX_VALUE,
            LocAngle.North,
            LocShape.CentrepieceStraight,
        )
    }

    private fun hideLadder(tile: CoordGrid = SURFACE_TILE) {
        val loc = locRepo.findExact(tile, LocShape.CentrepieceStraight) ?: return
        if (ServerCacheManager.getObject(loc.id)?.gameval != "loc.ladder_outside_to_underground") {
            return
        }
        locRepo.del(loc, Int.MAX_VALUE)
    }

    private fun shouldReveal(player: Player): Boolean {
        val stage = quest.stage(player)
        if (stage < STAGE_BLANKET || stage >= STAGE_COMPLETE) {
            return false
        }
        return insideCircle(player.coords)
    }

    private suspend fun ProtectedAccess.climb(descending: Boolean) {
        arriveDelay()
        anim("seq.human_reachforladder")
        delay(1)
        telejump(player.coords.translateZ(if (descending) DUNGEON_OFFSET else -DUNGEON_OFFSET))
    }

    private companion object {
        private const val DUNGEON_OFFSET = 6400
        private val SURFACE_TILE = CoordGrid(2561, 3222, 0)
        private val OLD_SURFACE_TILE = CoordGrid(2561, 3221, 0)

        private fun insideCircle(coords: CoordGrid): Boolean =
            coords.level == 0 && coords.x in 2559..2563 && coords.z in 3220..3224
    }
}
