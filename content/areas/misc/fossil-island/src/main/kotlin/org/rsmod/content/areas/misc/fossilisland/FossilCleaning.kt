package org.rsmod.content.areas.misc.fossilisland

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.api.table.FossilIslandFossilRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The tool crate and the cleaning bench in the Museum Camp's tent. */
class FossilCleaning : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.fossil_tool_crate") { searchCrate() }
        onOpLoc1(BENCH) { mes("Use your fossil on the bench to clean it.") }
        for (fossil in Fossils.all.filterNot(FossilIslandFossilRow::identified)) {
            onOpLocU(BENCH, fossil.fossilGameval) { startCleaning(it.invSlot) }
        }
        onPlayerQueue(CLEAN_QUEUE) { cleanNext() }
    }

    private suspend fun ProtectedAccess.searchCrate() {
        val take = choice2("Yes.", true, "No.", false, title = "Take cleaning kit?")
        ifClose()
        if (take) {
            takeKit()
        }
    }

    fun ProtectedAccess.takeKit() {
        var taken = 0
        for ((obj, name) in TOOLS + CLOTHES) {
            if (obj in inv || obj in worn) {
                continue
            }
            if (invAdd(inv, obj).failure) {
                // UNVERIFIED: no recording searches the crate with a full inventory.
                mes("You don't have enough inventory space.")
                return
            }
            mes("You take $name.")
            taken++
        }
        if (taken == 0) {
            mes("You did not take anything.")
        }
    }

    suspend fun ProtectedAccess.startCleaning(slot: Int) {
        if (!hasKit()) {
            mesbox(
                "You will need a full archaeology kit to clean your finds. Wear leather gloves and " +
                    "boots and have a rock pick, trowel and specimen brush. You can find them in the " +
                    "tool crate."
            )
            return
        }
        clean(slot)
    }

    private fun ProtectedAccess.cleanNext() {
        val slot = inv.indexOfFirst { Fossils.of(it)?.identified == false }
        if (slot != -1 && hasKit()) {
            clean(slot)
        }
    }

    private fun ProtectedAccess.clean(slot: Int) {
        val fossil = Fossils.of(inv[slot])?.takeUnless { it.identified } ?: return
        val found = random.pick(kindsOf(fossil.size))
        if (invReplaceSlot(inv, slot, 1, found.fossil).failure) {
            return
        }
        vars["varbit.fossil_found_fossils"] = 1
        if (random.randomBoolean()) {
            mes("You clean the fossil with your brush.")
            anim("seq.vm_player_use_specimen_brush")
            spotanim("spotanim.vm_specimen_brush_dust_spotanim")
            soundSynth("synth.vm_brush")
        } else {
            mes("You clean the fossil with your rock pick.")
            anim("seq.vm_player_use_rockpick")
            spotanim("spotanim.vm_rockpick_dust_spotanim")
            soundSynth("synth.vm_rockpick")
        }
        if (inv.any { Fossils.of(it)?.identified == false }) {
            weakQueue(CLEAN_QUEUE, CLEAN_TICKS)
        }
    }

    /** UNVERIFIED: that a large find is a plant half of the time is the wiki's estimate. */
    private fun ProtectedAccess.kindsOf(size: Int): List<FossilIslandFossilRow> {
        val found = if (size == Fossils.LARGE && random.randomBoolean()) Fossils.PLANT else size
        return Fossils.all.filter { it.identified && it.size == found }
    }

    private fun ProtectedAccess.hasKit(): Boolean =
        TOOLS.all { (tool, _) -> tool in inv } && CLOTHES.all { (piece, _) -> piece in worn }

    private companion object {
        const val BENCH = "loc.fossil_cleaning_bench_built"
        const val CLEAN_QUEUE = "queue.fossil_cleaning"
        const val CLEAN_TICKS = 6

        val TOOLS =
            listOf(
                "obj.trowel" to "a trowel",
                "obj.rockpick" to "a rock pick",
                "obj.specimen_brush" to "a specimen brush",
            )
        val CLOTHES =
            listOf(
                "obj.leather_gloves" to "a pair of leather gloves",
                "obj.leather_boots" to "a pair of leather boots",
            )
    }
}
