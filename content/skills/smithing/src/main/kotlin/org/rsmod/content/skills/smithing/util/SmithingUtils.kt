package org.rsmod.content.skills.smithing.util

import dev.openrune.types.ItemServerType
import kotlin.random.Random
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.craftingLvl
import org.rsmod.api.player.stat.smithingLvl
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

object SmithingUtils {
    private val SMITHS_UNIFORM_PIECES = listOf(
        "obj.smithing_uniform_torso",
        "obj.smithing_uniform_legs",
        "obj.smithing_uniform_gloves",
        "obj.smithing_uniform_gloves_ice",
        "obj.smithing_uniform_boots"
    )

    suspend fun requireSmithingLevel(
        access: ProtectedAccess,
        level: Int,
        actionDescription: String,
    ): Boolean {
        if (access.player.smithingLvl < level) {
            access.mesbox(
                "You need a Smithing level of at least $level to $actionDescription.",
            )
            return false
        }
        return true
    }

    suspend fun requireSmithingAndCraftingLevel(
        access: ProtectedAccess,
        level: Int,
        actionDescription: String,
    ): Boolean {
        val player = access.player
        if (player.smithingLvl < level || player.craftingLvl < level) {
            access.mesbox(
                "You need both Smithing and Crafting level of at least $level to $actionDescription.",
            )
            return false
        }
        return true
    }

    fun itemName(type: ItemServerType, fallback: String = "item"): String = type.name.ifBlank { fallback }

    fun prefixAn(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return "a"
        }
        return when (trimmed.first().lowercaseChar()) {
            'a', 'e', 'i', 'o', 'u' -> "an $trimmed"
            else -> "a $trimmed"
        }
    }

    fun countLiteral(count: Int): String =
        when (count) {
            1 -> "one"
            2 -> "two"
            else -> count.toString()
        }

    fun ProtectedAccess.hasHammer(): Boolean = inv.hasHammer()

    internal fun Inventory.hasHammer(): Boolean =
        "obj.hammer" in this || "obj.imcando_hammer" in this || "obj.imcando_hammer_offhand" in this

    fun anvilActionDelay(player: Player): Int {
        val piecesWorn = SMITHS_UNIFORM_PIECES.count { it in player.worn }
        return when {
            piecesWorn >= 4 -> 4
            piecesWorn > 0 && Random.nextDouble() < piecesWorn * 0.2 -> 4
            else -> 5
        }
    }

    fun pluralize(name: String, count: Int): String {
        val lower = name.lowercase()
        if (count == 1) {
            return lower
        }
        return when {
            lower.endsWith("s") -> lower
            lower.endsWith("y") -> "${lower.dropLast(1)}ies"
            lower.endsWith("x") || lower.endsWith("ch") || lower.endsWith("sh") -> "${lower}es"
            else -> "${lower}s"
        }
    }
}
