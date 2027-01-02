package org.rsmod.content.events.randomevents

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Npc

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
