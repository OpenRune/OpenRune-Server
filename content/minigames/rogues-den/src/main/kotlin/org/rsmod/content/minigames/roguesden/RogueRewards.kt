package org.rsmod.content.minigames.roguesden

import org.rsmod.api.config.constants
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal const val CRATE = "obj.roguesden_crate"
internal const val KIT = "obj.roguesden_kit"

/** What comes out of the equipment crate and the Rogue kit. */
class RogueRewards : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(CRATE) { searchCrate(it.slot) }
        onOpHeld1(KIT) { buildFromKit() }
    }

    internal suspend fun ProtectedAccess.searchCrate(slot: Int) {
        val wantsPiece =
            choice2(
                "A piece of Rogue equipment.", true,
                "A Rogue kit.", false,
                title = "What can you see in the crate?",
            )
        val piece = if (wantsPiece) choosePiece() else null
        ifClose()
        if (piece == null) {
            // UNVERIFIED: the message is the wiki's; every recorded crate held a piece.
            if (invReplace(inv, CRATE, 1, KIT).success) {
                mes("Opening the crate, you find a Rogue kit.")
            }
            return
        }
        if (inv[slot]?.isType(CRATE) != true || invDel(inv, CRATE, 1, slot = slot).failure) {
            return
        }
        invAdd(inv, piece.obj, slot = slot)
        mes("Opening the crate, you find ${piece.found}")
        CollectionLog.grant(player, piece.obj)
    }

    private suspend fun ProtectedAccess.choosePiece(): Piece =
        choice5(
            "Mask.", Piece.Mask,
            "Top.", Piece.Top,
            "Trousers.", Piece.Trousers,
            "Boots.", Piece.Boots,
            "Gloves.", Piece.Gloves,
            title = "Which outfit piece do you want?",
        )

    /** UNVERIFIED: the menu is the wiki's; no recording builds anything from a kit. */
    internal suspend fun ProtectedAccess.buildFromKit() {
        val tool =
            choice4(
                "Spade", "obj.spade",
                "Chisel", "obj.chisel",
                "Rope", "obj.rope",
                "Tinderbox", "obj.tinderbox",
                title = "What do you want to make?",
            )
        ifClose()
        if (KIT in inv && invReplace(inv, KIT, 1, tool).failure) {
            mes(constants.dm_invspace)
        }
    }

    private enum class Piece(val obj: String, val found: String) {
        Mask("obj.roguesden_helm", "a Rogue mask."),
        Top("obj.roguesden_body", "a Rogue top... how convenient."),
        Trousers("obj.roguesden_legs", "a pair of Rogue trousers."),
        Boots("obj.roguesden_boots", "a pair of Rogue boots."),
        Gloves("obj.roguesden_gloves", "a pair of Rogue gloves."),
    }
}
