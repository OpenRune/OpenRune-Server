package org.rsmod.content.skills.woodcutting.scripts

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.queue.WorldQueueList

/** Leaves a trunk behind when an ent dies, which only the player who killed it can chop. */
@Singleton
class EntTrunks
@Inject
constructor(private val npcRepo: NpcRepository, private val worldQueues: WorldQueueList) :
    NpcDeathKillHook {
    private val trunks = hashMapOf<NpcUid, Trunk>()

    override fun onKill(context: NpcDeathKillContext) {
        val logs =
            when {
                context.npc.type.isType("npc.wilderness_ent") -> WILDERNESS_LOGS
                context.npc.type.isType("npc.wcguild_ent") -> GUILD_LOGS
                else -> return
            }
        val trunk = Npc("npc.ent_trunk", context.npc.coords)
        npcRepo.add(trunk, TRUNK_TICKS)
        val uid = trunk.uid
        trunks[uid] = Trunk(context.hero.uid, logs)
        worldQueues.add(TRUNK_TICKS) { trunks.remove(uid) }
    }

    /** How many logs a successful chop gives [player], or null if the trunk is not theirs. */
    fun logsPerChop(trunk: Npc, player: Player): Int? =
        trunks[trunk.uid]?.takeIf { it.owner == player.uid }?.logs

    private data class Trunk(val owner: PlayerUid, val logs: Int)

    private companion object {
        const val TRUNK_TICKS = 101
        const val WILDERNESS_LOGS = 2
        const val GUILD_LOGS = 1
    }
}
