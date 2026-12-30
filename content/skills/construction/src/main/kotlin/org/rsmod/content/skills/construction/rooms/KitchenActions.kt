package org.rsmod.content.skills.construction.rooms

import dev.openrune.types.ItemServerType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBoost
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.table.construction.ConstructionBarrelRow
import org.rsmod.api.table.construction.ConstructionTeaRow
import org.rsmod.content.skills.construction.servants.ObjCount
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class KitchenActions : PluginScript() {

    override fun ScriptContext.startup() {
        for (row in ConstructionBarrelRow.all()) {
            onOpLocU(row.barrelGameval, "obj.beer_glass") { fillFromBarrel(row) }
        }

        for (name in SINK_LOCS) {
            onOpLocU(name, "obj.poh_kettle_empty") { fillKettleAtSink() }
            onOpLocU(name, "obj.bucket_empty") { fillAtSink("obj.bucket_empty", "obj.bucket_water", "bucket") }
            onOpLocU(name, "obj.vial_empty") { fillAtSink("obj.vial_empty", "obj.vial_water", "vial") }
            onOpLocU(name, "obj.jug_empty") { fillAtSink("obj.jug_empty", "obj.jug_water", "jug") }
        }

        for (tea in ConstructionTeaRow.all()) {
            onOpHeldU(tea.teapotEmptyGameval, "obj.poh_tea_leaves") { teapotAddLeaves(tea) }
            onOpHeldU(tea.teapotLeavesGameval, "obj.poh_kettle_boiled") { brewTea(tea) }
            for ((index, teapot) in tea.teapotDosesGamevals.withIndex()) {
                onOpHeldU(teapot, tea.cupEmptyGameval) { pourTea(tea, index) }
            }
            onOpHeldU(tea.cupTeaGameval, "obj.bucket_milk") { addMilk(tea) }
            onOpHeld1(tea.cupTeaGameval) { drinkTea(tea, tea.cupTea) }
            onOpHeld1(tea.cupMilkyGameval) { drinkTea(tea, tea.cupMilky) }
        }

        for (stoveName in BOILABLE_STOVES) {
            onOpLocU(stoveName, "obj.poh_kettle_water") { boilKettle() }
        }
    }

    private suspend fun ProtectedAccess.fillFromBarrel(row: ConstructionBarrelRow) {
        val amount = countDialog("How many glasses would you like to fill?")
        repeat(amount) {
            if (!swap(listOf(some("obj.beer_glass")), listOf(some(row.ale)))) {
                mes("You've run out of glasses.")
                return
            }
            anim(row.pourAnimGameval)
            delay(2)
        }
    }

    private fun ProtectedAccess.fillKettleAtSink() {
        if (!swap(listOf(some("obj.poh_kettle_empty")), listOf(some("obj.poh_kettle_water")))) return
        mes("You fill the kettle with water.")
    }

    private fun ProtectedAccess.fillAtSink(emptyObj: String, filledObj: String, name: String) {
        if (!swap(listOf(some(emptyObj)), listOf(some(filledObj)))) return
        mes("You fill the $name with water.")
    }

    private suspend fun ProtectedAccess.boilKettle() {
        anim("seq.human_cooking")
        delay(2)
        if (!swap(listOf(some("obj.poh_kettle_water")), listOf(some("obj.poh_kettle_boiled")))) return
        mes("You boil the water in the kettle.")
    }

    private fun ProtectedAccess.teapotAddLeaves(tea: ConstructionTeaRow) {
        val taken = listOf(some("obj.poh_tea_leaves"), some(tea.teapotEmpty))
        if (!swap(taken, listOf(some(tea.teapotLeaves)))) return
        mes("You add tea leaves to the teapot.")
    }

    private fun ProtectedAccess.brewTea(tea: ConstructionTeaRow) {
        val taken = listOf(some("obj.poh_kettle_boiled"), some(tea.teapotLeaves))
        val given = listOf(some("obj.poh_kettle_empty"), some(tea.teapotDoses.last()))
        if (!swap(taken, given)) return
        mes("You pour the hot water into the teapot.")
    }

    private fun ProtectedAccess.pourTea(tea: ConstructionTeaRow, doses: Int) {
        val emptier = tea.teapotDoses.getOrNull(doses - 1) ?: tea.teapotEmpty
        val taken = listOf(some(tea.teapotDoses[doses]), some(tea.cupEmpty))
        if (!swap(taken, listOf(some(emptier), some(tea.cupTea)))) return
        mes("You pour a cup of tea.")
    }

    private fun ProtectedAccess.addMilk(tea: ConstructionTeaRow) {
        val taken = listOf(some(tea.cupTea), some("obj.bucket_milk"))
        if (!swap(taken, listOf(some(tea.cupMilky), some("obj.bucket_empty")))) return
        mes("You add some milk to the tea.")
    }

    private fun ProtectedAccess.drinkTea(tea: ConstructionTeaRow, cup: ItemServerType) {
        if (!swap(listOf(some(cup)), listOf(some(tea.cupEmpty)))) return
        anim("seq.human_eat")
        player.statBoost("stat.construction", tea.boost, 0)
        mes("You drink the tea. It's tasty and refreshing.")
    }

    private fun ProtectedAccess.swap(take: List<ObjCount>, give: List<ObjCount>): Boolean =
        exchange(player, inv, take, give)

    private companion object {
        val SINK_LOCS = listOf("loc.poh_sink_1", "loc.poh_sink_2", "loc.poh_sink_3", "loc.poh_sink_4")

        val BOILABLE_STOVES = listOf("loc.poh_stove_2", "loc.poh_stove_3", "loc.poh_stove_4", "loc.poh_stove_5", "loc.poh_stove_6", "loc.poh_stove_7")
    }
}
