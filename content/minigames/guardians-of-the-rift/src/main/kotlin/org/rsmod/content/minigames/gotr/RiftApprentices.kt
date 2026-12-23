package org.rsmod.content.minigames.gotr

import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.table.GotrShortcutRow
import org.rsmod.content.interfaces.omnishop.openOmnishop
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Apprentices Tamara, Cordelia and Felix. */
class RiftApprentices
@Inject
constructor(
    private val game: RiftGame,
    private val npcs: NpcRepository,
    private val random: GameRandom,
) : PluginScript() {
    private var tamaraClock = TAMARA_PAUSE.first
    private var cordeliaClock = CORDELIA_PAUSE.first

    override fun ScriptContext.startup() {
        onOpNpc1("npc.gotr_tamara_1op") { talkToTamara(it.npc) }
        onOpNpc1("npc.gotr_tamara_2op") { talkToTamara(it.npc) }
        onOpNpc1("npc.gotr_reward_trader") { talkToFelix(it.npc) }
        onOpNpc3("npc.gotr_reward_trader") { trade() }
        onEvent<GameLifecycle.LateCycle> { shout() }
        game.onShortcut = ::announceShortcut
    }

    private fun shout() {
        if (!game.isMiningTime) return
        if (--tamaraClock <= 0) {
            tamaraClock = random.of(TAMARA_PAUSE)
            val lines = if (game.isUnderAttack) TAMARA_FIGHT else TAMARA_PREPARATION
            find("npc.gotr_tamara_parent")?.say(pick(lines))
        }
        if (--cordeliaClock <= 0) {
            cordeliaClock = random.of(CORDELIA_PAUSE)
            val lines = if (game.isUnderAttack) CORDELIA_FIGHT else CORDELIA_PREPARATION
            find("npc.gotr_cordelia")?.say(pick(lines))
        }
    }

    private fun pick(lines: Map<String, Int>): String {
        var roll = random.of(lines.values.sum())
        return lines.entries.first { (_, weight) -> (roll < weight).also { roll -= weight } }.key
    }

    private fun find(npc: String): Npc? =
        npcs.findAll(ZoneKey.from(RiftMap.APPRENTICES), zoneRadius = 1).firstOrNull {
            it.type.isType(npc)
        }

    private suspend fun ProtectedAccess.talkToTamara(npc: Npc) =
        startDialogue(npc) {
            chatPlayer(
                quiz,
                "I was wondering if you could do something for me while I work to close the rift.",
            )
            chatNpc(
                quiz,
                "What is it? The rift will open soon and we should all be preparing to close it.",
            )
            if (game.isLockRequested) {
                chatPlayer(
                    neutral,
                    "I've changed my mind, we should allow other adventurers to join us in " +
                        "closing the rift.",
                )
                game.isLockRequested = false
                chatNpc(neutral, "I'll no longer close the barrier once the rift opens.")
            } else {
                chatPlayer(
                    quiz,
                    "I was wondering if you could close the barrier so that other adventurers " +
                        "don't interfere with us closing the rift.",
                )
                chatNpc(
                    confused,
                    "Why would you want to do that? Wouldn't more help be appreciated?",
                )
                chatPlayer(
                    neutral,
                    "I believe that we already have what it takes to close the rift and I " +
                        "wouldn't want any other adventurers getting in the way.",
                )
                game.isLockRequested = true
                chatNpc(
                    neutral,
                    "I'll close the barrier once the rift opens. If you change your mind before " +
                        "the rift opens I can revert this.",
                )
            }
        }

    private suspend fun ProtectedAccess.talkToFelix(npc: Npc) =
        startDialogue(npc) {
            chatNpc(happy, "Hey, ${player.displayName}. Got any abyssal pearls you want to trade?")
            offerTopics()
        }

    private suspend fun Dialogue.offerTopics() {
        when (
            choice4(
                "Let's see what you have.",
                1,
                "What's that rift guardian doing over there?",
                2,
                "Why are you selling things here?",
                3,
                "Could you tell me more about this place.",
                4,
            )
        ) {
            1 -> showWares()
            2 -> explainGuardian()
            3 -> explainShop()
            4 -> explainTemple()
        }
    }

    private suspend fun Dialogue.showWares() {
        chatPlayer(neutral, "Let's see what you have.")
        chatNpc(
            neutral,
            "I have my general store, but I also have a small collection of lanterns available, " +
                "if that interests you?",
        )
        val wantsLantern =
            choice2("Can I see your general items?", false, "Lanterns, you say?", true)
        if (wantsLantern) {
            explainLanterns()
        } else {
            access.trade()
        }
    }

    /** The purchase itself has never been recorded, so Felix keeps his lanterns to himself. */
    private suspend fun Dialogue.explainLanterns() {
        chatPlayer(quiz, "Lanterns, you say?")
        chatNpc(
            neutral,
            "Yes, powerful artefacts of The Abyss. We have accumulated a small collection of " +
                "them from all of the fighting.",
        )
        chatPlayer(quiz, "Do the wizards not use them in the fight against the abyss?")
        chatNpc(
            neutral,
            "Absolutely not. We know how powerful they are, yet their magic is too unknown to " +
                "us to risk using.",
        )
        chatPlayer(quiz, "Could I have one to aid in the fight?")
        chatNpc(
            neutral,
            "I'm afraid I can't just give you one. We're under strict instructions to only " +
                "provide lanterns to people who prove themselves as committed to the cause.",
        )
        chatPlayer(quiz, "How committed does one have to be?")
        chatNpc(
            neutral,
            "If you've fought the abyss enough to amass 1,500 abyssal pearls, that would be " +
                "enough.",
        )
        if (access.inv.count("obj.abyssal_pearl") < LANTERN_PEARLS) {
            chatPlayer(sad, "Ah, I don't have enough on me right now.")
            chatNpc(
                happy,
                "That's alright. Feel free to come back when you have more pearls on you.",
            )
        }
    }

    private suspend fun Dialogue.explainGuardian() {
        chatPlayer(quiz, "What's that rift guardian doing over there?")
        chatNpc(
            happy,
            "They're great, aren't they? I don't know their name, if they even have one, so I " +
                "just call them Rifty.",
        )
        chatNpc(
            happy,
            "That rift they have is a folded-space storage rift, just like the ones Traiborn " +
                "uses! Small on the outside, but big on the inside!",
        )
        chatPlayer(quiz, "But what's the rift for?")
        chatNpc(
            neutral,
            "The guardians use it to store things. If you help hold back the Abyss, they'll let " +
                "you take things from the rift in return.",
        )
        offerTrade()
    }

    private suspend fun Dialogue.explainShop() {
        chatPlayer(quiz, "Why are you selling things here?")
        chatNpc(
            neutral,
            "Sedridor told us to make sure there was plenty of incentive for people to help us. " +
                "He also wants us to gather abyssal pearls for research purposes. I thought this " +
                "would be a good way of doing both!",
        )
        chatPlayer(quiz, "So you sell things in exchange for abyssal pearls?")
        chatNpc(
            happy,
            "Exactly! I've got some interesting things from the Wizards' Tower, along with some " +
                "cool stuff the Guardians of the Rift gave us. Want to take a look?",
        )
        offerTopics()
    }

    private suspend fun Dialogue.explainTemple() {
        chatPlayer(quiz, "Could you tell me more about this place.")
        chatNpc(
            neutral,
            "Well, I only really know what the Great Guardian told us. This is the Temple of the " +
                "Eye, or at least, what's left of it. It was built long ago to house the Eye, a " +
                "powerful Saradominist artefact.",
        )
        chatNpc(
            neutral,
            "Apparently, servants of some 'Fallen Empire' desired this artefact. However, in " +
                "their attempt to steal it, they accidently opened a rift into a deadly area of " +
                "the Abyss called the Scar.",
        )
        chatNpc(
            neutral,
            "Were it not for the Justiciar of the Lion, the rift would have endangered all of " +
                "Gielinor. She used the Eye to close it and then created the Guardians of the " +
                "Rift to protect this temple.",
        )
        chatNpc(
            neutral,
            "Of course, the rift is open again now, but with our help, the Guardians of the Rift " +
                "are keeping it under control.",
        )
        offerTrade()
    }

    private suspend fun Dialogue.offerTrade() {
        chatNpc(quiz, "Anyway, did you want to trade?")
        offerTopics()
    }

    /** The runes on offer follow the altars that the player's quests have opened. */
    private fun ProtectedAccess.trade() {
        val law = QuestRequirements.hasCompleted(player, "quest_trollstronghold")
        val death = QuestRequirements.hasCompleted(player, "quest_mourningsendpart2")
        val blood = QuestRequirements.hasCompleted(player, "quest_sinsofthefather")
        openOmnishop(
            when {
                law && death && blood -> "dbrow.gotr_reward_shop_all"
                law && death -> "dbrow.gotr_reward_shop_law_death"
                law && blood -> "dbrow.gotr_reward_shop_law_blood"
                death && blood -> "dbrow.gotr_reward_shop_death_blood"
                law -> "dbrow.gotr_reward_shop_law"
                death -> "dbrow.gotr_reward_shop_death"
                blood -> "dbrow.gotr_reward_shop_blood"
                else -> "dbrow.gotr_reward_shop_none"
            }
        )
    }

    private fun announceShortcut(opened: GotrShortcutRow) {
        find("npc.gotr_tamara_parent")
            ?.say("I've opened a portal to the huge guardian fragment mine to the ${opened.side}!")
    }

    private companion object {
        const val LANTERN_PEARLS = 1500

        val TAMARA_PAUSE = 20..25
        val CORDELIA_PAUSE = 25..30

        /** Every line with its share of the recorded shouts. */
        val TAMARA_PREPARATION =
            mapOf(
                "The essence piles here contain lots of rift guardian parts." to 1,
                "Remember to combine guardian fragments with pure essence!" to 2,
            )
        val TAMARA_FIGHT =
            mapOf(
                "The cells here can be used to power up barriers and rift guardians!" to 8,
                "Take uncharged cells with you to charge them at altars!" to 8,
                "Imbued essence can only be made at altars. Keep an eye out for the right altars " +
                    "to open!" to 5,
                "Don't forget that different cells produce different rift guardians!" to 1,
            )
        val CORDELIA_PREPARATION =
            mapOf(
                "We need shield barriers up before anything comes through that rift!" to 2,
                "We need to assemble rift guardian before those creatures arrive!" to 1,
            )
        val CORDELIA_FIGHT =
            mapOf(
                "We need to power up the Great Guardian!" to 3,
                "We need more rift guardians!" to 1,
                "We need to protect the Great Guardian!" to 1,
            )
    }
}
