package org.rsmod.content.areas.misc.mortmyre

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.enums.NamedEnums.druid_pouch_charges
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeldU
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The number of filled pouches in the stack is the number of charges. */
class DruidPouch @Inject constructor(private val quest: NatureSpirit) : PluginScript() {
    private val charges by lazy {
        druid_pouch_charges.backing.entries
            .map { Blossom(it.key.id, it.key.internalName, checkNotNull(it.value)) }
            .sortedByDescending(Blossom::charges)
    }

    override fun ScriptContext.startup() {
        for (pouch in listOf(FILLED, EMPTY)) {
            onOpHeld4(pouch) { fillIfTold(pouch) }
            for (blossom in listOf(FUNGUS, STEM, PEAR)) {
                onOpHeldU(blossom, pouch) { fillIfTold(pouch) }
            }
        }
    }

    fun isFilled(player: Player): Boolean = FILLED in player.inv

    private suspend fun ProtectedAccess.fillIfTold(pouch: String) {
        if (quest.hasReached(player, NatureSpirit.SICKLE_BLESSED)) {
            fill()
        } else {
            objbox(pouch, "You've not been told how to use this item yet.")
        }
    }

    fun ProtectedAccess.fill() {
        val carried = charges.flatMap { blossom -> List(inv.physicalCount(blossom.obj)) { blossom } }
        if (carried.size < BLOSSOMS_PER_FILL) {
            mes("You need at least three blossomed items to add something to the druid pouch.")
            return
        }
        val used = carried.take(BLOSSOMS_PER_FILL)
        val gained = used.sumOf(Blossom::charges)
        if (!player.fill(used, gained)) {
            return
        }
        mes("You add ${NUMBERS[gained]} harvested items to your druid pouch.")
        soundSynth("synth.lunar_hunter_kit_inv")
        quest.filledPouch(player)
    }

    private fun Player.fill(used: List<Blossom>, gained: Int): Boolean {
        val filled = FILLED.asRSCM(RSCMType.OBJ)
        val empty = EMPTY.asRSCM(RSCMType.OBJ)
        val emptySlot = if (FILLED in inv) null else inv.indexOfFirst { it?.id == empty }
        return invTransaction(inv) {
                val carried = select(inv)
                for (blossom in used) {
                    delete(carried, blossom.id, count = 1)
                }
                if (emptySlot != null) {
                    delete(carried, empty, count = 1, slot = emptySlot)
                }
                add(carried, filled, count = gained, slot = emptySlot)
            }
            .success
    }

    /** The last charge leaves an empty pouch in its slot. */
    fun ProtectedAccess.spendCharge(): Boolean {
        val slot = inv.indexOfFirst { it?.id == FILLED.asRSCM(RSCMType.OBJ) }
        val pouch = inv[slot] ?: return false
        if (pouch.count > 1) {
            return invDel(inv, FILLED, count = 1).success
        }
        val emptied = player.invTransaction(inv) {
            val carried = select(inv)
            delete(carried, FILLED.asRSCM(RSCMType.OBJ), count = 1, slot = slot)
            add(carried, EMPTY.asRSCM(RSCMType.OBJ), count = 1, slot = slot)
        }
        return emptied.success
    }

    private data class Blossom(val id: Int, val obj: String, val charges: Int)

    internal companion object {
        const val FILLED = "obj.druid_pouch"
        const val EMPTY = "obj.druid_pouch_empty"
        const val FUNGUS = "obj.mortmyremushroom"
        const val STEM = "obj.mortmyrebuddingstem"
        const val PEAR = "obj.mortmyrepear"
        const val BLOSSOMS_PER_FILL = 3
        val NUMBERS =
            mapOf(
                3 to "three",
                4 to "four",
                5 to "five",
                6 to "six",
                7 to "seven",
                8 to "eight",
                9 to "nine",
            )
    }
}
