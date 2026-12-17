package org.rsmod.api.combat.manager

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import kotlin.collections.any
import kotlin.contracts.contract
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.combat.commons.magic.SpellQuestRequirement
import org.rsmod.api.combat.commons.magic.Spellbook
import org.rsmod.api.config.refs.BaseParams
import org.rsmod.api.invtx.invDelAll
import org.rsmod.api.player.events.PlayerAttackRecord
import org.rsmod.api.player.events.PlayerSpellRuneEvents
import org.rsmod.api.player.events.ResourceKind
import org.rsmod.api.player.events.ResourceSpend
import org.rsmod.api.player.events.attackRecord
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.magicLvl
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.enumVarBit
import org.rsmod.api.random.GameRandom
import org.rsmod.api.spells.runes.MagicRunes
import org.rsmod.api.spells.runes.combo.ComboRuneRepository
import org.rsmod.api.spells.runes.compact.CompactRuneRepository
import org.rsmod.api.spells.runes.fake.FakeRuneRepository
import org.rsmod.api.spells.runes.staves.StaffSubstituteRepository
import org.rsmod.api.spells.runes.subs.RuneSubstituteRepository
import org.rsmod.api.spells.runes.unlimited.UnlimitedRuneRepository
import org.rsmod.api.table.QuestRow
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isAnyType
import org.rsmod.game.inv.isType

public class MagicRuneManager
@Inject
constructor(
    private val fakes: FakeRuneRepository,
    private val combos: ComboRuneRepository,
    private val compact: CompactRuneRepository,
    private val unlimited: UnlimitedRuneRepository,
    private val staffSubs: StaffSubstituteRepository,
    private val runeSubs: RuneSubstituteRepository,
    private val questRequirements: Set<SpellQuestRequirement>,
    private val eventBus: EventBus,
    private val random: GameRandom,
) {
    private val Player.spellbook by enumVarBit<Spellbook>("varbit.spellbook")

    /**
     * Attempts to cast [spell] by first verifying the player meets all requirements, and then
     * consuming the necessary objs and/or varp values.
     *
     * This combines the checks from [validateAccess] and the obj requirement check and consumption
     * logic from [delReqs]. If any requirement is not met or cannot be consumed, the appropriate
     * failure message is sent to the player, and a failure result is returned.
     *
     * _This function does **not** perform the actual effects of the spell._
     *
     * @return A [CastResult] indicating whether the requirements were successfully removed. Returns
     *   [CastResult.Success] if all objs and/or vars were removed, or [CastResult.Failure] if
     *   something went wrong.
     */
    public fun attemptCast(
        player: Player,
        spell: MagicSpell,
        book: Spellbook = player.spellbook,
    ): CastResult {
        val accessFailure = validateAccess(player, spell, book)
        if (accessFailure != null) {
            return accessFailure
        }
        val result = delReqs(player, spell)
        if (result is CastResult.Success) {
            eventBus.publishIfHeard {
                SkillingActionCompleteEvent(player, SkillingActionContext.SpellCast(spell.obj))
            }
        }
        return result
    }

    /**
     * Returns `true` if the player meets all requirements needed to cast [spell], and if [book]
     * matches the spell's required [MagicSpell.spellbook].
     *
     * **Note:** This does **not** consume any objs or modify varp values (e.g., rune pouch
     * quantities). To validate and consume the requirements, use [attemptCast] instead; or call
     * [delReqs] to explicitly consume the requirements.
     */
    public fun canCastSpell(
        player: Player,
        spell: MagicSpell,
        book: Spellbook = player.spellbook,
    ): Boolean {
        val accessFailure = validateAccess(player, spell, book)
        if (accessFailure != null) {
            return false
        }
        return hasRunes(player, spell)
    }

    /**
     * Returns `true` if the player meets all requirements needed to cast [spell], and if [book]
     * matches the spell's required [MagicSpell.spellbook]. Unlike [canCastSpell], this function
     * does not send any failure messages.
     *
     * **Note:** This does **not** consume any objs or modify varp values (e.g., rune pouch
     * quantities).
     */
    public fun canCastSpellSilently(
        player: Player,
        spell: MagicSpell,
        book: Spellbook = player.spellbook,
    ): Boolean {
        if (validateAccess(player, spell, book, sendMessages = false) != null) {
            return false
        }
        return validateSpell(player, spell).none(MagicRunes.Validation::isInvalid)
    }

    /**
     * Returns `true` if the player has all the consumable requirements needed to cast [spell].
     * Otherwise, sends the appropriate missing-requirement message to [player] and returns `false`.
     */
    public fun hasRunes(player: Player, spell: MagicSpell): Boolean {
        val invalid = validateSpell(player, spell).firstOrNull(MagicRunes.Validation::isInvalid)
        if (invalid != null) {
            val message = invalid.requirementMessage()
            player.mes(message)
            return false
        }
        return true
    }

    /**
     * Attempts to delete all objs required to cast [spell], as defined by [MagicSpell.objReqs].
     *
     * If one or more requirements cannot be removed, the appropriate message is sent to [player],
     * and this function returns [CastResult.Failure].
     *
     * This function delegates to [delAll], which includes safeguards to ensure that the player has
     * enough of each requirement before any removals occur.
     *
     * @return A [CastResult] indicating whether the requirements were successfully removed. Returns
     *   [CastResult.Success] if all objs and/or vars were removed, or [CastResult.Failure] if
     *   something went wrong.
     */
    public fun delReqs(player: Player, spell: MagicSpell): CastResult {
        val validations = validateSpell(player, spell).toList()
        val valid = validations.filterIsInstance<MagicRunes.Validation.Valid>()

        val allValid = valid.size == validations.size
        if (!allValid) {
            val invalid = validations.firstOrNull(MagicRunes.Validation::isInvalid)
            if (invalid != null) {
                val message = invalid.requirementMessage()
                player.mes(message)
            }
            return CastResult.Failure.MissingObjRequirements
        }

        return delAll(player, spell, valid)
    }

    private fun delAll(
        player: Player,
        spell: MagicSpell,
        validations: List<MagicRunes.Validation.Valid>,
    ): CastResult {
        require(validations.isNotEmpty()) { "`validations` should not be empty." }

        val sourced = validations.filterIsInstance<MagicRunes.Validation.Valid.HasEnough>()

        // Since `HasEnough` and `Unlimited` are the only possible `Valid` types, if `sourced` is
        // empty, then all validations must be `Unlimited`. In that case, we don't need to delete
        // anything, so we can return `true` early.
        val allUnlimitedSources = sourced.isEmpty()
        if (allUnlimitedSources) {
            return CastResult.Success.AllUnlimited
        }

        val sources = sourced.flatMap { it.sources }

        // Ensure player has enough varbits to be removed.
        val varbitSources = sources.filterIsInstance<MagicRunes.Source.VarBitSource>()
        val varbitCounts =
            varbitSources.groupingBy { it.varbit }.fold(0L) { count, source -> count + source.count }
        val enoughVarBits = varbitCounts.all { (varbit, count) -> player.vars[varbit] >= count }
        if (!enoughVarBits) {
            return CastResult.Failure.NotEnoughVarBit
        }

        val record = player.attackRecord
        val saveChance = if (record == null) prepareRunes(player, spell) else 0
        val (saved, spent) =
            sourced.partition { it.isRunes() && rollsSave(record, saveChance) }
        val spentSources = spent.flatMap { it.sources }

        val invSources = spentSources.filterIsInstance<MagicRunes.Source.InvSource>()

        val consume = ArrayList<InvObj>(invSources.size)
        for (source in invSources) {
            val (type, slot, required) = source
            val invObj = player.inv[slot]
            if (!invObj.isType(type)) {
                continue
            }
            consume += invObj.copy(count = required)
        }

        // A saved Sunfire rune still counts as used, so the spell keeps its bonus.
        val usedSunfire =
            sources.filterIsInstance<MagicRunes.Source.InvSource>().any {
                it.obj == "obj.sunfirerune" && player.inv[it.slot].isType(it.obj)
            }

        // An empty transaction reports failure, and pouch-only or fully saved casts have none.
        if (consume.isNotEmpty() && !player.invDelAll(player.inv, consume, strict = true).success) {
            return CastResult.Failure.NotEnoughInvObj
        }

        for (source in spentSources.filterIsInstance<MagicRunes.Source.VarBitSource>()) {
            val result = player.vars[source.varbit] - source.count
            check(result >= 0) {
                "Expected result to be positive: " +
                    "$result (source=$source, validations=$validations)"
            }
            VarPlayerIntMapSetter.set(player, source.varbit, result)
        }

        if (record != null) {
            spent.forEach { record.addRunes(it, saved = false) }
            saved.forEach { record.addRunes(it, saved = true) }
        } else {
            publishRunesSpent(player, spell, spent, saved)
        }

        return CastResult.Success.Consumed(usedSunfire)
    }

    private fun prepareRunes(player: Player, spell: MagicSpell): Int {
        if (eventBus.unbound[PlayerSpellRuneEvents.Prepare::class.java] == null) {
            return 0
        }
        val event = PlayerSpellRuneEvents.Prepare(player, spell.obj)
        eventBus.publish(event)
        return event.saveChance
    }

    private fun rollsSave(record: PlayerAttackRecord?, saveChance: Int): Boolean =
        record?.rollSave(random)
            ?: (saveChance > 0 && random.of(maxExclusive = PERCENT) < saveChance)

    private fun MagicRunes.Validation.Valid.HasEnough.isRunes(): Boolean =
        sources.all { runeType(it.obj)?.isCategoryType("category.rune") == true }

    private fun publishRunesSpent(
        player: Player,
        spell: MagicSpell,
        spent: List<MagicRunes.Validation.Valid.HasEnough>,
        saved: List<MagicRunes.Validation.Valid.HasEnough>,
    ) {
        if (eventBus.unbound[PlayerSpellRuneEvents.Spent::class.java] == null) {
            return
        }
        val runes =
            spent.flatMap { it.resources(saved = false) } +
                saved.flatMap { it.resources(saved = true) }
        eventBus.publish(PlayerSpellRuneEvents.Spent(player, spell.obj, runes))
    }

    private fun PlayerAttackRecord.addRunes(
        runes: MagicRunes.Validation.Valid.HasEnough,
        saved: Boolean,
    ) {
        for (rune in runes.resources(saved)) {
            addResource(rune.kind, rune.item, rune.count, rune.saved)
        }
    }

    private fun MagicRunes.Validation.Valid.HasEnough.resources(saved: Boolean): List<ResourceSpend> =
        sources.map { ResourceSpend(ResourceKind.Rune, runeType(it.obj), it.count, saved) }

    public fun validateSpell(player: Player, spell: MagicSpell): List<MagicRunes.Validation> {
        val runePack = validateRunePack(player, spell.obj)
        return if (runePack != null) {
            listOf(runePack)
        } else {
            validateReqs(player, spell.objReqs)
        }
    }

    private fun validateRunePack(
        player: Player,
        spell: ItemServerType,
    ): MagicRunes.Validation.Valid? =
        MagicRunes.validateRunePack(
            player = player,
            spell = spell,
            useFakeRunes = player.useFakeRunes(),
            allowBlighted = player.allowBlighted(),
        )

    private fun validateReqs(
        player: Player,
        reqs: List<MagicSpell.ObjRequirement>,
    ): List<MagicRunes.Validation> =
        MagicRunes.validateRequirements(
            inv = player.inv,
            worn = player.worn,
            pouch = player.currentRunePouch(),
            requirements = MagicRunes.RequirementList.from(reqs),
            useFakeRunes = player.useFakeRunes(),
            runeFountain = player.nearFountainOfRune(),
            compact = compact,
            unlimited = unlimited,
            combos = combos,
            fakes = fakes,
            runeSubs = runeSubs,
            staffSubs = staffSubs,
        )

    /**
     * Verifies that the player meets the magic level requirement to cast [spell], and that the
     * provided [book] matches the spell's [MagicSpell.spellbook].
     */
    private fun validateAccess(
        player: Player,
        spell: MagicSpell,
        book: Spellbook,
        sendMessages: Boolean = true,
    ): CastResult.Failure? {
        if (spell.spellbook != book) {
            // Official behavior: This does not send a message - it simply no-ops.
            return CastResult.Failure.IncorrectSpellbook
        }
        if (player.magicLvl < spell.levelReq) {
            if (sendMessages) {
                player.mes("Your Magic level is not high enough for this spell.")
            }
            return CastResult.Failure.MissingLevelRequirement
        }
        val quest = spell.questReq
        if (quest != null && questRequirements.any { !it.hasCompleted(player, quest) }) {
            if (sendMessages) {
                val name = QuestRow.getRow("dbrow.$quest").displayname
                player.mes("You need to complete $name to cast this spell.")
            }
            return CastResult.Failure.MissingQuestRequirement
        }
        return null
    }

    private fun runeType(obj: String): ItemServerType? =
        ServerCacheManager.getItem(obj.asRSCM(RSCMType.OBJ))

    private fun Player.useFakeRunes(): Boolean {
        return vars["varbit.barbassault_areaexit_pending"] == 1 || vars["varbit.br_ingame"] == 1
    }

    private fun Player.allowBlighted(): Boolean {
        return vars["varbit.blighted_items_allowed"] == 1
    }

    private fun Player.nearFountainOfRune(): Boolean {
        return vars["varbit.fountain_of_rune_active"] == 1
    }

    private fun Player.currentRunePouch(): MagicRunes.RunePouch? {
        val hasRunePouch = inv.any { it.isRegularRunePouch() || it.isDivineRunePouch() }
        if (!hasRunePouch) {
            return null
        }
        val hasDivineRunePouch = inv.any { it.isDivineRunePouch() }

        val pouchCompactRune1 = vars["varbit.rune_pouch_type_1"]
        val pouchCompactRune2 = vars["varbit.rune_pouch_type_2"]
        val pouchCompactRune3 = vars["varbit.rune_pouch_type_3"]
        val pouchCountVarBit1 = "varbit.rune_pouch_quantity_1"
        val pouchCountVarBit2 = "varbit.rune_pouch_quantity_2"
        val pouchCountVarBit3 = "varbit.rune_pouch_quantity_3"

        val pouchCompactRune4: Int
        val pouchCountVarBit4: String?
        if (hasDivineRunePouch) {
            pouchCompactRune4 = vars["varbit.rune_pouch_type_4"]
            pouchCountVarBit4 = "varbit.rune_pouch_quantity_4"
        } else {
            pouchCompactRune4 = 0
            pouchCountVarBit4 = null
        }

        return MagicRunes.RunePouch(
            compactId1 = pouchCompactRune1,
            compactId2 = pouchCompactRune2,
            compactId3 = pouchCompactRune3,
            compactId4 = pouchCompactRune4,
            countVarBit1 = pouchCountVarBit1,
            countVarBit2 = pouchCountVarBit2,
            countVarBit3 = pouchCountVarBit3,
            countVarBit4 = pouchCountVarBit4,
            count1 = vars[pouchCountVarBit1],
            count2 = vars[pouchCountVarBit2],
            count3 = vars[pouchCountVarBit3],
            count4 = pouchCountVarBit4?.let(vars::get) ?: 0,
        )
    }

    private fun InvObj?.isRegularRunePouch(): Boolean =
        isAnyType("obj.bh_rune_pouch", "obj.bh_rune_pouch_trouver")

    private fun InvObj?.isDivineRunePouch(): Boolean =
        isAnyType("obj.divine_rune_pouch", "obj.divine_rune_pouch_trouver")

    private fun MagicRunes.Validation.requirementMessage(): String =
        when (this) {
            is MagicRunes.Validation.Invalid.NotEnoughRunes -> {
                obj.runeRequirementMessage()
            }
            is MagicRunes.Validation.Invalid.NotWearing -> {
                obj.wornRequirementMessage()
            }
            else -> "You do not have enough runes to cast this spell."
        }

    private fun ItemServerType.runeRequirementMessage(): String {
        if (isCategoryType("category.rune")) {
            val name = name.dropLast(5) + " Runes"
            return "You do not have enough $name to cast this spell."
        }
        val name = if (name.endsWith('s')) name else "${name}s"
        return "You do not have enough ${name.lowercase()} to cast this spell."
    }

    private fun ItemServerType.wornRequirementMessage(): String {
        val custom = paramOrNull(BaseParams.spell_worn_req_message)
        return when {
            custom != null -> custom
            isType("obj.ibanstaff") -> {
                "You must wield Iban's Staff to cast this spell."
            }
            isType("obj.saradomin_staff") -> {
                "You must be wielding the Staff of Saradomin or the " +
                    "Staff of Light to cast this spell."
            }
            isType("obj.zamorak_staff") -> {
                "You must be wielding the Staff of Zamorak, Staff of the " +
                    "Dead, Thammaron's Sceptre, or the Accursed Sceptre to " +
                    "cast this spell."
            }
            isType("obj.guthix_staff") -> {
                "You must wield the Staff of Guthix, Staff of Balance " +
                    "or the Void Knight Mace to cast this spell."
            }
            isType("obj.slayer_staff") -> {
                "You need to be wielding a suitable staff to cast this spell."
            }
            else -> "You need a $name to cast this spell."
        }
    }

    public sealed class CastResult {
        public sealed class Success : CastResult() {
            public object AllUnlimited : Success()

            public data class Consumed(val usedSunfire: Boolean) : Success()
        }

        public sealed class Failure : CastResult() {
            public object NotEnoughVarBit : Failure()

            public object NotEnoughInvObj : Failure()

            /**
             * Unlike [NotEnoughVarBit] and [NotEnoughInvObj], this failure occurs before any
             * consumption is attempted. It indicates a lower-level validation failure from
             * [MagicRunes].
             */
            public object MissingObjRequirements : Failure()

            public object MissingLevelRequirement : Failure()

            public object MissingQuestRequirement : Failure()

            public object IncorrectSpellbook : Failure()
        }
    }

    public companion object {
        private const val PERCENT = 100

        public fun CastResult.isFailure(): Boolean {
            contract { returns(true) implies (this@isFailure is CastResult.Failure) }
            return this is CastResult.Failure
        }

        public fun CastResult.isSuccess(): Boolean {
            contract { returns(true) implies (this@isSuccess is CastResult.Success) }
            return this is CastResult.Success
        }

        public fun CastResult.consumedRune(): Boolean {
            contract { returns(true) implies (this@consumedRune is CastResult.Success.Consumed) }
            return this is CastResult.Success.Consumed
        }
    }
}
