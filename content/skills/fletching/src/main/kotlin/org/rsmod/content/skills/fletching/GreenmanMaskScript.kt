package org.rsmod.content.skills.fletching

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.dbcol.DbHelper
import jakarta.inject.Inject
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.stats.xpmod.XpModifiers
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

private data class MaskStyle(
    val mask: ItemServerType,
    val leaf: ItemServerType?,
    val leafAmount: Int,
    val bit: Int?,
    val uiName: String?,
)

/**
 * Styles are separate objs rather than a worn transmog var, so changing style swaps the held mask
 * for that style's `mask_object`. Which styles are unlocked is a bit set on `varp.greenman_mask`,
 * keyed by each row's `unlocked_bit`.
 *
 * Both tables are read through raw column values: `mask_object` and `namedobj` are typed `namedobj`
 * in the cache, which the generated row classes reject as a literal mismatch - the same reason
 * `content/interfaces/omnishop` reads its rows this way.
 */
class GreenmanMaskScript @Inject constructor(private val xpMods: XpModifiers) : PluginScript() {
    private val styles: List<MaskStyle> = loadStyles()

    override fun ScriptContext.startup() {
        val masks = styles.map { it.mask.internalName }.distinct()
        for (mask in masks) {
            onOpHeld3(mask) { changeStyle(it.slot, mask) }
        }
        for (style in styles) {
            val leaf = style.leaf?.internalName ?: continue
            for (mask in masks) {
                onOpHeldU(leaf, mask) { unlock(style, mask, it.secondSlot) }
            }
        }
    }

    private suspend fun ProtectedAccess.unlock(style: MaskStyle, mask: String, slot: Int) {
        val bit = style.bit ?: return
        val leaf = style.leaf ?: return
        val needed = style.leafAmount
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
        if (wear(slot, mask, style.mask.internalName)) {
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
        val available = styles.filter { style -> style.bit?.let { isUnlocked(it) } ?: true }
        if (available.size <= 1) {
            mes("You haven't unlocked any other styles for this mask.", ChatType.Spam)
            return
        }
        val entries =
            available.map { SkillMultiEntry(it.mask.internalName, emptyList(), it.uiName) }
        val styleByEntry = entries.zip(available).toMap()
        openSkillMulti(
            SkillMultiConfig(
                actionType = SkillingActionType.DEFAULT,
                verb = "wear",
                entries = entries,
                maxCountProvider = { _, _ -> 1 },
                titleOverride = "Which style would you like?",
            )
        ) { selection ->
            val chosen = styleByEntry[selection.entry]?.mask?.internalName
            // The mask may have moved or been dropped while the picker was open.
            if (chosen != null && wear(slot, current, chosen) && chosen != current) {
                mes(FORM_CHANGED, ChatType.Spam)
            }
        }
    }

    private fun ProtectedAccess.isUnlocked(bit: Int): Boolean =
        (player.greenmanStyles and (1 shl bit)) != 0

    private companion object {
        private const val FORM_CHANGED = "Your greenman mask takes another form."
        private const val MASK_TABLE = "dbtable.greenman_mask"
        private const val TRANSMOG_TABLE = "dbtable.item_transmog"
        private const val COL_MASK_OBJ = "dbcol.greenman_mask:mask_object"
        private const val COL_LEAF = "dbcol.greenman_mask:leaf_required"
        private const val COL_LEAF_AMOUNT = "dbcol.greenman_mask:leaf_required_amount"
        private const val COL_UNLOCKED_BIT = "dbcol.greenman_mask:unlocked_bit"
        private const val COL_GROUP = "dbcol.item_transmog:group"
        private const val COL_NAMEDOBJ = "dbcol.item_transmog:namedobj"
        private const val COL_UI_NAME = "dbcol.item_transmog:ui_name"

        private fun loadStyles(): List<MaskStyle> {
            val names = transmogNames()
            return rows(MASK_TABLE).mapNotNull { row ->
                val maskId = row.int(COL_MASK_OBJ) ?: return@mapNotNull null
                val mask = ServerCacheManager.getItem(maskId) ?: return@mapNotNull null
                MaskStyle(
                    mask = mask,
                    leaf = row.int(COL_LEAF)?.let { ServerCacheManager.getItem(it) },
                    leafAmount = row.int(COL_LEAF_AMOUNT) ?: 0,
                    bit = row.int(COL_UNLOCKED_BIT),
                    uiName = names[mask.id],
                )
            }
        }

        private fun transmogNames(): Map<Int, String> =
            rows(TRANSMOG_TABLE)
                .filter { it.int(COL_GROUP) == TRANSMOG_GROUP }
                .mapNotNull { row ->
                    val obj = row.int(COL_NAMEDOBJ) ?: return@mapNotNull null
                    row.string(COL_UI_NAME)?.let { obj to it }
                }
                .toMap()

        private fun rows(table: String): List<RawRow> =
            runCatching { DbHelper.table(table).map { RawRow(it.id) } }.getOrDefault(emptyList())
    }
}

/** Raw column reads, so a column's cache literal cannot stop the script from loading. */
private class RawRow(id: Int) {
    private val helper = DbHelper.row(id)

    private fun values(column: String): List<Any> {
        val decoded = runCatching { helper.getColumn(column).column.values?.toList() }.getOrNull()
        if (decoded != null) return decoded
        val fallback =
            ServerCacheManager.getDbtable(helper.tableId)
                ?.columns
                ?.get(column.asRSCM() and 0xFFFF)
                ?.values
        return fallback?.toList().orEmpty()
    }

    fun int(column: String): Int? = (values(column).firstOrNull() as? Number)?.toInt()

    fun string(column: String): String? = values(column).firstOrNull() as? String
}
