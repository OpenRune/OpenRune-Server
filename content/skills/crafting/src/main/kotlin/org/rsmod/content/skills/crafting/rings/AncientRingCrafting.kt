package org.rsmod.content.skills.crafting.rings

import dev.openrune.types.ItemServerType
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.table.AncientRingRow
import org.rsmod.content.skills.crafting.util.hasCompletedQuest
import org.rsmod.content.skills.crafting.withArticle
import org.rsmod.game.entity.Player

internal const val DESERT_TREASURE_2 = "quest_deserttreasure2"
internal const val CHROMIUM_INGOT = "obj.chromium_ingot"
private const val CHISEL = "obj.chisel"
private const val BLOOD_RUNE = "obj.bloodrune"
private const val RING_MOULD = "obj.ring_mould"

private const val CRAFTING = "stat.crafting"
private const val MAGIC = "stat.magic"
private const val CRAFTING_LEVEL = 80
private const val MAGIC_LEVEL = 90

private const val BLOOD_RUNES = 500
private const val INGOTS = 3

private const val ICON_XP = 400.0
private const val RING_XP = 2500.0

private val Player.learnedFusing by boolVarBit("varbit.dt2_player_learned_icon_fusing")

internal suspend fun ProtectedAccess.breakDownRing(row: AncientRingRow) {
    val ring = row.oldRing
    val icon = row.oldIcon
    if (!player.hasCompletedQuest(DESERT_TREASURE_2)) {
        // UNVERIFIED: wording without Desert Treasure II
        mesbox("You need to complete Desert Treasure II - The Fallen Empire to do that.")
        return
    }
    if (!hasLevel(CRAFTING, "Crafting", CRAFTING_LEVEL)) return
    doubleobjbox(
        ring.internalName,
        CHISEL,
        "Are you sure you wish to break down the ${ring.name} into ${icon.name.withArticle()}? " +
            "This cannot be reversed.",
    )
    if (!confirm("Break down the ${ring.name}?") || CHISEL !in inv) return
    if (!swapInPlace(ring, icon, CRAFTING, ICON_XP)) return
    anim("seq.human_cutting")
    soundSynth("synth.chisel")
    objbox(
        icon.internalName,
        "You successfully break down the ${ring.name} into ${icon.name.withArticle()}.",
    )
}

internal suspend fun ProtectedAccess.combineIcon(row: AncientRingRow) {
    val oldIcon = row.oldIcon
    val vestige = row.vestige
    if (!player.learnedFusing) {
        doubleobjbox(
            oldIcon.internalName,
            vestige.internalName,
            "You're not quite sure how to combine those. Perhaps a Fremennik could help.",
        )
        return
    }
    if (!hasRingLevels()) return
    if (inv.count(BLOOD_RUNE) < BLOOD_RUNES) {
        objbox(BLOOD_RUNE, "You'll also need $BLOOD_RUNES blood runes to be able to combine those.")
        return
    }
    val materials = "the ${oldIcon.name}, ${vestige.name} and $BLOOD_RUNES blood runes"
    val result = row.icon.name.withArticle()
    doubleobjbox(
        oldIcon.internalName,
        vestige.internalName,
        "Are you sure you wish to combine $materials to create $result?",
    )
    if (!confirm("Combine $materials?")) return
    val inputs =
        arrayOf(SkillingInput(vestige.internalName), SkillingInput(BLOOD_RUNE, BLOOD_RUNES))
    if (!swapInPlace(oldIcon, row.icon, MAGIC, ICON_XP, *inputs)) return
    anim("seq.human_xbow_enchant_arrowtip_walkmerge")
    soundSynth("synth.enchant_dragon_ring")
    objbox(row.icon.internalName, "You successfully combine $materials to create $result.")
}

internal suspend fun ProtectedAccess.craftHeldRing() {
    val row = AncientRingRow.all().firstOrNull { it.icon.internalName in inv }
    if (row == null) {
        objbox(CHROMIUM_INGOT, "You don't have any items to craft with this.")
        return
    }
    craftRing(row)
}

internal suspend fun ProtectedAccess.craftRing(row: AncientRingRow) {
    val icon = row.icon
    val ring = row.ring.name.withArticle()
    if (!hasRingLevels()) return
    if (inv.count(CHROMIUM_INGOT) < INGOTS) {
        objbox(CHROMIUM_INGOT, "You'll need $INGOTS chromium ingots to craft $ring.")
        return
    }
    if (RING_MOULD !in inv) {
        objbox(RING_MOULD, "You'll need a ring mould to craft $ring.")
        return
    }
    doubleobjbox(
        CHROMIUM_INGOT,
        icon.internalName,
        "Craft $ring? This process cannot be reversed.",
    )
    if (!confirm("Craft $ring?") || RING_MOULD !in inv) return
    if (!swapInPlace(icon, row.ring, CRAFTING, RING_XP, SkillingInput(CHROMIUM_INGOT, INGOTS))) return
    anim("seq.human_furnace")
    soundSynth("synth.furnace")
    objbox(row.ring.internalName, "You successfully craft $ring.")
}

private suspend fun ProtectedAccess.confirm(title: String): Boolean =
    choice2("Yes.", true, "No.", false, title = title)

private suspend fun ProtectedAccess.hasRingLevels(): Boolean =
    hasLevel(MAGIC, "Magic", MAGIC_LEVEL) && hasLevel(CRAFTING, "Crafting", CRAFTING_LEVEL)

private suspend fun ProtectedAccess.hasLevel(stat: String, name: String, level: Int): Boolean {
    if (stat(stat) >= level) return true
    // UNVERIFIED: wording without the required level
    mesbox("You need a $name level of at least $level to do that.")
    return false
}

private fun ProtectedAccess.swapInPlace(
    from: ItemServerType,
    into: ItemServerType,
    skill: String,
    xp: Double,
    vararg extra: SkillingInput,
): Boolean {
    val slot = inv.indices.firstOrNull { inv[it]?.id == from.id } ?: return false
    val product =
        SkillingProduct(
            player = player,
            skill = skill,
            item = into.internalName,
            experience = xp,
            source = SkillingProductSource.Crafting("AncientRings"),
            inputs = listOf(SkillingInput(from.internalName, slot = slot), *extra),
        )
    return awardSkillingProduct(product) == SkillingAwardResult.Success
}
