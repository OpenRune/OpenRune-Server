package org.rsmod.content.skills.herblore.decanting

import dev.openrune.types.ItemServerType
import org.rsmod.api.table.PotionRow

/** A drink that can be poured between vessels: `vials[0]` is the one-dose item. */
class PotionDoses(private val vials: List<ItemServerType>, val vessel: ItemServerType) {
    val capacity: Int
        get() = vials.size

    fun ofDose(dose: Int): ItemServerType = vials[dose - 1]

    fun ofDoseOrVessel(dose: Int): ItemServerType = if (dose == 0) vessel else ofDose(dose)

    companion object {
        // UNVERIFIED: obj id order, from one recording that poured ancient brew before remedy.
        val ALL: List<PotionDoses> by lazy {
            PotionRow.all()
                .filter { it.raidOnly.isEmpty() && it.minigameOnly.isEmpty() }
                .map { PotionDoses(it.items.reversed(), it.empty) }
                .sortedBy { it.ofDose(1).id }
        }
    }
}
