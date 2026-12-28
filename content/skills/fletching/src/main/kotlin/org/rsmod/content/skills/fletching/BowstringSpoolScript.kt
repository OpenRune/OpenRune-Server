package org.rsmod.content.skills.fletching

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeldSubOp
import org.rsmod.api.script.onOpHeldU
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal var Player.spoolStrings by intVarBit("varbit.bowstring_spool_charges")
private var Player.spoolsCombined by intVarBit("varbit.bowstring_spool_size")

/** Capacity with one spool, rising as further spools are combined in, up to six in total. */
private val SPOOL_CAPACITIES = intArrayOf(250, 500, 2_000, 5_000, 10_000, 100_000)

internal fun spoolCapacity(player: Player): Int =
    SPOOL_CAPACITIES[player.spoolsCombined.coerceIn(0, SPOOL_CAPACITIES.size - 1)]

/**
 * The spool's strings are stored against the account rather than the item, which is why they live
 * in a varbit and survive losing the spool itself.
 */
class BowstringSpoolScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(SPOOL) { fill() }
        onOpHeld2(SPOOL) { check() }
        onOpHeldSubOp(SPOOL) { event ->
            if (event.op.slot == EMPTY_OP) {
                when (event.subop) {
                    SUBOP_STRINGS -> empty(noted = false)
                    SUBOP_NOTES -> empty(noted = true)
                }
            }
        }
        onOpHeldU(SPOOL, STRING) { fill() }
        onOpHeldU(SPOOL, CERT_STRING) { fill() }
        onOpHeldU(SPOOL, SPOOL) { combine(it.firstSlot, it.secondSlot) }

        // Strings spun from flax land on the spool by themselves, so a spinning run never fills
        // the inventory. They are moved after the award rather than diverted before it, which
        // leaves the flax and the experience to the spinning flow that owns them.
        onEvent<SkillingActionCompleteEvent> {
            val made = context as? SkillingActionContext.Product ?: return@onEvent
            val source = made.source as? SkillingProductSource.Crafting ?: return@onEvent
            if (source.section != SPINNING || made.item != STRING || made.count <= 0) {
                return@onEvent
            }
            player.absorbSpunStrings(made.count)
        }
    }

    private fun Player.absorbSpunStrings(spun: Int) {
        if (inv.count(SPOOL) <= 0) return
        val room = spoolCapacity(this) - spoolStrings
        val moving = minOf(spun, room, inv.count(STRING))
        if (moving <= 0) return
        if (invDel(inv, STRING, moving).failure) return
        spoolStrings += moving
    }

    /**
     * Spools are consumed into the one kept, up to six in all. The strings themselves are account
     * wide, so only the capacity changes; nothing is carried across.
     */
    private fun ProtectedAccess.combine(firstSlot: Int, secondSlot: Int) {
        if (firstSlot == secondSlot) return
        val spoolId = SPOOL.asRSCM(RSCMType.OBJ)
        if (inv[firstSlot]?.id != spoolId || inv[secondSlot]?.id != spoolId) return
        if (player.spoolsCombined >= SPOOL_CAPACITIES.size - 1) {
            mes("Your spool already holds as much as it can.", ChatType.Spam)
            return
        }
        if (invDel(inv, SPOOL, 1, secondSlot).failure) return
        player.spoolsCombined++
        mes("You combine the spools. It now holds up to ${spoolCapacity(player)} bow strings.")
    }

    private fun ProtectedAccess.fill() {
        val room = spoolCapacity(player) - player.spoolStrings
        if (room <= 0) {
            mes("Your spool is already full.", ChatType.Spam)
            return
        }
        val loose = minOf(room, inv.count(STRING))
        val noted = minOf(room - loose, inv.count(CERT_STRING))
        if (loose + noted <= 0) {
            mes("You don't have any bow strings to put on the spool.", ChatType.Spam)
            return
        }
        if (loose > 0 && invDel(inv, STRING, loose).failure) return
        if (noted > 0 && invDel(inv, CERT_STRING, noted).failure) {
            if (loose > 0) invAdd(inv, STRING, loose)
            return
        }
        val added = loose + noted
        player.spoolStrings += added
        mes("You add $added bow ${strings(added)} to the spool.", ChatType.Spam)
    }

    private fun ProtectedAccess.check() {
        val stored = player.spoolStrings
        val max = spoolCapacity(player)
        mes("Your spool holds $stored bow ${strings(stored)} of a possible $max.")
    }

    private fun ProtectedAccess.empty(noted: Boolean) {
        val stored = player.spoolStrings
        if (stored <= 0) {
            mes("Your spool is empty.", ChatType.Spam)
            return
        }
        // Bow strings take a slot each, so only free slots can hold them; the notes stack, and
        // invAdd will find room in an existing stack when there is no free slot at all.
        val obj = if (noted) CERT_STRING else STRING
        val taking = if (noted) stored else minOf(stored, inv.freeSpace())
        val handed = if (taking <= 0) 0 else invAdd(inv, obj, taking).completed()
        if (handed <= 0) {
            mes("You don't have enough inventory space.", ChatType.Spam)
            return
        }
        // Charged for what actually landed, so a partial hand-over cannot lose strings.
        player.spoolStrings = stored - handed
        mes("You take $handed bow ${strings(handed)} from the spool.", ChatType.Spam)
    }

    private fun strings(count: Int) = if (count == 1) "string" else "strings"

    private companion object {
        private const val SPOOL = "obj.bowstring_spool"
        private const val STRING = "obj.bow_string"
        private const val CERT_STRING = "obj.cert_bow_string"
        private const val SPINNING = "Spinning"
        private const val EMPTY_OP = 3
        // The client numbers subops from zero; the obj config lists them from one.
        private const val SUBOP_STRINGS = 0
        private const val SUBOP_NOTES = 1
    }
}
