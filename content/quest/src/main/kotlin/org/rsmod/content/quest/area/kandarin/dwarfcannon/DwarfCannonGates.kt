package org.rsmod.content.quest.area.kandarin.dwarfcannon

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.generic.locs.doors.DoorTranslations
import org.rsmod.content.generic.locs.doors.swingDoubleThrough
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DwarfCannonGates @Inject constructor(private val locRepo: LocRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(LEFT) { openGate(it.loc, clickedLeft = true) }
        onOpLoc1(RIGHT) { openGate(it.loc, clickedLeft = false) }
    }

    private suspend fun ProtectedAccess.openGate(clicked: BoundLocInfo, clickedLeft: Boolean) {
        val shape = clicked.shape
        val angle = clicked.angle
        val leftTile =
            if (clickedLeft) {
                clicked.coords
            } else {
                DoorTranslations.translateCloseOpposite(clicked.coords, shape, angle)
            }
        val rightTile = DoorTranslations.translateClose(leftTile, shape, angle)
        swingDoubleThrough(
            locRepo,
            left = locRepo.findExact(leftTile, shape),
            leftOpen = LEFT_OPEN,
            right = locRepo.findExact(rightTile, shape),
            rightOpen = RIGHT_OPEN,
            clicked = clicked,
            sound = OPEN_SOUND,
            openTicks = OPEN_TICKS,
        )
    }

    private companion object {
        const val LEFT = "loc.mcannon_dwarf_railing_gate_mir"
        const val LEFT_OPEN = "loc.mcannon_dwarf_railing_gate_mir_inact"
        const val RIGHT = "loc.mcannon_dwarf_railing_gate"
        const val RIGHT_OPEN = "loc.mcannon_dwarf_railing_gate_inact"
        const val OPEN_SOUND = "synth.door_open"

        const val OPEN_TICKS = 3
    }
}
