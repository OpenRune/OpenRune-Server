package org.rsmod.content.skills.cooking

import dev.openrune.rscm.RSCM.asRSCM
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.InvGain
import org.rsmod.api.invtx.invConsumeAndAdd
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeldU
import org.rsmod.content.skills.Material
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DoughMakingEvents : PluginScript() {

    private val waterSources = listOf(
        "obj.jug_water" to "obj.jug_empty",
        "obj.bucket_water" to "obj.bucket_empty",
        "obj.bowl_water" to "obj.bowl_empty",
    )

    override fun ScriptContext.startup() {
        waterSources.forEach { (water, emptyContainer) ->
            onOpHeldU("obj.pot_flour", water) { chooseDough(water, emptyContainer) }
        }
    }

    private suspend fun ProtectedAccess.chooseDough(water: String, emptyContainer: String) {
        val materials = listOf(Material("obj.pot_flour"), Material(water))
        openSkillMulti(SkillMultiConfig(
            verb = "make",
            entries = listOf(
                SkillMultiEntry("obj.bread_dough", materials),
                SkillMultiEntry("obj.pastry_dough", materials),
                SkillMultiEntry("obj.pizza_base", materials),
            ),
        )) { selection ->
            val consume = listOf(
                InvCost("obj.pot_flour".asRSCM(), 1),
                InvCost(water.asRSCM(), 1),
            )
            val byproducts = listOf(
                InvGain("obj.pot_empty".asRSCM(), 1),
                InvGain(emptyContainer.asRSCM(), 1),
            )
            var madeDough = false
            for (i in 0 until selection.amount) {
                val result = player.invConsumeAndAdd(
                    inv, consume, selection.entry.item.id, 1, byproducts,
                )
                if (result.failure) break
                madeDough = true
            }
            if (madeDough) {
                val name = selection.entry.item.name
                mes("You mix the flour and water to make some $name.")
            }
        }
    }
}
