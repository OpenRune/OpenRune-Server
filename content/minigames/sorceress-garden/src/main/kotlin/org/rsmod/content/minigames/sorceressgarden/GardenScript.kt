package org.rsmod.content.minigames.sorceressgarden

import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.thievingLvl
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.table.SorceressGardenRow
import org.rsmod.content.generic.locs.doors.DoorTranslations
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GardenScript : PluginScript() {
    override fun ScriptContext.startup() {
        for (garden in SorceressGardenRow.all()) {
            onOpLoc1(garden.gate.internalName) { passGate(it.loc, garden) }
        }
        onOpLoc1("loc.100_osman_fountain") { drinkFromFountain() }
        onOpLoc1("loc.sorceress_shelves") { searchShelves() }
    }

    private suspend fun ProtectedAccess.passGate(gate: BoundLocInfo, garden: SorceressGardenRow) {
        arriveDelay()
        val inside = DoorTranslations.translateOpen(gate.coords, gate.shape, gate.angle)
        val isLeaving = coords == inside
        if (!isLeaving && player.thievingLvl < garden.level) {
            // UNVERIFIED: wording.
            mes("You need a Thieving level of ${garden.level} to pick the lock of this gate.")
            return
        }
        // UNVERIFIED: that the gate stays shut, and its sound, were only seen on a Leagues world.
        delay(1)
        teleport(if (isLeaving) gate.coords else inside, TeleportType.Exempt)
        soundSynth("synth.iron_door_open")
    }

    private suspend fun ProtectedAccess.drinkFromFountain() {
        arriveDelay()
        anim("seq.100_osman_fountain_drink")
        delay(DRINK_TICKS)
        telejump(BESIDE_APPRENTICE, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.searchShelves() {
        arriveDelay()
        mes("You search the shelves ...")
        delay(SEARCH_TICKS)
        if (invAdd(inv, "obj.beer_glass").failure) {
            // UNVERIFIED: wording.
            mes("You don't have enough inventory space.")
            return
        }
        mes("... and among the strange paraphernalia, you find an empty beer glass.")
    }

    private companion object {
        const val SEARCH_TICKS = 4

        // UNVERIFIED: how long drinking takes.
        const val DRINK_TICKS = 8
        val BESIDE_APPRENTICE = CoordGrid(3321, 3141)
    }
}
