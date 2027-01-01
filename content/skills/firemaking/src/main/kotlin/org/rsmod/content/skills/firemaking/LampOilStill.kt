package org.rsmod.content.skills.firemaking

import dev.openrune.ServerCacheManager
import org.rsmod.api.config.constants
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.table.LightSourcesRow
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private const val RIMMINGTON_STILL = "loc.lamp_oil_still"
private const val DORGESH_KAAN_STILL = "loc.dorgesh_market_still"

private var Player.oilInStill by boolVarBit("varbit.lamp_oil_still_state")
private var Player.repellentInStill by boolVarBit("varbit.ii_lamp_oil_still_smelly")

/** UNVERIFIED: that a still holds oil and repellent at once. The game keeps them in two varbits. */
class LampOilStill : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLocU(RIMMINGTON_STILL, "obj.swamp_tar") {
            if (refineTar(it.invSlot, "There is already lamp oil in the still.")) {
                spam("You refine some swamp tar into lamp oil.")
            }
        }
        onOpLocU(DORGESH_KAAN_STILL, "obj.swamp_tar") {
            if (refineTar(it.invSlot, "There is already oil in the still.")) {
                mes("You refine some swamp tar into lamp oil.")
            }
        }
        for (source in LightSourcesRow.all()) {
            val empty = source.emptyGameval ?: continue
            onOpLocU(RIMMINGTON_STILL, empty) { fill(source, it.invSlot) }
            onOpLocU(DORGESH_KAAN_STILL, empty) { fill(source, it.invSlot) }
        }
        onOpLocU(RIMMINGTON_STILL, "obj.ii_imp_repellent") { refineRepellent() }
        onOpLocU(RIMMINGTON_STILL, "obj.butterfly_jar") { coatJar(it.invSlot) }
    }

    private fun ProtectedAccess.refineTar(slot: Int, alreadyFull: String): Boolean {
        if (player.oilInStill) {
            mes(alreadyFull)
            return false
        }
        if (invDel(inv, "obj.swamp_tar", count = 1, slot = slot).failure) {
            return false
        }
        player.oilInStill = true
        return true
    }

    private fun ProtectedAccess.fill(source: LightSourcesRow, slot: Int) {
        if (!player.oilInStill) {
            mes("You will have to make some oil in the still first.")
            return
        }
        if (invReplaceSlot(inv, slot, 1, source.unlit).success) {
            player.oilInStill = false
            spam("You put some oil in the ${source.noun}.")
        }
    }

    private fun ProtectedAccess.refineRepellent() {
        if (player.repellentInStill) {
            // UNVERIFIED: what a second bottle says.
            mes(constants.dm_default)
            return
        }
        if (invReplace(inv, "obj.ii_imp_repellent", 1, "obj.vial_empty").success) {
            player.repellentInStill = true
            spam("You refine some imp repellent oil. Phew, that's smelly!")
        }
    }

    private fun ProtectedAccess.coatJar(slot: Int) {
        if (!player.repellentInStill) {
            mes("You will have to add some imp repellent oil in the still first.")
            return
        }
        val implingJar = checkNotNull(ServerCacheManager.getItem("obj.ii_impling_jar"))
        if (invReplaceSlot(inv, slot, 1, implingJar).success) {
            player.repellentInStill = false
            spam(
                "You coat the butterfly jar with evil smelling distillate, creating an impling jar."
            )
        }
    }
}
