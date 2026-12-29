package org.rsmod.content.minigames.sorceressgarden

import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.stat.thievingLvl
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.table.SorceressGardenRow
import org.rsmod.content.generic.locs.lockpick.WallCrossing
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GardenScript @Inject constructor(private val locRepo: LocRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        for (garden in SorceressGardenRow.all()) {
            onOpLoc1(garden.gate.internalName) { passGate(it.loc, garden) }
        }
        onOpLoc1("loc.100_osman_fountain") { drinkFromFountain() }
        onOpLoc1("loc.sorceress_shelves") { searchShelves() }
    }

    private suspend fun ProtectedAccess.passGate(gate: BoundLocInfo, garden: SorceressGardenRow) {
        arriveDelay()
        val inside = WallCrossing.across(gate.coords, gate.coords, gate.angleId)
        val route = if (coords == inside) listOf(gate.coords) else listOf(gate.coords, inside)
        if (coords != inside && player.thievingLvl < garden.level) {
            // UNVERIFIED: wording.
            mes("You need a Thieving level of ${garden.level} to pick the lock of this gate.")
            return
        }
        locRepo.del(gate, OPEN_TICKS)
        locRepo.add(inside, garden.openGate.internalName, OPEN_TICKS, gate.turnAngle(), gate.shape)
        soundSynth("synth.gate_open")
        delay(1)
        forcedWalk(route.filter { it != coords }, crossTiles = route.size)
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
        const val OPEN_TICKS = 3
        const val SEARCH_TICKS = 4

        /** With the tick to arrive, this makes the 9 ticks that the Shortest Path plugin lists. */
        const val DRINK_TICKS = 8
        val BESIDE_APPRENTICE = CoordGrid(3321, 3141)
    }
}
