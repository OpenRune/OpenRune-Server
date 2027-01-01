package org.rsmod.content.skills.magic.runepouch

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeldU
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class DivineRunePouchScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(THREAD) { objbox(THREAD, INSPECT) }
        onOpHeldU(THREAD, POUCH) { augment(it.firstSlot, it.secondSlot) }
        onOpHeld3(DIVINE_POUCH) { revert(it.slot) }
    }

    private suspend fun ProtectedAccess.augment(threadSlot: Int, pouchSlot: Int) {
        // UNVERIFIED: the wording of both refusals.
        if (NEEDLES.none { it in inv }) {
            mes("You need a needle to do this.")
            return
        }
        if (stat("stat.crafting") < CRAFTING_LEVEL) {
            mes("You need a Crafting level of at least $CRAFTING_LEVEL to do this.")
            return
        }
        doubleobjbox(POUCH, THREAD, AUGMENT)
        if (!choice2("Yes.", true, "No.", false)) return
        if (weaveIn(threadSlot, pouchSlot)) objbox(DIVINE_POUCH, AUGMENTED)
    }

    fun ProtectedAccess.weaveIn(threadSlot: Int, pouchSlot: Int): Boolean =
        player
            .invTransaction(inv) {
                val held = select(inv)
                delete {
                    from = held
                    obj = THREAD.asRSCM(RSCMType.OBJ)
                    strictCount = 1
                    strictSlot = threadSlot
                }
                delete {
                    from = held
                    obj = POUCH.asRSCM(RSCMType.OBJ)
                    strictCount = 1
                    strictSlot = pouchSlot
                }
                insert {
                    into = held
                    obj = DIVINE_POUCH.asRSCM(RSCMType.OBJ)
                    strictCount = 1
                    strictSlot = pouchSlot
                }
            }
            .success

    private suspend fun ProtectedAccess.revert(slot: Int) {
        if (inv.isFull()) {
            // UNVERIFIED: the wording of this message.
            mes(NO_SPACE)
            return
        }
        if (RunePouch.slot(player, DIVINE_SLOT) != null) {
            // UNVERIFIED: the wording of this warning.
            val confirmed =
                choice2(
                    "Yes.",
                    true,
                    "No.",
                    false,
                    title = "All runes in the fourth slot will be lost. Revert?",
                )
            if (!confirmed) return
        }
        if (pullOut(slot)) doubleobjbox(THREAD, POUCH, REVERTED)
    }

    fun ProtectedAccess.pullOut(slot: Int): Boolean {
        val reverted =
            player.invTransaction(inv) {
                val held = select(inv)
                delete {
                    from = held
                    obj = DIVINE_POUCH.asRSCM(RSCMType.OBJ)
                    strictCount = 1
                    strictSlot = slot
                }
                insert {
                    into = held
                    obj = POUCH.asRSCM(RSCMType.OBJ)
                    strictCount = 1
                    strictSlot = slot
                }
                insert {
                    into = held
                    obj = THREAD.asRSCM(RSCMType.OBJ)
                    strictCount = 1
                }
            }
        if (reverted.failure) return false
        RunePouch.setSlot(player, DIVINE_SLOT, null, 0)
        return true
    }

    private companion object {
        const val THREAD = "obj.thread_of_elidinis"
        const val POUCH = "obj.bh_rune_pouch"
        const val DIVINE_POUCH = "obj.divine_rune_pouch"
        val NEEDLES = listOf("obj.needle", "obj.costumeneedle")

        const val CRAFTING_LEVEL = 75
        const val DIVINE_SLOT = 3

        const val INSPECT = "This thread looks like it could be used to augment a rune pouch."
        const val AUGMENT =
            "You are attempting to use the <col=000080>Thread of Elidinis to augment your rune " +
                "pouch. This process is reversible at any time and the thread will be returned."
        const val AUGMENTED =
            "You skillfully weave the Thread of Elidinis into the rune pouch and watch as it " +
                "transforms into something more."
        const val REVERTED =
            "You skillfully remove the Thread of Elidinis from the divine rune pouch reverting " +
                "it to its prior state."
        const val NO_SPACE = "You don't have enough inventory space."
    }
}
