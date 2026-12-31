package org.rsmod.content.skills.crafting.scripts

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.craftingLvl
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.table.crafting.CraftingHandRow
import org.rsmod.content.skills.crafting.CraftingMode
import org.rsmod.content.skills.crafting.CraftingProduct
import org.rsmod.content.skills.crafting.craftOnce
import org.rsmod.content.skills.crafting.registerHeldCrafting
import org.rsmod.content.skills.crafting.selectCraftingProduct
import org.rsmod.content.skills.crafting.toCraftingProduct
import org.rsmod.content.skills.crafting.util.isKnifeFletching
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class HeldCraftingScript : PluginScript() {
    override fun ScriptContext.startup() {
        val etching = CraftingHandRow.getRow("dbrow.crafting_etch_araxyte_fang")
        val products = CraftingHandRow.all()
            .filterNot { it.rowId == etching.rowId }
            .map { it.toCraftingProduct() }
            .filter { it.section.mode != CraftingMode.SERVICE }
        registerHeldCrafting(products)
        registerFangEtching(etching.toCraftingProduct())

        // Native "Fletch" op on the bark itself shares the knife-on-bark selection/worker.
        val fletching = products.filter { it.isKnifeFletching() }
        for (bark in fletching.flatMap { p -> p.inputs.map { it.internal } }.distinct()) {
            val recipes = fletching.filter { p -> p.inputs.any { it.internal == bark } }
            onOpHeld1(bark) {
                if (inv[it.slot]?.id != it.obj.id) {
                    return@onOpHeld1
                }
                selectCraftingProduct(recipes.first().section, recipes)
            }
        }
    }

    private fun ScriptContext.registerFangEtching(product: CraftingProduct) {
        val fang = product.inputs.single().internal
        val chisel = product.tools.single()
        onOpHeld1(fang) {
            if (inv[it.slot]?.id == it.obj.id) {
                etchFang(product, chisel)
            }
        }
        onOpHeldU(chisel, fang) { etchFang(product, chisel) }
        onOpHeldU(fang, "obj.zenyte_amulet_enchanted") {
            // UNVERIFIED: message box presentation (wiki transcript)
            mesbox("You need to etch the fang in order to use it to craft.")
        }
    }

    private suspend fun ProtectedAccess.etchFang(product: CraftingProduct, chisel: String) {
        // UNVERIFIED: etching dialogue interfaces and effects (wiki transcript)
        when {
            player.craftingLvl < product.level ->
                mesbox("Creating an etched araxyte fang requires level 86 crafting.")
            !inv.contains(chisel) ->
                mesbox("Creating a araxyte fang requires a chisel.")
            else -> {
                delay(product.ticksAt(0))
                craftOnce(product)
            }
        }
    }
}
