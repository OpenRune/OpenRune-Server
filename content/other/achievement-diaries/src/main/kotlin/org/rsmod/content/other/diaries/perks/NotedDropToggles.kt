package org.rsmod.content.other.diaries.perks

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

/**
 * The elite noted drops a taskmaster can switch off, with that taskmaster's lines from the wiki
 * transcripts. A set varbit means the drops stay loose.
 */
internal enum class NotedDropToggles(
    val taskmaster: String,
    val claimed: String,
    val loose: String,
) {
    MetalBars(
        "npc.agilityarena_tickettrader",
        "varbit.karamja_elite_reward",
        "varbit.karamja_elite_reward_bars",
    ) {
        override fun option(noted: Boolean): String = "Can I change the metal dragons' bar drops?"

        override suspend fun Dialogue.talk(noted: Boolean) {
            chatPlayer(quiz, option(noted))
            val change =
                choice2(
                    if (noted) "Drop bars as items instead." else "Drop bars as banknotes instead.",
                    true,
                    "Okay.",
                    false,
                    title =
                        if (noted) "Bars are dropped as banknotes."
                        else "Bars are dropped as items.",
                )
            if (change) {
                setNoted(player, !noted)
            }
            val form = if (noted != change) "banknotes" else "normal items"
            chatNpc(
                happy,
                "Arrr, those metal dragons under Brimhaven will drop their bars as $form for ye.",
            )
        }
    },
    DagannothBones(
        "npc.viking_frem_diary",
        "varbit.fremennik_elite_reward",
        "varbit.diary_loose_dagannoth_bones",
    ) {
        override fun option(noted: Boolean): String = "About the Dagannoth Kings..."

        override suspend fun Dialogue.talk(noted: Boolean) {
            chatPlayer(quiz, option(noted))
            if (noted) {
                chatNpc(
                    neutral,
                    "Ah, yes. Because you've completed the elite tasks for the Fremennik " +
                        "Province, their bones will be noted for you.",
                )
                chatNpc(
                    neutral,
                    "If you'd prefer, I can change it so they will drop their bones as they " +
                        "normally would?",
                )
            } else {
                chatNpc(
                    neutral,
                    "Ah, yes. You wanted the bones from the Dagannoth Kings to remain unnoted " +
                        "when you killed them.",
                )
                chatNpc(neutral, "If you'd prefer, I can change them back to being noted instead?")
            }
            val change =
                if (noted) {
                    choice2("Yes, give me unnoted bones.", true, "No, keep the bones noted.", false)
                } else {
                    choice2("Yes, give me noted bones.", true, "No, keep the bones unnoted.", false)
                }
            if (!change) {
                chatNpc(neutral, "Very well. If you change your mind, come talk to me again.")
                return
            }
            setNoted(player, !noted)
            val result =
                if (noted) "they will drop their bones normally." else "their bones will be noted."
            chatNpc(neutral, "Very well. In future, when you kill a Dagannoth King, $result")
        }
    },
    DragonBones(
        "npc.lesser_fanatic_diary",
        "varbit.wilderness_elite_reward",
        "varbit.diary_loose_dragon_bones",
    ) {
        override fun option(noted: Boolean): String =
            if (noted) {
                "About the noted lava dragon bones I receive..."
            } else {
                "About the noted lava dragon bones I could receive..."
            }

        override suspend fun Dialogue.talk(noted: Boolean) {
            chatPlayer(quiz, option(noted))
            val change: String
            val keep: String
            if (noted) {
                chatNpc(
                    quiz,
                    "Ah, you would like to be able to bury them on the spot? Would you like to " +
                        "receive bones in their proper form, rather than as banknotes?",
                )
                change = "I'd prefer proper bones rather than banknotes."
                keep = "I'm happy getting the bones as banknotes."
            } else {
                chatNpc(
                    quiz,
                    "Ah, you would like to be able to carry lots of them? Banknotes are very " +
                        "convenient for that. Do you want to receive noted lava dragon bones?",
                )
                change = "I'd like to receive noted lava dragon bones!"
                keep = "I'm happy getting proper bones rather than banknotes."
            }
            if (choice2(change, true, keep, false)) {
                chatPlayer(happy, if (noted) change else "$change Not big and bulky proper bones!")
                setNoted(player, !noted)
                chatNpc(
                    happy,
                    "Very well, I have done that for you. Speak with me again if you change your " +
                        "mind.",
                )
            } else {
                chatPlayer(neutral, keep)
                chatNpc(neutral, "Very well. Speak with me again if you change your mind.")
            }
        }
    };

    abstract fun option(noted: Boolean): String

    abstract suspend fun Dialogue.talk(noted: Boolean)

    fun offeredTo(player: Player): Boolean = player.vars[claimed] != 0

    fun option(player: Player): String = option(isNoted(player))

    suspend fun Dialogue.talk() {
        talk(isNoted(player))
    }

    fun isNoted(player: Player): Boolean = player.vars[loose] == 0

    fun setNoted(player: Player, noted: Boolean) {
        VarPlayerIntMapSetter.set(player, loose, if (noted) 0 else 1)
    }

    companion object {
        fun of(taskmaster: String): NotedDropToggles? = entries.find { it.taskmaster == taskmaster }
    }
}
