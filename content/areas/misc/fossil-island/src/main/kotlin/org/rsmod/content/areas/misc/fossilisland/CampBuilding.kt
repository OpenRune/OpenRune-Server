package org.rsmod.content.areas.misc.fossilisland

import org.rsmod.api.enums.DaddysHomeEnums.daddys_home_hammers
import org.rsmod.api.enums.DaddysHomeEnums.daddys_home_nails
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.table.MuseumCampBuildingRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The six things to build in the Museum Camp.
 *
 * UNVERIFIED: no recording builds any of them. Levels and materials come from the cache's examine
 * texts, experience from the wiki; the messages and the animation are those of the STASH units.
 */
class CampBuilding : PluginScript() {
    override fun ScriptContext.startup() {
        for (building in MuseumCampBuildingRow.all()) {
            onOpLoc1(building.locGameval) { build(building) }
        }
    }

    suspend fun ProtectedAccess.build(building: MuseumCampBuildingRow) {
        arriveDelay()
        if (vars[building.builtVarbit] != 0) {
            return
        }
        if (stat("stat.construction") < building.level) {
            mes("You need a Construction level of ${building.level} to build this.")
            return
        }
        if (daddys_home_hammers.none { (_, hammer) -> hammer != null && hammer in inv }) {
            mes("You need a hammer to build this.")
            return
        }
        val tool = building.tool
        if (tool != null && tool !in inv) {
            mes("You need a ${tool.name.lowercase()} to build this.")
            return
        }
        if (materialsFor(building) == null) {
            return
        }
        anim("seq.human_poh_build")
        soundSynth("synth.poh_build_wood")
        delay(BUILD_TICKS)
        val taken = materialsFor(building)
        if (taken == null || vars[building.builtVarbit] != 0) {
            return
        }
        for ((obj, count) in taken) {
            check(invDel(inv, obj, count).success)
        }
        vars[building.builtVarbit] = 1
        statAdvance("stat.construction", building.xp.toDouble())
    }

    /** The materials that will be used up, or `null` if something is missing. */
    private fun ProtectedAccess.materialsFor(
        building: MuseumCampBuildingRow
    ): List<Pair<String, Int>>? {
        val materials = building.materialsGamevals.zip(building.counts)
        if (materials.any { (material, count) -> inv.count(material) < count }) {
            mes("You don't have the materials to build this.")
            return null
        }
        if (building.nails == 0) {
            return materials
        }
        val nails =
            daddys_home_nails
                .mapNotNull { it.value?.internalName }
                .firstOrNull { inv.count(it) >= building.nails }
        if (nails == null) {
            mes("You need ${building.nails} nails of the same metal to build this.")
            return null
        }
        return materials + (nails to building.nails)
    }

    private companion object {
        const val BUILD_TICKS = 3
    }
}
