package org.rsmod.content.skills.runecrafting.action

import dev.openrune.types.ItemServerType
import kotlin.math.floor
import org.rsmod.api.enums.NamedEnums
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.skilling.consumeSkillingInputs
import org.rsmod.api.player.stat.baseRunecraftingLvl
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.ComboruneRecipeRow
import org.rsmod.api.table.SkillFeaturesRow
import org.rsmod.api.table.runecrafting.RunecraftingRunesRow
import org.rsmod.content.skills.runecrafting.essencepouch.EssencePouch
import org.rsmod.content.skills.runecrafting.items.BindingNecklace.consumeChargeAfterCombo
import org.rsmod.content.skills.runecrafting.items.BindingNecklace.isWearing
import org.rsmod.content.skills.runecrafting.items.BloodEssence
import org.rsmod.content.skills.runecrafting.items.BloodEssence.applyBloodRuneBonus
import org.rsmod.content.skills.runecrafting.items.RaimentsOfTheEye.applyBonus
import org.rsmod.content.skills.runecrafting.magic.MagicImbue.isActive

object RunecraftAction {
    private const val RUNECRAFT_WAIT_CYCLE = 3
    private const val RUNECRAFT_SOUND = "synth.bind_runes"
    private const val RUNE_ESSENCE = EssencePouch.RUNE_ESSENCE
    private const val PURE_ESSENCE = EssencePouch.PURE_ESSENCE
    private const val DAEYALT_ESSENCE = EssencePouch.DAEYALT_ESSENCE
    private const val GUARDIAN_ESSENCE = EssencePouch.GUARDIAN_ESSENCE
    private const val DARK_ESSENCE = EssencePouch.DARK_ESSENCE_FRAGMENT
    private const val SUNFIRE_RUNE = "obj.sunfirerune"
    private const val DAEYALT_XP_MULTIPLIER = 1.5
    private const val OURANIA_XP_MULTIPLIER = 1.7
    private const val CORE_RUNE_MULTIPLIER = 11
    private const val CORE_XP_MULTIPLIER = 10

    private val TWISTED_EXTRACT =
        NamedEnums.runecrafting_extract_bonus.keys.single {
            it.internalName == "obj.scar_extract_twisted"
        }

    private val RunecraftingRunesRow.experience: Double
        get() = xp / 10.0

    suspend fun ProtectedAccess.preCraft(instant: Boolean = false) {
        playCraftEffects(spotanimHeight = 100)
        if (!instant) {
            delay(RUNECRAFT_WAIT_CYCLE)
        }
    }

    private fun ProtectedAccess.playCraftEffects(spotanimHeight: Int) {
        anim("seq.human_runecraft")
        spotanim("spotanim.runecrafting", height = spotanimHeight)
        soundSynth(RUNECRAFT_SOUND)
    }

    suspend fun ProtectedAccess.craftRune(
        rune: RunecraftingRunesRow,
        xpMods: XpModifiers,
        ouraniaAltar: Boolean = false,
    ) {
        if (!canCraftRune(rune)) {
            return
        }

        preCraft(instant = inv.physicalCount(GUARDIAN_ESSENCE) > 0)

        val validEssence = rune.input.map { it.internalName }.toSet()
        val acceptsDaeyalt = PURE_ESSENCE in validEssence
        val daeyaltEssCount =
            if (acceptsDaeyalt) {
                minOf(inv.physicalCount(DAEYALT_ESSENCE), essenceLimit(rune))
            } else {
                0
            }

        if (daeyaltEssCount > 0) {
            craftDaeyaltEssence(rune, xpMods, daeyaltEssCount, ouraniaAltar)
            return
        }

        craftStandardEssence(rune, xpMods, validEssence, ouraniaAltar)
    }

    private suspend fun ProtectedAccess.craftDaeyaltEssence(
        rune: RunecraftingRunesRow,
        xpMods: XpModifiers,
        daeyaltEssCount: Int,
        ouraniaAltar: Boolean,
    ) {
        val level = player.baseRunecraftingLvl
        val baseMultiplier = getBonusMultiplier(rune.output.internalName, level).toInt()
        val baseProduced = daeyaltEssCount * baseMultiplier
        val produced = applyBonus(baseProduced)

        val xpMultiplier =
            if (ouraniaAltar) {
                DAEYALT_XP_MULTIPLIER * OURANIA_XP_MULTIPLIER
            } else {
                DAEYALT_XP_MULTIPLIER
            }

        finishEssenceCraft(
            rune,
            listOf(SkillingInput(DAEYALT_ESSENCE, daeyaltEssCount)),
            daeyaltEssCount * rune.experience * xpMultiplier,
            xpMods,
            ouraniaAltar,
            produced,
        )
    }

    private suspend fun ProtectedAccess.craftStandardEssence(
        rune: RunecraftingRunesRow,
        xpMods: XpModifiers,
        validEssence: Set<String>,
        ouraniaAltar: Boolean,
    ) {
        var limit = essenceLimit(rune)
        fun essenceToUse(essence: String, accepted: Boolean): Int {
            val count = if (accepted) minOf(inv.physicalCount(essence), limit) else 0
            limit -= count
            return count
        }

        val pureEssCount = essenceToUse(PURE_ESSENCE, PURE_ESSENCE in validEssence)
        val guardianEssCount = essenceToUse(GUARDIAN_ESSENCE, PURE_ESSENCE in validEssence)
        val darkEssCount = essenceToUse(DARK_ESSENCE, DARK_ESSENCE in validEssence)
        val runeEssCount = essenceToUse(RUNE_ESSENCE, RUNE_ESSENCE in validEssence)
        val totalEssence = runeEssCount + pureEssCount + guardianEssCount + darkEssCount
        if (totalEssence <= 0) {
            return
        }

        val inputs =
            listOf(
                SkillingInput(PURE_ESSENCE, pureEssCount),
                SkillingInput(GUARDIAN_ESSENCE, guardianEssCount),
                SkillingInput(DARK_ESSENCE, darkEssCount),
                SkillingInput(RUNE_ESSENCE, runeEssCount),
            ).filter { it.count > 0 }

        val level = player.baseRunecraftingLvl
        val baseMultiplier = getBonusMultiplier(rune.output.internalName, level).toInt()

        val basePure = pureEssCount * baseMultiplier
        val baseGuardian = guardianEssCount * baseMultiplier
        val baseDark = darkEssCount * baseMultiplier
        val baseRune = runeEssCount * baseMultiplier
        val totalXp = totalEssence * rune.experience
        val xpMultiplier = if (ouraniaAltar) OURANIA_XP_MULTIPLIER else 1.0
        val produced =
            applyBonus(basePure) +
                applyBonus(baseGuardian) +
                applyBonus(baseDark) +
                applyBonus(baseRune)

        finishEssenceCraft(
            rune,
            inputs,
            totalXp * xpMultiplier,
            xpMods,
            ouraniaAltar,
            produced,
        )
    }

    /** Every essence takes one of each reagent, and a craft stops with the first that runs out. */
    private fun ProtectedAccess.essenceLimit(rune: RunecraftingRunesRow): Int =
        rune.reagents.minOfOrNull { inv.physicalCount(it.internalName) } ?: Int.MAX_VALUE

    private fun ProtectedAccess.finishEssenceCraft(
        rune: RunecraftingRunesRow,
        inputs: List<SkillingInput>,
        xp: Double,
        xpMods: XpModifiers,
        ouraniaAltar: Boolean,
        producedRunes: Int,
    ) {
        val essenceCount = inputs.sumOf { it.count }
        val output = rune.output.internalName
        val extract = rune.extract.internalName
        val extractsPerEssence =
            if (output == SUNFIRE_RUNE) {
                getBonusMultiplier(output, player.baseRunecraftingLvl).toInt()
            } else {
                1
            }
        val usedExtracts = minOf(essenceCount * extractsPerEssence, inv.count(extract))
        var totalRunes = producedRunes
        val ingredients =
            inputs + rune.reagents.map { SkillingInput(it.internalName, essenceCount) }
        val craftInputs =
            if (usedExtracts > 0) {
                totalRunes += usedExtracts * NamedEnums.runecrafting_extract_bonus.getValue(rune.extract)
                ingredients + SkillingInput(extract, usedExtracts)
            } else {
                ingredients
            }

        val source = SkillingProductSource.Runecrafting(rune, ouraniaAltar)
        if (!awardRunecraftProduct(output, totalRunes, xp, xpMods, source, craftInputs)) {
            return
        }

        if (!ouraniaAltar && output == BloodEssence.BLOOD_RUNE) {
            val bonus = applyBloodRuneBonus(essenceCount) ?: return
            awardSkillingProduct(
                SkillingProduct(
                    player = player,
                    skill = "stat.runecrafting",
                    item = output,
                    count = bonus,
                    grantsExperience = false,
                    source = source,
                    isBonus = true,
                ),
            )
        }
    }

    internal fun ProtectedAccess.awardRunecraftProduct(
        output: String,
        count: Int,
        baseXp: Double,
        xpMods: XpModifiers,
        source: SkillingProductSource,
        inputs: List<SkillingInput>,
    ): Boolean {
        val product =
            SkillingProduct(
                player = player,
                skill = "stat.runecrafting",
                item = output,
                count = count,
                experience = baseXp * xpMods.get(player, "stat.runecrafting"),
                source = source,
                inputs = inputs,
            )
        val result = awardSkillingProduct(product)
        if (result == SkillingAwardResult.InventoryFull) {
            mes("You don't have enough inventory space.")
        }
        return result == SkillingAwardResult.Success
    }

    private suspend fun ProtectedAccess.canCraftRune(rune: RunecraftingRunesRow): Boolean {
        val level = player.baseRunecraftingLvl
        if (level < rune.statReq.first().t1) {
            mesbox(
                "You need Runecrafting level ${rune.statReq.first().t1} to craft ${rune.output.name.lowercase()}s.",
            )
            return false
        }

        val validEssenceIds = rune.input.map { it.internalName }.toSet()
        val acceptsPureSubstitutes = PURE_ESSENCE in validEssenceIds
        val checkIds =
            when {
                acceptsPureSubstitutes ->
                    validEssenceIds + DAEYALT_ESSENCE + GUARDIAN_ESSENCE
                DARK_ESSENCE in validEssenceIds ->
                    validEssenceIds
                else -> validEssenceIds
            }
        val hasEssence = checkIds.any { inv.physicalCount(it) > 0 }
        if (!hasEssence) {
            val essenceName = rune.input.first().name.lowercase()
            if (acceptsPureSubstitutes) {
                mesbox(
                    "You do not have any $essenceName, Daeyalt essence, or guardian essence to bind.",
                )
            } else {
                mesbox("You do not have any $essenceName to bind.")
            }
            return false
        }

        val missing = rune.reagents.firstOrNull { inv.physicalCount(it.internalName) == 0 }
        if (missing != null) {
            // UNVERIFIED: the wording.
            val reagent = missing.name.lowercase().removeSuffix("s")
            mesbox("You do not have any ${reagent}s to bind.")
            return false
        }

        return true
    }

    suspend fun ProtectedAccess.craftOurania(xpMods: XpModifiers) {
        val daeyaltCount = inv.physicalCount(DAEYALT_ESSENCE)
        if (daeyaltCount > 0) {
            craftOuraniaDaeyalt(xpMods, daeyaltCount)
            return
        }

        if (!hasPureLikeEssence()) {
            mesbox("You do not have any pure essence to bind.")
            return
        }

        preCraft()

        craftOuraniaBatch(
            countPureLikeEssence(),
            xpMultiplier = OURANIA_XP_MULTIPLIER,
            xpMods = xpMods,
        ) { pureLikeInputs(it) }
    }

    private suspend fun ProtectedAccess.craftOuraniaDaeyalt(
        xpMods: XpModifiers,
        daeyaltCount: Int,
    ) {
        preCraft()
        val xpMultiplier = DAEYALT_XP_MULTIPLIER * OURANIA_XP_MULTIPLIER
        craftOuraniaBatch(daeyaltCount, xpMultiplier = xpMultiplier, xpMods = xpMods) {
            listOf(SkillingInput(DAEYALT_ESSENCE, it))
        }
    }

    /**
     * One award per rolled rune type: a type's essence is taken only if its runes fit. This altar
     * gives one rune per essence, whatever the player's level gives at the rune's own altar.
     */
    private fun ProtectedAccess.craftOuraniaBatch(
        essenceCount: Int,
        xpMultiplier: Double,
        xpMods: XpModifiers,
        essenceInputs: (Int) -> List<SkillingInput>,
    ) {
        val level = player.baseRunecraftingLvl
        val rolls = List(essenceCount) { rollOuraniaRune(level) }

        for ((output, rolled) in rolls.groupBy { it.output.internalName }) {
            val rune = rolled.first()
            val produced = rolled.sumOf { applyBonus(1) }
            val xp = rolled.size * rune.experience * xpMultiplier
            val source = SkillingProductSource.Runecrafting(rune, ourania = true)
            val inputs = essenceInputs(rolled.size)
            if (!awardRunecraftProduct(output, produced, xp, xpMods, source, inputs)) {
                return
            }
        }
    }

    suspend fun ProtectedAccess.craftCore(
        rune: RunecraftingRunesRow,
        coreItem: String,
        xpMods: XpModifiers,
    ) {
        if (!inv.contains(coreItem)) {
            return
        }

        val level = player.baseRunecraftingLvl
        if (level < rune.statReq.first().t1) {
            mesbox(
                "You need Runecrafting level ${rune.statReq.first().t1} to craft ${rune.output.name.lowercase()}s.",
            )
            return
        }

        preCraft()

        val multiplier = getBonusMultiplier(rune.output.internalName, level).toInt()
        val produced = applyBonus(CORE_RUNE_MULTIPLIER * multiplier)
        awardRunecraftProduct(
            rune.output.internalName,
            produced,
            rune.experience * CORE_XP_MULTIPLIER,
            xpMods,
            SkillingProductSource.Runecrafting(rune),
            listOf(SkillingInput(coreItem)),
        )
    }

    suspend fun ProtectedAccess.craftAether(xpMods: XpModifiers) {
        val aetherRune =
            RunecraftingRunesRow.all().firstOrNull {
                it.output.internalName == "obj.aetherrune"
            } ?: return

        val level = player.baseRunecraftingLvl
        if (level < aetherRune.statReq.first().t1) {
            mesbox("You need Runecrafting level ${aetherRune.statReq.first().t1} to craft aether runes.")
            return
        }

        val guardianCount = inv.physicalCount(GUARDIAN_ESSENCE)
        val soulCount = inv.count("obj.soulrune")
        val craftCount = minOf(guardianCount, soulCount)
        if (craftCount <= 0) {
            mes("You need guardian essence and soul runes to craft aether runes.")
            return
        }

        if (!inv.contains("obj.cosmic_soul_catalyst")) {
            mes("You need an aether catalyst to craft aether runes.")
            return
        }

        preCraft()

        val extract = aetherRune.extract
        val usedExtracts = minOf(craftCount, inv.count(extract.internalName))
        val totalRunes =
            applyBonus(craftCount) +
                usedExtracts * NamedEnums.runecrafting_extract_bonus.getValue(extract)

        awardRunecraftProduct(
            aetherRune.output.internalName,
            totalRunes,
            craftCount * aetherRune.experience,
            xpMods,
            SkillingProductSource.Runecrafting(aetherRune),
            buildList {
                add(SkillingInput("obj.cosmic_soul_catalyst"))
                add(SkillingInput(GUARDIAN_ESSENCE, craftCount))
                add(SkillingInput("obj.soulrune", craftCount))
                if (usedExtracts > 0) {
                    add(SkillingInput(extract.internalName, usedExtracts))
                }
            },
        )
    }

    private fun rollOuraniaRune(level: Int): RunecraftingRunesRow {
        val eligible =
            RunecraftingRunesRow.all().filter { row ->
                val output = row.output.internalName
                output !in ouraniaExcludedRunes &&
                    row.statReq.first().t1 <= level &&
                    PURE_ESSENCE in row.input.map { it.internalName }
            }
        return eligible.randomOrNull() ?: RunecraftingRunesRow.all().first { it.output.internalName == "obj.airrune" }
    }

    private lateinit var sunfireMultiplierLevels: List<Int>

    fun loadSunfireMultiplierLevels() {
        sunfireMultiplierLevels =
            listOf(
                    "dbrow.skill_feature_runecraft_2sunfirerune",
                    "dbrow.skill_feature_runecraft_3sunfirerune",
                )
                .map { SkillFeaturesRow.getRow(it).skill[1] }
    }

    private val ouraniaExcludedRunes =
        setOf(
            SUNFIRE_RUNE,
            "obj.wrathrune",
            "obj.aetherrune",
            "obj.soulrune",
        )

    fun getBonusMultiplier(rune: String, level: Int): Double =
        when (rune) {
            "obj.airrune" -> floor(level / 11.0) + 1
            "obj.mindrune" -> floor(level / 14.0) + 1
            "obj.waterrune" -> floor(level / 19.0) + 1
            "obj.earthrune" -> floor(level / 26.0) + 1
            "obj.firerune" -> floor(level / 35.0) + 1
            SUNFIRE_RUNE -> 1.0 + sunfireMultiplierLevels.count { level >= it }
            "obj.bodyrune" -> floor(level / 46.0) + 1
            "obj.cosmicrune" -> floor(level / 59.0) + 1
            "obj.chaosrune" -> floor(level / 74.0) + 1
            "obj.astralrune" -> floor(level / 82.0) + 1
            "obj.naturerune" -> floor(level / 91.0) + 1
            "obj.lawrune" -> floor(level / 95.0) + 1
            "obj.deathrune" -> floor(level / 99.0) + 1
            else -> 1.0
        }

    suspend fun ProtectedAccess.craftCombination(
        combo: ComboruneRecipeRow,
        xpMods: XpModifiers,
        lootTracker: RunecraftLootTracker,
        altarId: Int,
    ) {
        val output = combo.output ?: return
        val input = combo.input ?: return
        val talisman = combo.talisman ?: return
        val xp = combo.xp ?: return

        if (!canCraftCombo(output, input, talisman, combo.statReq.first().t1)) {
            return
        }

        playCraftEffects(spotanimHeight = 92)

        val daeyaltCount = inv.physicalCount(DAEYALT_ESSENCE)
        val useDaeyalt = daeyaltCount > 0
        val essenceCount = if (useDaeyalt) daeyaltCount else countPureLikeEssence()
        val craftCount = minOf(essenceCount, inv.count(input.internalName))
        if (craftCount <= 0) {
            return
        }

        val inputs = buildList {
            if (!player.isActive()) {
                add(SkillingInput(talisman.internalName))
            }
            if (useDaeyalt) {
                add(SkillingInput(DAEYALT_ESSENCE, craftCount))
            } else {
                addAll(pureLikeInputs(craftCount))
            }
            add(SkillingInput(input.internalName, craftCount))
        }

        val wearingBinding = player.isWearing()
        val finalCount =
            if (wearingBinding) {
                craftCount
            } else {
                (1..craftCount).count { random.of(100) < 50 }
            }

        if (finalCount <= 0) {
            // TODO: the message for a batch where every bind fails
            consumeSkillingInputs(inputs)
            return
        }
        val usedExtracts = minOf(finalCount, inv.count(TWISTED_EXTRACT.internalName))
        val totalRunes =
            finalCount +
                usedExtracts * NamedEnums.runecrafting_extract_bonus.getValue(TWISTED_EXTRACT)
        val craftInputs =
            if (usedExtracts > 0) {
                inputs + SkillingInput(TWISTED_EXTRACT.internalName, usedExtracts)
            } else {
                inputs
            }

        val xpMultiplier = if (useDaeyalt) DAEYALT_XP_MULTIPLIER else 1.0
        val crafted =
            awardRunecraftProduct(
                output.internalName,
                totalRunes,
                finalCount * (xp.toDouble() / 10.0) * xpMultiplier,
                xpMods,
                SkillingProductSource.CombinationRunecrafting(combo),
                craftInputs,
            )
        if (!crafted) {
            return
        }
        lootTracker.track(player, altarId, output.id, totalRunes)
        if (wearingBinding) {
            consumeChargeAfterCombo()
        }
        if (finalCount == craftCount) {
            mes("You bind the temple's power into ${output.name}.")
        } else {
            mes("You partially succeed to bind the temple's power into ${output.name}.")
        }
    }

    private fun ProtectedAccess.countPureLikeEssence(): Int =
        inv.physicalCount(PURE_ESSENCE) + inv.physicalCount(GUARDIAN_ESSENCE)

    private fun ProtectedAccess.hasPureLikeEssence(): Boolean = countPureLikeEssence() > 0

    internal fun ProtectedAccess.hasCombinationEssence(): Boolean =
        inv.physicalCount(DAEYALT_ESSENCE) > 0 || hasPureLikeEssence()

    private fun ProtectedAccess.pureLikeInputs(amount: Int): List<SkillingInput> {
        val pure = minOf(amount, inv.physicalCount(PURE_ESSENCE))
        return listOf(
            SkillingInput(PURE_ESSENCE, pure),
            SkillingInput(GUARDIAN_ESSENCE, amount - pure),
        ).filter { it.count > 0 }
    }

    private suspend fun ProtectedAccess.canCraftCombo(
        output: ItemServerType,
        input: ItemServerType,
        talisman: ItemServerType,
        requiredLevel: Int?,
    ): Boolean {
        val levelReq = requiredLevel ?: return false
        val level = player.baseRunecraftingLvl
        val outputName = output.name
        val inputName = input.name
        val talismanName = talisman.name

        // UNVERIFIED: the text of the four refusals below (guess)
        if (level < levelReq) {
            mesbox("You need Runecrafting level $levelReq to craft ${outputName}s.")
            return false
        }
        if (!hasCombinationEssence()) {
            mes("You need pure essence to craft ${outputName}s.")
            return false
        }
        if (!inv.contains(input.internalName)) {
            mes("You need ${inputName}s to craft ${outputName}s.")
            return false
        }
        if (!player.isActive() && !inv.contains(talisman.internalName)) {
            val article = if (talismanName.first() in "AE") "an" else "a"
            mes("You need $article $talismanName to craft ${outputName}s.")
            return false
        }
        return true
    }
}
