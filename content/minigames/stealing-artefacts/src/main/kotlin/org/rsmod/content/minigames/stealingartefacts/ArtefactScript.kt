package org.rsmod.content.minigames.stealingartefacts

import dtx.core.ArgMap
import dtx.rs.RSDropTable
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.table.StealingArtefactsHousesRow
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ArtefactScript
@Inject
constructor(private val dropTables: DropTableRegistry, private val loot: LootDelivery) :
    PluginScript() {
    override fun ScriptContext.startup() {
        for (house in StealingArtefactsHousesRow.all()) {
            val drawers = house.drawers.gameval
            val table = dropTables.forLoc(drawers) ?: error("No drop table for '$drawers'.")
            onOpLoc1(drawers) { pickLock(house, table) }
        }
        onPlayerSoftTimer(CARRYING_TIMER) { checkArtefact(player) }
        onPlayerLogin { if (player.isSmuggling) player.loseArtefact() }
    }

    private suspend fun ProtectedAccess.pickLock(
        house: StealingArtefactsHousesRow,
        table: RSDropTable<Player, DropRollItem>,
    ) {
        arriveDelay()
        // UNVERIFIED: the three refusals, the animation and its length. No source mentions failing.
        if (player.artefactTask != house.task) {
            mes("You have no reason to pick this lock.")
            return
        }
        if (LOCKPICKS.none { it in inv }) {
            mes("You need a lockpick for this lock.")
            return
        }
        if (inv.isFull()) {
            mes("You don't have enough inventory space.")
            return
        }
        mes("You attempt to pick the lock.")
        anim("seq.human_picklock_chest")
        delay(PICK_TICKS)
        mes("You manage to pick the lock.")
        val drops = table.roll(player, ArgMap()).toDropList()
        loot.give(player, LootSource.Loc(house.drawers.gameval), drops)
        TrainingXpSource.note(player, "thieving:artefact_lock")
        statAdvance(THIEVING, LOCK_XP)
        player.artefactTask = ArtefactTask.DELIVER
        player.softTimer(CARRYING_TIMER, 1, afterInteractions = true)
    }

    /** Artefacts have to be carried away on foot, and are gone for good once dropped. */
    private fun checkArtefact(player: Player) {
        if (player.isSmuggling && (player.hasTeleported || !player.hasArtefact)) {
            player.loseArtefact()
        }
        if (!player.isSmuggling) player.clearSoftTimer(CARRYING_TIMER)
    }

    /** Ladders keep players on their tile, so only teleports go further than running does. */
    private val Player.hasTeleported: Boolean
        get() = coords.chebyshevDistance(previousCoords) > RUN_TILES

    private companion object {
        const val CARRYING_TIMER = "timer.stealing_artefacts_carrying"
        const val PICK_TICKS = 3
        const val LOCK_XP = 750.0
        const val RUN_TILES = 2
        val LOCKPICKS = listOf("obj.lockpick", "obj.kr_hairclip")
    }
}
