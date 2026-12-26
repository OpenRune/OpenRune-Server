package org.rsmod.content.skills.construction.rooms

import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class WorkshopActions : PluginScript() {

    override fun ScriptContext.startup() {
        for ((locName, items) in TOOL_TIERS) {
            val id = PohLocResolver.requireLocId(locName, op = 1, action = "Search tools")
            onProtectedEvent<LocEvents.Op1>(id) { takeTool(items) }
        }
    }

    private suspend fun ProtectedAccess.takeTool(items: List<Item>) {
        val chosen = selectItem(items) ?: return
        if (inv.freeSpace() < 1) {
            mes("You need some more free inventory space to take this.")
            return
        }
        player.invAdd(inv, chosen.obj, 1)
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

    private data class Item(val label: String, val obj: String)

    private object Next

    private object Prev

    private companion object {
        private const val SAW = "obj.poh_saw"
        private const val HAMMER = "obj.hammer"
        private const val CHISEL = "obj.chisel"
        private const val SHEARS = "obj.shears"
        private const val BUCKET = "obj.bucket_empty"
        private const val KNIFE = "obj.knife"
        private const val SPADE = "obj.spade"
        private const val TINDERBOX = "obj.tinderbox"
        private const val BROWN_APRON = "obj.brown_apron"
        private const val GLASSBLOWING_PIPE = "obj.glassblowingpipe"
        private const val NEEDLE = "obj.needle"
        private const val AMULET_MOULD = "obj.amulet_mould"
        private const val NECKLACE_MOULD = "obj.necklace_mould"
        private const val RING_MOULD = "obj.ring_mould"
        private const val HOLY_MOULD = "obj.holy_symbol_mould"
        private const val BRACELET_MOULD = "obj.jewl_bracelet_mould"
        private const val TIARA_MOULD = "obj.tiara_mould"
        private const val RAKE = "obj.rake"
        private const val TROWEL = "obj.gardening_trowel"
        private const val SEED_DIBBER = "obj.dibber"
        private const val WATERING_CAN = "obj.watering_can_8"
        private const val SECATEURS = "obj.secateurs"

        val TOOL_TIERS = listOf(
            "loc.poh_tools1" to listOf(
                Item("A saw.", SAW), Item("A hammer.", HAMMER),
                Item("A chisel.", CHISEL), Item("A pair of shears.", SHEARS),
            ),
            "loc.poh_tools2" to listOf(
                Item("A bucket.", BUCKET), Item("A knife.", KNIFE),
                Item("A spade.", SPADE), Item("A tinderbox.", TINDERBOX),
            ),
            "loc.poh_tools3" to listOf(
                Item("A brown apron.", BROWN_APRON), Item("A glassblowing pipe.", GLASSBLOWING_PIPE),
                Item("A needle.", NEEDLE),
            ),
            "loc.poh_tools4" to listOf(
                Item("An amulet mould.", AMULET_MOULD), Item("A necklace mould.", NECKLACE_MOULD),
                Item("A ring mould.", RING_MOULD), Item("A holy mould.", HOLY_MOULD),
                Item("A bracelet mould.", BRACELET_MOULD), Item("A tiara mould.", TIARA_MOULD),
            ),
            "loc.poh_tools5" to listOf(
                Item("A rake.", RAKE), Item("A spade.", SPADE),
                Item("A trowel.", TROWEL), Item("A seed dibber.", SEED_DIBBER),
                Item("A watering can.", WATERING_CAN), Item("A pair of secateurs.", SECATEURS),
            ),
        )
    }
}
