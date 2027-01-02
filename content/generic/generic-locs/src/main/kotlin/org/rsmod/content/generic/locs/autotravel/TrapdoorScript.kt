package org.rsmod.content.generic.locs.autotravel

import dev.openrune.types.ObjectServerType
import dev.openrune.types.aconverted.SynthType
import jakarta.inject.Inject
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpContentLoc1
import org.rsmod.api.script.onOpContentLoc2
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.table.TrapdoorsRow
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Opens and closes trapdoors and manholes. `dbtable.trapdoors` holds the ones with recorded texts
 * and sounds; climbing down those is up to their area or the map transports. Any other trapdoor the
 * travel coverage report paired with its open model turns over silently, and its open model's first
 * op climbs down through it.
 */
class TrapdoorScript
@Inject
constructor(private val locRepo: LocRepository, private val traveller: AutoTraveller) :
    PluginScript() {
    override fun ScriptContext.startup() {
        for (row in TrapdoorsRow.all()) {
            onOpLoc1(row.closed) { open(it.loc, row) }
            onOpLoc2(row.opened) { close(it.loc, row) }
        }
        onOpContentLoc1(CLOSED) { turnOver(it.loc, it.type.param(params.next_loc_stage)) }
        onOpContentLoc1(OPEN) { with(traveller) { travel(it.loc, TravelKind.Down, up = false) } }
        onOpContentLoc2(OPEN) { turnOver(it.loc, it.type.param(params.next_loc_stage)) }
    }

    private suspend fun ProtectedAccess.open(loc: BoundLocInfo, row: TrapdoorsRow) {
        val type = if (row.openMessageFiltered) ChatType.Spam else ChatType.GameMessage
        row.openMessage?.let { mes(it, type) }
        turnOver(loc, row.opened, row.openSound, "seq.human_openchest".takeIf { row.byHand })
    }

    private suspend fun ProtectedAccess.close(loc: BoundLocInfo, row: TrapdoorsRow) {
        row.closeMessage?.let { spam(it) }
        turnOver(loc, row.closed, row.closeSound, "seq.human_closechest".takeIf { row.byHand })
    }

    private suspend fun ProtectedAccess.turnOver(
        loc: BoundLocInfo,
        next: ObjectServerType,
        sound: Int? = null,
        seq: String? = null,
    ) {
        if (seq != null) {
            arriveDelay()
            anim(seq)
        }
        sound?.let { soundSynth(SynthType(it)) }
        if (seq != null) delay(1)
        locRepo.change(loc, next, DURATION)
    }

    private companion object {
        const val CLOSED = "content.auto_trapdoor_closed"
        const val OPEN = "content.auto_trapdoor_open"
        const val DURATION = 500
    }
}
