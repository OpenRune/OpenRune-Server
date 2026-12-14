package org.rsmod.content.raids.cox.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.output.UpdateRun
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.cookingLvl
import org.rsmod.api.player.stat.herbloreLvl
import org.rsmod.api.player.stat.woodcuttingLvl
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpLocCategoryU
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The raid's gathering and supplies, from tsps `Resources`, `Herblore` and `Supplies`.
 *
 * Wiki: saplings give kindling by Woodcutting level, 0 to level / 12 a chop (0 counts as 1), at
 * most 8, for 30-81.5 XP by the amount, and none with 28 held; gourds from the gourd tree, filled
 * at a geyser; golpar, buchu and noxifer clean at 47, 52 and 60 Herblore; each potion is herb,
 * secondary and water gourd, an overload noxifer with an elder, twisted and kodai of one
 * strength, made at the best strength the level allows; raid fish and bats cook at 1-90 for 10-28
 * XP and never burn. rsprox captures: kindling every 5 ticks of chopping, the sapling falling
 * (Mod Ash: 1 in max(3, 2 x raiders), five times rarer by the Ice Demon) and growing back after
 * 54-64 ticks; tools taken with a pickup anim and the item the next tick.
 */
class CoxSuppliesScript @Inject constructor(private val raids: CoxRaids) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(SAPLING) { if (inRaid()) chop(it.loc) }
        onOpLoc1(GOURD_TREE) { if (inRaid()) pickGourds(lots = false) }
        onOpLoc2(GOURD_TREE) { if (inRaid()) pickGourds(lots = true) }
        onOpLoc1(GEYSER) { if (inRaid()) fillGourds() }
        onOpLocU(GEYSER, EMPTY_GOURD) { if (inRaid()) fillGourds() }
        onOpHeld4(WATER_GOURD) { invReplace(player.inv, it.slot, 1, obj(EMPTY_GOURD)); soundSynth("synth.liquid") }
        onOpLoc1(ENERGY_WELL) { if (inRaid()) touchWell() }
        onOpLoc1(WEEDS) { if (inRaid()) rake() }
        onOpLoc1(OLD_TOOLS) { if (inRaid()) takeTools() }
        onOpLoc2(OLD_TOOLS) { if (inRaid()) takeTool(RAKE) }
        onOpLoc3(OLD_TOOLS) { if (inRaid()) takeTool(SPADE) }
        onOpLoc4(OLD_TOOLS) { if (inRaid()) takeTool(DIBBER) }
        for ((loc, obj) in LYING_TOOLS) onOpLoc1(loc) { if (inRaid()) pickUp(obj, one = obj in ONE_ONLY) }

        onOpLoc1(FISHING_SPOT) { resources(it.loc)?.fish(this, it.loc.coords) }
        onOpLocU(FISHING_SPOT, ResourcesRoom.BAIT) { resources(it.loc)?.fish(this, it.loc.coords) }
        for (bat in ResourcesRoom.BATS) onOpNpc1(bat.npc) { (raids.roomOfNpc(it.npc) as? ResourcesRoom)?.catchBat(this, it.npc) }
        for (patch in ResourcesRoom.PATCH_LOCS) {
            onOpLoc1(patch) { resources(it.loc)?.pick(this, it.loc.coords) }
            onOpLoc2(patch) { resources(it.loc)?.inspect(this, it.loc.coords) }
            onOpLoc3(patch) { resources(it.loc)?.clear(this, it.loc.coords) }
            onOpLocU(patch, ResourcesRoom.SPADE) { resources(it.loc)?.clear(this, it.loc.coords) }
            for (herb in ResourcesRoom.HERBS) onOpLocU(patch, herb.seed) { resources(it.loc)?.plant(this, it.loc, herb.seed) }
        }

        for (food in FOODS) onOpLocCategoryU(COOKING_FIRE, food.raw) { if (inRaid()) cook(food) }
        for (herb in CLEAN_HERBS) onOpHeld1(herb.grimy) { clean(herb, it.slot) }
        val pairs = HashSet<Set<String>>()
        for (recipe in RECIPES) {
            val inputs = recipe.inputs.distinct()
            for (i in inputs.indices) {
                for (j in i + 1 until inputs.size) {
                    if (pairs.add(setOf(inputs[i], inputs[j]))) onOpHeldU(inputs[i], inputs[j]) { if (inRaid()) mix() }
                }
            }
        }
    }

    private fun ProtectedAccess.inRaid(): Boolean = raids.inside(player) != null

    private fun ProtectedAccess.resources(loc: BoundLocInfo): ResourcesRoom? {
        val raid = raids.inside(player) ?: return null
        return raids.roomAt(raid, loc.coords) as? ResourcesRoom
    }

    private fun ProtectedAccess.bestAxe(): String? {
        val held = listOfNotNull(player.righthand) + player.inv.filterNotNull { true }
        return held.map { getInvObj(it) }
            .filter { it.isContentType(AXE_CONTENT) && player.woodcuttingLvl >= it.param(params.levelrequire) }
            .maxByOrNull { it.param(params.levelrequire) }
            ?.let { RSCM.getReverseMapping(RSCMType.SEQ, it.param(params.skill_anim).id) }
    }

    private suspend fun ProtectedAccess.chop(sapling: BoundLocInfo) {
        val raid = raids.inside(player) ?: return
        val anim = bestAxe()
        if (anim == null) {
            mes("You do not have an axe which you have the woodcutting level to use.")
            return
        }
        if (player.inv.isFull() && player.inv.count(KINDLING) <= 0) {
            mes("Not enough space in your inventory.")
            return
        }
        mes("You swing your axe...")
        var ticks = 0
        while (true) {
            if (deps().locRepo.findExact(sapling.coords, sapling.shape)?.id != sapling.id) return
            if (ticks % 4 == 0) anim(anim)
            delay(1)
            if (++ticks % KINDLING_TICKS != 0) continue
            val have = player.inv.count(KINDLING)
            if (have >= KINDLING_CAP) {
                mes("You already have the maximum amount of kindlings.")
                return
            }
            val amount = minOf(KINDLING_CAP - have, maxOf(1, random.of(0, minOf(MAX_YIELD, player.woodcuttingLvl / 12))))
            if (invAdd(player.inv, KINDLING, amount).failure) return
            statAdvance("stat.woodcutting", KINDLING_XP[amount - 1])
            soundSynth("synth.tree_creak_1")
            val iceDemon = raids.roomAt(raid, sapling.coords) is IceDemonRoom
            val odds = maxOf(3, 2 * raid.scale) * if (iceDemon) 5 else 1
            if (random.of(0, odds - 1) == 0) {
                fell(sapling)
                return
            }
        }
    }

    private fun ProtectedAccess.deps() = raids.deps

    private fun fell(sapling: BoundLocInfo) {
        val repo = raids.deps.locRepo
        val live = repo.findExact(sapling.coords, sapling.shape) ?: return
        repo.change(live, ServerCacheManager.getObject(STUMP.asRSCM(RSCMType.LOC))!!, raids.deps.random.of(REGROW_MIN, REGROW_MAX))
        raids.deps.worldRepo.soundArea(sapling.coords, "synth.tree_fall", radius = 4)
    }

    private suspend fun ProtectedAccess.pickGourds(lots: Boolean) {
        if (player.inv.isFull()) {
            mes("You need some more free inventory space to pick the gourd tree.")
            return
        }
        while (!player.inv.isFull()) {
            anim("seq.picking_high")
            delay(2)
            val free = player.inv.freeSpace()
            if (free <= 0) return
            if (invAdd(player.inv, EMPTY_GOURD, if (lots) free else 1).failure) return
            mes(if (lots) "You pick some gourd fruit from the tree, tearing the tops off in the process." else "You pick a gourd fruit from the tree, tearing the top off in the process.")
            soundSynth("synth.farming_pick")
            if (lots) return
        }
    }

    private fun ProtectedAccess.fillGourds() {
        val count = player.inv.count(EMPTY_GOURD)
        if (count <= 0) {
            mes("You need an empty gourd vial to fill from the geyser.")
            return
        }
        repeat(count) { invReplace(player.inv, EMPTY_GOURD, 1, WATER_GOURD) }
        anim("seq.human_pickuptable")
        mes(if (count > 1) "You fill the gourd vials from the geyser." else "You fill the gourd vial from the geyser.")
    }

    private fun ProtectedAccess.touchWell() {
        anim("seq.human_pickuptable")
        if (player.runEnergy >= constants.run_max_energy) {
            mes("The pool has no effect on you.")
            return
        }
        soundSynth("synth.zap")
        player.runEnergy = constants.run_max_energy
        UpdateRun.energy(player, player.runEnergy)
        mes("You feel replenished.")
    }

    private suspend fun ProtectedAccess.rake() {
        if (player.inv.count(RAKE) <= 0) {
            mes("You need a rake to do that.")
            return
        }
        fun noRoom() = player.inv.isFull() && SEEDS.any { player.inv.count(it) <= 0 }
        if (noRoom()) {
            mes("You need some free inventory space to do this.")
            return
        }
        anim("seq.farming_raking")
        soundSynth("synth.farming_raking")
        delay(RAKE_FIRST)
        while (true) {
            if (noRoom()) {
                mes("You need some free inventory space to do this.")
                return
            }
            if (invAdd(player.inv, SEEDS[random.of(0, SEEDS.size - 1)], random.of(1, 3)).failure) return
            anim("seq.farming_raking")
            soundSynth("synth.farming_raking")
            delay(RAKE_TICKS)
        }
    }

    private suspend fun ProtectedAccess.takeTools() {
        if (player.inv.isFull()) {
            mes("You need some free inventory space to take the tools.")
            return
        }
        if (listOf(RAKE, SPADE, DIBBER).all { player.inv.count(it) > 0 }) {
            mes("You have nothing more to take from here.")
            return
        }
        val pick = choice4("Rake.", RAKE, "Spade.", SPADE, "Seed dibber.", DIBBER, "Take all.", "all", title = "Select a Tool")
        if (pick == "all") listOf(RAKE, SPADE, DIBBER).forEach { takeTool(it, quiet = true) } else takeTool(pick)
    }

    private fun ProtectedAccess.takeTool(obj: String, quiet: Boolean = false) {
        if (player.inv.count(obj) > 0) {
            if (!quiet) mes("You already have a ${obj(obj).name.lowercase()}.")
            return
        }
        if (player.inv.isFull()) {
            mes("You need some free inventory space to take the tools.")
            return
        }
        invAdd(player.inv, obj, 1)
    }

    private suspend fun ProtectedAccess.pickUp(obj: String, one: Boolean) {
        val name = obj(obj).name.lowercase()
        if (player.inv.isFull()) {
            mes("You need some free inventory space to take a $name.")
            return
        }
        if (one && player.inv.count(obj) > 0) {
            mes("You already have one of those.")
            return
        }
        anim("seq.human_pickupfloor")
        delay(1)
        soundSynth("synth.pick2")
        invAdd(player.inv, obj, 1)
    }

    private suspend fun ProtectedAccess.cook(food: Food) {
        if (player.cookingLvl < food.level) {
            mes("You need a Cooking level of ${food.level} to cook this.")
            return
        }
        while (player.inv.count(food.raw) > 0) {
            anim("seq.human_firecooking")
            delay(COOK_TICKS)
            if (invDel(player.inv, food.raw, 1).failure) return
            invAdd(player.inv, food.cooked, 1)
            statAdvance("stat.cooking", food.xp)
            spam("You successfully cook the ${obj(food.cooked).name.lowercase()}.")
        }
    }

    private fun ProtectedAccess.clean(herb: CleanHerb, slot: Int) {
        if (player.herbloreLvl < herb.level) {
            mes("You need a Herblore level of at least ${herb.level} to clean a ${herb.name}.")
            return
        }
        if (invReplace(player.inv, slot, 1, obj(herb.clean)).failure) return
        soundSynth(CLEAN_SOUNDS[random.of(0, CLEAN_SOUNDS.size - 1)])
        statAdvance("stat.herblore", herb.xp)
        spam("You clean the ${obj(herb.clean).name}.")
    }

    private fun ProtectedAccess.mixable(): List<Pair<Recipe, Int>> {
        val level = player.herbloreLvl
        val out = mutableListOf<Pair<Recipe, Int>>()
        for (recipe in RECIPES) {
            if (recipe.overload) continue
            val tier = recipe.levels.indexOfLast { level >= it }
            if (tier >= 0 && recipe.inputs.all { player.inv.count(it) > 0 }) out += recipe to tier
        }
        val cap = OVERLOAD.levels.indexOfLast { level >= it }
        if (cap >= 0 && player.inv.count(NOXIFER) > 0) {
            for (set in 2 downTo 0) {
                if (OVERLOAD_INPUTS[set].all { player.inv.count(it) > 0 }) {
                    out += OVERLOAD.copy(inputs = listOf(NOXIFER) + OVERLOAD_INPUTS[set]) to minOf(set, cap)
                    break
                }
            }
        }
        return out
    }

    private suspend fun ProtectedAccess.mix() {
        val options = mixable()
        if (options.isEmpty()) {
            mes("Nothing interesting happens.")
            return
        }
        val pick =
            when (options.size) {
                1 -> options[0]
                2 -> choice2(label(options[0]), options[0], label(options[1]), options[1])
                3 -> choice3(label(options[0]), options[0], label(options[1]), options[1], label(options[2]), options[2])
                else -> choice4(label(options[0]), options[0], label(options[1]), options[1], label(options[2]), options[2], label(options[3]), options[3])
            }
        while (true) {
            val (recipe, tier) = mixable().firstOrNull { it.first.name == pick.first.name } ?: return
            for (input in recipe.inputs) if (invDel(player.inv, input, 1).failure) return
            invAdd(player.inv, recipe.outputs[tier], 1)
            anim("seq.human_herbing_vial")
            soundSynth("synth.grind")
            statAdvance("stat.herblore", recipe.xp[tier])
            val others = recipe.inputs.drop(1).filter { it != WATER_GOURD }.map { obj(it).name.lowercase() }
            val joined = if (others.size > 1) others.dropLast(1).joinToString(", ") + " and " + others.last() else others.first()
            mes("You mix your ${recipe.herbName} together with your $joined into a potion perfectly!")
            delay(MIX_TICKS)
        }
    }

    private fun label(option: Pair<Recipe, Int>): String = obj(option.first.outputs[option.second]).name

    private fun obj(name: String) = checkNotNull(ServerCacheManager.getItem(name.asRSCM(RSCMType.OBJ)))

    class Food(val raw: String, val cooked: String, val level: Int, val xp: Double)

    class CleanHerb(val name: String, val grimy: String, val clean: String, val level: Int, val xp: Double)

    data class Recipe(
        val name: String,
        val herbName: String,
        val inputs: List<String>,
        val outputs: List<String>,
        val levels: List<Int>,
        val xp: List<Double>,
        val overload: Boolean = false,
    )

    private companion object {
        const val SAPLING = "loc.raids_woodsource_roots"
        const val STUMP = "loc.raids_woodsource_roots_depleted"
        const val GOURD_TREE = "loc.raids_gourd_tree"
        const val GEYSER = "loc.raids_geyser"
        const val ENERGY_WELL = "loc.raids_energy_pool"
        const val WEEDS = "loc.raids_weeds"
        const val OLD_TOOLS = "loc.raids_farming_tools"
        const val FISHING_SPOT = "loc.raids_floor_water_edge1_fishing"
        const val COOKING_FIRE = "category.cooking_fire"
        const val AXE_CONTENT = "content.woodcutting_axe"
        const val KINDLING = "obj.raids_wood"
        const val EMPTY_GOURD = "obj.raids_vial_empty"
        const val WATER_GOURD = "obj.raids_vial_water"
        const val RAKE = "obj.rake"
        const val SPADE = ResourcesRoom.SPADE
        const val DIBBER = ResourcesRoom.DIBBER
        const val NOXIFER = "obj.raids_noxifer"
        const val KINDLING_CAP = 28
        const val KINDLING_TICKS = 5
        const val MAX_YIELD = 8
        const val REGROW_MIN = 54
        const val REGROW_MAX = 64
        const val RAKE_FIRST = 4
        const val RAKE_TICKS = 3
        const val COOK_TICKS = 4
        const val MIX_TICKS = 2

        val KINDLING_XP = listOf(30.0, 45.0, 55.0, 62.5, 68.5, 73.5, 77.7, 81.5)
        val SEEDS = ResourcesRoom.HERBS.map { it.seed }
        val LYING_TOOLS =
            listOf(
                "loc.raids_lasercrabs_hammer" to "obj.hammer",
                "loc.raids_icedemon_tinderbox" to "obj.tinderbox",
                "loc.raids_icedemon_axe" to "obj.bronze_axe",
                "loc.raids_stoneguardians_pickaxe" to "obj.iron_pickaxe",
            )
        val ONE_ONLY = setOf("obj.bronze_axe", "obj.iron_pickaxe")
        val CLEAN_SOUNDS = listOf("synth.herblore_clean_herb_1", "synth.herblore_clean_herb_2", "synth.herblore_clean_herb_3", "synth.herblore_clean_herb_4")

        val FOODS =
            listOf(
                Food("obj.raids_fish0_raw", "obj.raids_fish0_cooked", 1, 10.0),
                Food("obj.raids_fish1_raw", "obj.raids_fish1_cooked", 15, 13.0),
                Food("obj.raids_fish2_raw", "obj.raids_fish2_cooked", 30, 16.0),
                Food("obj.raids_fish3_raw", "obj.raids_fish3_cooked", 45, 19.0),
                Food("obj.raids_fish4_raw", "obj.raids_fish4_cooked", 60, 22.0),
                Food("obj.raids_fish5_raw", "obj.raids_fish5_cooked", 75, 25.0),
                Food("obj.raids_fish6_raw", "obj.raids_fish6_cooked", 90, 28.0),
                Food("obj.raids_bat0_raw", "obj.raids_bat0_cooked", 1, 10.0),
                Food("obj.raids_bat1_raw", "obj.raids_bat1_cooked", 15, 13.0),
                Food("obj.raids_bat2_raw", "obj.raids_bat2_cooked", 30, 16.0),
                Food("obj.raids_bat3_raw", "obj.raids_bat3_cooked", 45, 19.0),
                Food("obj.raids_bat4_raw", "obj.raids_bat4_cooked", 60, 22.0),
                Food("obj.raids_bat5_raw", "obj.raids_bat5_cooked", 75, 25.0),
                Food("obj.raids_bat6_raw", "obj.raids_bat6_cooked", 90, 28.0),
            )

        val CLEAN_HERBS =
            listOf(
                CleanHerb("golpar", "obj.raids_grimy_golpar", "obj.raids_golpar", 47, 1.0),
                CleanHerb("buchu leaf", "obj.raids_grimy_buchuleaf", "obj.raids_buchuleaf", 52, 2.0),
                CleanHerb("noxifer", "obj.raids_grimy_noxifer", "obj.raids_noxifer", 60, 3.0),
            )

        private val GOLPAR_LEVELS = listOf(47, 59, 70)
        private val GOLPAR_XP = listOf(6.5, 10.0, 13.0)
        private val BUCHU_LEVELS = listOf(52, 65, 78)
        private val BUCHU_XP = listOf(13.5, 20.0, 26.5)
        private const val GOLPAR = "obj.raids_golpar"
        private const val BUCHU = "obj.raids_buchuleaf"
        private const val STINKHORN = "obj.raids_stinkhorn_mushroom"
        private const val CICELY = "obj.raids_cicely"
        private const val JUICE = "obj.raids_endarkened_juice"

        private val ELDER = listOf("obj.raids_vial_elder_weak_4", "obj.raids_vial_elder_4", "obj.raids_vial_elder_strong_4")
        private val TWISTED = listOf("obj.raids_vial_twisted_weak_4", "obj.raids_vial_twisted_4", "obj.raids_vial_twisted_strong_4")
        private val KODAI = listOf("obj.raids_vial_kodai_weak_4", "obj.raids_vial_kodai_4", "obj.raids_vial_kodai_strong_4")

        val OVERLOAD =
            Recipe(
                "overload", "noxifer", emptyList(),
                listOf("obj.raids_vial_overload_weak_4", "obj.raids_vial_overload_4", "obj.raids_vial_overload_strong_4"),
                listOf(60, 75, 90), listOf(33.5, 50.0, 66.5), overload = true,
            )
        val OVERLOAD_INPUTS = (0..2).map { listOf(ELDER[it], TWISTED[it], KODAI[it]) }

        val RECIPES =
            listOf(
                Recipe("elder", "golpar", listOf(GOLPAR, STINKHORN, WATER_GOURD), ELDER, GOLPAR_LEVELS, GOLPAR_XP),
                Recipe("twisted", "golpar", listOf(GOLPAR, CICELY, WATER_GOURD), TWISTED, GOLPAR_LEVELS, GOLPAR_XP),
                Recipe("kodai", "golpar", listOf(GOLPAR, JUICE, WATER_GOURD), KODAI, GOLPAR_LEVELS, GOLPAR_XP),
                Recipe(
                    "revitalisation", "buchu leaf", listOf(BUCHU, STINKHORN, WATER_GOURD),
                    listOf("obj.raids_vial_revitalisation_weak_4", "obj.raids_vial_revitalisation_4", "obj.raids_vial_revitalisation_strong_4"),
                    BUCHU_LEVELS, BUCHU_XP,
                ),
                Recipe(
                    "prayer enhance", "buchu leaf", listOf(BUCHU, CICELY, WATER_GOURD),
                    listOf("obj.raids_vial_prayer_weak_4", "obj.raids_vial_prayer_4", "obj.raids_vial_prayer_strong_4"),
                    BUCHU_LEVELS, BUCHU_XP,
                ),
                Recipe(
                    "xeric's aid", "buchu leaf", listOf(BUCHU, JUICE, WATER_GOURD),
                    listOf("obj.raids_vial_xericaid_weak_4", "obj.raids_vial_xericaid_4", "obj.raids_vial_xericaid_strong_4"),
                    BUCHU_LEVELS, BUCHU_XP,
                ),
                Recipe(
                    "antipoison", "noxifer", listOf(NOXIFER, CICELY, WATER_GOURD),
                    listOf("obj.raids_vial_antipoison_weak_4", "obj.raids_vial_antipoison_4", "obj.raids_vial_antipoison_strong_4"),
                    listOf(60, 75, 90), listOf(13.5, 20.0, 26.5),
                ),
                OVERLOAD.copy(inputs = listOf(NOXIFER) + OVERLOAD_INPUTS.flatten()),
            )
    }
}
