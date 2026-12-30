package org.rsmod.content.skills.construction.rooms

import dev.openrune.types.ItemServerType
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.table.construction.ConstructionCrystalBallRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class StudyActions : PluginScript() {

    override fun ScriptContext.startup() {
        for (name in TELESCOPE_LOCS) {
            val id = PohLocResolver.requireLocId(name, op = 1, action = "Observe telescope")
            onProtectedEvent<LocEvents.Op1>(id) { observeTelescope() }
        }

        for (row in ConstructionCrystalBallRow.all()) {
            for (staff in row.staves) {
                onOpLocU(row.ballGameval, staff.gameval) { attuneStaff(row, staff) }
            }
        }
    }

    private fun ProtectedAccess.observeTelescope() {
        anim("seq.human_use_telescope")
        val directions = listOf(
            "Tramosa Landing", "Karamja", "the Kharidian Desert",
            "Morytania", "the Feldip Hills", "Kandarin",
            "Misthalin", "Asgarnia", "the Wilderness", "Tirannwn",
        )
        mes("You look through the telescope...")
        mes("You can see a shooting star heading towards ${directions.random()}.")
    }

    private suspend fun ProtectedAccess.attuneStaff(
        row: ConstructionCrystalBallRow,
        staff: ItemServerType,
    ) {
        val element = choice4(
            "Air", 0, "Water", 1, "Earth", 2, "Fire", 3,
            title = "Which element would you like to attune to?",
        )
        val attuned = row.staves[element]
        if (attuned.id == staff.id) {
            mes("Your staff is already attuned to that element.")
            return
        }
        val runes = listOf(some(ELEMENT_RUNES[element], row.runes)).filter { it.count > 0 }
        if (!exchange(player, inv, listOf(some(staff)) + runes, listOf(some(attuned)))) {
            mes("You need ${row.runes} runes to attune that staff.")
            return
        }
        mes("The crystal ball glows and your staff is attuned.")
    }

    private companion object {
        val TELESCOPE_LOCS = listOf("loc.poh_telescope_1", "loc.poh_telescope_2", "loc.poh_telescope_3")

        val ELEMENT_RUNES = listOf("obj.airrune", "obj.waterrune", "obj.earthrune", "obj.firerune")
    }
}
