package org.rsmod.content.skills.farming

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.farmingLvl
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.generic.locs.water.WateringCans
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.objtx.TransactionResultList

/**
 * Owns every patch state transition. Non-suspend operations revalidate the stored state, run the
 * caller's `pay` transaction and only then mutate, so a failed payment changes nothing. Events are
 * published once, after the new state is stored and produce/XP awarded.
 */
@Singleton
class FarmingService
@Inject
constructor(
    private val xpMods: XpModifiers,
    private val random: GameRandom,
    private val eventBus: EventBus,
    private val siteAccess: FarmingSiteAccess,
    private val equipment: FarmingEquipment,
) {
    private class Part(val patch: PatchDef, val varbit: String, val coord: CoordGrid)

    private val parts: Map<String, List<Part>> =
        FarmingPatches.all.flatMap { patch ->
            patch.locs.indices.mapNotNull { i ->
                transmitVarbit(patch.locs[i])?.let { Part(patch, it, patch.coords[i]) }
            }
        }.groupBy(Part::varbit)

    fun refresh(player: Player, millis: Long = System.currentTimeMillis()) {
        grow(player, millis)
        transmitNearby(player)
    }

    fun state(player: Player, patch: PatchDef): PatchState {
        grow(player, System.currentTimeMillis())
        return stored(player, patch)
    }

    fun cure(
        player: Player,
        patch: PatchDef,
        expected: PatchState? = null,
        pay: () -> Boolean,
    ): CureResult {
        val state = state(player, patch)
        if (expected != null && state != expected) return CureResult.STALE
        val crop = state.crop
        val refusal =
            when {
                crop == null -> CureResult.EMPTY
                state.health == Health.DEAD -> CureResult.DEAD
                state.health != Health.DISEASED -> CureResult.NOT_DISEASED
                // TODO: pruning diseased trees with secateurs (wiki: 75% success, yields leaves; no capture of the anim or delay)
                crop.kind.prunes -> CureResult.PRUNE_ONLY
                else -> null
            }
        if (refusal != null) return refusal
        if (!pay()) return CureResult.UNPAID
        store(player, patch, state.copy(health = Health.HEALTHY))
        return CureResult.CURED
    }

    fun treat(
        player: Player,
        patch: PatchDef,
        compost: Compost,
        expected: PatchState? = null,
        pay: () -> Boolean,
    ): TreatResult {
        val state = state(player, patch)
        if (expected != null && state != expected) return TreatResult.STALE
        val crop = state.crop
        val refusal =
            when {
                crop == null && !state.cleared -> TreatResult.WEEDS
                state.health == Health.DEAD -> TreatResult.DEAD
                crop != null && state.grown(crop) -> TreatResult.GROWN
                state.compost != Compost.NONE -> TreatResult.ALREADY
                else -> null
            }
        if (refusal != null) return refusal
        if (!pay()) return TreatResult.UNPAID
        store(player, patch, state.copy(compost = compost))
        return TreatResult.TREATED
    }

    suspend fun ProtectedAccess.inspect(patch: PatchDef) {
        val state = state(player, patch)
        val crop = state.crop
        val status =
            when {
                !state.cleared && crop == null -> "The patch needs weeding."
                crop == null -> "The patch is empty."
                state.health == Health.DEAD -> "The ${crop.name} has died."
                state.health == Health.DISEASED -> "The ${crop.name} is diseased."
                state.grown(crop) -> "The ${crop.name} is fully grown."
                else -> "The patch has ${crop.name} growing in it and is at state ${state.stage + 1}/${crop.stages + 1}."
            }
        mes("This is ${article(patch.kind.label)}. ${soil(state.compost)} $status")
    }

    /**
     * One rake stroke per call. The weed lands when [actionDelay] is reached and the next stroke is
     * re-triggered, so walking away or clicking elsewhere cancels the rest.
     */
    fun ProtectedAccess.rake(patch: PatchDef, bound: BoundLocInfo) {
        val active = actionDelay >= mapClock
        val state = state(player, patch)
        if (!inv.contains(RAKE)) {
            if (!active) mes("You need a rake to clear this patch.")
            return resetAnim()
        }
        if (state.cleared || state.crop != null) return resetAnim()
        if (actionDelay != mapClock) {
            if (!active) {
                actionDelay = mapClock + RAKE_TICKS
                anim(ANIM_RAKE)
            }
            return opLoc1(bound)
        }
        if (invAdd(inv, WEEDS, 1, strict = true).failure) {
            mes("You don't have enough inventory space to hold any more weeds.")
            return resetAnim()
        }
        val next = state.copy(weeds = state.weeds + 1)
        store(player, patch, next)
        award(patch, RAKE_XP)
        if (next.cleared) return resetAnim()
        actionDelay = mapClock + RAKE_TICKS
        anim(ANIM_RAKE)
        opLoc1(bound)
    }

    suspend fun ProtectedAccess.plant(patch: PatchDef, seed: String, slot: Int) {
        siteAccess.denial(player, patch)?.let { return mes(it) }
        val crop = FarmingCrops.bySeed(seed)?.takeIf(Crop::shipped) ?: return mes(NOTHING)
        val sapling = crop.kind.sapling
        val tool = if (sapling) SPADE else DIBBER
        val state = state(player, patch)
        when {
            crop.kind != patch.kind ->
                mes("You can only plant ${crop.name} ${if (sapling) "saplings" else "seeds"} in ${article(crop.kind.label)}.")
            !state.cleared -> mes("This patch needs weeding first.")
            state.crop != null || state.scarecrow -> mes("There is already something growing in this patch.")
            player.farmingLvl < crop.level -> mes("You need a Farming level of ${crop.level} to plant ${crop.name}.")
            !inv.contains(tool) -> mes(if (sapling) "You need a spade to do that." else "You need a seed dibber to plant seeds.")
            inv.count(seed) < crop.seedsPerPlant ->
                mes("You need ${crop.seedsPerPlant} ${crop.name} seeds to plant this patch.")
            else -> plantNow(patch, crop, seed, slot)
        }
    }

    private suspend fun ProtectedAccess.plantNow(patch: PatchDef, crop: Crop, seed: String, slot: Int) {
        val sapling = crop.kind.sapling
        val tool = if (sapling) SPADE else DIBBER
        anim(if (sapling) ANIM_DIG else ANIM_PLANT)
        soundSynth(if (sapling) SOUND_DIG else SOUND_PLANT)
        delay(if (sapling) SAPLING_PLANT_TICKS else PLANT_TICKS)
        siteAccess.denial(player, patch)?.let {
            resetAnim()
            mes(it)
            return
        }
        val current = state(player, patch)
        if (!current.cleared || current.crop != null || current.scarecrow || !inv.contains(tool) ||
            player.farmingLvl < crop.level || inv.count(seed) < crop.seedsPerPlant ||
            (sapling && (slot !in inv.indices || inv[slot]?.id != seed.asRSCM(RSCMType.OBJ)))
        ) {
            resetAnim()
            return
        }
        val seedCount = equipment.seedCost(player, crop)
        val paid =
            if (sapling) {
                val pot = checkNotNull(ServerCacheManager.getItem(PLANT_POT))
                invReplaceSlot(inv, slot, 1, pot).success
            } else invDel(inv, seed, seedCount, strict = true).success
        if (!paid) return
        store(player, patch, PatchState(weeds = PatchState.CLEARED, cropIndex = crop.index, compost = current.compost))
        equipment.planted(player, crop, seedCount)
        val name = ServerCacheManager.getItem(seed)?.name?.lowercase() ?: crop.name
        val planted =
            when {
                sapling -> "the $name"
                crop.seedsPerPlant == 1 -> article(name)
                else -> "${crop.seedsPerPlant} ${name}s"
            }
        spam("You plant $planted in the ${patch.kind.label}.")
        eventBus.publish(FarmingPlantEvent(player, patch, crop))
    }

    suspend fun ProtectedAccess.water(patch: PatchDef, can: String, canSlot: Int) {
        val state = state(player, patch)
        val crop = state.crop
        when {
            crop == null -> mes("There is nothing to water on this patch.")
            state.health != Health.HEALTHY -> mes("Water won't cure your crops.")
            state.grown(crop) -> mes("Your crops are already fully grown.")
            state.watered -> mes("This patch has already been watered.")
            crop.art.watered.isEmpty() -> mes("Nothing interesting happens.")
            else -> {
                anim(ANIM_WATER)
                delay(2)
                val current = state(player, patch)
                resetAnim()
                if (current.cropIndex != state.cropIndex || current.health != Health.HEALTHY ||
                    current.grown(crop) || current.watered
                ) return
                if (!WateringCans.consume(player, can, canSlot)) {
                    mes("Your watering can is empty.")
                    return
                }
                store(player, patch, current.copy(watered = true))
                // UNVERIFIED: 1 XP per watering (guess)
                award(patch, WATER_XP)
                spam("You water the ${crop.name}.")
            }
        }
    }

    suspend fun ProtectedAccess.plantCure(patch: PatchDef) {
        if (!inv.contains(PLANT_CURE)) {
            mes("You need a plant cure to cure the disease on this patch.")
            return
        }
        val before = state(player, patch)
        // Dry run: UNPAID means the patch can be cured; payment waits until the cure lands.
        when (cure(player, patch, before) { false }) {
            CureResult.UNPAID -> Unit
            CureResult.PRUNE_ONLY -> return mes(NOTHING)
            else -> return mes("There is nothing on this patch that needs curing.")
        }
        spam("You treat the ${patch.kind.label} with the plant cure.")
        anim(ANIM_CURE)
        soundSynth(SOUND_CURE)
        delay(3)
        val paid = cure(player, patch, before) { invReplace(inv, PLANT_CURE, 1, VIAL).success }
        if (paid == CureResult.CURED) spam("It is restored to health.")
    }

    /** Check-health pays check and planting XP once and makes the tree choppable. */
    fun ProtectedAccess.checkHealth(patch: PatchDef) {
        val state = state(player, patch)
        val crop = state.crop ?: return
        if (!crop.checksHealth || !state.grown(crop) || state.health != Health.HEALTHY || state.phase != Phase.GROWING) {
            return
        }
        store(player, patch, state.copy(phase = Phase.CHECKED))
        award(patch, crop.checkXp + crop.plantXp)
        spam("You examine the tree for signs of disease and find that it is in perfect health.")
        eventBus.publish(FarmingCheckHealthEvent(player, patch, crop))
    }

    /**
     * One pick per call, re-triggered like woodcutting so walking away or clicking elsewhere
     * cancels the rest. Returns false when this crop's harvest is not shipped, so the caller can
     * fall through.
     */
    fun ProtectedAccess.harvest(patch: PatchDef, bound: BoundLocInfo): Boolean {
        val active = actionDelay >= mapClock
        val current = state(player, patch)
        val crop = current.crop ?: return active
        if (!crop.harvestShipped || crop.harvest == HarvestModel.CHOP) return false
        val spade = crop.kind == PatchKind.ALLOTMENT
        val recorded = spade || crop.kind == PatchKind.HERB
        fun stop(): Boolean {
            if (!recorded) resetAnim()
            return true
        }
        if (spade && !inv.contains(SPADE)) {
            if (!active) mes("You need a spade to harvest this patch.")
            return stop()
        }
        if (!harvestable(current, crop)) return stop()
        if (actionDelay != mapClock) {
            if (!active) {
                if (crop.harvest == HarvestModel.LIVES) spam("You begin to harvest the ${patch.kind.label}.")
                actionDelay = mapClock + if (recorded) 1 else HARVEST_TICKS
                pickAnim(spade)
            }
            opLoc1(bound)
            return true
        }
        val produce = checkNotNull(crop.produce)
        val amount =
            if (crop.harvest == HarvestModel.BATCH) {
                crop.harvestAmount(player.farmingLvl, equipment.magicSecateurs(player, crop)) { random.of(it) }
            } else 1
        val transaction = prepareHarvest(player, produce, amount)
        if (!transaction.success) {
            mes("You don't have enough inventory space to hold any more produce.")
            return stop()
        }
        val next = nextAfterHarvest(current, crop, patch)
        val final = next.cropIndex == 0
        transaction.commitAll()
        store(player, patch, next)
        if (crop.kind == PatchKind.HERB) soundSynth(SOUND_PICK)
        award(patch, crop.harvestXp + if (final) crop.plantXp else 0.0)
        eventBus.publish(FarmingHarvestEvent(player, patch, crop, produce, amount, final))
        if (final) {
            mes("The ${patch.kind.label} is now empty.")
            return stop()
        }
        if (recorded && !prepareHarvest(player, produce, 1).success) {
            spam("You have run out of inventory space.")
            return stop()
        }
        actionDelay = mapClock + HARVEST_TICKS
        pickAnim(spade)
        opLoc1(bound)
        return true
    }

    private fun ProtectedAccess.pickAnim(spade: Boolean) {
        anim(if (spade) ANIM_DIG else ANIM_HARVEST)
        if (spade) soundSynth(SOUND_DIG)
    }

    private fun prepareHarvest(player: Player, produce: String, amount: Int): TransactionResultList<InvObj> =
        player.invTransaction(player.inv, autoCommit = false) {
            add(select(player.inv), produce.asRSCM(RSCMType.OBJ), amount)
        }

    private fun ProtectedAccess.nextAfterHarvest(state: PatchState, crop: Crop, patch: PatchDef): PatchState =
        when (crop.harvest) {
            HarvestModel.LIVES -> {
                val itemPercent = equipment.harvestItemPercent(player, crop)
                val threshold = crop.saveThreshold(player.farmingLvl, itemPercent, FarmingPatches.yieldBonus(player, patch))
                state.harvested(random.of(SAVE_ROLL) < threshold)
            }
            HarvestModel.BATCH, HarvestModel.CHOP -> state.empty()
        }

    private fun harvestable(state: PatchState, crop: Crop): Boolean =
        state.health == Health.HEALTHY &&
            state.grown(crop) &&
            state.produce > 0

    private suspend fun ProtectedAccess.digStump(patch: PatchDef, state: PatchState): Boolean {
        if (!inv.contains(SPADE)) {
            mes("You need a spade to do that.")
            return true
        }
        spam("You start digging up the tree stump.")
        anim(ANIM_DIG)
        soundSynth(SOUND_DIG)
        delay(4)
        resetAnim()
        if (!inv.contains(SPADE)) return true
        when (finishStumpDig(player, patch, state, player.farmingLvl)) {
            StumpDig.DONE -> spam("You dig up the tree stump.")
            StumpDig.REGROWN -> mes("You are too late - the tree has already regrown.")
            // UNVERIFIED: stump roots with a full inventory (guess)
            StumpDig.NO_ROOM -> mes("You don't have enough inventory space to hold the roots.")
            StumpDig.CHANGED -> Unit
        }
        return true
    }

    /** Roots and the emptied patch commit together, only while the same stump still stands. */
    internal fun finishStumpDig(player: Player, patch: PatchDef, expected: PatchState, level: Int): StumpDig {
        val current = state(player, patch)
        if (current != expected) {
            val regrown = current == expected.copy(phase = Phase.CHECKED)
            return if (regrown) StumpDig.REGROWN else StumpDig.CHANGED
        }
        val crop = checkNotNull(current.crop)
        // TODO: stump digs can fail below 99 Farming (wiki description); every dig succeeds here.
        val rootsObj = checkNotNull(crop.roots)
        val roots = prepareHarvest(player, rootsObj, FarmingTreeRoots.count(rootsObj, level))
        if (!roots.success) return StumpDig.NO_ROOM
        roots.commitAll()
        store(player, patch, current.empty())
        eventBus.publish(FarmingClearEvent(player, patch, crop, dead = false))
        return StumpDig.DONE
    }

    suspend fun ProtectedAccess.dig(patch: PatchDef): Boolean {
        val state = state(player, patch)
        val crop = state.crop ?: return false
        if (state.phase == Phase.STUMP) return digStump(patch, state)
        val dead = state.health == Health.DEAD
        val digUp = !state.grown(crop) && multiCrop(patch.kind)
        if (!dead && !digUp) return false
        if (!inv.contains(SPADE)) {
            mes("You need a spade to do that.")
            return true
        }
        if (!dead && player.vars[DIG_WARNING_DISABLED] == 0) {
            when (
                choice3(
                    "Yes, I want to clear it for new crops.",
                    1,
                    "Yes, clear the patch and don't ask me again.",
                    2,
                    "No, I want to leave it as it is.",
                    3,
                    title = "Are you sure you want to dig up this patch?",
                )
            ) {
                2 -> VarPlayerIntMapSetter.set(player, DIG_WARNING_DISABLED, 1)
                3 -> return true
            }
        }
        if (state(player, patch) != state || !inv.contains(SPADE)) return true
        spam("You start digging the farming patch...")
        // UNVERIFIED: live often digs more 4-tick cycles before clearing, more at low Farming; odds unknown (recording tallies)
        anim(ANIM_DIG)
        soundSynth(SOUND_DIG)
        delay(4)
        anim(ANIM_DIG)
        soundSynth(SOUND_DIG)
        delay(2)
        val current = state(player, patch)
        if (current != state || !inv.contains(SPADE)) return true
        store(player, patch, current.empty())
        if (dead) award(patch, crop.plantXp)
        spam("You have successfully cleared this patch for new crops.")
        eventBus.publish(FarmingClearEvent(player, patch, crop, dead))
        return true
    }

    suspend fun ProtectedAccess.fillPot(patch: PatchDef) {
        val state = state(player, patch)
        if (state.crop != null || !state.cleared) return mes("The patch needs to be empty and weeded first.")
        if (!inv.contains(TROWEL)) return mes("You need a gardening trowel to do that.")
        anim(ANIM_COMPOST)
        delay(FILL_TICKS)
        resetAnim()
        val current = state(player, patch)
        if (current.crop != null || !current.cleared || !inv.contains(TROWEL)) return
        invReplace(inv, PLANT_POT, 1, FILLED_POT)
    }

    /** Site XP bonuses (Falador medium diary +10%) apply to every Farming action on that patch. */
    private fun ProtectedAccess.award(patch: PatchDef, xp: Double) = awardPatchXp(player, patch, xp)

    fun awardPatchXp(player: Player, patch: PatchDef, xp: Double) {
        val crop = state(player, patch).crop
        val source = if (crop != null) "farming:${crop.seed}" else "farming:${patch.kind.name.lowercase()}:${patch.site}"
        TrainingXpSource.note(player, source)
        val bonus = 1 + FarmingPatches.xpBonusPercent(player, patch) / 100.0
        player.statAdvance(STAT_FARMING, xp * bonus * xpMods.get(player, STAT_FARMING))
    }

    private fun multiCrop(kind: PatchKind): Boolean = FarmingCrops.all.count { it.kind == kind } > 1

    internal fun stored(player: Player, patch: PatchDef): PatchState = PatchState.unpack(player.vars[patch.varp])

    internal fun store(player: Player, patch: PatchDef, state: PatchState) {
        val before = stored(player, patch)
        if (before == state) return
        VarPlayerIntMapSetter.set(player, patch.varp, state.pack())
        transmitNearby(player)
        eventBus.publish(FarmingPatchChangeEvent(player, patch, before, state))
    }

    private fun grow(player: Player, millis: Long) {
        val now = Math.floorDiv(FarmingClock.millis(player, millis), FarmingClock.MINUTE_MILLIS)
        val last = player.vars[VARP_CLOCK].toLong()
        if (now <= last) return
        VarPlayerIntMapSetter.set(player, VARP_CLOCK, now.toInt())
        if (last == 0L) return
        val patches = FarmingPatches.all
        val before = Array(patches.size) { stored(player, patches[it]) }
        val after = before.copyOf()
        val diseaseFree = BooleanArray(patches.size) { FarmingPatches.diseaseFree(player, patches[it]) }
        FarmingGrowth(patches, diseaseFree, random).replay(after, last, now, FarmingClock.offset(player))
        for (i in patches.indices) {
            if (after[i] != before[i]) VarPlayerIntMapSetter.set(player, patches[i].varp, after[i].pack())
        }
        if (!before.contentEquals(after)) eventBus.publish(FarmingRefreshEvent(player, before, after))
    }

    /** Other patch kinds reuse these selectors, so leaving supported patches must reset them. */
    fun transmitNearby(player: Player) {
        val here = player.coords
        for ((varbit, candidates) in parts) {
            var nearest: Part? = null
            var nearestDistance = TRANSMIT_RADIUS
            for (part in candidates) {
                if (part.coord.level != here.level) continue
                val distance = part.coord.chebyshevDistance(here)
                if (distance <= nearestDistance) {
                    nearest = part
                    nearestDistance = distance
                }
            }
            val state = nearest?.let { stored(player, it.patch) }
            VarPlayerIntMapSetter.set(player, varbit, state?.transmit(state.crop) ?: 0)
        }
    }

    private fun transmitVarbit(loc: String): String? {
        val type = ServerCacheManager.getObject(loc) ?: return null
        if (type.multiVarBit <= 0) return null
        return RSCM.getReverseMapping(RSCMType.VARBIT, type.multiVarBit).takeIf { it.isNotBlank() }
    }

    private companion object {
        const val VARP_CLOCK = "varp.farming_clock"
        const val DIG_WARNING_DISABLED = "varbit.settings_farming_dig_disable_warning"
        const val VIAL = "obj.vial_empty"
        const val PLANT_POT = "obj.plantpot_empty"
        const val FILLED_POT = "obj.plantpot_compost"
        const val TROWEL = "obj.gardening_trowel"
        const val ANIM_DIG = "seq.human_dig"
        const val TRANSMIT_RADIUS = 52

        // UNVERIFIED: live raking cycles every 4 ticks and yields a weed on roughly a third of cycles; this is a guaranteed weed every 3
        const val RAKE_TICKS = 3
        const val PLANT_TICKS = 3
        const val FILL_TICKS = 3
        const val SAPLING_PLANT_TICKS = 1
        const val HARVEST_TICKS = 3
        const val RAKE_XP = 4.0
        const val WATER_XP = 1.0
        const val SAVE_ROLL = 256

        fun soil(compost: Compost): String =
            if (compost == Compost.NONE) "The soil has not been treated." else "The soil has been treated with ${compost.label}."

        fun article(noun: String): String = if (noun.first() in "aeiou") "an $noun" else "a $noun"
    }
}
