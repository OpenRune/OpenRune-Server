package org.rsmod.content.skills.thieving

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import org.rsmod.api.table.thieving.ThievingChestConfigRow
import org.rsmod.api.table.thieving.ThievingPickpocketRow
import org.rsmod.api.table.thieving.ThievingStallRow

private val PICKPOCKET_OPS = setOf("Pickpocket", "Steal-from")

/**
 * Pickpockets a quest hands out rather than this skill: they give a quest item and no experience,
 * so they are not thieving targets and must not be reported as missing ones.
 */
private val QUEST_PICKPOCKETS =
    listOf(
        "npc.handsand_sandy0",
        "npc.lost_tribe_sigmund_there",
        "npc.curator",
        "npc.student2",
        "npc.troll_prison_guard1",
        "npc.troll_prison_guard2",
        "npc.fenk_fenkenstrain_model",
        "npc.brain_island_fenkenstrain",
        "npc.dorgesh_dark_wizard_there",
        "npc.saradominist_zealot",
        "npc.raidquest_library_historian_3op",
        "npc.lotg_goblin_priest_blue_2op",
        "npc.lotg_goblin_priest_orange_2op",
        "npc.lotg_goblin_priest_black_2op",
        "npc.lotg_goblin_priest_white_2op",
        "npc.lotg_goblin_priest_purple_2op",
        "npc.lotg_goblin_priest_yellow_2op",
        "npc.vmq3_tower_twilight_pickpocket_variant_1",
        "npc.vmq3_tower_twilight_pickpocket_variant_2",
        "npc.vmq3_tower_twilight_pickpocket_variant_3",
        "npc.doti_patzi_core_pickpocket",
        "npc.doti_adala_mask_inside_pickpocket",
        "npc.doti_constantinius_pickpocket",
        "npc.doti_cozyac_pickpocket",
        "npc.doti_xocotla_pickpocket",
        "npc.doti_pavo_pickpocket",
        "npc.feud_villager_1_1",
        "npc.feud_villager_1_2",
        "npc.feud_villager_1_3",
        "npc.feud_villager_2_1",
        "npc.feud_villager_2_2",
        "npc.feud_villager_2_3",
        "npc.feud_villager_3_1",
        "npc.feud_villager_3_2",
        "npc.feud_villager_3_3",
    )

internal fun questPickpocketIds(): Set<Int> =
    QUEST_PICKPOCKETS.mapTo(HashSet()) { it.asRSCM(RSCMType.NPC) }
private const val XP_SCALE = 10.0
private const val TRAP_DAMAGE_DIVISOR = 100
private val UNCOUNTABLE_SUFFIXES = setOf("coal", "ore", "fish", "ray")

internal val ThievingPickpocketRow.experience: Double
    get() = xp / XP_SCALE

internal val ThievingStallRow.experience: Double
    get() = xp / XP_SCALE

internal val ThievingPickpocketRow.stunDamage: IntRange
    get() = stunDamageMin..stunDamageMax

internal val ThievingPickpocketRow.pouchObj: String?
    get() = coinPouch?.internalName

internal val ThievingPickpocketRow.pouchCoins: IntRange
    get() = (pouchCoinsMin ?: 0)..(pouchCoinsMax ?: 0)

internal fun ThievingPickpocketRow.npcTypes(): List<NpcServerType> {
    val ids = npcs.mapTo(HashSet()) { it.id }
    val cats = categories.toHashSet()
    return ServerCacheManager.getNpcs().values.filter { it.id in ids || it.category in cats }
}

internal fun pocketOwnerName(visible: String, lowercase: Boolean, properName: Boolean): String {
    val properNoun = visible.drop(1).any { it.isUpperCase() }
    val name = if (lowercase && !properNoun) visible.lowercase() else visible
    return if (properName || name.contains(" the ")) name else "the $name"
}

internal fun ThievingPickpocketRow.pickpocketTypes(): List<NpcServerType> =
    npcTypes().filter { it.hasPickpocketOp(op) }

internal fun NpcServerType.isPickpocketable(): Boolean = (1..5).any { hasPickpocketOp(it) }

private fun NpcServerType.hasPickpocketOp(op: Int): Boolean =
    actions.getOpOrNull(op - 1) in PICKPOCKET_OPS

internal enum class ChestMethod {
    Trapped,
    Locked,
    Picklock,
}

internal val ThievingChestConfigRow.experience: Double
    get() = xp / XP_SCALE

internal val ThievingChestConfigRow.chestMethod: ChestMethod
    get() = ChestMethod.entries[method]

internal fun trapDamage(hitpoints: Int, scale: Int, base: Int): Int =
    (hitpoints * scale + base) / TRAP_DAMAGE_DIVISOR

internal fun lootNoun(name: String, count: Int): String {
    val lower = name.lowercase()
    val uncountable = lower.endsWith("s") || UNCOUNTABLE_SUFFIXES.any { lower.endsWith(it) }
    return if (count > 1 && !uncountable) "${lower}s" else lower
}
