package org.rsmod.content.areas.misc.kharazijungle

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LeafyPalmTree
@Inject
constructor(private val locRepo: LocRepository, private val objRepo: ObjRepository) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.kharazi_bamboo_tree_base_leafy") { shake(it.loc) }
    }

    private suspend fun ProtectedAccess.shake(tree: BoundLocInfo) {
        arriveDelay()
        mes("You give the tree a good shake.")
        delay(2)
        locRepo.change(tree, "loc.kharazi_bamboo_tree_inac", REGROW_TICKS)
        objRepo.add("obj.palm_leaf", player.coords, LEAF_TICKS, player)
        mes("A palm leaf falls to the ground.")
    }

    private companion object {
        const val REGROW_TICKS = 58
        const val LEAF_TICKS = 200
    }
}
