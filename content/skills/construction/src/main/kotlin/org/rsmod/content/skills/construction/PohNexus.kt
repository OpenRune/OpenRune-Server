package org.rsmod.content.skills.construction

import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.resyncVar
import org.rsmod.game.entity.Player

/** The teleports in a portal nexus by slot, 0 for a free slot, and the one on its left click. */
internal data class NexusLayout(val slots: List<Int>, val leftClick: Int) {
    val teleports: List<Int>
        get() = slots.filter { it != 0 }

    /** Puts [id] in the first free slot, or returns null if it has none or holds [id] already. */
    fun add(id: Int, capacity: Int): NexusLayout? {
        val free = slots.indexOf(0)
        if (id in slots || free !in 0 until capacity) return null
        return copy(slots = slots.toMutableList().also { it[free] = id })
    }

    fun remove(id: Int): NexusLayout =
        NexusLayout(
            slots = slots.map { if (it == id) 0 else it },
            leftClick = if (PohNexus.baseId(leftClick) == id) 0 else leftClick,
        )

    fun swap(first: Int, second: Int): NexusLayout? {
        if (first !in slots.indices || second !in slots.indices) return null
        val swapped = slots.toMutableList()
        swapped[first] = slots[second]
        swapped[second] = slots[first]
        return copy(slots = swapped)
    }

    fun addedTo(saved: NexusLayout): List<Int> = teleports - saved.teleports.toSet()
}

/**
 * The portal nexus of a house. Its windows read a second, temporary set of slots, which the client
 * edits by itself while teleports are dragged around; the server repeats every step on its copy.
 */
internal object PohNexus {
    const val ROOM_TYPE = 28

    private const val ALTERNATE_OFFSET = 150

    private var Player.savedLeftClick: Int by intVarBit("varbit.poh_nexus_left_click")
    private var Player.shownLeftClick: Int by intVarBit("varbit.poh_nexus_left_click_temp")
    private var Player.shownTier: Int by intVarBit("varbit.poh_nexus_id")

    fun saved(player: Player): NexusLayout =
        NexusLayout(SAVED_SLOTS.map { player.vars[it] }, player.savedLeftClick)

    fun shown(player: Player): NexusLayout =
        NexusLayout(SHOWN_SLOTS.map { player.vars[it] }, player.shownLeftClick)

    fun save(player: Player, layout: NexusLayout) {
        write(player, SAVED_SLOTS, layout.slots)
        player.savedLeftClick = layout.leftClick
    }

    fun show(player: Player, layout: NexusLayout) {
        write(player, SHOWN_SLOTS, layout.slots)
        player.shownLeftClick = layout.leftClick
    }

    fun showTier(player: Player, tier: Int) {
        player.shownTier = tier
    }

    fun shownCapacity(player: Player): Int =
        when (player.shownTier) {
            1 -> 4
            2 -> 8
            3 -> SHOWN_SLOTS.size
            else -> 0
        }

    /** Undoes a change the client made to its own copy of the slots and the server refused. */
    fun resync(player: Player) {
        SHOWN_VARPS.forEach(player::resyncVar)
    }

    fun clear(player: Player) {
        save(player, NexusLayout(SAVED_SLOTS.map { 0 }, leftClick = 0))
    }

    fun baseId(id: Int): Int = if (isAlternate(id)) id - ALTERNATE_OFFSET else id

    fun alternateId(id: Int): Int = baseId(id) + ALTERNATE_OFFSET

    fun isAlternate(id: Int): Boolean = id > ALTERNATE_OFFSET

    private fun write(player: Player, varbits: List<String>, values: List<Int>) {
        for ((varbit, value) in varbits.zip(values)) {
            if (player.vars[varbit] != value) VarPlayerIntMapSetter.set(player, varbit, value)
        }
    }

    private val SAVED_SLOTS =
        listOf(
            "varbit.poh_nexus_tele_1",
            "varbit.poh_nexus_tele_2",
            "varbit.poh_nexus_tele_3",
            "varbit.poh_nexus_tele_4",
            "varbit.poh_nexus_tele_5",
            "varbit.poh_nexus_tele_6",
            "varbit.poh_nexus_tele_7",
            "varbit.poh_nexus_tele_8",
            "varbit.poh_nexus_tele_9",
            "varbit.poh_nexus_tele_10",
            "varbit.poh_nexus_tele_11",
            "varbit.poh_nexus_tele_12",
            "varbit.poh_nexus_tele_13",
            "varbit.poh_nexus_tele_14",
            "varbit.poh_nexus_tele_15",
            "varbit.poh_nexus_tele_16",
            "varbit.poh_nexus_tele_17",
            "varbit.poh_nexus_tele_18",
            "varbit.poh_nexus_tele_19",
            "varbit.poh_nexus_tele_20",
            "varbit.poh_nexus_tele_21",
            "varbit.poh_nexus_tele_22",
            "varbit.poh_nexus_tele_23",
            "varbit.poh_nexus_tele_24",
            "varbit.poh_nexus_tele_25",
            "varbit.poh_nexus_tele_26",
            "varbit.poh_nexus_tele_27",
            "varbit.poh_nexus_tele_28",
            "varbit.poh_nexus_tele_29",
            "varbit.poh_nexus_tele_30",
            "varbit.poh_nexus_tele_31",
            "varbit.poh_nexus_tele_32",
            "varbit.poh_nexus_tele_33",
            "varbit.poh_nexus_tele_34",
            "varbit.poh_nexus_tele_35",
            "varbit.poh_nexus_tele_36",
            "varbit.poh_nexus_tele_37",
            "varbit.poh_nexus_tele_38",
            "varbit.poh_nexus_tele_39",
            "varbit.poh_nexus_tele_40",
            "varbit.poh_nexus_tele_41",
        )

    private val SHOWN_SLOTS =
        listOf(
            "varbit.poh_nexus_tele_1_temp",
            "varbit.poh_nexus_tele_2_temp",
            "varbit.poh_nexus_tele_3_temp",
            "varbit.poh_nexus_tele_4_temp",
            "varbit.poh_nexus_tele_5_temp",
            "varbit.poh_nexus_tele_6_temp",
            "varbit.poh_nexus_tele_7_temp",
            "varbit.poh_nexus_tele_8_temp",
            "varbit.poh_nexus_tele_9_temp",
            "varbit.poh_nexus_tele_10_temp",
            "varbit.poh_nexus_tele_11_temp",
            "varbit.poh_nexus_tele_12_temp",
            "varbit.poh_nexus_tele_13_temp",
            "varbit.poh_nexus_tele_14_temp",
            "varbit.poh_nexus_tele_15_temp",
            "varbit.poh_nexus_tele_16_temp",
            "varbit.poh_nexus_tele_17_temp",
            "varbit.poh_nexus_tele_18_temp",
            "varbit.poh_nexus_tele_19_temp",
            "varbit.poh_nexus_tele_20_temp",
            "varbit.poh_nexus_tele_21_temp",
            "varbit.poh_nexus_tele_22_temp",
            "varbit.poh_nexus_tele_23_temp",
            "varbit.poh_nexus_tele_24_temp",
            "varbit.poh_nexus_tele_25_temp",
            "varbit.poh_nexus_tele_26_temp",
            "varbit.poh_nexus_tele_27_temp",
            "varbit.poh_nexus_tele_28_temp",
            "varbit.poh_nexus_tele_29_temp",
            "varbit.poh_nexus_tele_30_temp",
            "varbit.poh_nexus_tele_31_temp",
            "varbit.poh_nexus_tele_32_temp",
            "varbit.poh_nexus_tele_33_temp",
            "varbit.poh_nexus_tele_34_temp",
            "varbit.poh_nexus_tele_35_temp",
            "varbit.poh_nexus_tele_36_temp",
            "varbit.poh_nexus_tele_37_temp",
            "varbit.poh_nexus_tele_38_temp",
            "varbit.poh_nexus_tele_39_temp",
            "varbit.poh_nexus_tele_40_temp",
            "varbit.poh_nexus_tele_41_temp",
        )

    private val SHOWN_VARPS =
        listOf(
            "varp.poh_nexus_temp",
            "varp.poh_nexus_teleport1_temp",
            "varp.poh_nexus_teleport2_temp",
            "varp.poh_nexus_teleport3_temp",
            "varp.poh_nexus_teleport4_temp",
            "varp.poh_nexus_teleport5_temp",
            "varp.poh_nexus_teleport6_temp",
            "varp.poh_nexus_teleport7_temp",
            "varp.poh_nexus_teleport8_temp",
            "varp.poh_nexus_teleport9_temp",
        )
}
