package org.rsmod.content.skills.herblore

import org.rsmod.api.config.Constants
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.stat.skillCycles
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.herblore.HerbloreBarbarianMixesRow
import org.rsmod.content.skills.Material
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BarbarianMixesEvents : PluginScript() {

    private val Player.choosesMixAmount by boolVarBit("varbit.settings_barbarian_potion_makex")

    override fun ScriptContext.startup() {
        HerbloreDefinitions.barbarianMixes.forEach { mix ->
            onOpHeldU(mix.twoDosePotion.internalName, mix.mixIngredient.internalName) {
                handleBarbarianMix(mix)
            }
        }
        onPlayerQueueWithArgs<BarbarianMixTask>("queue.herblore_barbarian_mix") {
            processBarbarianMixTick(it.args)
        }
    }

    private suspend fun ProtectedAccess.handleBarbarianMix(mix: HerbloreBarbarianMixesRow) {
        if (!meetsStatReqs(mix.statReq)) {
            return
        }

        if (!player.choosesMixAmount) {
            startBarbarianMix(mix, amount = 1)
            return
        }

        openSkillMulti(
            SkillMultiConfig(
                verb = "make",
                actionType = SkillingActionType.MAKE,
                entries =
                    listOf(
                        SkillMultiEntry(
                            mix.barbarianMix.internalName,
                            listOf(
                                Material(mix.twoDosePotion.internalName),
                                Material(mix.mixIngredient.internalName),
                            ),
                        )
                    ),
                maxCountProvider = { inventory, _ ->
                    minOf(
                        inventory.count(mix.twoDosePotion.internalName),
                        inventory.count(mix.mixIngredient.internalName),
                    )
                },
            ),
        ) { selection ->
            startBarbarianMix(mix, selection.amount)
        }
    }

    private suspend fun ProtectedAccess.startBarbarianMix(mix: HerbloreBarbarianMixesRow, amount: Int) {
        if (!meetsStatReqs(mix.statReq)) {
            return
        }

        if (!inv.contains(mix.twoDosePotion.internalName) || !inv.contains(mix.mixIngredient.internalName)) {
            mes(Constants.dm_default)
            return
        }

        weakQueue("queue.herblore_barbarian_mix", 1, BarbarianMixTask(mix, amount, 0))
    }

    private suspend fun ProtectedAccess.processBarbarianMixTick(task: BarbarianMixTask) {
        val mix = task.mix

        if (!meetsStatReqs(mix.statReq)) {
            resetAnim()
            return
        }

        if (!inv.contains(mix.twoDosePotion.internalName) || !inv.contains(mix.mixIngredient.internalName)) {
            resetAnim()
            return
        }

        val fishEggs = SkillingInput(mix.mixIngredient.internalName)
        val saved = HerbloreGoggles.rollSave(player, random)
        val product =
            SkillingProduct(
                player = player,
                skill = "stat.herblore",
                item = mix.barbarianMix.internalName,
                experience = mix.xp.toDouble(),
                source = SkillingProductSource.BarbarianMix(mix),
                inputs =
                    listOfNotNull(
                        SkillingInput(mix.twoDosePotion.internalName),
                        fishEggs.takeUnless { saved },
                    ),
            )
        when (awardSkillingProduct(product)) {
            SkillingAwardResult.Success -> Unit
            SkillingAwardResult.InventoryFull -> {
                mes("You don't have enough inventory space to make this mix.")
                resetAnim()
                return
            }
            SkillingAwardResult.Cancelled -> {
                if (!product.cancelled) mes(Constants.dm_default)
                resetAnim()
                return
            }
        }

        spam("You combine your potion with the fish eggs.")
        anim("seq.human_herbing_vial")
        soundSynth("synth.grind")

        val created = task.created + 1
        if (created < task.amount) {
            weakQueue("queue.herblore_barbarian_mix", player.skillCycles("stat.herblore", 4), BarbarianMixTask(mix, task.amount, created))
        }
    }

    private data class BarbarianMixTask(
        val mix: HerbloreBarbarianMixesRow,
        val amount: Int,
        val created: Int,
    )
}
