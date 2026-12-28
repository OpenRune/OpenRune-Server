package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import kotlin.math.max
import kotlin.random.Random
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.mechanics.toxins.impl.PlayerDisease
import org.rsmod.api.mechanics.toxins.impl.PlayerPoison
import org.rsmod.api.mechanics.toxins.impl.PlayerVenom
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.PotionEffectRow
import org.rsmod.content.drops.clueScrollTransformObj
import org.rsmod.content.other.consumables.potion.PotionEffectService
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.SailingQuests
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.charting.ChartingSpot
import org.rsmod.content.skills.sailing.charting.DrinkCrates
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * transcript and its drinks' pages:
 * - A sealed crate floats at each drink task's spot and is pried open from the deck within 12
 *   tiles. Before Prying Times is done Steve Beanie is named; then a crowbar is needed, then the
 *   drink's Sailing level; a bottle already sampled stays in the crate unless it can be sampled
 *   again, and so does one with no room for it or one already held.
 * - Drinking one, anywhere aboard a boat, warns first until told not to ask again; then the
 *   drinking, the drink's lines, its charting (75 XP, once) and its effect. Effects that need
 *   deck creatures, teleports with the boat or cutscenes come with their own stage; until then
 *   those drinks give their lines and charting only.
 */
class DrinkCrateScript
@Inject
constructor(
    private val boats: SailingBoats,
    private val locRepo: LocRepository,
    private val objRepo: ObjRepository,
    private val collision: CollisionFlagMap,
    private val potions: PotionEffectService,
) : PluginScript() {
    private val pendingCrates = ArrayList<CoordGrid>()

    override fun ScriptContext.startup() {
        onOpLoc1(DrinkCrates.LOC) { pryOpen(it.loc) }
        for (spot in DrinkCrates.spots) {
            val obj = DrinkCrates.objId(spot) ?: continue
            val type = ServerCacheManager.getItem(obj) ?: continue
            onOpHeld1(type) { drink(spot) }
        }
        onPlayerQueueWithArgs<DrinkStep>(QUEUE) { step(it.args) }
        onPlayerLogin { player.markPryingTimesStout() }

        for (spot in DrinkCrates.spots) {
            // Prying Times keeps its own crate on the grog's tile.
            val at = spot.data.location ?: continue
            if (spot.key != DrinkCrates.PRYING_TIMES) {
                pendingCrates += at
            }
        }
        onEvent<GameLifecycle.StartCycle> { placeCrates() }
    }

    private fun placeCrates() {
        if (pendingCrates.isEmpty()) {
            return
        }
        val ready = pendingCrates.filter { collision.isZoneAllocated(it.x, it.z, it.level) }
        for (at in ready) {
            locRepo.add(at, DrinkCrates.LOC, Int.MAX_VALUE, LocAngle.West, LocShape.CentrepieceStraight)
        }
        pendingCrates.removeAll(ready.toSet())
    }

    /**
     * Prying Times charts its stout when drunk during the quest. Quests here come complete, so a
     * player who has it done but the task not charted gets the chart (its XP was the quest's).
     */
    private fun org.rsmod.game.entity.Player.markPryingTimesStout() {
        val spot = Charting.spot(DrinkCrates.PRYING_TIMES) ?: return
        if (SailingQuests.completed(this, PRYING_TIMES_QUEST) && !Charting.isCharted(this, spot)) {
            Charting.mark(this, spot)
        }
    }

    /* Prying open */

    private suspend fun ProtectedAccess.pryOpen(loc: BoundLocInfo) {
        val spot = DrinkCrates.at(loc.coords.x, loc.coords.z) ?: return
        val boat = boats.boatAboard(player)
        if (boat != null && !withinReach(boat.entity.deckToRoot(player.coords), loc.coords)) {
            mes(CANT_REACH)
            return
        }
        if (SailingScript.leaveHelm(player, boat)) {
            delay(1)
        }
        if (!SailingQuests.completed(player, PRYING_TIMES_QUEST)) {
            mesbox(if (player.vars[PRYING_TIMES_STAGE] == 0) SEE_STEVE else FINISH_STEVE)
            return
        }
        if (inv.count(DrinkCrates.CROWBAR) == 0) {
            mesbox(NO_CROWBAR)
            return
        }
        val obj = DrinkCrates.obj(spot)
        val name = drinkName(spot)
        val level = DrinkCrates.level(spot)
        if (stat(Charting.SAILING) < level) {
            objbox(
                obj,
                "The crate contains a bottle of $name, but you doubt your ability to stomach it. You need a " +
                    "Sailing level of $level to do so.",
            )
            return
        }
        if (!DrinkCrates.isRepeatable(spot) && Charting.isCharted(player, spot)) {
            objbox(obj, "The crate contains a bottle of $name, but you don't take it as you've already sampled it before.")
            return
        }
        // A full inventory refuses even when a bottle is already held.
        if (inv.freeSpace() == 0) {
            objbox(obj, "The crate contains a bottle of $name, but you don't have enough room to take it.")
            return
        }
        if (inv.count(obj) > 0) {
            objbox(obj, "The crate contains a bottle of $name, but you don't take it as you already have one.")
            return
        }
        soundSynth(SOUND_PRY)
        invAdd(inv, obj, 1)
        objbox(obj, "You pry open the crate and take a bottle of $name to sample.")
    }

    private fun withinReach(from: CoordGrid, to: CoordGrid): Boolean =
        from.level == to.level && max(kotlin.math.abs(from.x - to.x), kotlin.math.abs(from.z - to.z)) <= DECK_REACH

    private fun drinkName(spot: ChartingSpot): String =
        DrinkCrates.name(spot) { DrinkCrates.objId(spot)?.let { ServerCacheManager.getItem(it)?.name } }

    /* Drinking */

    private suspend fun ProtectedAccess.drink(spot: ChartingSpot) {
        val obj = DrinkCrates.obj(spot)
        val boat = boats.boatAboard(player)
        if (boat == null) {
            mes(NOT_ABOARD)
            return
        }
        if (SailingScript.leaveHelm(player, boat)) {
            delay(1)
        }
        if (player.vars[NO_WARNING] == 0) {
            mesbox(WARNING)
            val pick = choice3("Yes.", 1, "Yes, and don't ask again.", 2, "No.", 0, title = CHOICE)
            ifClose()
            if (pick == 0) {
                return
            }
            if (pick == 2) {
                player.setVarbit(NO_WARNING, 1)
            }
        }
        if (inv.count(obj) == 0 || boats.boatAboard(player) == null) {
            return
        }
        invDel(inv, obj, 1)
        anim(SEQ_DRINK)
        spotanim(SPOTANIM_DRINK, height = SPOTANIM_HEIGHT)
        soundSynth(SOUND_DRINK)
        val lines = listOf("You drink the bottle of ${drinkName(spot)}.") +
            (spot.data.drink?.lines ?: emptyList()).filter { it !in ENGINE_LINES }
        with(Charting) { chart(spot, lines) }
        effect(spot)
    }

    /** The drink's own effect, as the Wiki's drink pages give it. */
    private fun ProtectedAccess.effect(spot: ChartingSpot) {
        val maxHp = statBase(HITPOINTS)
        when (spot.key.removePrefix("drink_crate_")) {
            "prying_times" -> COMBAT.forEach { statDrain(it, 2, 0) }
            "sorodamin_bru" -> {
                statDrain(DEFENCE, 2, 20)
                COMBAT.forEach { statDrain(it, 2, 10) }
                hit(5)
            }
            "smuggled_rum" -> {
                statBoost(STRENGTH, Random.nextInt(1, 6), 0)
                statDrain(ATTACK, Random.nextInt(1, 6), 0)
            }
            "marrow_wine" -> {
                statBoost(FARMING, 5, 0)
                statDrain(AGILITY, 0, 26)
            }
            "slug_balm" -> {
                statDrain(STRENGTH, 0, 20)
                statDrain(MAGIC, 0, 20)
            }
            "ogre_prayer" -> {
                hit(maxHp / 2)
                potion("dbrow.effect_prayer_restore")
            }
            "myths_mixer" -> hit(maxHp * 25 / 100)
            "creators_cocktail" -> if (worn.count(SOUL_CAPE_BLUE) == 0) hit(maxHp / 3)
            "destructors_cocktail" -> if (worn.count(SOUL_CAPE_RED) == 0) hit(maxHp * 33 / 100)
            "dognose_draught" -> {
                val amount = Random.nextInt(1, 4)
                statBoost(COOKING, amount, 0)
                statDrain(FARMING, amount, 0)
            }
            "headless_unicornman" -> repeat(inv.freeSpace()) { invAdd(inv, ENSOULED_HEADS.random(), 1) }
            "life_water" -> {
                statHeal(HITPOINTS, 0, 100)
                statHeal(PRAYER, 0, 50)
                PlayerDisease.clear(player)
                potion("dbrow.effect_superantipoison")
            }
            "roberts_port" -> queue(QUEUE, ROBERTS_TICKS, DrinkStep(spot.key, 0))
            "kharazi_cooler" -> player.runEnergy = 0
            "point_punch" -> queue(QUEUE, 1, DrinkStep(spot.key, 0))
            "ooglug" -> potion("dbrow.effect_stamina")
            "black_lobster" -> {
                statSub(COOKING, stat(COOKING), 0)
                statSub(FISHING, stat(FISHING), 0)
                if (inv.freeSpace() > 0) {
                    invAdd(inv, BLACK_LOBSTER, 1)
                }
            }
            "crystal_vodka" -> hit(maxHp * 20 / 100)
            "crystal_water" -> {
                PlayerDisease.clear(player)
                potion("dbrow.effect_superantipoison")
            }
            "dwarvern_wizard" -> {
                statBoost(MAGIC, 4, 0)
                statBoost(MINING, 2, 0)
                statBoost(SMITHING, 2, 0)
                listOf(ATTACK, STRENGTH, DEFENCE).forEach { statSub(it, stat(it), 0) }
            }
            "goldless_ale" -> {
                val coins = minOf(GOLDLESS_COINS, inv.count(COINS))
                if (coins > 0) {
                    invDel(inv, COINS, coins)
                }
            }
            "drunk_impling" -> if (inv.freeSpace() > 0) invAdd(inv, IMPLING_JARS.random(), 1)
            "light_dark" -> hit(5)
            "mystery_fruit", "mystery_cider" -> mes(MYSTERY_FRUIT)
            "congratulation_wine" -> spotanim(FIREWORKS)
            "spinners_gasp" -> PlayerPoison.tryPoison(player, severity = SPINNERS_POISON)
            "zogres_kiss" -> {
                PlayerPoison.tryPoison(player, severity = SPINNERS_POISON)
                PlayerDisease.tryDisease(player, ZOGRE_DISEASE)
            }
            "zul_rye" -> PlayerVenom.tryVenom(player)
            "underground_milk" -> hit(maxHp * 66 / 100)
            "weiss_meltwater" -> hit(maxHp * 33 / 100)
            "suqah_cola" -> {
                statHeal(HITPOINTS, 0, 100)
                ALL_STATS.forEach { statBoost(it, 1, 0) }
            }
            "comp_kvass" -> mediumClue()
            "soul_bottle" -> soul("drink_crate_soul_juice", maxHp)
            "soul_juice" -> soul("drink_crate_soul_bottle", maxHp)
            "fishtongue_tonic" -> queue(QUEUE, 1, DrinkStep(spot.key, 0))
            "toad_cider" -> queue(QUEUE, 1, DrinkStep(spot.key, 0))
        }
    }

    /**
     * One of Robert's Port's five pangs of hunger: a kebab ends them, a cooked fish takes one and
     * otherwise it costs a tenth of the player's hitpoints. Going ashore ends them too. Returns how
     * many pangs there are in all.
     */
    private fun ProtectedAccess.hungerPang(): Int {
        if (player.worldEntity == null) {
            return 0
        }
        if (inv.count(KEBAB) > 0) {
            invDel(inv, KEBAB, 1)
            mes("You eat a kebab.")
            mes("The kebab entirely sates your desperate hunger.")
            return 0
        }
        val fish = inv.indices.firstOrNull { slot -> inv[slot]?.let { getInvObj(it).isCategoryType(COOKED_FISH) } == true }
        if (fish != null) {
            invDel(inv, getInvObj(checkNotNull(inv[fish])).internalName, 1, slot = fish)
            anim(SEQ_EAT)
            player.afterInventoryUpdates { soundSynth(SOUND_EAT) }
            mes("You eat a fish.")
            mes("It reduces your desperate hunger a bit.")
            return ROBERTS_HITS
        }
        hit(max(1, statBase(HITPOINTS) / 10))
        mes("Your stomach rebels at the lack of food. A nice fish would be welcome.")
        return ROBERTS_HITS
    }

    /** The soul pair: the second of the two drunk hits for nine tenths of the player's hitpoints. */
    private fun ProtectedAccess.soul(other: String, maxHp: Int) {
        val partner = Charting.spot(other) ?: return
        if (Charting.isCharted(player, partner)) {
            hit(maxHp * 90 / 100)
        }
    }

    private fun ProtectedAccess.mediumClue() {
        val reward = player.clueScrollTransformObj(MEDIUM_CLUE)
        if (reward == null || inv.freeSpace() == 0) {
            mes("You have a sneaking suspicion that you would have received a medium scroll box.")
            return
        }
        invAdd(inv, reward, 1)
    }

    private fun ProtectedAccess.potion(row: String) {
        val effect = runCatching { PotionEffectRow.getRow(row) }.getOrNull() ?: return
        potions.apply(this, effect)
    }

    private fun ProtectedAccess.hit(damage: Int) {
        if (damage > 0) {
            player.queueHit(1, HitType.Typeless, damage, NoopPlayerHitModifier)
        }
    }

    /* Effects over time */

    private fun ProtectedAccess.step(step: DrinkStep) {
        val next =
            when (step.key.removePrefix("drink_crate_")) {
                "point_punch" -> {
                    mes(COUGH)
                    invAddOrDrop(objRepo, ARROWHEADS.random(), POINT_PUNCH_TIPS)
                    hit(1)
                    POINT_PUNCH_COUGHS
                }
                "fishtongue_tonic" -> {
                    say(if (Random.nextBoolean()) "Glub." else "Blub.")
                    FISHTONGUE_SAYS
                }
                "toad_cider" -> {
                    say("Ribbit")
                    objRepo.add(SWAMP_TOAD, player.coords, TOAD_DURATION, player)
                    TOAD_RIBBITS
                }
                "roberts_port" -> hungerPang()
                else -> 0
            }
        if (step.index + 1 < next) {
            val ticks = if (step.key == ROBERTS_PORT) ROBERTS_TICKS else STEP_TICKS
            queue(QUEUE, ticks, DrinkStep(step.key, step.index + 1))
        }
    }

    private data class DrinkStep(val key: String, val index: Int)

    private companion object {
        const val PRYING_TIMES_QUEST = "quest_pryingtimes"
        const val PRYING_TIMES_STAGE = "varbit.quest_pry"
        const val QUEUE = "queue.sailing_drink_effect"
        const val NO_WARNING = "varbit.sailing_charting_drink_crate_warning"
        const val DECK_REACH = 12
        const val CANT_REACH = "I can't reach that!"

        const val SEQ_DRINK = "seq.wgs_thaersk_drinks_potion"
        const val SEQ_EAT = "seq.human_eat"
        const val SPOTANIM_DRINK = "spotanim.wgs_truth_potion_spot"
        const val SPOTANIM_HEIGHT = 92
        const val SOUND_PRY = "synth.gate_open"
        const val SOUND_DRINK = "synth.liquid"
        const val SOUND_EAT = "synth.eat"
        const val FIREWORKS = "spotanim.levelup_99_anim"

        const val SEE_STEVE = "Steve Beanie on the Pandemonium might be able to help you with prying open crates."
        const val FINISH_STEVE =
            "You should finish helping Steve Beanie on the Pandemonium before using the crowbar elsewhere."
        const val NO_CROWBAR = "You require a crowbar to do that."
        const val WARNING =
            "This drink has been sealed in a crate for an unknown amount of time. It could do anything to you, " +
                "good or bad. Are you sure you want to drink it?"
        const val CHOICE = "Are you sure you want to drink this?"

        const val NOT_ABOARD = "You need to be aboard a boat to drink this."
        const val MYSTERY_FRUIT = "You feel you have learnt something about the nature of the mystery fruit by drinking this."
        const val COUGH = "You cough up something sharp."

        /** Lines the toxins send themselves. */
        val ENGINE_LINES = setOf("You have been poisoned!")

        const val HITPOINTS = "stat.hitpoints"
        const val ATTACK = "stat.attack"
        const val STRENGTH = "stat.strength"
        const val DEFENCE = "stat.defence"
        const val MAGIC = "stat.magic"
        const val PRAYER = "stat.prayer"
        const val COOKING = "stat.cooking"
        const val FISHING = "stat.fishing"
        const val FARMING = "stat.farming"
        const val AGILITY = "stat.agility"
        const val MINING = "stat.mining"
        const val SMITHING = "stat.smithing"
        val COMBAT = listOf(ATTACK, STRENGTH, "stat.ranged", MAGIC)
        val ALL_STATS =
            listOf(
                "stat.attack",
                "stat.defence",
                "stat.strength",
                "stat.hitpoints",
                "stat.ranged",
                "stat.prayer",
                "stat.magic",
                "stat.cooking",
                "stat.woodcutting",
                "stat.fletching",
                "stat.fishing",
                "stat.firemaking",
                "stat.crafting",
                "stat.smithing",
                "stat.mining",
                "stat.herblore",
                "stat.agility",
                "stat.thieving",
                "stat.slayer",
                "stat.farming",
                "stat.runecrafting",
                "stat.hunter",
                "stat.construction",
                "stat.sailing",
            )

        const val SOUL_CAPE_BLUE = "obj.soul_cape_blue"
        const val SOUL_CAPE_RED = "obj.soul_cape_red"
        const val KEBAB = "obj.kebab"
        const val COOKED_FISH = "category.fish"
        const val COINS = "obj.coins"
        const val BLACK_LOBSTER = "obj.sailing_charting_black_lobster"
        const val SWAMP_TOAD = "obj.swamp_toad"
        const val MEDIUM_CLUE = "obj.trail_clue_medium_sextant001"
        val ENSOULED_HEADS =
            listOf(
                "obj.arceuus_corpse_chaosdruid",
                "obj.arceuus_corpse_dog",
                "obj.arceuus_corpse_elf",
                "obj.arceuus_corpse_giant",
                "obj.arceuus_corpse_hellhound",
            )
        val IMPLING_JARS =
            listOf(
                "obj.ii_captured_impling_1",
                "obj.ii_captured_impling_2",
                "obj.ii_captured_impling_3",
                "obj.ii_captured_impling_4",
                "obj.ii_captured_impling_5",
                "obj.ii_captured_impling_6",
                "obj.ii_captured_impling_7",
                "obj.ii_captured_impling_8",
                "obj.ii_captured_impling_9",
                "obj.ii_captured_impling_10",
            )
        val ARROWHEADS =
            listOf(
                "obj.bronze_arrowheads",
                "obj.iron_arrowheads",
                "obj.steel_arrowheads",
                "obj.mithril_arrowheads",
                "obj.adamant_arrowheads",
                "obj.rune_arrowheads",
                "obj.dragon_arrowheads",
            )

        const val GOLDLESS_COINS = 100
        const val ROBERTS_PORT = "drink_crate_roberts_port"
        const val ROBERTS_HITS = 5
        const val ROBERTS_TICKS = 20
        const val POINT_PUNCH_COUGHS = 5
        const val POINT_PUNCH_TIPS = 5
        const val FISHTONGUE_SAYS = 6
        const val TOAD_RIBBITS = 15
        const val TOAD_DURATION = 200
        const val STEP_TICKS = 2

        /** Severity 13: 13 hits 30 ticks apart, the Wiki's four minutes of poison. */
        const val SPINNERS_POISON = 13
        const val ZOGRE_DISEASE = 3
    }
}
