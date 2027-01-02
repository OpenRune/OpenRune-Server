package org.rsmod.content.other.barrows

import jakarta.inject.Inject
import org.rsmod.api.player.interact.HeldInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpWorn2
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BarrowsItemScript @Inject constructor(private val held: HeldInteractions) : PluginScript() {
    override fun ScriptContext.startup() {
        for (stage in BarrowsStage.all.filterNot { it.isBroken }) {
            onOpHeld3(stage.type) { check(stage) }
            onOpWorn2(stage.type.gameval) { check(stage) }
            onOpHeld5(stage.type) { warnAndDrop(it.slot, stage) }
        }
    }

    private fun ProtectedAccess.check(stage: BarrowsStage) {
        // UNVERIFIED: both wordings.
        if (stage.isPristine) {
            mes("Your ${stage.type.name} is fully repaired.")
            return
        }
        val left = BarrowsStage.POINTS_PER_STAGE - stage.wear(player)
        val percent = left * 100 / BarrowsStage.POINTS_PER_STAGE
        mes("Your ${stage.type.name} has $percent% left before it degrades further.")
    }

    private suspend fun ProtectedAccess.warnAndDrop(slot: Int, stage: BarrowsStage) {
        // UNVERIFIED: the window and its wording. The wiki only mentions a warning.
        if (confirmDestroy(stage.type.gameval, 1, DROP_TITLE, DROP_TEXT)) {
            dropBroken(slot, stage)
        }
    }

    suspend fun ProtectedAccess.dropBroken(slot: Int, stage: BarrowsStage) {
        if (inv[slot]?.id == stage.type.id) {
            held.drop(this, inv, slot, dropAs = stage.broken)
        }
    }

    private companion object {
        const val DROP_TITLE = "Are you sure you want to drop this item?"
        const val DROP_TEXT = "It will break when you drop it and will have to be repaired."
    }
}
