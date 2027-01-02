package org.rsmod.api.analytics

import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.stat.TrainingXpSources

internal class CycleActivity {
    private val lastNpc = HashMap<Int, String>()
    private val lastSkill = HashMap<Int, String>()
    private val pendingXp = ArrayList<PendingXp>()

    fun npc(characterId: Int, gameval: String) {
        lastNpc[characterId] = gameval
    }

    fun skill(characterId: Int, source: String) {
        lastSkill[characterId] = source
    }

    fun skill(characterId: Int, context: SkillingActionContext) {
        skill(characterId, TrainingXpSources.of(context))
    }

    fun xp(characterId: Int, stat: String, amount: Int, worldType: String = "main") {
        pendingXp +=
            PendingXp(
                characterId,
                stat,
                amount,
                lastNpc[characterId],
                lastSkill[characterId],
                worldType,
            )
    }

    fun drainXp(): List<ResolvedXp> {
        val resolved =
            pendingXp.map { pending ->
                ResolvedXp(
                    pending.characterId,
                    pending.stat,
                    pending.amount,
                    xpSource(pending.characterId, pending.stat, pending.npc, pending.skill),
                    pending.worldType,
                )
            }
        pendingXp.clear()
        return resolved
    }

    fun xpSource(
        characterId: Int,
        stat: String,
        npc: String? = lastNpc[characterId],
        skill: String? = lastSkill[characterId],
    ): String {
        if (stat in COMBAT_STATS && npc != null) {
            return "npc:$npc"
        }
        return skill ?: UNKNOWN
    }

    fun clear() {
        lastNpc.clear()
        lastSkill.clear()
        pendingXp.clear()
    }

    data class PendingXp(
        val characterId: Int,
        val stat: String,
        val amount: Int,
        val npc: String?,
        val skill: String?,
        val worldType: String,
    )

    data class ResolvedXp(
        val characterId: Int,
        val stat: String,
        val amount: Int,
        val source: String,
        val worldType: String = "main",
    )

    companion object {
        const val UNKNOWN = "unknown"

        private val COMBAT_STATS =
            setOf(
                "stat.attack",
                "stat.strength",
                "stat.defence",
                "stat.hitpoints",
                "stat.ranged",
                "stat.magic",
                "stat.slayer",
            )
    }
}
