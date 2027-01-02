package org.rsmod.content.events.randomevents

import dev.openrune.definition.type.widget.IfEvent
import jakarta.inject.Inject
import jakarta.inject.Singleton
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
    override fun greeting(name: String): String = "'Ey, $name! Ish yer round!"

    override fun callouts(name: String): List<String> =
        listOf("Oi, $name, over here!", "*hic* $name?", "Come on, $name, talk to me!")

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        for ((item, _) in rewards.table(REWARDS)) {
            rewards.give(player, item)
        }
        startDialogue(npc) {
            chatNpc(happy, "Hic! Shorry, ${player.displayName}, I mishtook you for a friend. Have a drink and a kebab on me!")
        }
    }

    companion object {
        const val REWARDS = "random_event_dwarf_rewards"
    }
}

@Singleton
class RickTurpentineRandomEvent
@Inject
constructor(
    events: RandomEvents,
    private val rewards: RandomEventRewards,
    private val random: GameRandom,
) : RandomEvent("rick_turpentine", "npc.macro_highwayman", "npc.macro_highwayman_underwater", events) {
    override fun greeting(name: String): String = "Ah, $name, there you are!"

    override fun callouts(name: String): List<String> =
        listOf("Psst, $name!", "Over here, $name!", "Don't ignore me, $name!")

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        val item = rewards.pick(REWARDS)
        val symbol = rewards.symbol(item)
        val count = if (symbol == COINS) random.of(MIN_COINS, MAX_COINS) else 1
        rewards.give(player, symbol, count)
        startDialogue(npc) {
            chatNpc(
                happy,
                "I robbed folk like you once, ${player.displayName}. I'm trying to make amends, so take this.",
            )
        }
    }

    companion object {
        const val REWARDS = "random_event_rick_rewards"
        const val COINS = "obj.coins"
        const val MIN_COINS = 80
        const val MAX_COINS = 640
    }
}

@Singleton
class DrJekyllRandomEvent
@Inject
constructor(events: RandomEvents, private val rewards: RandomEventRewards) :
    RandomEvent("dr_jekyll", "npc.macro_jekyll", "npc.macro_jekyll_underwater", events) {
    override fun greeting(name: String): String = "Ah, $name! Just the person I need!"

    override fun callouts(name: String): List<String> =
        listOf("I need your help, $name!", "Please, $name, a moment!", "Over here, $name!")

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        rewards.give(player, rewards.pick(REWARDS))
        startDialogue(npc) {
            chatNpc(
                happy,
                "My experiments are a mess, ${player.displayName}, but I owe you thanks. Take this potion.",
            )
        }
    }

    companion object {
        const val REWARDS = "random_event_jekyll_potions"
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
    override fun greeting(name: String): String = "Greetings, $name."

    override fun callouts(name: String): List<String> =
        listOf("A moment of your time, $name.", "Do not ignore me, $name.", "Hello, $name?")

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        rewards.give(player, rewards.pick(REWARDS))
        startDialogue(npc) {
            chatNpc(happy, "You have been chosen, ${player.displayName}. Accept this small gift.")
        }
    }

    companion object {
        const val REWARDS = "random_event_old_man_gifts"
    }
}

@Singleton
class SandwichLadyRandomEvent
@Inject
constructor(
    events: RandomEvents,
    private val rewards: RandomEventRewards,
    private val random: GameRandom,
) : RandomEvent("sandwich_lady", SandwichLadyRandomEvent.NPC, null, events) {
    override fun greeting(name: String): String = "Sandwiches, $name! Fresh sandwiches!"

    override fun callouts(name: String): List<String> =
        listOf("Hungry, $name?", "Come and get your food, $name!", "Over here, $name!")

    override fun ScriptContext.eventStartup() {
        onIfModalButton(KEY_BUTTON) { ifSetHide(KEY_LAYER, false) }
        onIfModalButton(BACK_BUTTON) { ifSetHide(KEY_LAYER, true) }
        for ((slot, component) in TRAY.withIndex()) {
            onIfModalButton(component) { take(slot) }
        }
    }

    override suspend fun ProtectedAccess.interact(npc: Npc) {
        val foods = rewards.table(FOODS)
        val (offered, position) = random.pick(foods)
        player.sandwichOffer = position
        speak("You look hungry to me. I tell you what - have a ${offered.name.lowercase()} on me.")
        ifOpenMainModal(INTERFACE)
        ifSetText(TRAY_LABEL, "Pick the ${offered.name.lowercase()} from the sandwich tray")
        for (component in TRAY + KEY_BUTTON + BACK_BUTTON) {
            ifSetEvents(component, -1..-1, IfEvent.Op1)
        }
    }

    private suspend fun ProtectedAccess.take(slot: Int) {
        val position = player.sandwichOffer
        if (position == 0) return
        player.sandwichOffer = 0
        ifClose()
        if (slot == position - 1) {
            val food = rewards.table(FOODS).first { it.second == position }.first
            rewards.give(player, rewards.symbol(food))
            speak("Hope that fills you up!")
        } else {
            speak("Hey, I didn't say you could have that!")
        }
    }

    private suspend fun ProtectedAccess.speak(text: String) {
        startDialogue { chatNpcSpecific("Sandwich lady", NPC, happy, text) }
    }

    companion object {
        const val NPC = "npc.macro_sandwich_lady_npc"
        const val FOODS = "random_event_sandwich_foods"
        const val INTERFACE = "interface.sandwich_tray"
        const val TRAY_LABEL = "component.sandwich_tray:sandwich_tray_label"
        const val KEY_LAYER = "component.sandwich_tray:sandwich_key"
        const val KEY_BUTTON = "component.sandwich_tray:sandwich_key_button"
        const val BACK_BUTTON = "component.sandwich_tray:sandwich_back_button"

        /** Tray positions; [FOODS] numbers each food by the position it lies on, counted from 1. */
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
