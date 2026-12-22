package org.rsmod.api.spells.runes

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.util.Wearpos
import kotlin.math.max
import kotlin.math.min
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.enums.NamedEnums.blighted_spell_packs
import org.rsmod.api.spells.runes.combo.ComboRuneRepository
import org.rsmod.api.spells.runes.compact.CompactRuneRepository
import org.rsmod.api.spells.runes.fake.FakeRuneRepository
import org.rsmod.api.spells.runes.staves.StaffSubstituteRepository
import org.rsmod.api.spells.runes.subs.RuneSubstituteRepository
import org.rsmod.api.spells.runes.unlimited.UnlimitedRuneRepository
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isType

public object MagicRunes {
    /*
     * Prioritize combo runes while both components are still needed, even when they can cover
     * only part of each cost. Use base runes next, then try combos for any remaining costs.
     * Accepted sources reserve their inventory slot or pouch quantity across all passes.
     */
    public fun validateRequirements(
        inv: Inventory,
        worn: Inventory,
        pouch: RunePouch?,
        requirements: RequirementList,
        useFakeRunes: Boolean,
        runeFountain: Boolean,
        compact: CompactRuneRepository,
        unlimited: UnlimitedRuneRepository,
        combos: ComboRuneRepository,
        fakes: FakeRuneRepository,
        runeSubs: RuneSubstituteRepository,
        staffSubs: StaffSubstituteRepository,
        preferSunfire: Boolean,
    ): List<Validation> {
        val validationList = mutableListOf<Validation>()

        val righthand = worn[Wearpos.RightHand.slot]
        val lefthand = worn[Wearpos.LeftHand.slot]

        // Attempt to validate combo runes that can substitute exactly two required runes.
        for ((combo, rune1, rune2) in combos.comboRunes) {

            val internalNameRune1 = RSCM.getReverseMapping(RSCMType.OBJ, rune1.id)
            val internalNameRune2 = RSCM.getReverseMapping(RSCMType.OBJ, rune2.id)

            val runeReq1 = requirements.findWithRemaining(internalNameRune1) ?: continue
            val runeReq2 = requirements.findWithRemaining(internalNameRune2) ?: continue

            // Combo runes are prioritized early only if both of their associated runes
            // are required. If the player has an unlimited source for either rune, that
            // rune is no longer required, and the combo rune is no longer prioritized.

            val hasUnlimited1 = unlimited.isSource(rune1, righthand, lefthand)
            if (hasUnlimited1) {
                continue
            }

            val hasUnlimited2 = unlimited.isSource(rune2, righthand, lefthand)
            if (hasUnlimited2) {
                continue
            }

            val minRemaining = min(runeReq1.remaining, runeReq2.remaining)
            val validation =
                resolveRune(
                    inv = inv,
                    righthand = righthand,
                    lefthand = lefthand,
                    pouch = pouch,
                    rune = combo,
                    required = minRemaining,
                    useFakeRunes = useFakeRunes,
                    runeFountain = runeFountain,
                    compact = compact,
                    unlimited = unlimited,
                    subs = runeSubs,
                    fakes = fakes,
                    validations = validationList,
                    allowPartial = true,
                )
            val covered =
                when (validation) {
                    is Validation.Valid.Unlimited -> minRemaining
                    is Validation.Valid.HasEnough -> validation.sources.sumOf { it.count }
                    is Validation.Invalid -> continue
                }
            validationList += validation
            runeReq1.remaining -= covered
            runeReq2.remaining -= covered
        }

        var searchComboRunes = false
        for (req in requirements.reqs) {
            check(req.remaining >= 0) { "Unexpected remain count: $req (list=$requirements)" }
            if (req.remaining == 0) {
                continue
            }

            if (req.wornSlot != null) {
                val validation = validateWorn(worn, req.type, req.wornSlot, staffSubs)
                validationList += validation
                req.remaining = if (validation.isValid) 0 else req.remaining
                continue
            }

            val validation =
                resolveRune(
                    inv = inv,
                    righthand = righthand,
                    lefthand = lefthand,
                    pouch = pouch,
                    rune = req.type,
                    required = req.remaining,
                    useFakeRunes = useFakeRunes,
                    runeFountain = runeFountain,
                    compact = compact,
                    unlimited = unlimited,
                    subs = runeSubs,
                    fakes = fakes,
                    validations = validationList,
                    allowPartial = false,
                    preferSunfire = preferSunfire,
                )

            // If this rune result is invalid, we defer handling it in case a combo rune can still
            // fulfill it.
            if (validation.isInvalid) {
                searchComboRunes = true
                continue
            }

            validationList += validation
            req.remaining = 0
        }

        if (!searchComboRunes) {
            return validationList
        }

        for ((combo, rune1, rune2) in combos.comboRunes) {
            val internalNameRune1 = RSCM.getReverseMapping(RSCMType.OBJ, rune1.id)
            val internalNameRune2 = RSCM.getReverseMapping(RSCMType.OBJ, rune2.id)

            val runeReq1 = requirements.findWithRemaining(internalNameRune1)
            val runeReq2 = requirements.findWithRemaining(internalNameRune2)
            if (runeReq1 == null && runeReq2 == null) {
                continue
            }
            val remaining1 = runeReq1?.remaining ?: 0
            val remaining2 = runeReq2?.remaining ?: 0
            val maxRemaining = max(remaining1, remaining2)
            check(maxRemaining > 0) // `findWithRemaining` should always check that `remaining` > 0.

            val validation =
                validateRune(
                    inv = inv,
                    righthand = righthand,
                    lefthand = lefthand,
                    pouch = pouch,
                    rune = combo,
                    required = maxRemaining,
                    useFakeRunes = useFakeRunes,
                    runeFountain = runeFountain,
                    compact = compact,
                    unlimited = unlimited,
                    subs = runeSubs,
                    fakes = fakes,
                    validations = validationList,
                )

            // Only include the combo rune if its validation is successful.
            if (validation.isValid) {
                validationList += validation

                if (runeReq1 != null) {
                    runeReq1.remaining -= maxRemaining
                }

                if (runeReq2 != null) {
                    runeReq2.remaining -= maxRemaining
                }
            }
        }

        // Final pass: validate remaining runes that were skipped earlier to give combo runes a
        // chance to fulfill them.
        val missingRequirements = requirements.reqs.filter { it.remaining > 0 && !it.isWorn }
        if (missingRequirements.isNotEmpty()) {
            val missing = missingRequirements.map { Validation.Invalid.NotEnoughRunes(it.type) }
            validationList += missing
        }
        return validationList
    }

    public fun validateWorn(
        worn: Inventory,
        type: ItemServerType,
        wornSlot: Int,
        staffSubs: StaffSubstituteRepository,
    ): Validation {
        val obj = worn[wornSlot]
        return when {
            obj.isType(type) -> Validation.Valid.Unlimited
            obj != null && staffSubs.isValidSubstitute(type, obj) -> Validation.Valid.Unlimited
            else -> Validation.Invalid.NotWearing(type)
        }
    }

    public fun validateRune(
        inv: Inventory,
        righthand: InvObj?,
        lefthand: InvObj?,
        pouch: RunePouch?,
        rune: ItemServerType,
        required: Int,
        useFakeRunes: Boolean,
        runeFountain: Boolean,
        compact: CompactRuneRepository,
        unlimited: UnlimitedRuneRepository,
        subs: RuneSubstituteRepository,
        fakes: FakeRuneRepository,
        validations: List<Validation>,
    ): Validation =
        resolveRune(
            inv, righthand, lefthand, pouch, rune, required, useFakeRunes, runeFountain,
            compact, unlimited, subs, fakes, validations, allowPartial = false,
        )

    private fun resolveRune(
        inv: Inventory,
        righthand: InvObj?,
        lefthand: InvObj?,
        pouch: RunePouch?,
        rune: ItemServerType,
        required: Int,
        useFakeRunes: Boolean,
        runeFountain: Boolean,
        compact: CompactRuneRepository,
        unlimited: UnlimitedRuneRepository,
        subs: RuneSubstituteRepository,
        fakes: FakeRuneRepository,
        validations: List<Validation>,
        allowPartial: Boolean,
        preferSunfire: Boolean = false,
    ): Validation {
        require(required > 0) { "`required` must be greater than 0. (required=$required)" }

        val compactId = compact[rune]

        // Note: There are other conditions that should be handled here alongside `runeFountain`,
        // but their use cases are currently unclear. We will skip them for now until more
        // information becomes available.
        if (compactId != null && runeFountain) {
            return Validation.Valid.Unlimited
        }

        val highPrioritySource = unlimited.isHighPrioritySource(rune, righthand, lefthand)
        if (!highPrioritySource && useFakeRunes) {
            val fake = fakes[rune]
            if (fake != null) {
                val invFakeSlot = inv.indexOfFirst { it.isType(fake) }
                val invFakeRune = inv[invFakeSlot]
                val count =
                    (invFakeRune?.count ?: 0) - allocatedCount(validations) {
                        it is Source.InvSource && it.slot == invFakeSlot
                    }
                return if (count >= required) {

                    val internalName = RSCM.getReverseMapping(RSCMType.OBJ, fake.id)

                    val sources = listOf(Source.InvSource(internalName, invFakeSlot, required))
                    Validation.Valid.HasEnough(sources)
                } else {
                    Validation.Invalid.NotEnoughRunes(rune)
                }
            }
        }

        val unlimitedSource =
            highPrioritySource || unlimited.isLowPrioritySource(rune, righthand, lefthand)
        val runeToSpend =
            if (unlimitedSource) {
                if (!preferSunfire || useFakeRunes || !rune.isType("obj.firerune")) {
                    return Validation.Valid.Unlimited
                }
                subs[rune]?.firstOrNull { it.isType("obj.sunfirerune") }
                    ?: return Validation.Valid.Unlimited
            } else {
                rune
            }

        val invRuneSlot = inv.indexOfFirst { it.isType(runeToSpend) }
        val invRuneObj = inv[invRuneSlot]
        val invRuneCount =
            (invRuneObj?.count ?: 0) - allocatedCount(validations) {
                it is Source.InvSource && it.slot == invRuneSlot
            }

        // Fast-path: return single-list `HasEnough` validation when inv has enough runes.
        if (invRuneCount >= required) {
            val internalName = RSCM.getReverseMapping(RSCMType.OBJ, runeToSpend.id)
            val sources = listOf(Source.InvSource(internalName, invRuneSlot, required))
            return Validation.Valid.HasEnough(sources)
        }

        // UNVERIFIED: A short Sunfire stack falls back to the unlimited source (guess).
        if (unlimitedSource && pouch == null) {
            return Validation.Valid.Unlimited
        }

        val sources = mutableListOf<Source>()
        var remaining = required

        // Reduce remaining count from existing inv rune (if available).
        if (invRuneCount > 0) {
            remaining -= invRuneCount
            val internalName = RSCM.getReverseMapping(RSCMType.OBJ, runeToSpend.id)
            sources += Source.InvSource(internalName, invRuneSlot, invRuneCount)
        }

        if (pouch != null) {
            val paymentCompactId = if (unlimitedSource) compact[runeToSpend] else compactId
            val pouchCompactRune1 = pouch.compactId1
            val pouchCompactRune2 = pouch.compactId2
            val pouchCompactRune3 = pouch.compactId3
            val pouchCompactRune4 = pouch.compactId4

            val pouchRuneCount: Int
            val pouchCountVarBit: String?
            when {
                pouchCompactRune1 == paymentCompactId -> {
                    pouchRuneCount = pouch.count1
                    pouchCountVarBit = pouch.countVarBit1
                }

                pouchCompactRune2 == paymentCompactId -> {
                    pouchRuneCount = pouch.count2
                    pouchCountVarBit = pouch.countVarBit2
                }

                pouchCompactRune3 == paymentCompactId -> {
                    pouchRuneCount = pouch.count3
                    pouchCountVarBit = pouch.countVarBit3
                }

                pouchCompactRune4 == paymentCompactId -> {
                    pouchRuneCount = pouch.count4
                    pouchCountVarBit = pouch.countVarBit4
                }

                else -> {
                    pouchRuneCount = 0
                    pouchCountVarBit = null
                }
            }

            val availablePouchCount =
                pouchRuneCount - allocatedCount(validations) {
                    it is Source.VarBitSource && it.varbit == pouchCountVarBit
                }
            val take = min(availablePouchCount, remaining)
            if (pouchCountVarBit != null && take > 0 && (take == remaining || allowPartial)) {
                val internalName = RSCM.getReverseMapping(RSCMType.OBJ, runeToSpend.id)
                sources += Source.VarBitSource(pouchCountVarBit, take, internalName)
                remaining -= take
                if (remaining == 0) {
                    return Validation.Valid.HasEnough(sources)
                }
            }
        }

        if (unlimitedSource) {
            return Validation.Valid.Unlimited
        }

        val substitutes = subs[rune]
        if (substitutes != null) {
            for (sub in substitutes) {
                val validate =
                    validateRune(
                        inv = inv,
                        righthand = righthand,
                        lefthand = lefthand,
                        pouch = pouch,
                        rune = sub,
                        required = remaining,
                        useFakeRunes = useFakeRunes,
                        runeFountain = runeFountain,
                        compact = compact,
                        unlimited = unlimited,
                        subs = subs,
                        fakes = fakes,
                        validations = validations,
                    )
                val validResult = validate as? Validation.Valid ?: continue
                return when (validResult) {
                    // If the substitute rune has an unlimited source, return it as `Unlimited`
                    // so that the base rune is not consumed.
                    is Validation.Valid.Unlimited -> {
                        Validation.Valid.Unlimited
                    }
                    // If the substitute rune has enough to satisfy the remaining amount, merge
                    // its sources into the current list and return a `HasEnough` result.
                    is Validation.Valid.HasEnough -> {
                        sources += validResult.sources
                        Validation.Valid.HasEnough(sources)
                    }
                }
            }
        }

        return if (allowPartial && sources.isNotEmpty()) {
            Validation.Valid.HasEnough(sources)
        } else {
            Validation.Invalid.NotEnoughRunes(rune)
        }
    }

    private inline fun allocatedCount(
        validations: List<Validation>,
        matches: (Source) -> Boolean,
    ): Int {
        var count = 0
        for (validation in validations) {
            if (validation !is Validation.Valid.HasEnough) continue
            for (source in validation.sources) {
                if (matches(source)) count += source.count
            }
        }
        return count
    }

    public fun validateRunePack(
        player: Player,
        spell: ItemServerType,
        allowBlighted: Boolean,
    ): Validation.Valid? {
        if (!allowBlighted) return null
        val sack = blighted_spell_packs[spell] ?: return null
        val slot = player.inv.indexOfFirst { it.isType(sack) }
        if (slot == -1) return null

        return Validation.Valid.HasEnough(Source.InvSource(sack.gameval, slot, count = 1))
    }

    public sealed class Validation {
        public val isValid: Boolean
            get() = this is Valid

        public val isInvalid: Boolean
            get() = this is Invalid

        public sealed class Valid : Validation() {
            public data object Unlimited : Valid()

            public data class HasEnough(val sources: List<Source>) : Valid() {
                public constructor(single: Source) : this(listOf(single))
            }
        }

        public sealed class Invalid : Validation() {
            public data class NotEnoughRunes(val obj: ItemServerType) : Invalid()

            public data class NotWearing(val obj: ItemServerType) : Invalid()
        }
    }

    public sealed class Source {
        public abstract val obj: String
        public abstract val count: Int

        public data class InvSource(
            override val obj: String,
            val slot: Int,
            override val count: Int,
        ) : Source()

        public data class VarBitSource(
            val varbit: String,
            override val count: Int,
            override val obj: String,
        ) : Source()
    }

    public class RequirementList internal constructor(internal val reqs: List<Requirement>) {
        internal val size: Int
            get() = reqs.size

        internal fun findWithRemaining(obj: String): Requirement? {

            val internalName = RSCM.getReverseMapping(RSCMType.OBJ, obj.asRSCM(RSCMType.OBJ))

            return reqs.firstOrNull { it.type.isType(internalName) && it.remaining > 0 }
        }

        internal data class Requirement(
            val type: ItemServerType,
            var remaining: Int,
            val wornSlot: Int?,
        ) {
            val isWorn: Boolean
                get() = wornSlot != null
        }

        override fun toString(): String = "RequirementList(reqs=$reqs)"

        public companion object {
            public fun from(requirements: List<MagicSpell.ObjRequirement>): RequirementList {
                val mapped = requirements.map { Requirement(it.obj, it.count, it.wornSlot) }
                return RequirementList(mapped)
            }
        }
    }

    public data class RunePouch(
        val compactId1: Int,
        val compactId2: Int,
        val compactId3: Int,
        val compactId4: Int,
        val countVarBit1: String,
        val countVarBit2: String,
        val countVarBit3: String,
        val countVarBit4: String?,
        val count1: Int,
        val count2: Int,
        val count3: Int,
        val count4: Int,
    )
}
