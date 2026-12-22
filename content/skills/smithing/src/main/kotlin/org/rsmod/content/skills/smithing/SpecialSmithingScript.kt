package org.rsmod.content.skills.smithing

import jakarta.inject.Inject
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.stat.skillCycles
import org.rsmod.api.script.onOpLocCategoryU
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.smithing.SmithingSpecialsRow
import org.rsmod.content.quest.area.falador.doricsquest.DoricsQuest
import org.rsmod.content.skills.Material
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.content.skills.smithing.util.SmithingUtils
import org.rsmod.content.skills.smithing.util.SmithingUtils.hasHammer
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Otto's training is not in yet, so barbarian anvils are open to everyone. */
class SpecialSmithingScript
@Inject
constructor(private val xpMods: XpModifiers, private val dorics: DoricsQuest) : PluginScript() {
    private data class SpecialSmithTask(val recipe: SmithingSpecialsRow, val amount: Int)

    override fun ScriptContext.startup() {
        val (barbarian, anvil) =
            SmithingSpecialsRow.all().partition { it.category == "Barbarian" }
        for ((bar, made) in barbarian.groupBy { it.input.first().internalName }) {
            onOpLocU("loc.brut_anvil", bar) { chooseProduct(made) }
        }
        for ((bar, made) in anvil.groupBy { it.input.first().internalName }) {
            onOpLocCategoryU("category.anvil", bar) {
                if (with(dorics) { mayUseAnvil(it.type) }) {
                    chooseProduct(made)
                }
            }
        }
        onPlayerQueueWithArgs<SpecialSmithTask>(QUEUE) { smith(it.args) }
    }

    private suspend fun ProtectedAccess.chooseProduct(made: List<SmithingSpecialsRow>) {
        if (!hasHammer()) {
            mes("You need a hammer to work metal with an anvil.")
            return
        }
        val menu =
            SkillMultiConfig(
                actionType = SkillingActionType.MAKE,
                verb = "make",
                entries = made.map { SkillMultiEntry(it.output.internalName, it.materials()) },
                showUnavailable = true,
            )
        openSkillMulti(menu) { selection ->
            val recipe = made.first { it.output.internalName == selection.entry.internal }
            if (canSmith(recipe)) {
                anim("seq.human_smithing")
                weakQueue(QUEUE, SMITH_TICKS, SpecialSmithTask(recipe, selection.amount))
            }
        }
    }

    private suspend fun ProtectedAccess.smith(task: SpecialSmithTask) {
        val recipe = task.recipe
        if (!canSmith(recipe)) {
            resetAnim()
            return
        }
        val product =
            SkillingProduct(
                player = player,
                skill = "stat.smithing",
                item = recipe.output.internalName,
                count = recipe.outputAmount,
                experience = recipe.xp / 10.0 * xpMods.get(player, "stat.smithing"),
                source = SkillingProductSource.AnvilSpecial(recipe),
                inputs = recipe.materials().map { SkillingInput(it.internal, it.count) },
            )
        val made = awardSkillingProduct(product) == SkillingAwardResult.Success
        if (!made || task.amount <= 1) {
            resetAnim()
            return
        }
        anim("seq.human_smithing")
        weakQueue(
            QUEUE,
            player.skillCycles("stat.smithing", SMITH_TICKS),
            task.copy(amount = task.amount - 1),
        )
    }

    private suspend fun ProtectedAccess.canSmith(recipe: SmithingSpecialsRow): Boolean {
        if (!hasHammer() || recipe.materials().any { inv.count(it.internal) < it.count }) {
            mes("You don't have everything you need to make that.")
            return false
        }
        return SmithingUtils.requireSmithingLevel(this, recipe.statReq.first().t1, "make that")
    }

    private fun SmithingSpecialsRow.materials(): List<Material> =
        input.mapIndexed { index, item -> Material(item.internalName, inputAmount[index]) }

    private companion object {
        const val QUEUE = "queue.smithing_special"
        const val SMITH_TICKS = 5
    }
}
