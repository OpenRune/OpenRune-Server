package org.rsmod.content.quest.area.kandarin.grandtree

import jakarta.inject.Inject
import org.rsmod.api.enums.NamedEnums.grand_tree_roots
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeGlough.Companion.NO_ROOM
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.ITEM_ZOOM
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.ROCK
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeItems.TOPAZ
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_SEARCHING_ROOTS
import org.rsmod.content.travel.maptransports.MapTransportTable
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The roots under the Grand Tree: one hides the last Daconia rock, others bar the way to the mine. */
class GrandTreeRoots
@Inject
constructor(private val tree: GrandTreeQuest, private val transports: MapTransportTable) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.largeroot_gnome") { search(it.loc) }
        onOpLoc1("loc.largeroot2_gnome") { search(it.loc) }
        onOpLoc1("loc.grandtree_rootdoor") { push(it.loc) }
    }

    private suspend fun ProtectedAccess.search(root: BoundLocInfo) {
        arriveDelay()
        delay(SEARCH_TICKS)
        if (hidesRock(root)) {
            objbox(ROCK, ITEM_ZOOM, "You've found a Daconia rock!")
            if (hidesRock(root) && !GrandTreeItems.give(player, ROCK)) mes(NO_ROOM)
            return
        }
        if (random.randomBoolean(TOPAZ_RATE) && GrandTreeItems.give(player, TOPAZ)) {
            // UNVERIFIED: the message for the gem (guess).
            mes("You find an uncut red topaz.")
            return
        }
        mes("You search the root but don't find anything.")
    }

    private fun ProtectedAccess.hidesRock(root: BoundLocInfo): Boolean {
        if (tree.stage(player) != STAGE_SEARCHING_ROOTS) return false
        if (GrandTreeItems.owns(player, ROCK)) return false
        if (player.daconiaRoot == 0) {
            player.daconiaRoot = random.of(1, grand_tree_roots.backing.entries.size)
        }
        return grand_tree_roots[player.daconiaRoot] == root.coords
    }

    private suspend fun ProtectedAccess.push(roots: BoundLocInfo) {
        if (!tree.unlocked(player)) {
            // UNVERIFIED: the message before the quest is done (guess).
            mes("The roots won't budge.")
            return
        }
        with(transports) { travel(roots.id, op = 1) }
    }

    private companion object {
        const val SEARCH_TICKS = 2
        const val TOPAZ_RATE = 1000
    }
}
