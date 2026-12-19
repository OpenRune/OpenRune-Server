package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.chatMesColorTag
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal fun Player.ownsLabNotes(notes: String): Boolean =
    inv.count(notes) > 0 ||
        worn.count(notes) > 0 ||
        (invMap["inv.bank"]?.count(notes) ?: 0) > 0

internal fun Player.inspectText(potion: InvObj): String {
    val modifier = MixologyPotions.modifierName(MixologyPotions.modifierOf(potion))
    val name = ServerCacheManager.getItem(potion.id)?.name.orEmpty()
    val colour =
        chatMesColorTag(MixologyPastes.POTION_COLOUR_OPAQUE, MixologyPastes.POTION_COLOUR_TRANSPARENT)
    val improved = if (MixologyPotions.hasDigweed(potion)) "Its quality has been improved!" else ""
    return "It's a vial of $colour$modifier $name</col>. $improved"
}

class LabNotesScript @Inject constructor() : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(BOOKSHELF) { searchBookshelf() }
        onOpHeld1(NOTES) { ifOpenMainModal(FORMULAS_INTERFACE) }
        for (row in MixologyPotions.rows()) {
            val finished = MixologyPotions.finishedOf(row.unfinished) ?: continue
            onOpHeld4(finished) { inspect(it.obj) }
        }
    }

    private suspend fun ProtectedAccess.searchBookshelf() {
        arriveDelay()
        if (player.ownsLabNotes(NOTES)) {
            mes(HAS_NOTES)
            return
        }
        if (!player.inv.hasFreeSpace()) {
            mesbox(NO_ROOM)
            return
        }
        invAdd(inv, NOTES)
        soundSynth(TAKE_SYNTH)
        objbox(NOTES, TAKEN)
    }

    private suspend fun ProtectedAccess.inspect(potion: InvObj) {
        objbox(potion, player.inspectText(potion))
    }

    private companion object {
        const val BOOKSHELF = "loc.mm_lab_notes_bookshelf"
        const val NOTES = "obj.mm_lab_notes"
        const val FORMULAS_INTERFACE = "interface.mm_formulas"
        const val TAKE_SYNTH = "synth.pick2"
        const val TAKEN = "You take a set of lab notes from the bookshelf."
        const val HAS_NOTES = "You search the bookshelf, but don't find anything worth reading."
        const val NO_ROOM = "You don't have enough room to take anything from the bookshelf."
    }
}
