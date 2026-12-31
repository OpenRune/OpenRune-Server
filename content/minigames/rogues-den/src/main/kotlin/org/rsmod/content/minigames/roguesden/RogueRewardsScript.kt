package org.rsmod.content.minigames.roguesden

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The equipment crates and kits that come out of the safes in the maze. */
class RogueRewardsScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(CRATE) { searchCrate() }
        onOpHeld1(KIT) { buildKit() }
    }

    private suspend fun ProtectedAccess.searchCrate() {
        val equipment =
            choice2(
                "A piece of Rogue equipment.",
                true,
                "A Rogue kit.",
                false,
                title = "What can you see in the crate?",
            )
        if (!equipment) {
            takeFromCrate(KIT, "a Rogue kit.")
            return
        }
        val piece =
            choice5(
                "Mask.",
                Piece.Mask,
                "Top.",
                Piece.Top,
                "Trousers.",
                Piece.Trousers,
                "Boots.",
                Piece.Boots,
                "Gloves.",
                Piece.Gloves,
                title = "Which outfit piece do you want?",
            )
        takeFromCrate(piece.obj, piece.found)
    }

    private fun ProtectedAccess.takeFromCrate(obj: String, found: String) {
        if (invReplace(inv, CRATE, 1, obj).failure) return
        mes("Opening the crate, you find $found")
        CollectionLog.grant(player, obj)
    }

    private suspend fun ProtectedAccess.buildKit() {
        val tool =
            choice4(
                "Spade",
                "obj.spade",
                "Chisel",
                "obj.chisel",
                "Rope",
                "obj.rope",
                "Tinderbox",
                "obj.tinderbox",
                title = "What do you want to make?",
            )
        // UNVERIFIED: what happens without room for the tool.
        if (invReplace(inv, KIT, 1, tool).failure) mes("You don't have enough inventory space.")
    }

    private enum class Piece(val obj: String, val found: String) {
        Mask("obj.roguesden_helm", "a Rogue mask."),
        Top("obj.roguesden_body", "a Rogue top... how convenient."),
        Trousers("obj.roguesden_legs", "a pair of Rogue trousers."),
        Boots("obj.roguesden_boots", "a pair of Rogue boots."),
        Gloves("obj.roguesden_gloves", "a pair of Rogue gloves."),
    }

    private companion object {
        const val CRATE = "obj.roguesden_crate"
        const val KIT = "obj.roguesden_kit"
    }
}
