package org.rsmod.content.other.barrows

import jakarta.inject.Inject
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.hook.GroundItemDropContext
import org.rsmod.api.player.hook.GroundItemDropResolver
import org.rsmod.api.player.hook.GroundItemDropSource
import org.rsmod.api.player.interact.HeldInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpWorn2
import org.rsmod.game.inv.InvObj
import org.rsmod.game.obj.Obj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BarrowsItemScript
@Inject
constructor(
    private val held: HeldInteractions,
    private val objRepo: ObjRepository,
    private val groundItemDrops: GroundItemDropResolver,
) : PluginScript() {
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
        if (player.dropTrigger != null) {
            held.drop(this, inv, slot)
            return
        }
        // UNVERIFIED: the window and its wording. The wiki only mentions a warning.
        if (confirmDestroy(stage.type.gameval, 1, DROP_TITLE, DROP_TEXT)) {
            dropBroken(slot, stage)
        }
    }

    fun ProtectedAccess.dropBroken(slot: Int, stage: BarrowsStage) {
        val taken = player.invDel(inv, stage.type.gameval, 1, slot, autoCommit = false)
        if (taken.failure) {
            return
        }
        val params =
            groundItemDrops.resolve(
                GroundItemDropContext(
                    player = player,
                    type = stage.broken,
                    coords = player.coords,
                    source = GroundItemDropSource.Manual,
                ),
                duration = player.lootDropDuration ?: DESPAWN,
                reveal = if (stage.broken.stockmarket) REVEAL else Int.MAX_VALUE,
            )
        val dropped = Obj.fromOwner(player, player.coords, InvObj(stage.broken))
        if (objRepo.add(dropped, params.duration, params.reveal)) {
            taken.commitAll()
            soundSynth("synth.put_down")
        }
    }

    private companion object {
        const val DESPAWN = 300
        const val REVEAL = 100
        const val DROP_TITLE = "Are you sure you want to drop this item?"
        const val DROP_TEXT = "It will break when you drop it and will have to be repaired."
    }
}
