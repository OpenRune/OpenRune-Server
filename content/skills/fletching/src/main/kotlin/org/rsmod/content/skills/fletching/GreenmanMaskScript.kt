package org.rsmod.content.skills.fletching

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.GreenmanMaskRow
import org.rsmod.api.table.ItemTransmogRow
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal var Player.greenmanStyles by intVarp("varp.greenman_mask")

private const val TRANSMOG_GROUP = 26
private const val UNLOCK_XP = 20.0

/**
 * Styles are separate objs rather than a worn transmog var, so changing style swaps the held mask
 * for that style's `mask_object`. Which styles are unlocked is a bit set on `varp.greenman_mask`,
 * keyed by each row's `unlocked_bit`.
 */
class GreenmanMaskScript @Inject constructor(private val xpMods: XpModifiers) : PluginScript() {
    private val styles = GreenmanMaskRow.all()

    override fun ScriptContext.startup() {
        val masks = styles.map { it.maskObject.internalName }.distinct()
        for (mask in masks) {
            onOpHeld3(mask) { changeStyle(it.slot, mask) }
        }
        for (row in styles) {
            val leaf = row.leafRequired?.internalName ?: continue
            for (mask in masks) {
                onOpHeldU(leaf, mask) { unlock(row, mask, it.secondSlot) }
            }
        }
    }

    private suspend fun ProtectedAccess.unlock(row: GreenmanMaskRow, mask: String, slot: Int) {
        val bit = row.unlockedBit ?: return
        val leaf = row.leafRequired ?: return
        val needed = row.leafRequiredAmount ?: return
        if (isUnlocked(bit)) {
            mes("You have already unlocked that style.", ChatType.Spam)
            return
        }
        if (inv.count(leaf.internalName) < needed) {
            mes("You need $needed ${leaf.name.lowercase()} to unlock that style.", ChatType.Spam)
            return
        }
        val proceed =
            choice2(
                "Use the leaves on the mask.",
                true,
                "Leave it for now.",
                false,
                title =
                    "You cannot get your leaves back once they are used on the mask. " +
                        "Are you sure you wish to use $needed leaves?",
            )
        if (!proceed) return
        if (inv.count(leaf.internalName) < needed) return
        if (inv[slot]?.id != mask.asRSCM(RSCMType.OBJ)) return
        if (invDel(inv, leaf.internalName, needed).failure) return
        player.greenmanStyles = player.greenmanStyles or (1 shl bit)
        statAdvance("stat.fletching", UNLOCK_XP * xpMods.get(player, "stat.fletching"))
        if (wear(slot, mask, row.maskObject.internalName)) {
            mes(FORM_CHANGED)
        }
    }

    /** Unlocking a style puts the mask into it, so both paths swap the held obj the same way. */
    private fun ProtectedAccess.wear(slot: Int, current: String, style: String): Boolean {
        if (style == current) return true
        if (inv[slot]?.id != current.asRSCM(RSCMType.OBJ)) return false
        if (invDel(inv, current, 1, slot).failure) return false
        if (invAdd(inv, style, 1).failure) {
            invAdd(inv, current, 1)
            return false
        }
        return true
    }

    private suspend fun ProtectedAccess.changeStyle(slot: Int, current: String) {
        val available = styles.filter { row -> row.unlockedBit?.let { isUnlocked(it) } ?: true }
        if (available.size <= 1) {
            mes("You haven't unlocked any other styles for this mask.", ChatType.Spam)
            return
        }
        val entries =
            available.map {
                SkillMultiEntry(it.maskObject.internalName, emptyList(), styleName(it))
            }
        val rowByEntry = entries.zip(available).toMap()
        openSkillMulti(
            SkillMultiConfig(
                actionType = SkillingActionType.DEFAULT,
                verb = "wear",
                entries = entries,
                maxCountProvider = { _, _ -> 1 },
                titleOverride = "Which style would you like?",
            )
        ) { selection ->
            val row = rowByEntry[selection.entry] ?: return@openSkillMulti
            val chosen = row.maskObject.internalName
            // The mask may have moved or been dropped while the picker was open.
            if (wear(slot, current, chosen) && chosen != current) {
                mes(FORM_CHANGED, ChatType.Spam)
            }
        }
    }

    private fun ProtectedAccess.isUnlocked(bit: Int): Boolean =
        (player.greenmanStyles and (1 shl bit)) != 0

    private fun styleName(row: GreenmanMaskRow): String? =
        TRANSMOG_NAMES[row.maskObject.id]

    private companion object {
        private const val FORM_CHANGED = "Your greenman mask takes another form."
        private val TRANSMOG_NAMES: Map<Int, String> by lazy {
            ItemTransmogRow.all()
                .filter { it.group == TRANSMOG_GROUP }
                .mapNotNull { row -> row.uiName?.let { row.namedobj.id to it } }
                .toMap()
        }
    }
}
