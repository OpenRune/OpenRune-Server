package org.rsmod.content.other.barrows

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.VarBitType
import dev.openrune.types.ItemServerType
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.BarrowsEquipmentRow
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

/** One of the forms a Barrows item goes through: pristine, 100, 75, 50, 25 and broken. */
class BarrowsStage
private constructor(private val row: BarrowsEquipmentRow, private val index: Int) {
    val type: ItemServerType = forms(row)[index]

    private val wearVarBit: VarBitType = checkNotNull(ServerCacheManager.getVarbit(row.wear))

    val pristine: ItemServerType
        get() = row.pristine

    val broken: ItemServerType
        get() = row.broken

    val isPristine: Boolean
        get() = index == 0

    val isBroken: Boolean
        get() = type.id == row.broken.id

    val wearSubject: String
        get() = row.wearSubject

    val next: ItemServerType
        get() = forms(row)[index + 1]

    /** The wear within the current form. All copies of an item share it. */
    fun wear(player: Player): Int = player.vars[wearVarBit]

    fun setWear(player: Player, wear: Int) {
        VarPlayerIntMapSetter.set(player, wearVarBit, wear)
    }

    fun lostPoints(player: Player): Int =
        when {
            isPristine -> 0
            isBroken -> POINTS_PER_STAGE * row.wornDown.size
            else -> POINTS_PER_STAGE * (index - 1) + wear(player)
        }

    fun repairCost(player: Player): Int = lostPoints(player) * row.coinsPerPoint

    companion object {
        const val POINTS_PER_STAGE = 250

        private val STAGES: Map<Int, BarrowsStage> =
            BarrowsEquipmentRow.all()
                .flatMap { row -> forms(row).indices.map { BarrowsStage(row, it) } }
                .associateBy { it.type.id }

        val all: Collection<BarrowsStage>
            get() = STAGES.values

        fun of(obj: InvObj?): BarrowsStage? = STAGES[obj?.id]

        private fun forms(row: BarrowsEquipmentRow) =
            listOf(row.pristine) + row.wornDown + row.broken
    }
}
