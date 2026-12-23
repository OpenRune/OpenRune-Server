package org.rsmod.content.minigames.gotr

import jakarta.inject.Inject
import kotlin.math.max
import kotlin.math.min
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseRunecraftingLvl
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.table.GotrRewardRow
import org.rsmod.api.table.GotrTalismanRewardRow
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.runecrafting.essencepouch.EssencePouch
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.hasFoundDiary by boolVarBit("varbit.gotr_book_obtained")
private var Player.hasUnlockedNeedle by boolVarBit("varbit.gotr_unlocked_needle")

/** The Rewards Guardian, where the energy of closed rifts and abyssal pearls become loot. */
class RiftRewards
@Inject
constructor(private val objs: ObjRepository, private val pets: PetRewards) : PluginScript() {
    private val rewards = GotrRewardRow.all()
    private val talismans = GotrTalismanRewardRow.all()

    override fun ScriptContext.startup() {
        onOpLoc1(REWARD_RIFT) { search(batch = 1) }
        onOpLoc2(REWARD_RIFT) { check() }
        onOpLoc3(REWARD_RIFT) { search(BIG_SEARCH) }
        onOpLocU(REWARD_RIFT, NEEDLE) { warpNeedle() }
        onOpLocU(REWARD_RIFT, DIARY) { showDiary() }
        onOpLocU(REWARD_RIFT, PEARLS) { tradePearls() }
    }

    private val Player.searches: Int
        get() = min(elementalPoints, catalyticPoints) + pearlSearches

    private suspend fun ProtectedAccess.check() {
        arriveDelay()
        mesbox(
            "You have ${player.catalyticPoints} catalytic energy and ${player.elementalPoints} " +
                "elemental energy. You can use them to search the rift ${player.searches} times. " +
                "You have searched the rift ${player.riftSearches} times."
        )
    }

    private suspend fun ProtectedAccess.search(batch: Int) {
        arriveDelay()
        if (player.searches == 0) {
            mesbox("There doesn't seem to be anything in the rift for you.")
            return
        }
        var wait = FIRST_SEARCH_TICKS
        while (hasSpace()) {
            anim("seq.picking_low_shorter")
            delay(wait)
            for (n in 1..batch) {
                if (player.searches == 0 || inv.freeSpace() < SPACE_NEEDED) break
                payForSearch()
                roll()
            }
            soundSynth("synth.pick")
            if (player.searches == 0) {
                resetAnim()
                mesbox("There doesn't seem to be anything else in the rift for you.")
                return
            }
            if (player.searches > MANY_SEARCHES) {
                mes("You can find ${player.searches} more rewards in the rift.")
            }
            wait = NEXT_SEARCH_TICKS
        }
    }

    private suspend fun ProtectedAccess.hasSpace(): Boolean {
        if (inv.freeSpace() >= SPACE_NEEDED) return true
        resetAnim()
        mesbox("You'll need two free inventory spaces to keep searching the rift.")
        return false
    }

    /** UNVERIFIED: whether searches bought with pearls go before those from energy. */
    private fun ProtectedAccess.payForSearch() {
        player.riftSearches++
        if (player.pearlSearches > 0) {
            player.pearlSearches--
            return
        }
        player.elementalPoints--
        player.catalyticPoints--
    }

    internal fun ProtectedAccess.roll() {
        rollRares()
        rollMain()
    }

    private fun ProtectedAccess.rollRares() {
        if (!player.hasFoundDiary && random.of(DIARY_CHANCE) == 0) {
            give(DIARY)
            player.hasFoundDiary = true
        }
        if (random.of(CATALYTIC_TALISMAN_CHANCE) == 0) give("obj.catalytic_talisman")
        if (!player.hasUnlockedNeedle && random.of(NEEDLE_CHANCE) == 0) {
            giveRare(ABYSSAL_NEEDLE)
            player.hasUnlockedNeedle = true
        }
        if (random.of(LANTERN_CHANCE) == 0) giveRare("obj.abyssal_lantern")
        for (dye in DYES) {
            if (random.of(DYE_CHANCE) == 0) giveRare(dye)
        }
        if (random.of(PET_CHANCE) == 0) pets.give(player, "obj.abyssalpet")
    }

    private fun ProtectedAccess.rollMain() {
        val pouch = missingPouch()
        val pouchWeight = if (pouch != null) POUCH_WEIGHT else 0
        var roll = random.of(rewards.sumOf { it.weight } + TALISMAN_WEIGHT + pouchWeight)
        if (pouch != null && roll < pouchWeight) {
            givePouch(pouch)
            return
        }
        roll -= pouchWeight
        if (roll < TALISMAN_WEIGHT) {
            giveTalisman()
            return
        }
        roll -= TALISMAN_WEIGHT
        val reward = rewards.first { row -> (roll < row.weight).also { if (!it) roll -= row.weight } }
        val rolled = random.of(reward.count[0], reward.count[1])
        give(reward.rewardGameval, scaledCount(rolled, player.baseRunecraftingLvl, reward.level))
    }

    /** UNVERIFIED: the order in which missing pouches come; the wiki only gives one chance. */
    private fun ProtectedAccess.missingPouch(): EssencePouch.Tier? {
        fun owns(tier: EssencePouch.Tier) = tier.items.any { it in inv || it in bank }
        if (owns(EssencePouch.Tier.Colossal)) return null
        return EssencePouch.craftablePouchTiers.firstOrNull { !owns(it) }
    }

    private fun ProtectedAccess.givePouch(pouch: EssencePouch.Tier) {
        give(pouch.intactItem)
        EssencePouch.resetTier(player, pouch)
        EssencePouch.setStoredEssenceType(player, pouch, EssencePouch.PURE_ESSENCE)
        val essence = ESSENCE_PER_POUCH * (EssencePouch.craftablePouchTiers.indexOf(pouch) + 1)
        EssencePouch.depositUpTo(player, pouch, essence)
    }

    private fun ProtectedAccess.giveTalisman() {
        var roll = random.of(talismans.sumOf { it.weight })
        val rolled = talismans.first { row -> (roll < row.weight).also { if (!it) roll -= row.weight } }
        val quest = rolled.quest
        val isLocked = quest != null && !QuestRequirements.hasCompleted(player, quest)
        if (isLocked) {
            give(AIR_TALISMAN, isNoted = true)
        } else {
            give(rolled.talismanGameval, isNoted = rolled.noted)
        }
    }

    private fun ProtectedAccess.giveRare(obj: String) {
        give(obj, colour = "<col=ef1020>")
        soundSynth("synth.found_gem")
    }

    private fun ProtectedAccess.give(
        obj: String,
        count: Int = 1,
        isNoted: Boolean = false,
        colour: String = "",
    ) {
        val name = RiftItems.nameOf(obj)
        val loot = if (count == 1) name else "$count x $name"
        spam("${colour}You found some loot: $loot")
        if (isNoted) invAddOrDropType(objs, ocCert(obj), count) else invAddOrDrop(objs, obj, count)
        CollectionLog.grant(player, obj, count)
    }

    private suspend fun ProtectedAccess.warpNeedle() {
        arriveDelay()
        if (!player.hasUnlockedNeedle) {
            mesbox("You're not sure what that would accomplish.")
            return
        }
        objbox(
            NEEDLE,
            "You place the needle inside the rift. You feel something strange touch your hands...",
        )
        if (invReplace(inv, NEEDLE, 1, ABYSSAL_NEEDLE).failure) return
        objbox(
            ABYSSAL_NEEDLE,
            "You quickly pull your hands back and find that the needle has warped into an " +
                "abyssal needle.",
        )
    }

    private suspend fun ProtectedAccess.showDiary() {
        arriveDelay()
        objbox(DIARY, "You show the diary to the Rewards Guardian.")
        startDialogue { chatPlayer(quiz, "Have you seen this diary before?") }
        mesbox(
            "The Rewards Guardian doesn't respond. They presumably don't recognise the diary."
        )
    }

    private suspend fun ProtectedAccess.tradePearls() {
        arriveDelay()
        if (inv.count(PEARLS) < PEARLS_PER_SEARCH) {
            mesbox(
                "You feel like you could trade in some of your Abyssal pearls for additional " +
                    "loot, if you had more of them."
            )
            return
        }
        mesbox(
            "You feel like you could trade in some of your Abyssal pearls for additional loot..."
        )
        val requested =
            countDialog(
                "How many additional reward rolls would you like to trade in for? Cost: " +
                    "$PEARLS_PER_SEARCH Abyssal pearls each."
            )
        val affordable = inv.count(PEARLS) / PEARLS_PER_SEARCH
        val searches = minOf(requested, affordable, MAX_PEARL_SEARCHES - player.pearlSearches)
        if (searches <= 0) return
        val pearls = searches * PEARLS_PER_SEARCH
        if (invDel(inv, PEARLS, pearls).failure) return
        player.pearlSearches += searches
        mesbox(
            "You toss $pearls Abyssal pearls back into the rift. You feel like you could pull an " +
                "additional $searches things from it."
        )
    }

    internal companion object {
        const val PEARLS_PER_SEARCH = 25

        /** The most that fits the varbit. */
        const val MAX_PEARL_SEARCHES = 511

        private const val REWARD_RIFT = "loc.gotr_reward_rift"
        private const val NEEDLE = "obj.needle"
        private const val ABYSSAL_NEEDLE = "obj.abyssal_needle"
        private const val DIARY = "obj.gotr_book"
        private const val PEARLS = "obj.abyssal_pearl"
        private const val AIR_TALISMAN = "obj.air_talisman"
        private val DYES =
            listOf("obj.abyssal_red_dye", "obj.abyssal_green_dye", "obj.abyssal_blue_dye")

        private const val BIG_SEARCH = 5
        private const val SPACE_NEEDED = 2
        private const val FIRST_SEARCH_TICKS = 2
        private const val NEXT_SEARCH_TICKS = 3

        /** UNVERIFIED: seen with 21 to 25 rewards left, not with 16 or fewer. */
        private const val MANY_SEARCHES = 20

        private const val POUCH_WEIGHT = 15
        private const val TALISMAN_WEIGHT = 16
        private const val ESSENCE_PER_POUCH = 2

        private const val DIARY_CHANCE = 20
        private const val CATALYTIC_TALISMAN_CHANCE = 200
        private const val NEEDLE_CHANCE = 300
        private const val LANTERN_CHANCE = 700
        private const val DYE_CHANCE = 1200
        private const val PET_CHANCE = 4000

        /** Runes that the player cannot craft yet shrink steeply, but never below a tenth. */
        fun scaledCount(count: Int, level: Int, required: Int): Int {
            if (level >= required) return count
            val scaled = count.toLong() * pow4(level) / pow4(required)
            return max(scaled.toInt(), count / 10).coerceAtLeast(1)
        }

        private fun pow4(level: Int): Long = level.toLong() * level * level * level
    }
}
