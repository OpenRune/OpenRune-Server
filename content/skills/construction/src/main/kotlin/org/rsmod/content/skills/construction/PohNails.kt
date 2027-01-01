package org.rsmod.content.skills.construction

import org.rsmod.api.enums.PohEnums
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

    private val bendChances: Map<String, Int?> =
        PohEnums.poh_nail_bend_chances.backing.mapKeys { it.key.internalName }

    /** How many in a hundred of these nails bend instead of going in. */
    fun bendChance(nail: String): Int = checkNotNull(bendChances[nail]) { "No bend chance: $nail" }

    fun count(inv: Inventory, material: String): Int = accepted(material).sumOf(inv::count)

    fun next(inv: Inventory, material: String): String? =
        accepted(material).firstOrNull { inv.count(it) > 0 }

    private fun accepted(material: String): List<String> =
        if (material == ANY_NAILS) BEST_FIRST else listOf(material)
}
