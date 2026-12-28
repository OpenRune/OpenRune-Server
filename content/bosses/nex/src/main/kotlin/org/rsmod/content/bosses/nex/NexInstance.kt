package org.rsmod.content.bosses.nex

import jakarta.inject.Inject
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

class NexInstance
@Inject
constructor(
    registry: BossInstanceRegistry,
    private val fight: NexFight,
    private val npcList: NpcList,
) : InstanceScript(registry) {

    override fun settingsRow(): String = "dbrow.instance_nex"

    override fun area(): InstanceArea = INSTANCE

    override fun ScriptContext.configure() {
        onEnterObject { enterPublic() }
        onOpLoc2(BARRIER) { defaultInstanceEntry() }
        onOpLoc3(BARRIER) { peek() }
        onOpLoc2(ALTAR) { defaultLeaveFlow() }
        onInstancePlayerJoin {
            val joined = player
            fight.deps.worldQueues.add(JOIN_DELAY_TICKS) { startFight(joined) }
        }
    }

    private suspend fun ProtectedAccess.enterPublic() {
        if (manager.sessionForPlayer(player) != null) {
            defaultLeaveFlow()
            return
        }
        enterPublicRoom(INSTANCE)
    }

    private fun ProtectedAccess.peek() {
        val session = manager.sessionsForKey(key).firstOrNull { it.isServerOwned }
        val count = session?.occupants?.size ?: 0
        mes("There ${if (count == 1) "is" else "are"} $count adventurer${if (count == 1) "" else "s"} on the other side of the barrier.")
        val boss = npcList.firstOrNull { fight.isBoss(it) && fight.stateOf(it) != null }
        val phase = boss?.let { fight.stateOf(it) }?.phase
        if (phase != null) mes("Nex is imbued with ${phase.key}.")
    }

    private fun startFight(player: Player) {
        if (!player.isSlotAssigned) return
        val boss =
            npcList.firstOrNull {
                it.isSlotAssigned &&
                    it.isVisType(NEX_SPAWNING) &&
                    fight.stateOf(it) == null &&
                    it.coords.level == player.coords.level &&
                    it.coords.chebyshevDistance(player.coords) <= START_RADIUS
            } ?: return
        fight.start(boss, player)
    }

    private companion object {
        private const val BARRIER = "loc.nex_fight_barrier"
        private const val ALTAR = "loc.nex_zaros_altar"
        private const val JOIN_DELAY_TICKS = 2
        private const val START_RADIUS = 40

        private val INSTANCE =
            InstanceArea.copyRegions(
                regionIds = listOf(11601),
                level = 0,
                npcSpawns = listOf(InstanceNpc(NEX_SPAWNING, CoordGrid(2924, 5202, 0))),
            )
    }
}
