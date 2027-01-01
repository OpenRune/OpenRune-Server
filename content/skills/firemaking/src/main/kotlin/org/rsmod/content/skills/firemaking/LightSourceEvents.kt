package org.rsmod.content.skills.firemaking

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.firemakingLvl
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.table.LightSourcesRow
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class LightSourceEvents : PluginScript() {

    override fun ScriptContext.startup() {
        LightSourcesRow.all().forEach { row ->
            onOpHeldU("obj.tinderbox", row.unlitGameval) { light(row, it.secondSlot) }
            onExtinguish(row)
        }
    }

    private fun ScriptContext.onExtinguish(row: LightSourcesRow) {
        when (val option = row.lit.interfaceOptions.indexOf("Extinguish")) {
            0 -> onOpHeld1(row.lit) { extinguish(row, it.slot) }
            1 -> onOpHeld2(row.lit) { extinguish(row, it.slot) }
            2 -> onOpHeld3(row.lit) { extinguish(row, it.slot) }
            3 -> onOpHeld4(row.lit) { extinguish(row, it.slot) }
            else -> error("No option to put out ${row.litGameval}: $option")
        }
    }

    private fun ProtectedAccess.light(source: LightSourcesRow, slot: Int) {
        if (player.firemakingLvl < source.level) {
            mes("You need a Firemaking level of ${source.level} to light this.")
            return
        }
        if (invReplaceSlot(inv, slot, 1, source.lit).failure) {
            return
        }
        val noun = source.noun ?: return
        spam("You light the $noun.")
        soundSynth("synth.skill_light_candle")
    }

    private fun ProtectedAccess.extinguish(source: LightSourcesRow, slot: Int) {
        if (invReplaceSlot(inv, slot, 1, source.unlit).failure) {
            return
        }
        val noun = source.noun ?: return
        spam("You extinguish the $noun.")
    }
}
