package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onIfModalButton
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

private var Player.sandwichOffer by intVarp("varp.random_event_sandwich_offer")

@Singleton
class DrunkenDwarfRandomEvent
@Inject
constructor(events: RandomEvents, private val rewards: RandomEventRewards) :
    RandomEvent("drunken_dwarf", "npc.macro_dwarf", null, events) {
    override val waveAnim: String
        get() = "seq.dwarf_drunkwave"

    override val arriveSound: String
        get() = "synth.dwarf_whistle"

    override fun greeting(name: String): String = "'Ello der $name! *hic*"

    override fun callouts(name: String): List<String> =
        listOf(
            "Hey, $name!",
            "Oi, are you der $name!",
            "Dunt ignore your mate, $name!",
            "I've got something for you, $name!",
            "Aww comeon, talk to ikle me $name!",
        )

    override fun ignoredLine(): String = "Aww, my mate doesn't like me."

    override fun partingLine(player: Player): String = "I need to go. 'Ave a good 'un buddy!"

    override fun strangerLine(owner: Player): String = "You're not my matey!"

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        player.soundSynth(HANDOUT_SOUND)
        for (gift in GIFTS) {
            rewards.give(player, gift)
        }
        startDialogue(npc) {
            chatNpc(happy, "I 'new it were you matey! 'Ere, have some ob the good stuff!")
        }
    }

    companion object {
        val GIFTS = listOf("obj.beer", "obj.kebab")
        private const val HANDOUT_SOUND = "synth.put_down"
    }
}

@Singleton
class RickTurpentineRandomEvent
@Inject
constructor(private val events: RandomEvents, private val rewards: RandomEventRewards) :
    RandomEvent("rick_turpentine", "npc.macro_highwayman", "npc.macro_highwayman_underwater", events) {
    override fun greeting(owner: Player): String =
        "Good day to you, ${lord(owner).lowercase()} ${owner.displayName}."

    override fun callouts(owner: Player): List<String> =
        listOf(
            "I seek a moment of your time, ${sir(owner, "ma'am")}!",
            "${lord(owner)} ${owner.displayName}, please speak to me!",
        )

    override fun partingLine(player: Player): String =
        "I must leave you now, ${sir(player, "ma'am")}!"

    override fun strangerLine(owner: Player): String =
        "It is someone else with whom I desire to speak, but ${events.pronoun(owner)} seems to " +
            "be preoccupied."

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        rewards.roll(player, RandomEventDropTables.PRESENTS)
        startDialogue(npc) {
            chatNpc(
                happy,
                "Today is your lucky day, ${sir(player, "madam")}! I am donating to the victims " +
                    "of crime to atone for my past actions!",
            )
        }
    }

    private fun lord(player: Player): String = if (events.isMale(player)) "Milord" else "Milady"

    private fun sir(player: Player, female: String): String =
        if (events.isMale(player)) "sirrah" else female
}

@Singleton
class DrJekyllRandomEvent
@Inject
constructor(private val events: RandomEvents, private val rewards: RandomEventRewards) :
    RandomEvent("dr_jekyll", "npc.macro_jekyll", "npc.macro_jekyll_underwater", events) {
    private class Trade(val herb: String, val name: String, val potion: String)

    /** From the highest herb down, which is the order he asks for them. */
    private val trades: List<Trade> = loadTrades()

    override fun greeting(name: String): String = "Hello, $name. I need a herb."

    override fun callouts(name: String): List<String> =
        listOf(
            "Hey, $name!",
            "Excuse me, $name?",
            "Can you hear me, $name?",
            "I just need a herb, $name!",
            "I'll give you a free potion, $name!",
        )

    override val staysDuringTalk: Boolean
        get() = true

    override fun partingLine(player: Player): String = "Excuse me, I must be off now."

    override fun strangerLine(owner: Player): String =
        "Sorry, I'm trying to get a herb from ${owner.displayName}, but " +
            "${events.pronoun(owner)} seems to be ignoring me."

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        val carried = trades.firstOrNull { player.inv.count(it.herb) > 0 }
        val trade = carried ?: trades.last()
        startDialogue(npc) {
            val article = if (trade.name.first() in VOWELS) "an" else "a"
            chatNpc(
                happy,
                "Have you got any ${trade.name}? I've fixed my Hyde problem, so it's not urgent, " +
                    "but I could do with $article ${trade.name}.",
            )
            val offered =
                carried != null && choice2(OFFER, true, KEEP, false).also {
                    chatPlayer(if (it) happy else neutral, if (it) OFFER else KEEP)
                }
            if (carried == null) chatPlayer(neutral, "I don't have any.")
            if (offered && invDel(inv, trade.herb, 1).success) {
                rewards.give(player, trade.potion)
                chatNpc(happy, "Thank you so much! Here, take this potion in return.")
            } else {
                rewards.give(player, SPARE_POTION)
                chatNpc(
                    happy,
                    "Fair enough. Here, have a spare potion, and thanks for your time.",
                )
            }
        }
    }

    private fun loadTrades(): List<Trade> {
        val herbs = requireEnum<Int, ItemServerType>(HERBS_ENUM)
        val potions = requireEnum<Int, ItemServerType>(POTIONS_ENUM)
        return herbs.entries
            .sortedByDescending { it.key }
            .map { (rank, herb) ->
                Trade(herb.gameval, herb.name.lowercase(), potions.getValue(rank).gameval)
            }
    }

    companion object {
        const val HERBS_ENUM = "enum.random_event_jekyll_herbs"
        const val POTIONS_ENUM = "enum.random_event_jekyll_potions"
        const val SPARE_POTION = "obj.2dose1strength"
        private const val OFFER = "Here you are."
        private const val KEEP = "No, I need it myself."
        private const val VOWELS = "aeiou"
    }
}

@Singleton
class MysteriousOldManRandomEvent
@Inject
constructor(events: RandomEvents, private val rewards: RandomEventRewards) :
    RandomEvent(
        "mysterious_old_man",
        "npc.macro_mysterious_old_man",
        "npc.macro_mysterious_old_man_underwater",
        events,
    ) {
    override fun callouts(name: String): List<String> = oldManCallouts(name)

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        rewards.roll(player, RandomEventDropTables.PRESENTS)
        startDialogue(npc) {
            chatNpc(
                happy,
                "Ah, so you are there. I hoped you would talk to me, I get so lonely. Here, have " +
                    "a present! I must be going now though.",
            )
        }
    }
}

/** The Mysterious Old Man also sends players to the mime and the maze. */
internal fun oldManCallouts(name: String): List<String> =
    listOf(
        "$name!",
        "Hello? $name?",
        "Talk to me, $name!",
        "$name? Are you there?",
        "I'd like to talk to you, $name!",
    )

@Singleton
class SandwichLadyRandomEvent
@Inject
constructor(
    events: RandomEvents,
    private val rewards: RandomEventRewards,
    private val random: GameRandom,
) : RandomEvent("sandwich_lady", SandwichLadyRandomEvent.NPC, null, events) {
    class Food(val obj: String, val model: Int) {
        val name: String = checkNotNull(ServerCacheManager.getItem(obj)).name.lowercase()
    }

    val foods: List<Food> = rewards.table(FOODS).map { (obj, model) -> Food(obj, model) }

    override fun greeting(name: String): String = "Sandwiches, $name!"

    override fun callouts(name: String): List<String> =
        listOf(
            "Did you hear me, $name?",
            "Sandwich delivery for $name!",
            "You think I made these just for fun?!!?",
            "All types of sandwiches, $name.",
            "Come on $name, I made these specially!!",
        )

    override fun partingLine(player: Player): String =
        "I'd best be going - lots more sandwiches to deliver!"

    override fun strangerLine(owner: Player): String =
        "This is for ${owner.displayName}, not you."

    override fun ScriptContext.eventStartup() {
        onIfModalButton(KEY_BUTTON) { ifSetHide(KEY_LAYER, false) }
        onIfModalButton(BACK_BUTTON) { ifSetHide(KEY_LAYER, true) }
        for ((slot, component) in TRAY.withIndex()) {
            onIfModalButton(component) { take(slot) }
        }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        val offered = random.pick(foods)
        val shown = foods.sortedBy { random.of(SHUFFLE_RANGE) }
        player.sandwichOffer = foods.indexOf(offered) * TRAY.size + shown.indexOf(offered) + 1
        speak("You look hungry to me. I tell you what - have a ${offered.name} on me.")
        ifOpenMainModal(INTERFACE)
        ifSetText(TRAY_LABEL, "Have a ${offered.name} for free!")
        for ((slot, food) in shown.withIndex()) {
            ifSetModel(TRAY[slot], food.model)
        }
        for (component in TRAY + KEY_BUTTON + BACK_BUTTON) {
            ifSetEvents(component, -1..-1, IfEvent.Op1)
        }
    }

    /** The food [player] was promised and the tray slot it lies on, or null without an offer. */
    fun offer(player: Player): Pair<Food, Int>? {
        val offer = player.sandwichOffer - 1
        return if (offer < 0) null else foods[offer / TRAY.size] to offer % TRAY.size
    }

    private suspend fun ProtectedAccess.take(slot: Int) {
        val (food, offeredSlot) = offer(player) ?: return
        player.sandwichOffer = 0
        ifClose()
        if (slot != offeredSlot) {
            speak("Hey, I didn't say you could have that!")
            return
        }
        val stale = food.obj == BAGUETTE && random.of(STALE_RATE) == 0
        rewards.give(player, if (stale) STALE_BAGUETTE else food.obj)
        speak("Hope that fills you up!")
    }

    private suspend fun ProtectedAccess.speak(text: String) {
        startDialogue { chatNpcSpecific("Sandwich lady", NPC, happy, text) }
    }

    companion object {
        const val NPC = "npc.macro_sandwich_lady_npc"
        const val FOODS = "enum.random_event_sandwich_foods"
        const val INTERFACE = "interface.sandwich_tray"
        const val TRAY_LABEL = "component.sandwich_tray:sandwich_tray_label"
        const val KEY_LAYER = "component.sandwich_tray:sandwich_key"
        const val KEY_BUTTON = "component.sandwich_tray:sandwich_key_button"
        const val BACK_BUTTON = "component.sandwich_tray:sandwich_back_button"
        const val STALE_BAGUETTE = "obj.stale_baguette"
        private const val BAGUETTE = "obj.baguette"
        private const val STALE_RATE = 64
        private const val SHUFFLE_RANGE = 1_000_000
        val TRAY =
            listOf(
                "component.sandwich_tray:sandwich_tray_0",
                "component.sandwich_tray:sandwich_tray_1",
                "component.sandwich_tray:sandwich_tray_2",
                "component.sandwich_tray:sandwich_tray_3",
                "component.sandwich_tray:sandwich_tray_4",
                "component.sandwich_tray:sandwich_tray_5",
                "component.sandwich_tray:sandwich_tray_6",
            )
    }
}
