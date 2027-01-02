package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.combat.commons.magic.Spellbook
import org.rsmod.api.death.PlayerRespawnPoint
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.api.table.construction.ConstructionPortalDestinationRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.construction.PohPortalDestinations
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

/** What a portal destination asks of the house owner who picks it, and where it leads. */
class PortalRoutes
@Inject
constructor(
    private val spells: MagicSpellRegistry,
    private val respawnPoint: PlayerRespawnPoint,
) {
    fun spellOf(destination: ConstructionPortalDestinationRow): MagicSpell? =
        destination.spell?.let { obj ->
            checkNotNull(spells.getObjSpell(obj)) {
                "Portal destination '${destination.name}' has no spell."
            }
        }

    /** The message for the first requirement [player] does not meet, or null if there is none. */
    fun missingRequirement(
        player: Player,
        destination: ConstructionPortalDestinationRow,
        magicLevel: Int,
    ): String? {
        val quest = destination.quest
        if (quest != null && !QuestRequirements.hasCompleted(player, quest)) {
            // UNVERIFIED: wording
            return "You haven't completed the quest needed to teleport there."
        }
        val spell = spellOf(destination) ?: return null
        if (spell.spellbook == Spellbook.Arceuus && !hasArceuusSpellbook(player)) {
            // UNVERIFIED: wording
            return "You need to unlock the Arceuus spellbook to direct a portal there."
        }
        if (magicLevel < spell.levelReq) {
            // UNVERIFIED: wording
            return "You need a Magic level of ${spell.levelReq} to direct a portal there."
        }
        return null
    }

    fun hasDiary(player: Player, destination: ConstructionPortalDestinationRow): Boolean {
        val rewards = destination.altDiary.mapNotNull(ServerCacheManager::getVarbit)
        return rewards.isEmpty() || rewards.any { player.vars[it] != 0 }
    }

    fun landing(
        player: Player,
        destination: ConstructionPortalDestinationRow,
        alternate: Boolean,
    ): CoordGrid =
        if (alternate) {
            checkNotNull(destination.altCoords) { "'${destination.name}' has no alternate." }
        } else {
            PohPortalDestinations.landing(player, destination, respawnPoint)
        }

    // Tyss, who grants the unlock, is not in the game yet; the house altars switch without it.
    private fun hasArceuusSpellbook(player: Player): Boolean =
        player.vars["varbit.arceuus_spellbook_unlocked"] != 0 ||
            player.vars["varbit.spellbook"] == Spellbook.Arceuus.varValue

    companion object {
        // UNVERIFIED: wording
        const val DIARY_MISSING =
            "You haven't completed the achievement diary needed to use that destination."
    }
}
