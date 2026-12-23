package org.rsmod.content.areas.misc.fossilisland

import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The Mycelium Transportation System: a Mushtree is found by using it once. */
class MagicMushtrees : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.fossil_magic_mushtree_trunk1") { use(it.loc.coords) }
        onOpLoc1("loc.fossil_magic_mushtree_trunk3") { use(it.loc.coords) }
    }

    suspend fun ProtectedAccess.use(trunk: CoordGrid) {
        val here = Mushtree.entries.minBy { it.landing.chebyshevDistance(trunk) }
        vars[here.found] = 1
        while (true) {
            openMap()
            val button = pauseButton().component
            val target = Mushtree.entries.firstOrNull { it.button == button } ?: return
            when {
                target == here -> {
                    mes("You are already at that Magic Mushtree.")
                    soundSynth("synth.interface_select1")
                }
                // UNVERIFIED: what live answers for a Mushtree that hasn't been found yet
                vars[target.found] == 0 -> soundSynth("synth.interface_select1")
                else -> {
                    crawlTo(target)
                    return
                }
            }
        }
    }

    private fun ProtectedAccess.openMap() {
        ifOpenMainModal("interface.fossil_mushtrees")
        Mushtree.entries.forEachIndexed { index, tree ->
            val name = if (vars[tree.found] == 0) "Not yet found" else tree.title
            ifSetText(tree.label, "<col=8f8f8f>${index + 1}.</col> $name")
        }
    }

    private suspend fun ProtectedAccess.crawlTo(tree: Mushtree) {
        anim("seq.human_crawling")
        soundSynth("synth.interface_select1")
        fadeOverlay(0, 255, 0, 0, FADE_CYCLES)
        ifClose()
        delay(3)
        telejump(tree.landing, TeleportType.Exempt)
        resetAnim()
        delay(1)
        fadeOverlay(0, 0, 0, 255, FADE_CYCLES)
        closeFadeOverlay(cycles = 2)
    }

    private enum class Mushtree(
        val title: String,
        val found: String,
        val button: String,
        val label: String,
        val landing: CoordGrid,
    ) {
        House(
            "House on the Hill",
            "varbit.fossil_mushtree_house",
            "component.fossil_mushtrees:button1",
            "component.fossil_mushtrees:tree1",
            CoordGrid(3764, 3879, 1),
        ),
        Valley(
            "Verdant Valley",
            "varbit.fossil_mushtree_valley",
            "component.fossil_mushtrees:button2",
            "component.fossil_mushtrees:tree2",
            CoordGrid(3760, 3758, 0),
        ),
        Swamp(
            "Sticky Swamp",
            "varbit.fossil_mushtree_swamp",
            "component.fossil_mushtrees:button3",
            "component.fossil_mushtrees:tree3",
            CoordGrid(3676, 3755, 0),
        ),
        Meadow(
            "Mushroom Meadow",
            "varbit.fossil_mushtree_meadow",
            "component.fossil_mushtrees:button4",
            "component.fossil_mushtrees:tree4",
            CoordGrid(3676, 3871, 0),
        ),
    }

    private companion object {
        const val FADE_CYCLES = 50
    }
}
