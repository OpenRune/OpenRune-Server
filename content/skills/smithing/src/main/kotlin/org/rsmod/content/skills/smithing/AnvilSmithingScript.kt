package org.rsmod.content.skills.smithing

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.hook.AnvilOpHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.stat.skillCycles
import org.rsmod.api.player.stat.smithingLvl
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLocCategory1
import org.rsmod.api.script.onOpLocCategoryU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.smithing.SmithingBarsRow
import org.rsmod.content.quest.area.falador.doricsquest.DoricsQuest
import org.rsmod.content.skills.crafting.interfaces.MakeQuantity
import org.rsmod.content.skills.crafting.interfaces.MakeQuantityColumn
import org.rsmod.content.skills.crafting.interfaces.makeQuantity
import org.rsmod.content.skills.crafting.interfaces.selectMakeQuantity
import org.rsmod.content.skills.crafting.interfaces.setMakeQuantity
import org.rsmod.content.skills.smithing.util.SmithingData
import org.rsmod.content.skills.smithing.util.SmithingProductMeta
import org.rsmod.content.skills.smithing.util.SmithingUtils
import org.rsmod.content.skills.smithing.util.SmithingUtils.hasHammer
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class AnvilSmithingScript
@Inject
constructor(
    private val xpMods: XpModifiers,
    private val dorics: DoricsQuest,
    private val anvilHooks: Set<@JvmSuppressWildcards AnvilOpHook>,
    private val restrictions: Set<@JvmSuppressWildcards SmithingRestrictHook>,
) : PluginScript() {

    private val hammers = setOf(
        "obj.hammer",
        "obj.imcando_hammer",
        "obj.imcando_hammer_offhand"
    )

    private var ProtectedAccess.smithingBarType by intVarBit(SmithingData.SMITHING_BAR_TYPE_VARBIT)
    private var ProtectedAccess.smithingBarLastType by intVarBit("varbit.smithing_bar_lasttype")
    private var ProtectedAccess.smithingItemLastType by intVarBit("varbit.smithing_item_lasttype")

    override fun ScriptContext.startup() {
        hammers.forEach { hammer ->
            onOpLocCategoryU(SmithingData.ANVIL_CATEGORY, hammer) {
                mes(
                    "To smith a metal bar, click on the anvil while you have the bar in your inventory.",
                )
            }
        }

        SmithingData.barOutputInternals.forEach { barInternal ->
            onOpLocCategoryU(SmithingData.ANVIL_CATEGORY, barInternal) {
                // TODO(content): [verify:in_game] Whether Doric also stops a bar used on his anvil.
                if (!with(dorics) { mayUseAnvil(it.type) }) return@onOpLocCategoryU
                SmithingData.barsByOutput[barInternal]?.let { queueOpenSmithing(it) }
            }
        }

        onOpLocCategory1(SmithingData.ANVIL_CATEGORY) {
            val hook = anvilHooks.firstOrNull { hook -> hook.claims(player, it.loc) }
            if (hook != null) {
                with(hook) { use(it.loc) }
                return@onOpLocCategory1
            }
            if (!with(dorics) { mayUseAnvil(it.type) }) return@onOpLocCategory1
            val bar = selectedBar()
            if (bar == null) {
                if (!hasHammer()) {
                    mesbox("You need a hammer to work the metal with.")
                } else {
                    mesbox("You should select an item from your inventory and use it on the anvil.")
                }
                return@onOpLocCategory1
            }
            queueOpenSmithing(bar)
        }

        SmithingData.smithingButtonComponents.forEach { component ->
            onIfModalButton(component) { handleSmithingInterfaceClick(it.component.packed) }
        }

        MakeQuantity.entries.forEach { quantity ->
            onIfModalButton(smithingComponent(quantity.button)) {
                selectMakeQuantity(makeQuantityColumn(), quantity)
            }
        }
        onIfModalButton(smithingComponent("make_some")) {}

        onPlayerQueueWithArgs<OpenAnvilTask>("queue.smithing_anvil_open") {
            openAnvilSmithing(it.args.barInternal)
        }

        onPlayerQueueWithArgs<AnvilSmithTask>("queue.smithing_anvil") {
            processSmithTask(it.args)
        }
    }

    private fun ProtectedAccess.queueOpenSmithing(bar: SmithingBarsRow) {
        weakQueue("queue.smithing_anvil_open", 1, OpenAnvilTask(bar.output.internalName))
    }

    private suspend fun ProtectedAccess.openAnvilSmithing(barInternal: String) {
        val bar = SmithingData.barsByOutput[barInternal] ?: return
        if (!canSmithBar(bar)) {
            return
        }
        openSmithingInterface(bar)
    }

    private suspend fun ProtectedAccess.handleSmithingInterfaceClick(componentPacked: Int) {
        val bar = SmithingData.barAtIndex(smithingBarType) ?: return
        val componentString = RSCM.getReverseMapping(RSCMType.COMPONENT, componentPacked)
        val itemName = SmithingData.typeForChild(componentString, bar) ?: return
        val meta = SmithingData.metaForName(bar, itemName) ?: return
        val denial = restrictions.firstNotNullOfOrNull { it.restrict(player, meta) }
        if (denial != null) {
            mes(denial)
            return
        }

        SmithingData.barIndexFor(bar)?.let { smithingBarLastType = it }
        val productIndex = SmithingData.smithingButtonComponents.indexOf(componentString) + 1
        if (productIndex > 0) {
            smithingItemLastType = productIndex
        }

        ifCloseSub(SmithingData.SMITHING_INTERFACE)
        startSmithing(meta, makeQuantity())
    }

    private fun ProtectedAccess.makeQuantityColumn(): MakeQuantityColumn {
        val bar = SmithingData.barAtIndex(smithingBarType)
        return MakeQuantityColumn(
            component = ::smithingComponent,
            countedObj = bar?.output?.internalName ?: SmithingData.barOutputInternals.first(),
            stepX = MAKEX_STEP_X,
            stepY = MAKEX_STEP_Y,
        )
    }

    private suspend fun ProtectedAccess.canSmithBar(bar: SmithingBarsRow): Boolean {
        if (!hasHammer()) {
            mes("You need a hammer to work metal with an anvil.")
            return false
        }
        val barName = SmithingUtils.itemName(bar.output, "bar").lowercase()
        return SmithingUtils.requireSmithingLevel(
            this,
            bar.statReq.first().t1,
            "work $barName",
        )
    }

    private suspend fun ProtectedAccess.openSmithingInterface(bar: SmithingBarsRow) {
        SmithingData.barIndexFor(bar)?.let { smithingBarType = it }
        setMakeQuantity(inv.count(bar.output.internalName))
        ifOpenMainModal(SmithingData.SMITHING_INTERFACE)
    }

    private fun ProtectedAccess.selectedBar(): SmithingBarsRow? {
        val smithingLevel = player.smithingLvl

        SmithingData.barAtIndex(smithingBarType)
            ?.takeIf { inv.contains(it.output.internalName) && smithingLevel >= it.statReq.first().t1 }
            ?.let {
                return it
            }

        val bestBar =
            SmithingData.allBars
                .filter { inv.contains(it.output.internalName) && smithingLevel >= it.statReq.first().t1 }
                .maxByOrNull { it.statReq.first().t1 }

        if (bestBar != null) {
            SmithingData.barIndexFor(bestBar)?.let { smithingBarType = it }
        }

        return bestBar
    }

    private suspend fun ProtectedAccess.startSmithing(meta: SmithingProductMeta, amount: Int) {
        if (!canSmithProduct(meta)) {
            return
        }

        val maxAmount = inv.count(meta.bar.output.internalName) / meta.barCount
        val craftAmount = amount.coerceAtMost(maxAmount)
        if (craftAmount <= 0) {
            return
        }

        anim("seq.human_smithing")
        // The first queue countdown includes the current tick.
        strongQueue(
            "queue.smithing_anvil",
            ANVIL_FIRST_DELAY + 1,
            AnvilSmithTask(meta, craftAmount, completed = 0),
        )
    }

    private suspend fun ProtectedAccess.processSmithTask(task: AnvilSmithTask) {
        if (!canSmithProduct(task.meta)) {
            resetAnim()
            return
        }

        performSmith(task.meta)

        val completed = task.completed + 1
        if (completed >= task.amount) {
            return
        }

        if (!canSmithProduct(task.meta)) {
            resetAnim()
            return
        }

        anim("seq.human_smithing", delay = 15)
        // Continuations also count down on the tick they are queued.
        weakQueue(
            "queue.smithing_anvil",
            player.skillCycles("stat.smithing", SmithingUtils.anvilActionDelay(player)) + 1,
            task.copy(completed = completed),
        )
    }

    private fun ProtectedAccess.performSmith(meta: SmithingProductMeta) {
        val product =
            SkillingProduct(
                player = player,
                skill = "stat.smithing",
                item = meta.product.internalName,
                count = meta.numProduced,
                experience = meta.barCount * meta.bar.smithxp / 10.0 * xpMods.get(player, "stat.smithing"),
                source = SkillingProductSource.Anvil(meta.bar, meta.product, meta.barCount),
                inputs = listOf(SkillingInput(meta.bar.output.internalName, meta.barCount)),
            )
        if (awardSkillingProduct(product) != SkillingAwardResult.Success) {
            resetAnim()
            return
        }
        val tutorialDagger = player.isInTutorial && meta.product.internalName == "obj.bronze_dagger"
        if (!tutorialDagger) {
            spam(forgedMessage(meta))
        }
    }

    private val Player.isInTutorial: Boolean
        get() = vars["varp.tutorial"] in 1 until 1000

    private fun forgedMessage(meta: SmithingProductMeta): String {
        val item = meta.name.removePrefix("${meta.bar.prefix} ")
        val made = if (meta.numProduced > 1) "some $item" else SmithingUtils.prefixAn(item)
        return "You hammer the ${meta.bar.prefix} and make $made."
    }

    private suspend fun ProtectedAccess.canSmithProduct(meta: SmithingProductMeta): Boolean {
        if (!canSmithBar(meta.bar)) {
            return false
        }

        if (!SmithingUtils.requireSmithingLevel(
                this,
                meta.level,
                "make ${SmithingUtils.prefixAn(meta.name)}",
            )
        ) {
            return false
        }

        if (meta.barCount > inv.count(meta.bar.output.internalName)) {
            val barName = SmithingUtils.itemName(meta.bar.output, "bar").lowercase()
            mesbox(
                "You don't have enough ${SmithingUtils.pluralize(barName, meta.barCount)} to make " +
                    SmithingUtils.prefixAn(meta.name) + ".",
            )
            return false
        }

        return true
    }

    private data class OpenAnvilTask(
        val barInternal: String,
    )

    private data class AnvilSmithTask(
        val meta: SmithingProductMeta,
        val amount: Int,
        val completed: Int,
    )

    private companion object {
        private const val ANVIL_FIRST_DELAY = 3
        private const val MAKEX_STEP_X = 0
        private const val MAKEX_STEP_Y = 45
    }
}

private fun smithingComponent(name: String): String = "component.smithing:$name"
