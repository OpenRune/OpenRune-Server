package org.rsmod.content.skills.construction.rooms

import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.PohVars.pohBuildingMode
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ParlourActions @Inject constructor(
    private val locRepo: LocRepository,
) : PluginScript() {

    override fun ScriptContext.startup() {
        for ((unlit, lit) in FIREPLACES) {
            val id = PohLocResolver.requireLocId(unlit, op = 1, action = "Light fireplace")
            onProtectedEvent<LocEvents.Op1>(id) { lightFireplace(it.loc, unlit, lit) }
        }
    }

    private suspend fun ProtectedAccess.lightFireplace(loc: BoundLocInfo, unlit: String, lit: String) {
        if (player.pohBuildingMode) {
            mes("You can't do this in building mode.")
            return
        }
        if (!inv.contains("obj.tinderbox")) {
            mes("You need a tinderbox to light the fireplace.")
            return
        }
        anim("seq.poh_fireplace_light")
        delay(2)
        @Suppress("DEPRECATION")
        locRepo.add(loc.coords, lit, FIRE_DURATION, loc.angle, loc.shape) {
            locRepo.add(loc.coords, unlit, Int.MAX_VALUE, loc.angle, loc.shape)
        }
        mes("You light the fireplace.")
    }

    private companion object {
        private const val FIRE_DURATION = 250

        val FIREPLACES = listOf(
            "loc.poh_fireplace_1" to "loc.poh_fireplace_1_lit",
            "loc.poh_fireplace_2" to "loc.poh_fireplace_2_lit",
            "loc.poh_fireplace_3" to "loc.poh_fireplace_3_lit",
        )
    }
}
