package org.rsmod.content.skills.farming

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.enums.SkillGuideEnums
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.table.SkillFeaturesRow
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * A chopped-down tree is a [Phase.STUMP] patch that regrows into its checked tree. The stump is
 * persisted in the patch varp and the regrowth countdown is a timer, which, unlike a queue, does
 * not hold up logout.
 */
@Singleton
class FarmingTreeStumps @Inject constructor(private val farming: FarmingService) {
    /** Turns the grown, checked tree on [patch] into its stump and schedules regrowth. */
    fun deplete(player: Player, patch: PatchDef, state: PatchState) {
        if (farming.stored(player, patch) != state) return
        farming.store(player, patch, state.copy(phase = Phase.STUMP))
        // TODO: per-patch regrowth timing; one timer regrows every stump, which holds only while
        // no two tree patches can be chopped within the delay.
        player.clearSoftTimer(TIMER)
        player.softTimer(TIMER, REGROW_TICKS)
    }

    internal fun regrow(player: Player, patch: PatchDef) {
        val state = farming.stored(player, patch)
        if (state.regrows) farming.store(player, patch, state.copy(phase = Phase.CHECKED))
    }

    private val PatchState.regrows: Boolean
        get() = phase == Phase.STUMP && crop?.harvest == HarvestModel.CHOP

    internal fun regrowAll(player: Player) {
        FarmingPatches.all.forEach { regrow(player, it) }
    }

    // TODO: how a stump saved at logout regrows is uncaptured; until then the countdown restarts.
    internal fun resume(player: Player) {
        if (FarmingPatches.all.any { farming.stored(player, it).regrows }) {
            player.softTimer(TIMER, REGROW_TICKS)
        }
    }

    internal companion object {
        const val TIMER = "timer.farming_tree_regrow"

        // UNVERIFIED: stump regrowth delay is one sample, 16 ticks from chop to regrow (rev 226 capture)
        const val REGROW_TICKS = 16
    }
}

class FarmingTreeStumpsScript @Inject constructor(private val stumps: FarmingTreeStumps) :
    PluginScript() {
    override fun ScriptContext.startup() {
        FarmingTreeRoots.load()
        onPlayerLogin { stumps.resume(player) }
        onPlayerSoftTimer(FarmingTreeStumps.TIMER) {
            player.clearSoftTimer(FarmingTreeStumps.TIMER)
            stumps.regrowAll(player)
        }
    }
}

internal object FarmingTreeRoots {
    private lateinit var thresholds: Map<Int, List<Int>>

    fun load() {
        val farming = checkNotNull(ServerCacheManager.getStats(STAT_FARMING))
        val guide = checkNotNull(SkillGuideEnums.skill_guide_skill_to_id[farming])
        thresholds =
            SkillFeaturesRow.all()
                .filter { it.skill.firstOrNull() == guide }
                .groupBy({ it.icon.id }, { it.skill[1] })
    }

    fun count(roots: String, level: Int): Int =
        1 + thresholds[roots.asRSCM(RSCMType.OBJ)].orEmpty().count { it <= level }
}

internal enum class StumpDig {
    DONE,
    REGROWN,
    NO_ROOM,
    CHANGED,
}
