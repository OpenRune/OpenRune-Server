package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.ObjectServerType
import dev.openrune.types.varp.VarpServerType
import dtx.core.ArgMap
import jakarta.inject.Inject
import java.time.Clock
import kotlin.math.roundToInt
import org.rsmod.api.config.constants
import org.rsmod.api.droptable.ClueScrollDrops
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.rollCount
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.enums.BirdhouseEnums.birdhouse_clue_nest_rates
import org.rsmod.api.enums.BirdhouseEnums.birdhouse_seed_weights
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.table.BirdhouseSpacesRow
import org.rsmod.api.table.BirdhouseTypesRow
import org.rsmod.api.table.TrailTierRow
import org.rsmod.api.table.hunter.HunterBirdHouseRow
import org.rsmod.api.utils.skills.SkillingSuccessRate
import org.rsmod.content.drops.easyClueDropDenominator
import org.rsmod.content.drops.eliteClueDropDenominator
import org.rsmod.content.drops.hardClueDropDenominator
import org.rsmod.content.drops.mediumClueDropDenominator
import org.rsmod.content.other.treasuretrails.TrailTiers
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.crafting.util.CraftingConstants
import org.rsmod.content.skills.crafting.util.hasCraftingTool
import org.rsmod.content.skills.crafting.util.holdsImcandoHammer
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BirdHouseScript
@Inject
constructor(
    private val objRepo: ObjRepository,
    private val marketPrices: MarketPrices,
    private val lootTracker: HunterLootTracker,
) : PluginScript() {
    private val clock: Clock = Clock.systemUTC()
    private val rules = HunterBirdHouseRow.getRow("dbrow.hunter_bird_house")
    internal val tiers: List<BirdhouseTypesRow> = BirdhouseTypesRow.all().sortedBy { it.hunterLevel }
    internal val spaces: List<Space> = BirdhouseSpacesRow.all().map(::Space)
    private val seedWeights: Map<Int, Int> =
        birdhouse_seed_weights.filterValuesNotNull().backing.mapKeys { it.key.id }
    private val clueNestRates: Map<String, Int> =
        birdhouse_clue_nest_rates.filterValuesNotNull().backing.mapKeys { it.key.internalName }

    override fun ScriptContext.startup() {
        for (space in spaces) {
            onOpLoc1(space.loc) { op1(space) }
            onOpLoc2(space.loc) { checkSeeds(space) }
            onOpLoc3(space.loc) { op3(space) }
            onOpLoc4(space.loc) { reset(space) }
            onOpLocU(space.loc) { useOn(space, it.objType) }
        }
    }

    private suspend fun ProtectedAccess.op1(space: Space) {
        val house = house(player, space)
        if (house == null) {
            val carried = carriedHouse()
            when {
                carried != null -> build(space, carried)
                !buildFromLogs(space) ->
                    // UNVERIFIED: the refusal's words, also where logs or tools are lacking (Leagues V capture)
                    mes("You do not have a birdhouse with the required hunter level to build here.")
            }
            return
        }
        if (house.stage != SEEDED) return
        val choice =
            choice4(
                "Check seed levels.",
                1,
                "Dismantle my trap.",
                2,
                "Dismantle and rebuild my trap.",
                3,
                "Do nothing.",
                4,
            )
        when (choice) {
            // UNVERIFIED: that this opens the box of the Seeds option (guess)
            1 -> checkSeeds(space)
            // UNVERIFIED: that the two dismantle options do what Empty and Reset do (guess from their names)
            2 -> op3(space)
            3 -> reset(space)
        }
    }

    private suspend fun ProtectedAccess.checkSeeds(space: Space) {
        val house = house(player, space) ?: return
        if (house.stage == SEEDED) {
            mesbox("Your birdhouse trap is set and consuming seed. Seed level is: ${seedLeft(player, space)}/10.")
            return
        }
        // UNVERIFIED: the level told by a partly filled house (guess; captures show only 0/10 here)
        val level = player.vars[space.seedsVarp] * 10 / rules.seedsNeeded
        mesbox(
            "Your birdhouse seed level is: $level/10. <col=800000>It must be full of seed before it<br>" +
                "<col=800000>will start catching birds.</col>"
        )
    }

    private fun seedLeft(player: Player, space: Space): Int {
        // UNVERIFIED: the level falls evenly, rounded up, and is 0/10 once full of birds (guess)
        val minutes = (rules.fullMinutes - minutesSeeded(player, space)).coerceIn(0, rules.fullMinutes)
        return (minutes * 10 + rules.fullMinutes - 1) / rules.fullMinutes
    }

    private suspend fun ProtectedAccess.useOn(space: Space, obj: ItemServerType) {
        val tier = tiers.firstOrNull { it.item.id == obj.id }
        when {
            // UNVERIFIED: a house used on a space is placed as Build places it (guess)
            tier != null && state(player, space) == 0 -> build(space, tier)
            obj.id in seedWeights -> addSeeds(space, obj)
            // UNVERIFIED: the reply to any other item, or to a house used on a taken space (guess)
            else -> mes("Nothing interesting happens.")
        }
    }

    private fun ProtectedAccess.carriedHouse(): BirdhouseTypesRow? =
        // UNVERIFIED: of several carried houses the highest the level allows is placed (guess)
        tiers.lastOrNull { it.item.internalName in inv && stat(HUNTER) >= it.hunterLevel }

    internal fun ProtectedAccess.build(space: Space, tier: BirdhouseTypesRow) {
        if (state(player, space) != 0) return
        if (stat(HUNTER) < tier.hunterLevel) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need a Hunter level of ${tier.hunterLevel} to place this bird house.")
            return
        }
        if (invDel(inv, tier.item.internalName).failure) return
        clear(player, space)
        setState(player, space, tier.bareState)
        anim(PICKUP_SEQ)
        soundSynth(PLACE_SYNTH)
    }

    internal suspend fun ProtectedAccess.addSeeds(space: Space, used: ItemServerType) {
        val state = state(player, space)
        val house = house(player, space)
        if (house == null) {
            // UNVERIFIED: refusal wording (guess)
            mes("There is no bird house here.")
            return
        }
        if (house.stage == SEEDED) {
            // UNVERIFIED: refusal wording (guess)
            mes("The bird house is already full of seeds.")
            return
        }
        val count = seedsToAdd(space, used)
        if (count == 0) return
        if (isValuable(used)) {
            // UNVERIFIED: warning and option wording (guess)
            val title = "These seeds are valuable. Use them on the bird house?"
            if (!choice2("Yes, use them.", true, "No.", false, title)) return
            if (state(player, space) != state || seedsToAdd(space, used) != count) return
        }
        if (invDel(inv, used.internalName, count).failure) return
        val held = player.vars[space.seedsVarp] + seedWeights.getValue(used.id) * count
        VarPlayerIntMapSetter.set(player, space.seedsVarp, held.coerceAtMost(rules.seedsNeeded))
        anim(PICKUP_SEQ)
        soundSynth(PLACE_SYNTH)
        if (held < rules.seedsNeeded) {
            // UNVERIFIED: a partly filled house is its tier's second loc, and nothing is said (cache only)
            setState(player, space, house.tier.bareState + PARTLY_SEEDED)
            return
        }
        VarPlayerIntMapSetter.set(player, space.seededVarp, nowMinutes())
        setState(player, space, house.tier.bareState + SEEDED)
        mes(SEEDED_MESSAGE, ChatType.Spam)
        mesbox(SEEDED_MESSAGE)
    }

    private fun ProtectedAccess.seedsToAdd(space: Space, used: ItemServerType): Int {
        val missing = rules.seedsNeeded - player.vars[space.seedsVarp]
        val weight = seedWeights.getValue(used.id)
        // UNVERIFIED: a high level seed is taken where only one low level seed is missing (guess)
        return minOf(inv.count(used.internalName), (missing + weight - 1) / weight)
    }

    private fun ProtectedAccess.isValuable(seed: ItemServerType): Boolean =
        vars["varbit.settings_birdhouse_seed_warning_enabled"] == 1 &&
            (marketPrices[seed] ?: seed.cost) > vars["varp.settings_birdhouse_seed_warning_value"]

    internal suspend fun ProtectedAccess.op3(space: Space) {
        val house = house(player, space)
        when {
            house == null -> return
            house.stage != SEEDED -> dismantle(space)
            isFull(player, space) -> empty(space)
            else -> {
                // UNVERIFIED: warning and option wording (guess)
                val title = "Empty the bird house? It isn't full yet."
                if (choice2("Yes - lose the bird house, its seeds and birds.", true, "No.", false, title)) {
                    dismantle(space)
                }
            }
        }
    }

    internal fun ProtectedAccess.dismantle(space: Space) {
        if (state(player, space) == 0) return
        // UNVERIFIED: no animation or sound, and no warning for a house that is not filled (guess)
        clear(player, space)
        // UNVERIFIED: a clockwork that does not fit falls to the ground (guess)
        invAddOrDrop(objRepo, CraftingConstants.CLOCKWORK)
        // UNVERIFIED: message wording (guess)
        mes("You dismantle the bird house.")
    }

    internal fun ProtectedAccess.empty(space: Space): Boolean {
        val house = house(player, space)
        if (house == null || house.stage != SEEDED) return false
        if (!isFull(player, space)) {
            // UNVERIFIED: refusal wording (guess)
            mes("The bird house isn't full of birds yet.")
            return false
        }
        val tier = house.tier
        val scrollBoxes = QuestRequirements.hasCompleted(player, "quest_xmarksthespot")
        val clues = clueNests(player, scrollBoxes)
        val nestTable =
            if (STRUNG_RABBIT_FOOT in player.worn) BirdHouseDropTables.nestStrungRabbitFoot else BirdHouseDropTables.nest
        val nests =
            rollNests(
                tier,
                stat(HUNTER),
                clues.mapValues { it.value.second },
                receives = { !scrollBoxes || receivesBox(player, clues.getValue(it).first) },
                nextNest = { nestTable.roll(player, ArgMap()).toDropList().single().obj },
                nextInt = { random.of(it) },
            )
        val feathers = BirdHouseDropTables.feathers.roll(player, ArgMap()).toDropList().single().rollCount(random)
        clear(player, space)
        anim(PICKUP_SEQ)
        // UNVERIFIED: loot that does not fit the inventory falls to the ground (guess)
        invAddOrDrop(objRepo, CraftingConstants.CLOCKWORK)
        dropOwned(RAW_BIRD_MEAT, rules.birds)
        val tracked = mutableListOf<Pair<String, Int>>()
        for (nest in nests) {
            val trail = clues[nest]?.first
            if (trail != null && scrollBoxes) {
                // UNVERIFIED: the same for a beginner, easy or medium box (captures show only hard and elite)
                val box = trail.boxObj.internalName
                invAddOrDrop(objRepo, box)
                invAddOrDrop(objRepo, EMPTY_NEST)
                repeat(2) { tracked += box to 1 }
            } else {
                // UNVERIFIED: a clue nest goes to the inventory and the loot tracker as other nests do (guess)
                invAddOrDrop(objRepo, nest)
                tracked += nest to 1
            }
        }
        invAddOrDrop(objRepo, FEATHER, feathers)
        tracked += FEATHER to feathers
        noteHunterXp(tier.item.internalName)
        statAdvance(HUNTER, tier.hunterXp.toDouble())
        mes(collectMessage(nests.size, feathers, tier.hunterXp), ChatType.Spam)
        lootTracker.track(player, rules.lootSource, tracked)
        soundSynth(PLACE_SYNTH)
        return true
    }

    private fun ProtectedAccess.dropOwned(obj: String, count: Int) {
        objRepo.add(obj, player.coords, constants.lootdrop_duration, receiver = player, count = count)
    }

    private fun clueNests(player: Player, scrollBoxes: Boolean): Map<String, Pair<TrailTierRow, Int>> {
        val nests = linkedMapOf<String, Pair<TrailTierRow, Int>>()
        for (tier in TrailTiers.playableTiers()) {
            val nest = tier.nestObj ?: continue
            val rate = clueNestRates[nest.internalName] ?: continue
            // UNVERIFIED: without scroll boxes a tier already held is left out and nothing is said (guess)
            if (!scrollBoxes && (!TrailTiers.canReceive(player, tier, false) || TrailTiers.owns(player, nest))) continue
            nests[nest.internalName] = tier to clueRate(player, tier, rate)
        }
        return nests
    }

    private fun receivesBox(player: Player, tier: TrailTierRow): Boolean =
        // UNVERIFIED: a hard or elite clue missed at its limit is told too (captures show the other three)
        ClueScrollDrops.resolve(player, ClueTier.entries.first { it.difficulty == tier.difficulty }) != null

    private fun clueRate(player: Player, tier: TrailTierRow, rate: Int): Int =
        when (tier.difficulty) {
            TrailTiers.EASY -> player.easyClueDropDenominator(rate)
            TrailTiers.MEDIUM -> player.mediumClueDropDenominator(rate)
            TrailTiers.HARD -> player.hardClueDropDenominator(rate)
            TrailTiers.ELITE -> player.eliteClueDropDenominator(rate)
            else -> rate
        }

    internal suspend fun ProtectedAccess.reset(space: Space) {
        if (!empty(space)) return
        delay(1)
        val carried = carriedHouse()
        if (carried != null) {
            // UNVERIFIED: a carried house is placed two ticks after the emptying (guess from the wiki)
            delay(1)
            build(space, carried)
            return
        }
        if (tiers.none { it.logs.internalName in inv }) {
            delay(1)
            mes("You need logs to make a birdhouse.")
            return
        }
        // UNVERIFIED: building from logs starts one tick after the emptying (guess from the wiki)
        // UNVERIFIED: nothing is said when a tool or a level is lacking (guess)
        buildFromLogs(space)
    }

    internal suspend fun ProtectedAccess.buildFromLogs(space: Space): Boolean {
        val buildable =
            tiers.filter {
                it.logs.internalName in inv &&
                    stat(CRAFTING) >= it.recipe.statReq.first().t1 &&
                    stat(HUNTER) >= it.hunterLevel
            }
        if (buildable.isEmpty() || !canCraft()) return false
        val tier = if (buildable.size == 1) buildable.single() else chooseLogs(buildable) ?: return true
        // UNVERIFIED: the Imcando hammer's animation (cache name only)
        anim(if (holdsImcandoHammer()) CraftingConstants.ANIM_BIRDHOUSE_IMCANDO else CraftingConstants.ANIM_BIRDHOUSE)
        soundSynth(MAKE_SYNTH)
        delay(2)
        if (!craft(tier)) return true
        delay(1)
        build(space, tier)
        return true
    }

    private fun ProtectedAccess.canCraft(): Boolean =
        CraftingConstants.CLOCKWORK in inv &&
            CraftingConstants.CHISEL in inv &&
            hasCraftingTool(CraftingConstants.HAMMER)

    internal fun ProtectedAccess.craft(tier: BirdhouseTypesRow): Boolean {
        if (!canCraft()) return false
        val made =
            player
                .invTransaction(inv) {
                    val target = select(inv)
                    delete(target, CraftingConstants.CLOCKWORK.asRSCM(RSCMType.OBJ), 1)
                    delete(target, tier.logs.id, 1)
                    add(target, tier.item.id, count = 1)
                }
                .success
        if (made) {
            TrainingXpSource.note(player, "crafting:birdhouse:${tier.item.internalName}")
            statAdvance(CRAFTING, tier.recipe.xp.toDouble() / CraftingConstants.FINE_XP_DIVISOR)
        }
        return made
    }

    private suspend fun ProtectedAccess.chooseLogs(tiers: List<BirdhouseTypesRow>): BirdhouseTypesRow? {
        val options = tiers.reversed()
        // UNVERIFIED: menu title, its order, and that only logs the levels allow are listed (guess)
        return options.getOrNull(menu("Select logs", hotkeys = true, choices = options.map { it.logs.name }))
    }

    private fun seedNestChance(level: Int): Int =
        (SkillingSuccessRate.successRate(rules.seedNestLow, rules.seedNestHigh, level.coerceIn(1, 99), 99) * 256)
            .roundToInt()

    private fun nestChance(level: Int, high: Int): Int = high * (level.coerceAtLeast(50) - 1) / 98

    internal fun rollNests(
        tier: BirdhouseTypesRow,
        level: Int,
        clueRates: Map<String, Int>,
        receives: (String) -> Boolean,
        nextNest: () -> String,
        nextInt: (Int) -> Int,
    ): List<String> {
        val nests = mutableListOf<String>()
        if (nextInt(256) < seedNestChance(level)) nests += SEED_NEST
        var clueGiven = false
        repeat(rules.nestRolls) {
            if (nextInt(1000) >= nestChance(level, tier.nestChance)) return@repeat
            // UNVERIFIED: each tier is rolled by itself, all in one nest roll (guess)
            val clues =
                if (clueGiven) emptyList() else clueRates.filterValues { nextInt(it) == 0 }.keys.filter(receives)
            if (clues.isNotEmpty()) {
                clueGiven = true
                nests += clues
            } else {
                // UNVERIFIED: a clue missed at its limit leaves a nest, and a later roll can give one (guess)
                nests += nextNest()
            }
        }
        return nests
    }

    private fun collectMessage(nests: Int, feathers: Int, xp: Int): String {
        val nestText =
            when (nests) {
                0 -> ""
                1 -> "a nest, "
                else -> "$nests nests, "
            }
        return "You dismantle and discard the trap, retrieving ${nestText}10 dead birds, " +
            "$feathers feathers and $xp Hunter XP."
    }

    internal fun state(player: Player, space: Space): Int = player.vars[space.transmitVarp]

    private fun house(player: Player, space: Space): House? {
        val state = state(player, space)
        val tier = tiers.firstOrNull { state in it.bareState..it.bareState + SEEDED } ?: return null
        return House(tier, state - tier.bareState)
    }

    private fun setState(player: Player, space: Space, value: Int) {
        VarPlayerIntMapSetter.set(player, space.transmitVarp, value)
    }

    private fun clear(player: Player, space: Space) {
        setState(player, space, 0)
        VarPlayerIntMapSetter.set(player, space.seedsVarp, 0)
        VarPlayerIntMapSetter.set(player, space.seededVarp, 0)
    }

    private fun isFull(player: Player, space: Space): Boolean = minutesSeeded(player, space) >= rules.fullMinutes

    private fun minutesSeeded(player: Player, space: Space): Int = nowMinutes() - player.vars[space.seededVarp]

    private fun nowMinutes(): Int = (clock.millis() / 60_000L).toInt()

    private class House(val tier: BirdhouseTypesRow, val stage: Int)

    internal class Space(row: BirdhouseSpacesRow) {
        val loc: ObjectServerType = row.loc
        val transmitVarp: VarpServerType = varp(row.transmitVarp)
        val seededVarp: VarpServerType = varp(row.seededVarp)
        val seedsVarp: VarpServerType = varp(row.seedsVarp)

        private fun varp(id: Int): VarpServerType = checkNotNull(ServerCacheManager.getVarp(id))
    }

    internal companion object {
        private const val HUNTER = "stat.hunter"
        private const val CRAFTING = "stat.crafting"
        private const val PARTLY_SEEDED = 1
        private const val SEEDED = 2
        const val RAW_BIRD_MEAT = "obj.spit_raw_bird_meat"
        const val FEATHER = "obj.feather"
        const val SEED_NEST = "obj.bird_nest_seeds_jan2019"
        const val EMPTY_NEST = "obj.bird_nest_empty"
        private const val STRUNG_RABBIT_FOOT = "obj.hunting_strung_rabbit_foot"
        private const val PICKUP_SEQ = "seq.human_pickupfloor"
        private const val MAKE_SYNTH = "synth.fletch"
        private const val PLACE_SYNTH = "synth.farming_fillplantpot"
        private const val SEEDED_MESSAGE = "Your birdhouse trap is now full of seed and will start to catch birds."
    }
}

internal val BirdhouseTypesRow.item: ItemServerType
    get() = recipe.output.first()

internal val BirdhouseTypesRow.logs: ItemServerType
    get() = recipe.input.first()
