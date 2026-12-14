package org.rsmod.content.skills.woodcutting

import dev.openrune.types.ObjectServerType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.annotations.InternalApi
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.player.stat.skillNeedsSpace
import org.rsmod.api.player.stat.woodcuttingLvl
import org.rsmod.api.stats.levelmod.InvisibleLevelMod
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.findAxe
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.treeLevelReq
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionLocOp
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.loc.BoundLocInfo

@Singleton
class WoodcuttingLevelBoosts @Inject constructor(private val areas: AreaChecker) :
    InvisibleLevelMod("stat.woodcutting") {
    private val groups = mutableMapOf<BoundLocInfo, Int>()

    internal fun snapshot(tree: BoundLocInfo, type: ObjectServerType, nearby: Sequence<Player>) {
        if (areas.inArea("area.woodcutting_guild", tree.coords) ||
            areas.inArea("area.sacred_grove", tree.coords)
        ) {
            return
        }

        val active = nearby.filter { it.activeTree() == tree }.toList()
        if (active.size < 2) return

        val cutters =
            active.asSequence().filter { it.canContinue(type) }.take(MAX_GROUP_BOOST).count()
        if (cutters > 1) {
            groups[tree] = cutters
        }
    }

    internal fun endTick() = groups.clear()

    override fun Player.calculateBoost(): Int {
        if (areas.inArea("area.woodcutting_guild", coords)) {
            return GUILD_BOOST
        }
        val tree = activeTree() ?: return 0
        return groups[tree] ?: 0
    }

    @OptIn(InternalApi::class)
    private fun Player.activeTree(): BoundLocInfo? {
        val cut = interaction as? InteractionLocOp ?: return null
        // Only a validated wild swing queues op 3; op 1 can still be walking up or starting.
        if (cut.op != InteractionOp.Op3 || !isWithinDistance(cut.target, 1)) return null
        if (isPendingLogout() || pendingLogout || loggingOut || idleLogout) return null
        if (isAccessProtected) return null
        return cut.target
    }

    private fun Player.canContinue(type: ObjectServerType): Boolean {
        if (woodcuttingLvl < type.treeLevelReq) return false
        if (inv.isFull() && skillNeedsSpace("stat.woodcutting", type.internalName)) return false
        return findAxe(this, type) != null
    }

    private companion object {
        const val GUILD_BOOST = 7
        const val MAX_GROUP_BOOST = 10
    }
}
