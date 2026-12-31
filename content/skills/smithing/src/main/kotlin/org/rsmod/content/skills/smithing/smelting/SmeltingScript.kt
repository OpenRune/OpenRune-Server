package org.rsmod.content.skills.smithing.smelting

import jakarta.inject.Inject
import kotlin.random.Random
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.hook.FurnaceSmeltHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.stat.resolveSkillRoll
import org.rsmod.api.player.stat.skillCycles
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocCategory2
import org.rsmod.api.script.onOpLocCategoryU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.smithing.SmithingBarsRow
import org.rsmod.content.skills.Material
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.crafting.interfaces.hasGoldCraftingBars
import org.rsmod.content.skills.crafting.interfaces.hasSilverCraftingBars
import org.rsmod.content.skills.crafting.interfaces.openGoldCrafting
import org.rsmod.content.skills.crafting.interfaces.openSilverCrafting
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.content.skills.smithing.hasCannonballFurnaceMould
import org.rsmod.content.skills.smithing.openCannonballFurnaceMenu
import org.rsmod.content.skills.smithing.util.SmithingBonuses
import org.rsmod.content.skills.smithing.util.SmithingBonuses.effectiveCoalAmount
import org.rsmod.content.skills.smithing.util.SmithingBonuses.isBarEligibleForVarrockArmour
import org.rsmod.content.skills.smithing.util.SmithingBonuses.isEdgevilleFurnace
import org.rsmod.content.skills.smithing.util.SmithingBonuses.rollVarrockDoubleBar
import org.rsmod.content.skills.smithing.util.SmithingBonuses.shouldConsumeSmithingCatalyst
import org.rsmod.content.skills.smithing.util.SmithingBonuses.varrockArmourTier
import org.rsmod.content.skills.smithing.util.SmithingUtils
import org.rsmod.game.inv.Inventory
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class SmeltingScript
@Inject
constructor(
    private val xpMods: XpModifiers,
    private val smeltHooks: Set<@JvmSuppressWildcards FurnaceSmeltHook>,
) : PluginScript() {

    private val allBars = SmithingBarsRow.Companion.all()
    private val normalBars = allBars.filter { it.output.internalName != "obj.lovakite_bar" }
    private val barsByOutput = allBars.associateBy { it.output.internalName }

    override fun ScriptContext.startup() {
        onOpLocCategory2("category.furnace") {
            val locInternal = it.type.internalName
            val coords = it.loc.coords
            val hook = smeltHooks.firstOrNull { hook -> hook.claims(player) }
            if (hook != null) {
                with(hook) { smelt() }
            } else if (hasBarSmeltMaterials()) {
                openStandardSmeltMenu(locInternal, coords)
            } else if (hasCannonballFurnaceMould()) {
                openCannonballFurnaceMenu(locInternal)
            } else if (hasGoldCraftingBars()) {
                openGoldCrafting()
            } else if (hasSilverCraftingBars()) {
                openSilverCrafting()
            } else {
                val fallback = smeltHooks.firstOrNull { it.claimsAsFallback(player) }
                if (fallback != null) with(fallback) { smelt() }
            }
        }

        onOpLoc1("loc.lovakengj_furnace_large_01") { openLovakiteSmeltMenu() }

        for (ore in normalBars.flatMap { bar -> bar.input.map { it.internalName } }.distinct()) {
            onOpLocCategoryU("category.furnace", ore) {
                if (hasBarSmeltMaterials()) {
                    openStandardSmeltMenu(it.type.internalName, it.loc.coords)
                } else {
                    mes("Nothing interesting happens.")
                }
            }
        }

        onPlayerQueueWithArgs<SmeltTask>("queue.smithing_bar_smelt") {
            processSmeltTask(it.args)
        }
    }

    private fun ProtectedAccess.hasBarSmeltMaterials(): Boolean =
        normalBars.any { hasItemsForBar(it) }

    private suspend fun ProtectedAccess.openStandardSmeltMenu(
        furnaceLocInternal: String,
        furnaceCoords: org.rsmod.map.CoordGrid,
    ) {
        val smeltable = normalBars.filter { hasItemsForBar(it) }
        if (smeltable.isEmpty()) {
            return
        }

        openSkillMulti(
            SkillMultiConfig(
                verb = "smelt",
                actionType = SkillingActionType.SMELT,
                entries = smeltable.map { smeltEntry(it) },
                maxCountProvider = { inventory, entry ->
                    barsByOutput[entry.internal]?.let { maxSmeltCount(inventory, it) } ?: 0
                },
            ),
        ) { selection ->
            val bar = barsByOutput[selection.entry.internal] ?: return@openSkillMulti
            startSmelting(bar, selection.amount, furnaceLocInternal, furnaceCoords)
        }
    }

    private suspend fun ProtectedAccess.openLovakiteSmeltMenu() {
        val bar = barsByOutput["obj.lovakite_bar"] ?: return
        if (!hasItemsForBar(bar, regularFurnace = false)) {
            return
        }

        openSkillMulti(
            SkillMultiConfig(
                verb = "smelt",
                actionType = SkillingActionType.SMELT,
                entries = listOf(smeltEntry(bar)),
                maxCountProvider = { inventory, _ ->
                    maxSmeltCount(inventory, bar, regularFurnace = false)
                },
            ),
        ) { selection ->
            startSmelting(
                bar,
                selection.amount,
                furnaceLocInternal = "",
                furnaceCoords = player.coords,
                regularFurnace = false,
            )
        }
    }

    private fun ProtectedAccess.smeltEntry(bar: SmithingBarsRow): SkillMultiEntry {
        val materials = buildList {
            add(Material(bar.input.first().internalName, bar.inputAmount.first()))
            val secondary = bar.input.getOrNull(1)
            val secondaryAmt = bar.input.getOrNull(1)?.let { bar.inputAmount.getOrNull(1) }
            if (secondary != null && secondaryAmt != null && secondaryAmt > 0) {
                add(Material(secondary.internalName, effectiveCoalAmount(inv, bar, regularFurnace = true)))
            }
        }
        return SkillMultiEntry(bar.output.internalName, materials)
    }

    private fun ProtectedAccess.startSmelting(
        bar: SmithingBarsRow,
        requestedAmount: Int,
        furnaceLocInternal: String,
        furnaceCoords: org.rsmod.map.CoordGrid,
        regularFurnace: Boolean = true,
    ) {
        val amount = minOf(requestedAmount, maxSmeltCount(inv, bar, regularFurnace))
        if (amount <= 0) {
            return
        }

        queueNext(
            bar,
            amount,
            completed = 0,
            furnaceLocInternal = furnaceLocInternal,
            furnaceCoords = furnaceCoords,
            regularFurnace = regularFurnace,
        )
    }

    private suspend fun ProtectedAccess.processSmeltTask(task: SmeltTask) {
        if (!canSmelt(task.bar, task.regularFurnace)) {
            resetAnim()
            return
        }

        val made =
            performSmelt(
                task.bar,
                task.isSuperHeat,
                task.furnaceLocInternal,
                task.furnaceCoords,
                task.regularFurnace,
                remaining = task.amount - task.completed,
            )

        val completed = task.completed + made
        if (completed >= task.amount || !canSmelt(task.bar, task.regularFurnace)) {
            return
        }

        queueNext(
            task.bar,
            task.amount,
            completed,
            task.isSuperHeat,
            task.furnaceLocInternal,
            task.furnaceCoords,
            task.regularFurnace,
        )
    }

    private fun ProtectedAccess.queueNext(
        bar: SmithingBarsRow,
        amount: Int,
        completed: Int,
        isSuperHeat: Boolean = false,
        furnaceLocInternal: String = "",
        furnaceCoords: org.rsmod.map.CoordGrid = player.coords,
        regularFurnace: Boolean = true,
    ) {
        weakQueue(
            "queue.smithing_bar_smelt",
            if (completed == 0) SMELT_INITIAL_DELAY else smeltWait(),
            SmeltTask(bar, amount, completed, isSuperHeat, furnaceLocInternal, furnaceCoords, regularFurnace),
        )
    }

    /** One bar takes the wait between smelts plus the furnace animation, split so both can shrink. */
    private fun ProtectedAccess.smeltCycle(): Int =
        player.skillCycles("stat.smithing", SMELT_CYCLE_DELAY + SMELT_ANIM_DELAY)

    private fun ProtectedAccess.smeltAnimDelay(): Int =
        minOf(SMELT_ANIM_DELAY, smeltCycle() - 1).coerceAtLeast(1)

    private fun ProtectedAccess.smeltWait(): Int = (smeltCycle() - smeltAnimDelay()).coerceAtLeast(1)

    private suspend fun ProtectedAccess.performSmelt(
        bar: SmithingBarsRow,
        isSuperHeat: Boolean,
        furnaceLocInternal: String,
        furnaceCoords: org.rsmod.map.CoordGrid,
        regularFurnace: Boolean,
        remaining: Int = 1,
    ): Int {
        anim("seq.human_furnace")
        soundSynth("synth.furnace")
        delay(smeltAnimDelay())

        val isIronBar = bar.output.internalName == "obj.iron_bar"
        val hasRingOfForging = "obj.ring_of_forging" in player.worn
        val success = if (isIronBar && !hasRingOfForging && !isSuperHeat) {
            player.resolveSkillRoll("stat.smithing", 0.5, Random.nextBoolean(), bar.output.internalName)
        } else {
            true
        }

        if (!success) {
            if (invDel(inv, bar.input.first().internalName, bar.inputAmount.first()).success) {
                mes("The ore is too impure and you fail to refine it.")
            }
            return 1
        }

        val product = smeltProduct(bar, isSuperHeat, regularFurnace)
        if (awardSkillingProduct(product) != SkillingAwardResult.Success) {
            return 1
        }

        // The Varrock platebody smelts the next ore at the same time: a second set of ores.
        val extra =
            !isSuperHeat &&
                remaining > 1 &&
                varrockExtraBar(bar, furnaceLocInternal, furnaceCoords) &&
                hasItemsForBar(bar, regularFurnace) &&
                awardSkillingProduct(smeltProduct(bar, isSuperHeat, regularFurnace, isBonus = true)) ==
                SkillingAwardResult.Success
        if (extra) {
            spam("The Varrock platebody enabled you to smelt your next ore simultaneously.")
        }
        val metal = SmithingUtils.itemName(bar.output, "bar").removeSuffix(" bar").lowercase()
        spam("You retrieve a bar of $metal.")
        return if (extra) 2 else 1
    }

    private fun ProtectedAccess.smeltProduct(
        bar: SmithingBarsRow,
        isSuperHeat: Boolean,
        regularFurnace: Boolean,
        isBonus: Boolean = false,
    ): SkillingProduct =
        SkillingProduct(
            player = player,
            skill = "stat.smithing",
            item = bar.output.internalName,
            experience = SmithingSmeltXp.resolve(player, inv, bar, isSuperHeat, xpMods, regularFurnace),
            source = SkillingProductSource.Smelting(bar),
            isBonus = isBonus,
            inputs = smeltInputs(bar, regularFurnace),
        )

    private fun ProtectedAccess.smeltInputs(
        bar: SmithingBarsRow,
        regularFurnace: Boolean,
    ): List<SkillingInput> = buildList {
        add(SkillingInput(bar.input.first().internalName, bar.inputAmount.first()))
        val secondary = bar.input.getOrNull(1)
        if (secondary != null && (bar.inputAmount.getOrNull(1) ?: 0) > 0) {
            val amount = effectiveCoalAmount(inv, bar, regularFurnace)
            add(SkillingInput(secondary.internalName, amount))
        }
        if (shouldConsumeSmithingCatalyst(inv, bar, regularFurnace)) {
            add(SkillingInput(SmithingBonuses.SMITHING_CATALYST))
        }
    }

    private fun ProtectedAccess.varrockExtraBar(
        bar: SmithingBarsRow,
        furnaceLocInternal: String,
        furnaceCoords: org.rsmod.map.CoordGrid,
    ): Boolean {
        if (!isEdgevilleFurnace(furnaceLocInternal, furnaceCoords)) {
            return false
        }
        val tier = player.varrockArmourTier() ?: return false
        if (!isBarEligibleForVarrockArmour(bar, tier)) {
            return false
        }
        return rollVarrockDoubleBar()
    }

    private suspend fun ProtectedAccess.canSmelt(bar: SmithingBarsRow, regularFurnace: Boolean = true): Boolean {
        val primaryAmt = bar.inputAmount.first()
        val secondary = bar.input.getOrNull(1)
        val secondaryAmt = effectiveCoalAmount(inv, bar, regularFurnace)
        val primaryName = SmithingUtils.itemName(bar.input.first(), "ore")

        val hasPrimary = inv.count(bar.input.first().internalName) >= primaryAmt
        val requiresSecondary = secondary != null && (bar.input.getOrNull(1)?.let { bar.inputAmount.getOrNull(1) } ?: 0) > 0
        val hasSecondary = !requiresSecondary || inv.count(secondary.internalName) >= secondaryAmt

        if (!hasPrimary || !hasSecondary) {
            val message =
                if (!requiresSecondary) {
                    "You don't have ${SmithingUtils.countLiteral(primaryAmt)} $primaryName to smelt."
                } else {
                    val secondaryName = SmithingUtils.itemName(secondary, "materials")
                    val barName = SmithingUtils.itemName(bar.output, "bar")
                    "You need ${SmithingUtils.countLiteral(primaryAmt)} $primaryName and " +
                        "${SmithingUtils.countLiteral(secondaryAmt)} $secondaryName to make " +
                        "${SmithingUtils.prefixAn(barName)}."
                }
            mesbox(message)
            return false
        }

        return SmithingUtils.requireSmithingLevel(
            this,
            bar.statReq.first().t1,
            "smelt $primaryName",
        )
    }

    private fun ProtectedAccess.hasItemsForBar(bar: SmithingBarsRow, regularFurnace: Boolean = true): Boolean {
        val primaryAmt = bar.inputAmount.first()
        val secondaryAmt = effectiveCoalAmount(inv, bar, regularFurnace)
        val secondary = bar.input.getOrNull(1)
        val hasPrimary = inv.count(bar.input.first().internalName) >= primaryAmt
        val requiresSecondary = secondary != null && (bar.input.getOrNull(1)?.let { bar.inputAmount.getOrNull(1) } ?: 0) > 0
        val hasSecondary = !requiresSecondary || inv.count(secondary.internalName) >= secondaryAmt
        return hasPrimary && hasSecondary
    }

    private fun maxSmeltCount(
        inventory: Inventory,
        bar: SmithingBarsRow,
        regularFurnace: Boolean = true,
    ): Int {
        val primaryAmt = bar.inputAmount.first()
        val effectiveSecondaryAmt = effectiveCoalAmount(inventory, bar, regularFurnace)
        val secondary = bar.input.getOrNull(1)
        val requiresSecondary = secondary != null && (bar.input.getOrNull(1)?.let { bar.inputAmount.getOrNull(1) } ?: 0) > 0

        val primaryCount = inventory.count(bar.input.first().internalName)
        val secondaryCount =
            if (requiresSecondary) {
                inventory.count(secondary.internalName)
            } else {
                Int.MAX_VALUE
            }

        return minOf(
            primaryCount / primaryAmt,
            if (requiresSecondary) secondaryCount / effectiveSecondaryAmt else Int.MAX_VALUE,
        )
    }

    private data class SmeltTask(
        val bar: SmithingBarsRow,
        val amount: Int,
        val completed: Int,
        val isSuperHeat: Boolean,
        val furnaceLocInternal: String,
        val furnaceCoords: org.rsmod.map.CoordGrid,
        val regularFurnace: Boolean,
    )

    private companion object {
        private const val SMELT_INITIAL_DELAY = 1
        private const val SMELT_CYCLE_DELAY = 5
        private const val SMELT_ANIM_DELAY = 2
    }
}
