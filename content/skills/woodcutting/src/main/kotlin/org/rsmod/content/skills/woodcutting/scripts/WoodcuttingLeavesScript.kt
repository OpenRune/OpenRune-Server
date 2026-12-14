package org.rsmod.content.skills.woodcutting.scripts

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.enums.ForestryRationEnums.forestry_ration_log_leaves
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.output.mes
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onEvent
import org.rsmod.content.skills.woodcutting.forestry.ForestryKit
import org.rsmod.content.skills.woodcutting.forestry.ForestryKit.ATTACHMENT
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class WoodcuttingLeavesScript
@Inject
constructor(private val random: GameRandom, private val objRepo: ObjRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onEvent<SkillingActionCompleteEvent> {
            val product = context as? SkillingActionContext.Product ?: return@onEvent
            if (product.isBonus || product.skill != "stat.woodcutting") return@onEvent
            val source = product.source as? SkillingProductSource.Woodcutting ?: return@onEvent
            val leaves = forestry_ration_log_leaves[source.productType] ?: return@onEvent
            // Farmed trees share the wild tree's logs but are cut through the patch loc.
            val tree = ServerCacheManager.getObject(source.tree.id)
            if (tree?.isContentType("content.tree") != true) return@onEvent
            if (!ForestryKit.hasAccess(player)) return@onEvent
            if (random.of(LEAF_ODDS) == 0) player.gatherLeaves(leaves.internalName)
        }
    }

    private fun Player.gatherLeaves(leaves: String) {
        val kit = invMap.getOrPut(ForestryKit.INVENTORY)
        val extra = ATTACHMENT in inv && invDel(inv, ATTACHMENT).success
        var dropped = false
        repeat(if (extra) 2 else 1) {
            if (invAdd(kit, leaves).failure && !invAddOrDrop(objRepo, leaves)) dropped = true
        }
        if (dropped) mes("You don't have room for all the leaves. Some fall to the ground.")
    }

    private companion object {
        const val LEAF_ODDS = 4
    }
}
