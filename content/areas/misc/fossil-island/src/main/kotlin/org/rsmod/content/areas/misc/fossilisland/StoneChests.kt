package org.rsmod.content.areas.misc.fossilisland

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.table.FossilIslandNoteRow
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.game.hit.HitType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The locked chests in the House on the Hill, which take numulites and may give an old note. */
class StoneChests @Inject constructor(private val objRepo: ObjRepository) : PluginScript() {
    private val notes: List<FossilIslandNoteRow> by lazy {
        FossilIslandNoteRow.all().sortedBy { it.note.id }
    }

    override fun ScriptContext.startup() {
        onOpLoc1("loc.fossil_dkl_chest1") {
            arriveDelay()
            search()
        }
    }

    private suspend fun ProtectedAccess.search() {
        if (vars[HOLE_KNOWN] == 0 && !tryHole()) {
            return
        }
        if (inv.count(NUMULITE) < PRICE) {
            startDialogue {
                chatPlayer(neutral, "Perhaps I should have brought some more numulites with me.")
            }
            return
        }
        val insert =
            choice2(
                "Yes, insert 100 numulites.",
                true,
                "Don't waste numulites!",
                false,
                title = "Insert 100 numulites into the hole?",
            )
        ifClose()
        if (insert) {
            openChest()
        }
    }

    private suspend fun ProtectedAccess.tryHole(): Boolean {
        mesbox(
            "It looks like the hole in the front of this locked chest exactly the size of a numulite."
        )
        if (NUMULITE !in inv) {
            return false
        }
        val insert =
            choice2(
                "Yes, insert a numulite.",
                true,
                "No, keep my numulites!",
                false,
                title = "Insert a numulite into the hole?",
            )
        ifClose()
        if (!insert || invDel(inv, NUMULITE, 1).failure) {
            return false
        }
        vars[HOLE_KNOWN] = 1
        anim("seq.human_pickuptable")
        soundSynth("synth.locked")
        objbox(
            NUMULITE,
            "You place a numulite into the hole, it rattles around and a mechanism clicks a few " +
                "times and the lid opens ever so slightly.",
        )
        objbox(
            NUMULITE,
            "You notice a scratched number 100 near the hole. Perhaps you should feed in more " +
                "numulites?",
        )
        return true
    }

    suspend fun ProtectedAccess.openChest() {
        if (invDel(inv, NUMULITE, PRICE).failure) {
            return
        }
        when (random.of(0..2)) {
            0 -> {
                soundSynth("synth.disarm_trap_failure")
                mes("The numulites seem to clunk hollowly and nothing happens to the chest.")
            }
            1 -> springSpike()
            else -> takeNote()
        }
    }

    /** The damage fits all 13 recorded stabs, which were taken at 39 to 99 hitpoints. */
    private fun ProtectedAccess.springSpike() {
        soundSynth("synth.disarm_trap_failure")
        mes(
            "The numulites seem to rattle louder and a spike shoots out of the hole, stabbing you."
        )
        say("Ow!")
        soundSynth("synth.human_hit_3", delay = 20)
        takeInstantHit(HitType.Typeless, minOf(MAX_DAMAGE, 4 + player.hitpoints / 15))
    }

    private suspend fun ProtectedAccess.takeNote() {
        soundSynth("synth.disarm_trap")
        val note = notes.firstOrNull { vars[it.varbit] == 0 && !owns(it.noteGameval) }
        if (note == null) {
            mes("You don't find anything much of interest.")
            startDialogue { chatPlayer(quiz, "Hmm, maybe I have all the old notes now.") }
            return
        }
        invAddOrDrop(objRepo, note.noteGameval)
        CollectionLog.grant(player, note.noteGameval)
        objbox(
            note.noteGameval,
            "The chest pops open and you snatch a very aged piece of parchment before it slams " +
                "shut again.",
        )
    }

    private companion object {
        const val NUMULITE = "obj.fossil_numulite"
        const val HOLE_KNOWN = "varbit.fossil_chest_hole_known"
        const val PRICE = 100
        const val MAX_DAMAGE = 9
    }
}
