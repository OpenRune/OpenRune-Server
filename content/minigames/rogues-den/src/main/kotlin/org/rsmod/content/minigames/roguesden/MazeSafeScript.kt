package org.rsmod.content.minigames.roguesden

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dtx.core.ArgMap
import dtx.rs.RSDropTable
import jakarta.inject.Inject
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.drops.LootDelivery
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The safes at the end of the maze. Whatever comes of it, players are back in the lobby after. */
class MazeSafeScript
@Inject
constructor(
    private val locRepo: LocRepository,
    private val dropRegistry: DropTableRegistry,
    private val loot: LootDelivery,
    private val traps: HiddenTraps,
    private val exit: MazeExit,
) : PluginScript() {
    override fun ScriptContext.startup() {
        val table = dropRegistry.forLoc(SAFE) ?: error("No drop table registered for '$SAFE'.")
        onOpLoc1(SAFE) { crack(it.loc, table) }
    }

    private suspend fun ProtectedAccess.crack(
        safe: BoundLocInfo,
        table: RSDropTable<Player, DropRollItem>,
    ) {
        arriveDelay()
        faceSafe(safe)
        delay(1)
        spam("You start cracking the safe.")
        workOnSafe()
        delay(ATTEMPT_TICKS)

        workOnSafe()
        val slipped = random.of(MAX_ROLL) > stat(THIEVING)
        if (slipped) {
            if (random.of(TRAP_CHANCE) == 0) {
                traps.spring(this, HiddenTraps.SAFE_MESSAGE)
                return
            }
            statSub(THIEVING, constant = 1, percent = 0)
        }
        open(safe, table)
        exit.returnToLobby(this)
    }

    private fun ProtectedAccess.open(safe: BoundLocInfo, table: RSDropTable<Player, DropRollItem>) {
        locRepo.openSafe(safe)
        val drops = table.roll(player, ArgMap()).toDropList()
        val received = loot.give(player, LootSource.Loc(SAFE), drops, lootTracker = false)
        for (found in received) {
            spam(
                if (found.item == KIT) "You find a handy Rogue kit."
                else "You find a crate of equipment."
            )
        }
        val event = mapClock
        ClientScripts.lootTrackerAddCustomSource(player, TRACKER_SAFE, event, TRACKER_THIEVING)
        for (found in received) {
            val obj = found.item.asRSCM(RSCMType.OBJ)
            ClientScripts.lootTrackerAddCustomLoot(player, TRACKER_SAFE, event, obj, found.count)
        }
    }

    private companion object {
        const val SAFE = "loc.roguesden_walldecor_mazesafe"
        const val KIT = "obj.roguesden_kit"
        const val ATTEMPT_TICKS = 2
        const val MAX_ROLL = 200
        const val TRACKER_SAFE = 1
        const val TRACKER_THIEVING = 6

        /** Half of the players who slip set off the trap, the others get away with a scratch. */
        const val TRAP_CHANCE = 2
    }
}
