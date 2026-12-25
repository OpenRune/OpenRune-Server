package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBoost
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class KitchenActions : PluginScript() {

    override fun ScriptContext.startup() {
        for ((locNames, items) in SHELF_TIERS + LARDER_TIERS) {
            for (locName in locNames) {
                val id = PohLocResolver.requireLocId(locName, op = 1, action = "Search shelves")
                onProtectedEvent<LocEvents.Op1>(id) { dispense(items) }
            }
        }

        for (barrel in BARRELS) {
            onOpLocU(barrel.loc, "obj.beer_glass") { fillFromBarrel(barrel.ale, barrel.pourAnim) }
        }

        for (name in SINK_LOCS) {
            onOpLocU(name, "obj.poh_kettle_empty") { fillKettleAtSink() }
            onOpLocU(name, "obj.bucket_empty") { fillAtSink("obj.bucket_empty", "obj.bucket_water", "bucket") }
            onOpLocU(name, "obj.vial_empty") { fillAtSink("obj.vial_empty", "obj.vial_water", "vial") }
            onOpLocU(name, "obj.jug_empty") { fillAtSink("obj.jug_empty", "obj.jug_water", "jug") }
        }

        for (tea in TEA_TYPES) {
            onOpHeldU(tea.teapotEmpty, "obj.poh_tea_leaves") { teapotAddLeaves(tea) }
            onOpHeldU(tea.teapotLeaves, "obj.poh_kettle_boiled") { brewTea(tea) }
            for (dose in 1..4) {
                onOpHeldU(tea.teapotDoses[dose - 1], tea.cupEmpty) { pourTea(tea, dose) }
            }
            onOpHeldU(tea.cupTea, "obj.bucket_milk") { addMilk(tea) }
            onOpHeld1(tea.cupTea) { drinkTea(it.slot, tea) }
            onOpHeld1(tea.cupMilky) { drinkTea(it.slot, tea) }
        }

        for (stoveName in BOILABLE_STOVES) {
            onOpLocU(stoveName, "obj.poh_kettle_water") { boilKettle() }
        }
    }

    private suspend fun ProtectedAccess.dispense(items: List<Item>) {
        val chosen = selectItem(items) ?: return
        if (inv.freeSpace() < 1) {
            mes("You need some more free inventory space to take this.")
            return
        }
        val amount = countDialog("How many would you like to take?")
        val take = minOf(amount, inv.freeSpace())
        if (take <= 0) {
            mes("You don't have enough free space to take this.")
            return
        }
        player.invAdd(inv, chosen.obj, take)
    }

    private suspend fun ProtectedAccess.selectItem(items: List<Item>): Item? {
        if (items.size <= 5) {
            return chooseFrom("What would you like to take?", items.map { it.label to it })
        }
        var page = 0
        while (true) {
            val opts: List<Pair<String, Any>> =
                if (page == 0) {
                    items.take(4).map { it.label to (it as Any) } + ("Next selection." to Next)
                } else {
                    items.drop(4).map { it.label to (it as Any) } + ("Previous selection." to Prev)
                }
            when (val chosen = chooseFrom("What would you like to take?", opts)) {
                Next -> page = 1
                Prev -> page = 0
                is Item -> return chosen
                else -> return null
            }
        }
    }

    private suspend fun <T> ProtectedAccess.chooseFrom(title: String, opts: List<Pair<String, T>>): T =
        when (opts.size) {
            1 -> opts[0].second
            2 -> choice2(opts[0].first, opts[0].second, opts[1].first, opts[1].second, title = title)
            3 -> choice3(
                opts[0].first, opts[0].second, opts[1].first, opts[1].second,
                opts[2].first, opts[2].second, title = title,
            )
            4 -> choice4(
                opts[0].first, opts[0].second, opts[1].first, opts[1].second,
                opts[2].first, opts[2].second, opts[3].first, opts[3].second, title = title,
            )
            else -> choice5(
                opts[0].first, opts[0].second, opts[1].first, opts[1].second,
                opts[2].first, opts[2].second, opts[3].first, opts[3].second,
                opts[4].first, opts[4].second, title = title,
            )
        }

    private suspend fun ProtectedAccess.fillFromBarrel(aleObj: String, pourAnim: String) {
        val amount = countDialog("How many glasses would you like to fill?")
        if (amount <= 0) return
        var filled = 0
        while (filled < amount) {
            if (inv.count("obj.beer_glass") < 1) {
                mes("You've run out of glasses.")
                break
            }
            anim(pourAnim)
            invDel(inv, "obj.beer_glass", 1)
            player.invAdd(inv, aleObj, 1)
            filled++
            delay(2)
        }
    }

    private fun ProtectedAccess.fillKettleAtSink() {
        invDel(inv, "obj.poh_kettle_empty", 1)
        player.invAdd(inv, "obj.poh_kettle_water", 1)
        mes("You fill the kettle with water.")
    }

    private fun ProtectedAccess.fillAtSink(emptyObj: String, filledObj: String, name: String) {
        invDel(inv, emptyObj, 1)
        player.invAdd(inv, filledObj, 1)
        mes("You fill the $name with water.")
    }

    private suspend fun ProtectedAccess.boilKettle() {
        invDel(inv, "obj.poh_kettle_water", 1)
        anim("seq.human_cooking")
        delay(2)
        player.invAdd(inv, "obj.poh_kettle_boiled", 1)
        mes("You boil the water in the kettle.")
    }

    private fun ProtectedAccess.teapotAddLeaves(tea: TeaType) {
        invDel(inv, "obj.poh_tea_leaves", 1)
        invDel(inv, tea.teapotEmpty, 1)
        player.invAdd(inv, tea.teapotLeaves, 1)
        mes("You add tea leaves to the teapot.")
    }

    private fun ProtectedAccess.brewTea(tea: TeaType) {
        invDel(inv, "obj.poh_kettle_boiled", 1)
        invDel(inv, tea.teapotLeaves, 1)
        player.invAdd(inv, "obj.poh_kettle_empty", 1)
        player.invAdd(inv, tea.teapotDoses[3], 1)
        mes("You pour the hot water into the teapot.")
    }

    private fun ProtectedAccess.pourTea(tea: TeaType, currentDose: Int) {
        invDel(inv, tea.teapotDoses[currentDose - 1], 1)
        invDel(inv, tea.cupEmpty, 1)
        if (currentDose > 1) {
            player.invAdd(inv, tea.teapotDoses[currentDose - 2], 1)
        } else {
            player.invAdd(inv, tea.teapotEmpty, 1)
        }
        player.invAdd(inv, tea.cupTea, 1)
        mes("You pour a cup of tea.")
    }

    private fun ProtectedAccess.addMilk(tea: TeaType) {
        invDel(inv, tea.cupTea, 1)
        invDel(inv, "obj.bucket_milk", 1)
        player.invAdd(inv, tea.cupMilky, 1)
        player.invAdd(inv, "obj.bucket_empty", 1)
        mes("You add some milk to the tea.")
    }

    private fun ProtectedAccess.drinkTea(slot: Int, tea: TeaType) {
        anim("seq.human_eat")
        val obj = inv[slot] ?: return
        val type = ServerCacheManager.getItem(obj.id) ?: return
        invDel(inv, type.internalName, 1)
        player.invAdd(inv, tea.cupEmpty, 1)
        player.statBoost("stat.construction", tea.boost, 0)
        mes("You drink the tea. It's tasty and refreshing.")
    }

    private data class Barrel(val loc: String, val ale: String, val pourAnim: String)

    private data class Item(val label: String, val obj: String)

    private object Next

    private object Prev

    data class TeaType(
        val cupEmpty: String,
        val cupTea: String,
        val cupMilky: String,
        val teapotEmpty: String,
        val teapotLeaves: String,
        val teapotDoses: List<String>,
        val boost: Int,
    )

    private companion object {
        val TEA_TYPES = listOf(
            TeaType(
                cupEmpty = "obj.poh_claycup_empty",
                cupTea = "obj.poh_claycup_tea",
                cupMilky = "obj.poh_claycup_tea_milky",
                teapotEmpty = "obj.poh_teapot_clay_empty",
                teapotLeaves = "obj.poh_teapot_clay_leaves",
                teapotDoses = listOf("obj.poh_teapot_clay_1", "obj.poh_teapot_clay_2", "obj.poh_teapot_clay_3", "obj.poh_teapot_clay_4"),
                boost = 1,
            ),
            TeaType(
                cupEmpty = "obj.poh_chinacup_empty",
                cupTea = "obj.poh_chinacup_tea",
                cupMilky = "obj.poh_chinacup_tea_milky",
                teapotEmpty = "obj.poh_teapot_porcelain_empty",
                teapotLeaves = "obj.poh_teapot_porcelain_leaves",
                teapotDoses = listOf("obj.poh_teapot_porcelain_1", "obj.poh_teapot_porcelain_2", "obj.poh_teapot_porcelain_3", "obj.poh_teapot_porcelain_4"),
                boost = 2,
            ),
            TeaType(
                cupEmpty = "obj.poh_giltchinacup_empty",
                cupTea = "obj.poh_giltchinacup_tea",
                cupMilky = "obj.poh_giltchinacup_tea_milky",
                teapotEmpty = "obj.poh_teapot_giltporcelain_empty",
                teapotLeaves = "obj.poh_teapot_giltporcelain_leaves",
                teapotDoses = listOf("obj.poh_teapot_giltporcelain_1", "obj.poh_teapot_giltporcelain_2", "obj.poh_teapot_giltporcelain_3", "obj.poh_teapot_giltporcelain_4"),
                boost = 3,
            ),
        )

        private const val KETTLE = "obj.poh_kettle_empty"
        private const val CLAY_TEAPOT = "obj.poh_teapot_clay_empty"
        private const val PORCELAIN_TEAPOT = "obj.poh_teapot_porcelain_empty"
        private const val GILT_TEAPOT = "obj.poh_teapot_giltporcelain_empty"
        private const val CLAY_CUP = "obj.poh_claycup_empty"
        private const val PORCELAIN_CUP = "obj.poh_chinacup_empty"
        private const val GILT_CUP = "obj.poh_giltchinacup_empty"
        private const val BEER_GLASS = "obj.beer_glass"
        private const val BOWL = "obj.bowl_empty"
        private const val CAKE_TIN = "obj.cake_tin"
        private const val PIE_DISH = "obj.piedish"
        private const val EMPTY_POT = "obj.pot_empty"
        private const val CHEFS_HAT = "obj.chefs_hat"
        private const val TEA_LEAVES = "obj.poh_tea_leaves"
        private const val MILK = "obj.bucket_milk"
        private const val EGG = "obj.egg"
        private const val FLOUR = "obj.pot_flour"
        private const val POTATO = "obj.potato"
        private const val GARLIC = "obj.garlic"
        private const val ONION = "obj.onion"
        private const val CHEESE = "obj.cheese"

        private fun shelf(vararg items: Item) = items.toList()

        val SHELF_TIERS = listOf(
            listOf("loc.poh_kitchen_shelves_1", "loc.poh_kitchen_crockery_1") to shelf(
                Item("A kettle.", KETTLE), Item("A teapot.", CLAY_TEAPOT), Item("A clay cup.", CLAY_CUP),
            ),
            listOf("loc.poh_kitchen_shelves_2", "loc.poh_kitchen_crockery_2") to shelf(
                Item("A kettle.", KETTLE), Item("A teapot.", CLAY_TEAPOT), Item("A clay cup.", CLAY_CUP),
                Item("An empty beer glass.", BEER_GLASS),
            ),
            listOf("loc.poh_kitchen_shelves_3", "loc.poh_kitchen_crockery_3") to shelf(
                Item("A kettle.", KETTLE), Item("A teapot.", PORCELAIN_TEAPOT), Item("A porcelain cup.", PORCELAIN_CUP),
                Item("An empty beer glass.", BEER_GLASS), Item("A cake tin.", CAKE_TIN),
            ),
            listOf("loc.poh_kitchen_shelves_4", "loc.poh_kitchen_crockery_4") to shelf(
                Item("A kettle.", KETTLE), Item("A teapot.", CLAY_TEAPOT), Item("A clay cup.", CLAY_CUP),
                Item("An empty beer glass.", BEER_GLASS), Item("A bowl.", BOWL),
            ),
            listOf("loc.poh_kitchen_shelves_5", "loc.poh_kitchen_crockery_5") to shelf(
                Item("A kettle.", KETTLE), Item("A teapot.", PORCELAIN_TEAPOT), Item("A porcelain cup.", PORCELAIN_CUP),
                Item("An empty beer glass.", BEER_GLASS), Item("A bowl.", BOWL), Item("A cake tin.", CAKE_TIN),
            ),
            listOf("loc.poh_kitchen_shelves_6", "loc.poh_kitchen_crockery_6") to shelf(
                Item("A kettle.", KETTLE), Item("A teapot.", PORCELAIN_TEAPOT), Item("A porcelain cup.", PORCELAIN_CUP),
                Item("An empty beer glass.", BEER_GLASS), Item("A bowl.", BOWL), Item("A pie dish.", PIE_DISH),
                Item("An empty pot.", EMPTY_POT),
            ),
            listOf("loc.poh_kitchen_shelves_7", "loc.poh_kitchen_crockery_7") to shelf(
                Item("A kettle.", KETTLE), Item("A teapot.", GILT_TEAPOT), Item("A porcelain cup.", GILT_CUP),
                Item("An empty beer glass.", BEER_GLASS), Item("A bowl.", BOWL), Item("A pie dish.", PIE_DISH),
                Item("An empty pot.", EMPTY_POT), Item("A Chef's hat.", CHEFS_HAT),
            ),
        )

        val LARDER_TIERS = listOf(
            listOf("loc.poh_larder_1") to shelf(
                Item("Tea leaves.", TEA_LEAVES), Item("A bucket of milk.", MILK),
            ),
            listOf("loc.poh_larder_2") to shelf(
                Item("Tea leaves.", TEA_LEAVES), Item("A bucket of milk.", MILK),
                Item("An egg.", EGG), Item("A pot of flour.", FLOUR),
            ),
            listOf("loc.poh_larder_3") to shelf(
                Item("Tea leaves.", TEA_LEAVES), Item("A bucket of milk.", MILK),
                Item("An egg.", EGG), Item("A pot of flour.", FLOUR),
                Item("A potato.", POTATO), Item("A garlic.", GARLIC),
                Item("An onion.", ONION), Item("Cheese.", CHEESE),
            ),
        )

        val BARRELS = listOf(
            Barrel("loc.poh_barrel_1", "obj.beer", "seq.poh_barrel_use2_beer"),
            Barrel("loc.poh_barrel_2", "obj.cider", "seq.poh_barrel_use2_cider"),
            Barrel("loc.poh_barrel_3", "obj.asgarnian_ale", "seq.poh_barrel_use2_asgarnian_ale"),
            Barrel("loc.poh_barrel_4", "obj.greenmans_ale", "seq.poh_barrel_use2_greenmans_ale"),
            Barrel("loc.poh_barrel_5", "obj.dragon_bitter", "seq.poh_barrel_use2_dragon_bitter"),
            Barrel("loc.poh_barrel_6", "obj.chefs_delight", "seq.poh_barrel_use2_moonlight_mead"),
        )

        val SINK_LOCS = listOf("loc.poh_sink_1", "loc.poh_sink_2", "loc.poh_sink_3", "loc.poh_sink_4")

        val BOILABLE_STOVES = listOf("loc.poh_stove_2", "loc.poh_stove_3", "loc.poh_stove_4", "loc.poh_stove_5", "loc.poh_stove_6", "loc.poh_stove_7")

    }
}
