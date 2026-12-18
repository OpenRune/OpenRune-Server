package org.rsmod.content.skills.fletching

import dev.or2.central.account.Rights
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.output.mes
import org.rsmod.api.script.onCommand
import org.rsmod.game.cheat.Cheat
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Spawns whatever a fletching flow needs, read straight off the packed tables so it cannot drift
 * from the recipes it is meant to test.
 *
 * `::fk` on its own gives the tools. `::fk <filter> [page] [sets]` matches the filter against each
 * recipe's output and category, then gives the inputs those recipes want. A filter usually wants
 * more materials than an inventory holds, so they are handed out a page at a time.
 */
class FletchingTestCommands : PluginScript() {
    override fun ScriptContext.startup() {
        onCommand("fk") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Spawn the materials and tools for a fletching flow"
            invalidArgs = "Use as ::fk [filter] [page] [sets] (ex: ::fk crossbow_stock 2)"
            cheat { kit() }
        }
        onCommand("fletchspool") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Give the bowstring spool and set its stored strings"
            invalidArgs = "Use as ::fletchspool [strings] [spools] (ex: ::fletchspool 500 2)"
            cheat { spool() }
        }
        onCommand("fletchmask") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Give the greenman mask and the leaves for every style"
            invalidArgs = "Use as ::fletchmask [unlock] (ex: ::fletchmask unlock)"
            cheat { mask() }
        }
    }

    private fun Cheat.kit() {
        val filter = args.getOrNull(0)?.lowercase()
        val page = args.getOrNull(1)?.toIntOrNull() ?: 1
        val sets = args.getOrNull(2)?.toIntOrNull() ?: DEFAULT_SETS
        if (filter == null || filter == "tools") {
            TOOLS.forEach { player.invAdd(player.inv, it, 1, strict = false) }
            player.mes("Spawned the fletching tools. Filters: ${FAMILIES.keys.joinToString(", ")}")
            player.mes("Or any output name, e.g. ::fk shortbow, ::fk bolts")
            return
        }

        val matches = recipesFor(filter)
        if (matches.isEmpty()) {
            player.mes("No fletching recipe matches '$filter'.")
            return
        }

        val wanted = LinkedHashMap<String, Int>()
        for (recipe in matches) {
            recipe.tool?.let { tool -> wanted[tool] = maxOf(wanted[tool] ?: 0, 1) }
            for (material in recipe.inputs) {
                val obj = material.obj.internalName
                wanted[obj] = maxOf(wanted[obj] ?: 0, material.count * sets)
            }
        }

        val materials = wanted.entries.toList()
        val perPage = player.inv.freeSpace()
        if (perPage <= 0) {
            player.mes("Your inventory is full - clear it before spawning materials.")
            return
        }
        val pages = (materials.size + perPage - 1) / perPage
        val current = page.coerceIn(1, pages)
        for ((obj, count) in materials.drop((current - 1) * perPage).take(perPage)) {
            player.invAdd(player.inv, obj, count, strict = false)
        }
        player.mes("'$filter' page $current/$pages, x$sets each.")
        if (pages > 1) {
            val next = if (current < pages) current + 1 else 1
            player.mes("Empty your inventory, then ::fk $filter $next for the next page.")
        }
    }

    private fun Cheat.spool() {
        val strings = args.getOrNull(0)?.toIntOrNull() ?: 250
        val spools = args.getOrNull(1)?.toIntOrNull()
        player.invAdd(player.inv, SPOOL, 1, strict = false)
        if (spools != null) {
            player.spoolsCombined = (spools - 1).coerceIn(0, MAX_SPOOLS - 1)
        }
        val capacity = spoolCapacity(player)
        player.spoolStrings = strings.coerceIn(0, capacity)
        player.mes("Spool holds ${player.spoolStrings} of a possible $capacity.")
    }

    private fun Cheat.mask() {
        player.invAdd(player.inv, MASK, 1, strict = false)
        for (leaf in LEAVES) {
            player.invAdd(player.inv, leaf, 300, strict = false)
        }
        if (args.getOrNull(0)?.lowercase() == "unlock") {
            player.greenmanStyles = ALL_STYLES
            player.mes("Gave the mask with every style unlocked.")
        } else {
            player.mes("Gave the mask and 300 of each leaf. Use 'unlock' to unlock every style.")
        }
    }

    private fun recipesFor(filter: String): List<FletchingRecipe> {
        FAMILIES[filter]?.let { return it() }
        return ALL_RECIPES.filter { recipe ->
            filter in recipe.output.internalName || filter in recipe.category.lowercase()
        }
    }

    private companion object {
        private const val DEFAULT_SETS = 5
        private const val SPOOL = "obj.bowstring_spool"
        private const val MASK = "obj.greenman_mask"
        private const val ALL_STYLES = 0b111111
        private const val MAX_SPOOLS = 6

        private val TOOLS =
            listOf(
                "obj.knife",
                "obj.fletching_knife",
                "obj.chisel",
                "obj.hammer",
                "obj.bowstring_spool",
            )

        private val LEAVES =
            listOf(
                "obj.leaves",
                "obj.leaves_oak",
                "obj.leaves_willow",
                "obj.leaves_maple",
                "obj.leaves_yew",
                "obj.leaves_magic",
            )

        private val FAMILIES: Map<String, () -> List<FletchingRecipe>> =
            mapOf(
                "cutting" to { FletchingDefinitions.cutting },
                "stringing" to { FletchingDefinitions.stringing },
                "attaching" to { FletchingDefinitions.attaching },
                "gemtips" to { FletchingDefinitions.gemTips },
                "assembly" to { FletchingDefinitions.assembly },
            )

        private val ALL_RECIPES: List<FletchingRecipe> by lazy {
            FletchingDefinitions.cutting +
                FletchingDefinitions.stringing +
                FletchingDefinitions.attaching +
                FletchingDefinitions.gemTips +
                FletchingDefinitions.assembly
        }
    }
}
