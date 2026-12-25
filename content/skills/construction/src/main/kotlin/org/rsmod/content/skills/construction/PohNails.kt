package org.rsmod.content.skills.construction

import org.rsmod.game.inv.Inventory

internal object PohNails {
    private const val ANY_NAILS = "obj.any_nails"

    private val BEST_FIRST =
        listOf(
            "obj.nails_dragon",
            "obj.nails_rune",
            "obj.nails_adamant",
            "obj.nails_mithril",
            "obj.nails_black",
            "obj.nails",
            "obj.nails_iron",
            "obj.nails_bronze",
        )

    fun isNailMaterial(material: String): Boolean =
        material == ANY_NAILS || material in BEST_FIRST

    fun count(inv: Inventory, material: String): Int = accepted(material).sumOf(inv::count)

    fun next(inv: Inventory, material: String): String? =
        accepted(material).firstOrNull { inv.count(it) > 0 }

    private fun accepted(material: String): List<String> =
        if (material == ANY_NAILS) BEST_FIRST else listOf(material)
}
