package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import java.time.Clock
import kotlin.math.roundToInt
import org.rsmod.api.config.constants
import org.rsmod.api.enums.BirdhouseEnums.birdhouse_clue_nest_rates
import org.rsmod.api.enums.BirdhouseEnums.birdhouse_feather_counts
import org.rsmod.api.enums.BirdhouseEnums.birdhouse_nest_weights
import org.rsmod.api.enums.BirdhouseEnums.birdhouse_seed_weights
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpLocU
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
constructor(private val objRepo: ObjRepository, private val marketPrices: MarketPrices) : PluginScript() {
    private val clock: Clock = Clock.systemUTC()

    override fun ScriptContext.startup() {
        for (space in SPACES) {
            onOpLoc1(space.loc) { op1(space) }
            onOpLoc2(space.loc) { addSeeds(space, null) }
            onOpLoc3(space.loc) { op3(space) }
            onOpLoc4(space.loc) { reset(space) }
            onOpLocU(space.loc) { useOn(space, it.objType) }
        }
    }

    private suspend fun ProtectedAccess.op1(space: Space) {
        val state = state(player, space)
        if (state == 0) {
            val carried = carriedHouse()
            when {
                carried != null -> build(space, carried)
                !buildFromLogs(space) ->
                    mes("You do not have a birdhouse with the required hunter level to build here.")
            }
            return
        }
        if (state % 3 != 0) return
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
            1 -> checkSeeds(space)
            2 -> op3(space)
            3 -> reset(space)
        }
    }

    private fun ProtectedAccess.checkSeeds(space: Space) {
        if (isFull(player, space)) {
            mes("Your bird house trap is full of birds.")
            return
        }
        val left = (RULES.fullMinutes - minutesSeeded(player, space)).coerceIn(0, RULES.fullMinutes)
        mes("Your bird house trap still has about ${left * 100 / RULES.fullMinutes}% of its seed left.")
    }

    private suspend fun ProtectedAccess.useOn(space: Space, obj: ItemServerType) {
        val tier = TIERS.firstOrNull { it.item.id == obj.id }
        when {
            tier != null && state(player, space) == 0 -> build(space, tier)
            SEEDS.keys.any { it.id == obj.id } -> addSeeds(space, obj)
            else -> mes("Nothing interesting happens.")
        }
    }

    private fun ProtectedAccess.carriedHouse(): BirdhouseTypesRow? =
        TIERS.lastOrNull { it.item.internalName in inv && stat(HUNTER) >= it.hunterLevel }

    internal fun ProtectedAccess.build(space: Space, tier: BirdhouseTypesRow) {
        if (state(player, space) != 0) return
        if (stat(HUNTER) < tier.hunterLevel) {
            mes("You need a Hunter level of ${tier.hunterLevel} to place this bird house.")
            return
        }
        if (invDel(inv, tier.item.internalName).failure) return
        clear(player, space)
        setState(player, space, tier.tier * 3 + 1)
        anim(PICKUP_SEQ)
        soundSynth(PLACE_SYNTH)
    }

    internal suspend fun ProtectedAccess.addSeeds(space: Space, used: ItemServerType?) {
        val state = state(player, space)
        if (state == 0) {
            mes("There is no bird house here.")
            return
        }
        if (state % 3 == 0) {
            mes("The bird house is already full of seeds.")
            return
        }
        val seeds = seedsToAdd(space, used)
        if (seeds.isEmpty()) {
            mes("You need some seeds to put in the bird house.")
            return
        }
        if (seeds.keys.any { isValuable(it) }) {
            val title = "These seeds are valuable. Use them on the bird house?"
            if (!choice2("Yes, use them.", true, "No.", false, title)) return
            if (state(player, space) != state || seedsToAdd(space, used) != seeds) return
        }
        val taken =
            player
                .invTransaction(inv) {
                    val target = select(inv)
                    for ((seed, count) in seeds) delete(target, seed.id, count)
                }
                .success
        if (!taken) return
        val held = player.vars[space.seedsVarp] + seeds.entries.sumOf { (seed, count) -> SEEDS.getValue(seed) * count }
        VarPlayerIntMapSetter.set(player, space.seedsVarp, held.coerceAtMost(RULES.seedsNeeded))
        anim(PICKUP_SEQ)
        soundSynth(PLACE_SYNTH)
        val bare = (state - 1) / 3 * 3 + 1
        if (held < RULES.seedsNeeded) {
            setState(player, space, bare + 1)
            return
        }
        VarPlayerIntMapSetter.set(player, space.seededVarp, nowMinutes())
        setState(player, space, bare + 2)
        mes(SEEDED_MESSAGE, ChatType.Spam)
        mesbox(SEEDED_MESSAGE)
    }

    private fun ProtectedAccess.seedsToAdd(space: Space, used: ItemServerType?): Map<ItemServerType, Int> {
        var missing = RULES.seedsNeeded - player.vars[space.seedsVarp]
        val seeds = linkedMapOf<ItemServerType, Int>()
        for ((seed, weight) in SEEDS) {
            if (used != null && seed.id != used.id) continue
            val count = minOf(inv.count(seed.internalName), (missing + weight - 1) / weight)
            if (count <= 0) continue
            seeds[seed] = count
            missing -= count * weight
        }
        return seeds
    }

    private fun ProtectedAccess.isValuable(seed: ItemServerType): Boolean =
        vars["varbit.settings_birdhouse_seed_warning_enabled"] == 1 &&
            (marketPrices[seed] ?: seed.cost) > vars["varp.settings_birdhouse_seed_warning_value"]

    internal suspend fun ProtectedAccess.op3(space: Space) {
        val state = state(player, space)
        when {
            state == 0 -> return
            state % 3 != 0 -> dismantle(space)
            isFull(player, space) -> empty(space)
            else -> {
                val title = "Empty the bird house? It isn't full yet."
                if (choice2("Yes - lose the bird house, its seeds and birds.", true, "No.", false, title)) {
                    dismantle(space)
                }
            }
        }
    }

    internal fun ProtectedAccess.dismantle(space: Space) {
        if (state(player, space) == 0) return
        clear(player, space)
        invAddOrDrop(objRepo, CraftingConstants.CLOCKWORK)
        mes("You dismantle the bird house.")
    }

    internal fun ProtectedAccess.empty(space: Space): Boolean {
        val state = state(player, space)
        if (state == 0 || state % 3 != 0) return false
        if (!isFull(player, space)) {
            mes("The bird house isn't full of birds yet.")
            return false
        }
        val tier = TIERS[state / 3 - 1]
        val scrollBoxes = QuestRequirements.hasCompleted(player, "quest_xmarksthespot")
        val clues = clueNests(player, scrollBoxes)
        val nests =
            rollNests(tier, stat(HUNTER), STRUNG_RABBIT_FOOT in player.worn, clues.mapValues { it.value.second }) {
                random.of(it)
            }
        val feathers = FEATHERS[random.of(FEATHERS.size)]
        clear(player, space)
        anim(PICKUP_SEQ)
        soundSynth(PLACE_SYNTH)
        invAddOrDrop(objRepo, CraftingConstants.CLOCKWORK)
        dropOwned(RAW_BIRD_MEAT, RULES.birds)
        for (nest in nests) {
            val trail = clues[nest]?.first
            if (trail != null && scrollBoxes) {
                invAddOrDrop(objRepo, trail.boxObj.internalName)
                dropOwned(EMPTY_NEST, 1)
            } else {
                invAddOrDrop(objRepo, nest)
            }
        }
        invAddOrDrop(objRepo, FEATHER, feathers)
        statAdvance(HUNTER, tier.hunterXp.toDouble())
        mes(collectMessage(nests.size, feathers, tier.hunterXp), ChatType.Spam)
        return true
    }

    private fun ProtectedAccess.dropOwned(obj: String, count: Int) {
        objRepo.add(obj, player.coords, constants.lootdrop_duration, receiver = player, count = count)
    }

    private fun clueNests(player: Player, scrollBoxes: Boolean): Map<String, Pair<TrailTierRow, Int>> {
        val nests = linkedMapOf<String, Pair<TrailTierRow, Int>>()
        for (tier in TrailTiers.playableTiers()) {
            val nest = tier.nestObj ?: continue
            val rate = CLUE_RATES[nest.internalName] ?: continue
            if (!TrailTiers.canReceive(player, tier, scrollBoxes)) continue
            if (!scrollBoxes && TrailTiers.owns(player, nest)) continue
            nests[nest.internalName] = tier to clueRate(player, tier, rate)
        }
        return nests
    }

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
            delay(1)
            build(space, carried)
            return
        }
        if (TIERS.none { it.logs.internalName in inv }) {
            delay(1)
            mes("You need logs to make a birdhouse.")
            return
        }
        buildFromLogs(space)
    }

    internal suspend fun ProtectedAccess.buildFromLogs(space: Space): Boolean {
        val buildable =
            TIERS.filter {
                it.logs.internalName in inv &&
                    stat(CRAFTING) >= it.craftingLevel &&
                    stat(HUNTER) >= it.hunterLevel
            }
        if (buildable.isEmpty() || !canCraft()) return false
        val tier = if (buildable.size == 1) buildable.single() else chooseLogs(buildable) ?: return true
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
        if (made) statAdvance(CRAFTING, tier.craftingXp.toDouble())
        return made
    }

    private suspend fun ProtectedAccess.chooseLogs(tiers: List<BirdhouseTypesRow>): BirdhouseTypesRow? {
        val options = tiers.reversed()
        return options.getOrNull(menu("Select logs", hotkeys = true, choices = options.map { it.logs.name }))
    }

    internal fun state(player: Player, space: Space): Int = player.vars[space.transmitVarp]

    private fun setState(player: Player, space: Space, value: Int) {
        VarPlayerIntMapSetter.set(player, space.transmitVarp, value)
    }

    private fun clear(player: Player, space: Space) {
        setState(player, space, 0)
        VarPlayerIntMapSetter.set(player, space.seedsVarp, 0)
        VarPlayerIntMapSetter.set(player, space.seededVarp, 0)
    }

    private fun isFull(player: Player, space: Space): Boolean = minutesSeeded(player, space) >= RULES.fullMinutes

    private fun minutesSeeded(player: Player, space: Space): Int = nowMinutes() - player.vars[space.seededVarp]

    private fun nowMinutes(): Int = (clock.millis() / 60_000L).toInt()

    internal data class Space(
        val loc: String,
        val transmitVarp: String,
        val seededVarp: String,
        val seedsVarp: String,
    )

    internal companion object {
        private const val HUNTER = "stat.hunter"
        private const val CRAFTING = "stat.crafting"
        const val RAW_BIRD_MEAT = "obj.spit_raw_bird_meat"
        const val FEATHER = "obj.feather"
        const val SEED_NEST = "obj.bird_nest_seeds_jan2019"
        const val EMPTY_NEST = "obj.bird_nest_empty"
        private const val STRUNG_RABBIT_FOOT = "obj.hunting_strung_rabbit_foot"
        private const val PICKUP_SEQ = "seq.human_pickupfloor"
        private const val MAKE_SYNTH = "synth.fletch"
        private const val PLACE_SYNTH = "synth.farming_fillplantpot"
        private const val SEEDED_MESSAGE = "Your birdhouse trap is now full of seed and will start to catch birds."

        val SPACES =
            listOf(
                Space(
                    "loc.birdhouse_1",
                    "varp.birdhouse_transmit_a",
                    "varp.birdhouse_seeded_a",
                    "varp.birdhouse_seeds_a",
                ),
                Space(
                    "loc.birdhouse_2",
                    "varp.birdhouse_transmit_b",
                    "varp.birdhouse_seeded_b",
                    "varp.birdhouse_seeds_b",
                ),
                Space(
                    "loc.birdhouse_3",
                    "varp.birdhouse_transmit_c",
                    "varp.birdhouse_seeded_c",
                    "varp.birdhouse_seeds_c",
                ),
                Space(
                    "loc.birdhouse_4",
                    "varp.birdhouse_transmit_d",
                    "varp.birdhouse_seeded_d",
                    "varp.birdhouse_seeds_d",
                ),
            )

        private val RULES by lazy { HunterBirdHouseRow.getRow("dbrow.hunter_bird_house") }

        val TIERS: List<BirdhouseTypesRow> by lazy { BirdhouseTypesRow.all().sortedBy { it.tier } }

        private val SEEDS: Map<ItemServerType, Int> by lazy {
            birdhouse_seed_weights.filterValuesNotNull().backing.toList().sortedBy { it.second }.toMap()
        }

        private val FEATHERS: List<Int> by lazy { birdhouse_feather_counts.filterValuesNotNull().values.toList() }

        private val NESTS: Map<String, Int> by lazy {
            birdhouse_nest_weights.filterValuesNotNull().backing.mapKeys { it.key.internalName }
        }

        private val CLUE_RATES: Map<String, Int> by lazy {
            birdhouse_clue_nest_rates.filterValuesNotNull().backing.mapKeys { it.key.internalName }
        }

        private fun seedNestChance(level: Int): Int =
            (SkillingSuccessRate.successRate(RULES.seedNestLow, RULES.seedNestHigh, level.coerceIn(1, 99), 99) * 256)
                .roundToInt()

        fun nestChance(level: Int, high: Int): Int = high * (level.coerceAtLeast(50) - 1) / 98

        fun rollNests(
            tier: BirdhouseTypesRow,
            level: Int,
            strungRabbitFoot: Boolean,
            clueRates: Map<String, Int>,
            nextInt: (Int) -> Int,
        ): List<String> {
            val nests = mutableListOf<String>()
            if (nextInt(256) < seedNestChance(level)) nests += SEED_NEST
            val weights = if (strungRabbitFoot) NESTS + (EMPTY_NEST to RULES.rabbitFootEmptyNests) else NESTS
            var clueGiven = false
            repeat(RULES.nestRolls) {
                if (nextInt(1000) >= nestChance(level, tier.nestChance)) return@repeat
                val clues = if (clueGiven) emptyList() else clueRates.filterValues { nextInt(it) == 0 }.keys
                if (clues.isNotEmpty()) {
                    clueGiven = true
                    nests += clues
                } else {
                    nests += weightedNest(weights, nextInt(weights.values.sum()))
                }
            }
            return nests
        }

        private fun weightedNest(weights: Map<String, Int>, roll: Int): String {
            var bound = 0
            return weights.entries.first { (_, weight) ->
                    bound += weight
                    roll < bound
                }
                .key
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
    }
}
