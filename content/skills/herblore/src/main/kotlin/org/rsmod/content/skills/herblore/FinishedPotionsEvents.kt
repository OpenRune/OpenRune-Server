package org.rsmod.content.skills.herblore

import jakarta.inject.Inject
import org.rsmod.api.config.Constants
import org.rsmod.api.player.events.interact.HeldUDefaultEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.stat.skillCycles
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.herblore.HerbloreFinishedRow
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FinishedPotionsEvents
@Inject
constructor(
    private val random: GameRandom,
    private val hooks: Set<@JvmSuppressWildcards HerbloreHook>,
) : PluginScript() {

    override fun ScriptContext.startup() {
        HerbloreDefinitions.itemToPotions.keys.filter { it !in heldUExclude }.forEach { item ->
            onOpHeldU(item) { handleFinishedPotionMix(it) }
        }

        onPlayerQueueWithArgs<FinishedPotionTask>("queue.herblore_finished") {
            processFinishedTick(it.args)
        }
    }

    private suspend fun ProtectedAccess.handleFinishedPotionMix(ev: HeldUDefaultEvents.Type) {
        val item1 = ev.first.internalName
        val item2 = ev.second.internalName

        if (isHerbVialMix(item1, item2) || isPestleMix(item1, item2) || isSwampTarMix(item1, item2)) {
            return
        }

        val candidates = HerbloreDefinitions.findPotionCandidates(item1, item2)
        if (candidates.isEmpty()) {
            return
        }

        val validCandidates = candidates.filter { potion ->
            potion.statReq.all { statBase(it.t0.internalName) >= it.t1 } && potion.hasRequiredMaterials(inv)
        }

        if (validCandidates.isEmpty()) {
            val belowLevel = candidates.filter { potion ->
                potion.statReq.any { statBase(it.t0.internalName) < it.t1 }
            }
            if (belowLevel.isNotEmpty()) {
                val required = belowLevel.minOf { it.levelRequired }
                mesbox("You need a Herblore level of $required to make this potion.")
            }
            return
        }

        val candidatesWithMax = validCandidates
            .map { potion -> potion to potion.maxProducible(inv) }
            .filter { (_, max) -> max > 0 }

        if (candidatesWithMax.isEmpty()) {
            return
        }

        openSkillMulti(
            SkillMultiConfig(
                verb = "make",
                entries =
                    candidatesWithMax.map { (potion, _) ->
                        SkillMultiEntry(
                            potion.outputPotion.internalName,
                            potion.skillMultiMaterials,
                        )
                    },
                maxCountProvider = { inventory, entry ->
                    validCandidates
                        .firstOrNull { it.outputPotion.internalName == entry.internal }
                        ?.maxProducible(inventory) ?: 0
                },
            ),
        ) { selection ->
            val potion = candidatesWithMax.firstOrNull { (row, _) ->
                row.outputPotion.internalName == selection.entry.internal
            }?.first ?: return@openSkillMulti

            startFinishedPotion(potion, selection.amount)
        }
    }

    private suspend fun ProtectedAccess.startFinishedPotion(potion: HerbloreFinishedRow, amount: Int) {
        if (!meetsStatReqs(potion.statReq)) {
            return
        }

        if (!potion.hasRequiredMaterials(inv)) {
            mes(Constants.dm_default)
            return
        }

        // Weak queues count the tick that starts the brew.
        queueFinishedPotion(FinishedPotionTask(potion, amount, 0), potion.brewTicks.getOrNull(0) ?: 2)
    }

    private fun ProtectedAccess.queueFinishedPotion(task: FinishedPotionTask, delay: Int) {
        anim("seq.human_herbing_vial")
        soundSynth("synth.grind")
        weakQueue("queue.herblore_finished", delay, task)
    }

    private suspend fun ProtectedAccess.processFinishedTick(task: FinishedPotionTask) {
        val potion = task.potion
        if (!meetsStatReqs(potion.statReq)) {
            resetAnim()
            return
        }

        if (!potion.hasRequiredMaterials(inv)) {
            resetAnim()
            return
        }

        val bonus = hooks.firstNotNullOfOrNull { it.brewBonus(player, potion) }
        val brewResult =
            if (bonus != null) {
                AmuletOfChemistry.BrewResult(bonus.output, extraDoseApplied = false, crumbled = false)
            } else {
                AmuletOfChemistry.rollBrewOutput(player, random, potion)
            }
        val savedSecondaries = HerbloreGoggles.rollSavedSecondaryCounts(player, random, potion)
        val product =
            potion.brewProduct(player, brewResult.output, savedSecondaries, brewResult.extraDoseApplied)
        when (awardSkillingProduct(product)) {
            SkillingAwardResult.Success -> Unit
            SkillingAwardResult.InventoryFull -> {
                mes("You don't have enough inventory space to make this potion.")
                resetAnim()
                return
            }
            SkillingAwardResult.Cancelled -> {
                if (!product.cancelled) mes(Constants.dm_default)
                resetAnim()
                return
            }
        }
        AmuletOfChemistry.applyBrewOutput(player, brewResult)

        val itemForMessage = if (potion.secondaries.size > 1) {
            potion.unfPot
        } else {
            potion.secondaries.firstOrNull() ?: potion.unfPot
        }
        spam("You mix the ${itemForMessage.name.lowercase()} into your potion.")

        bonus?.let { mes(it.message) }

        if (brewResult.extraDoseApplied && !brewResult.alchemists) {
            showChemistryProc(brewResult)
        }

        if (brewResult.crumbled && player.shouldStopBrewingOnChemistryCrumble()) {
            resetAnim()
            return
        }

        val created = task.created + 1
        if (created < task.amount && potion.hasRequiredMaterials(inv)) {
            val delay = player.skillCycles("stat.herblore", potion.brewTicks.getOrNull(1) ?: 4)
            queueFinishedPotion(task.copy(created = created), delay)
        }
    }

    private fun ProtectedAccess.showChemistryProc(result: AmuletOfChemistry.BrewResult) {
        val doses = checkNotNull(AmuletOfChemistry.parseDose(result.output))
        // UNVERIFIED: Proc wording for outputs below four doses (wiki description).
        val message = "Your amulet of chemistry helps you create a $doses-dose potion."
        val charges = player.chemistryChargeCount()
        when {
            result.crumbled -> mes("$message <col=ff0000>It then crumbles to dust.</col>")
            charges == 1 -> mes("$message <col=ff0000>It has one charge left.</col>")
            else -> spam("$message It has $charges charges left.")
        }
    }

    private fun isHerbVialMix(item1: String, item2: String): Boolean =
        (item1 == "obj.vial_water" && item2 in HerbloreDefinitions.herbItemNames) ||
            (item2 == "obj.vial_water" && item1 in HerbloreDefinitions.herbItemNames)

    private fun isPestleMix(item1: String, item2: String): Boolean =
        item1 == "obj.pestle_and_mortar" || item2 == "obj.pestle_and_mortar"

    private fun isSwampTarMix(item1: String, item2: String): Boolean =
        item1 == "obj.swamp_tar" || item2 == "obj.swamp_tar"

    private data class FinishedPotionTask(
        val potion: HerbloreFinishedRow,
        val amount: Int,
        val created: Int,
    )

    companion object {

        private val heldUExclude: Set<String> = buildSet {
            add("obj.vial_water")
            add("obj.pestle_and_mortar")
            add("obj.swamp_tar")
            addAll(HerbloreDefinitions.herbItemNames)
            HerbloreDefinitions.barbarianMixes.forEach { mix ->
                add(mix.twoDosePotion.internalName)
                add(mix.mixIngredient.internalName)
            }
        }
    }
}
