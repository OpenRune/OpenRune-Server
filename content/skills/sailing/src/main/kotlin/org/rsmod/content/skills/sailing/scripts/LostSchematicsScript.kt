package org.rsmod.content.skills.sailing.scripts

import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.skills.sailing.LostSchematics
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class LostSchematicsScript : PluginScript() {
    override fun ScriptContext.startup() {
        for (schematic in LostSchematics.all) {
            onOpHeld1(schematic.obj) { readSchematic(schematic, it.slot) }
            val map = schematic.map
            if (map != null) {
                onOpHeld1(map) { mes(schematic.directions ?: "") }
            }
            val box = schematic.box
            if (box != null) {
                onOpLoc1(box.closed) { openLockbox(schematic, box) }
            }
        }
    }

    private suspend fun ProtectedAccess.openLockbox(
        schematic: LostSchematics.Schematic,
        box: LostSchematics.Lockbox,
    ) {
        if (player.vars[box.unlocked] > 0 || LostSchematics.unavailable(this, schematic)) {
            mes(EMPTY)
            return
        }
        if (!LostSchematics.owns(this, box.key)) {
            mes(LOCKED)
            return
        }
        if (inv.freeSpace() == 0) {
            mes(LostSchematics.NO_ROOM)
            return
        }
        invDel(inv, box.key, 1)
        player.setVarbit(box.unlocked, 1)
        invAdd(inv, schematic.obj, 1)
        objbox(schematic.obj, FOUND)
    }

    private fun ProtectedAccess.readSchematic(schematic: LostSchematics.Schematic, slot: Int) {
        if (player.vars[schematic.varbit] > 0) {
            mes(ALREADY_READ)
            return
        }
        invDel(inv, schematic.obj, 1, slot = slot)
        player.setVarbit(schematic.varbit, 1)
        mes("You read the schematic and learn how to build ${schematic.teaches}.")
    }

    private companion object {
        const val EMPTY = "The lockbox is empty."
        const val LOCKED = "The lockbox is locked."
        const val FOUND = "You unlock the box and find a lost schematic!"
        const val ALREADY_READ = "You have already read this schematic."
    }
}
