package org.rsmod.content.skills.cooking

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.cooking.CookingCutFruitRow
import org.rsmod.content.skills.Material
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FruitCuttingEvents @Inject constructor(private val objRepo: ObjRepository) : PluginScript() {

    override fun ScriptContext.startup() {
        for (fruit in CookingCutFruitRow.all()) {
            onOpHeldU("obj.knife", fruit.wholeGameval) { chooseCut(fruit) }
        }
        onPlayerQueueWithArgs<Cut>("queue.cooking_cut_fruit") { cutNext(it.args) }
    }

    private suspend fun ProtectedAccess.chooseCut(fruit: CookingCutFruitRow) {
        val whole = listOf(Material(fruit.wholeGameval))
        openSkillMulti(
            SkillMultiConfig(
                actionType = SkillingActionType.CUT,
                verb = "cut",
                entries =
                    listOf(
                        SkillMultiEntry(fruit.slicesGameval, whole, fruit.sliceLabel),
                        SkillMultiEntry(fruit.chunksGameval, whole, "Dice it"),
                    ),
                titleOverride = "How would you like to cut the ${fruit.whole.name.lowercase()}?",
                eventsEndAtMaxCount = true,
                padLabels = true,
            )
        ) { selection ->
            val slices = selection.entry.internal == fruit.slicesGameval
            weakQueue("queue.cooking_cut_fruit", FIRST_CUT, Cut(fruit, slices, selection.amount))
        }
    }

    private fun ProtectedAccess.cutNext(cut: Cut) {
        val (fruit, slices, left) = cut
        if (!invDel(inv, fruit.wholeGameval).success) return
        val piece = if (slices) fruit.slicesGameval else fruit.chunksGameval
        repeat(if (slices) fruit.sliceCount else 1) { invAddOrDrop(objRepo, piece) }
        val shape = if (slices) fruit.sliceName else "chunks"
        spam("You cut the ${fruit.whole.name.lowercase()} into $shape.")
        if (left > 1 && fruit.wholeGameval in inv) {
            weakQueue("queue.cooking_cut_fruit", NEXT_CUT, cut.copy(left = left - 1))
        }
    }

    private data class Cut(val fruit: CookingCutFruitRow, val slices: Boolean, val left: Int)

    private companion object {
        /** A queue counts the tick it is added on, so these are one and two ticks. */
        const val FIRST_CUT = 2
        const val NEXT_CUT = 3
    }
}
