package org.rsmod.content.quest.area.corsaircove

import jakarta.inject.Inject
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerCoordsChanged
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class CorsairCurseScript
@Inject
constructor(
    private val scenes: CurseScenes,
    private val telescope: TelescopeScene,
    private val driftwood: DriftwoodScene,
    private val fight: IthoiFight,
    private val locRepo: LocRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        with(fight) { register() }

        onEvent<SessionStateEvent.PrepareLogin> { scenes.restoreLogin(player) }
        onPlayerLogout { scenes.logout(player) }
        onPlayerCoordsChanged { scenes.closeIfLeft(player) }

        onOpLoc1("loc.corscurs_telescope") { with(telescope) { useTelescope() } }
        for (pile in DRIFTWOOD) {
            onOpLocU(pile, TINDERBOX) { with(driftwood) { lightDriftwood() } }
        }
        onOpLoc1("loc.raids_icedemon_tinderbox") { takeTinderbox(it.loc) }
        onOpLoc1("loc.sand_withspade") { takeSpade(it.loc) }
    }

    private suspend fun ProtectedAccess.takeTinderbox(shelf: BoundLocInfo) {
        if (shelf.coords != TINDERBOX_SHELF) {
            return
        }
        arriveDelay()
        if (inv.isFull()) {
            mes(INVENTORY_FULL)
            return
        }
        anim("seq.human_pickupfloor")
        delay(1)
        if (invAdd(inv, TINDERBOX, 1).success) {
            soundSynth("synth.pick2")
        }
    }

    private suspend fun ProtectedAccess.takeSpade(sand: BoundLocInfo) {
        arriveDelay()
        if (locRepo.findExact(sand.coords, sand.shape)?.id != sand.id) {
            return
        }
        if (invAdd(inv, "obj.spade", 1).failure) {
            mes(INVENTORY_FULL)
            return
        }
        anim("seq.human_pickuptable")
        soundSynth("synth.remove_axe")
        locRepo.change(sand, "loc.sand_withoutspade", SPADE_RETURNS_TICKS)
    }

    private companion object {
        const val TINDERBOX = "obj.tinderbox"
        const val INVENTORY_FULL = "You don't have enough inventory space."
        const val SPADE_RETURNS_TICKS = 13

        val TINDERBOX_SHELF = CoordGrid(2543, 2862, 1)
        val DRIFTWOOD =
            listOf(
                "loc.corscurs_driftwood_multi",
                "loc.corscurs_driftwood_dry",
                "loc.corscurs_driftwood_damp",
            )
    }
}
