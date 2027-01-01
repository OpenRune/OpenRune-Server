package org.rsmod.content.skills.sailing

import org.rsmod.api.player.hook.SpadeDigHook
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.entity.Player

/**
 * used it, or owns or knows the schematic digs up nothing.
 */
public class LostSchematicDig : SpadeDigHook {
    override fun claims(player: Player): Boolean = at(player) != null

    override suspend fun ProtectedAccess.dig() {
        val schematic = at(player) ?: return
        val box = schematic.box ?: return
        val spent =
            player.vars[box.unlocked] > 0 ||
                LostSchematics.unavailable(this, schematic) ||
                LostSchematics.owns(this, box.key)
        if (spent) {
            mes(NOTHING)
            return
        }
        if (inv.freeSpace() == 0) {
            mes(LostSchematics.NO_ROOM)
            return
        }
        invAdd(inv, box.key, 1)
        objbox(box.key, FOUND)
    }

    private fun at(player: Player): LostSchematics.Schematic? {
        val coords = player.coords
        if (coords.level != 0) {
            return null
        }
        return LostSchematics.all.firstOrNull { schematic ->
            val box = schematic.box
            box != null && box.digX == coords.x && box.digZ == coords.z
        }
    }

    private companion object {
        const val FOUND = "You dig up a small key."
        const val NOTHING = "You dig a hole in the ground... but find nothing."
    }
}
