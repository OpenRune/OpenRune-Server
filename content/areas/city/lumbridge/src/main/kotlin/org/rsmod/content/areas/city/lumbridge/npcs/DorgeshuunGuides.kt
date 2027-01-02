package org.rsmod.content.areas.city.lumbridge.npcs

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private const val IRON_ORE = "obj.iron_ore"
private const val SILVER_ORE = "obj.silver_ore"

private const val LOST_TRIBE = "quest_losttribe"
private const val DEATH_TO_THE_DORGESHUUN = "quest_deathtothedorgeshuun"
private const val LOST_TRIBE_COMPLETE = 11
private const val DORGESHUUN_COMPLETE = 12
private const val DARTOG_PRESENT = 13

private const val FADE_CYCLES = 50

private var Player.lostTribe by intVarBit("varbit.lost_tribe_quest")
private var Player.dorgeshuunQuest by intVarBit("varbit.dttd_main")

/**
 * Kazgar, Mistag and Dartog lead players between Lumbridge Castle's cellar, the Dorgeshuun mines
 * and the water mill's cellar. They only stand there, or show their extra options, once the quest
 * varbits say so, which [openTunnels] lifts for players whose quests count as completed.
 */
class DorgeshuunGuides @Inject constructor(private val objRepo: ObjRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onPlayerLogin { player.openTunnels() }

        for (kazgar in listOf("npc.lost_tribe_guide_2ops", "npc.lost_tribe_guide_3ops")) {
            onOpNpc1(kazgar) { startDialogue(it.npc) { kazgar() } }
            onOpNpc3(kazgar) { guideTo(MINES, KAZGAR) }
        }
        onOpNpc4("npc.lost_tribe_guide_3ops") { guideTo(WATERMILL_FROM_CASTLE, KAZGAR) }

        for (mistag in listOf("npc.lost_tribe_mistag_2ops", "npc.lost_tribe_mistag_3ops")) {
            onOpNpc1(mistag) { startDialogue(it.npc) { mistag() } }
            onOpNpc3(mistag) { guideTo(CASTLE, MISTAG) }
        }
        onOpNpc4("npc.lost_tribe_mistag_3ops") { guideTo(WATERMILL_FROM_MINES, MISTAG) }

        onOpNpc1("npc.dttd_maze_guide_there") { startDialogue(it.npc) { dartog() } }
        onOpNpc3("npc.dttd_maze_guide_there") { guideTo(MINES, DARTOG) }
        onOpNpc4("npc.dttd_maze_guide_there") { guideTo(CASTLE, DARTOG) }
    }

    private fun Player.openTunnels() {
        if (QuestRequirements.hasCompleted(this, LOST_TRIBE)) {
            lostTribe = maxOf(lostTribe, LOST_TRIBE_COMPLETE)
        }
        if (QuestRequirements.hasCompleted(this, DEATH_TO_THE_DORGESHUUN)) {
            lostTribe = maxOf(lostTribe, DORGESHUUN_COMPLETE)
            dorgeshuunQuest = maxOf(dorgeshuunQuest, DARTOG_PRESENT)
        }
    }

    private suspend fun ProtectedAccess.guideTo(destination: CoordGrid, guideLine: String) {
        spam(guideLine)
        fadeOverlay(0, 255, 0, 0, FADE_CYCLES)
        ifClose()
        delay(3)
        telejump(destination)
        val arrival = mapClock
        loadDelay()
        if (mapClock == arrival) {
            delay(1)
        }
        fadeOverlay(0, 0, 0, 255, FADE_CYCLES)
        closeFadeOverlay()
    }

    private suspend fun Dialogue.kazgar() {
        chatNpc(neutral, "Hello, surface-dweller.")
        when (menu(kazgarTopics("Who are you?" to Topic.Who, "Good bye, cave-dweller." to Topic.Bye))) {
            Topic.Who -> {
                chatPlayer(quiz, "Who are you?")
                chatNpc(
                    neutral,
                    "Mistag posted me here when surface-dwellers started visiting the mine. If you " +
                        "have business in the Dorgeshuun mines I will guide you through the tunnels.",
                )
                kazgarTrip(menu(kazgarTopics(null, "Maybe some other time." to Topic.Later)))
            }
            Topic.Mines -> kazgarTrip(Topic.Mines)
            Topic.Watermill -> kazgarTrip(Topic.Watermill)
            else -> chatPlayer(happy, "Good bye, cave-dweller.")
        }
    }

    private fun Dialogue.kazgarTopics(
        first: Pair<String, Topic>?,
        last: Pair<String, Topic>,
    ): List<Pair<String, Topic>> = buildList {
        first?.let(::add)
        add(TO_MINES to Topic.Mines)
        if (player.lostTribe >= DORGESHUUN_COMPLETE) {
            add(TO_WATERMILL to Topic.Watermill)
        }
        add(last)
    }

    private suspend fun Dialogue.kazgarTrip(topic: Topic) {
        when (topic) {
            Topic.Mines -> {
                chatPlayer(quiz, TO_MINES)
                if (player.lostTribe >= DORGESHUUN_COMPLETE) {
                    chatNpc(happy, "Of course! You're always welcome in our mines!")
                } else {
                    chatNpc(happy, "All right. Follow me.")
                }
                access.guideTo(MINES, KAZGAR)
            }
            Topic.Watermill -> {
                chatPlayer(quiz, TO_WATERMILL)
                chatNpc(happy, "Of course!")
                access.guideTo(WATERMILL_FROM_CASTLE, KAZGAR)
            }
            else -> chatPlayer(neutral, "Maybe some other time.")
        }
    }

    private suspend fun Dialogue.dartog() {
        chatNpc(neutral, "Hello, surface-dweller. Can I help you?")
        when (
            menu(
                "Who are you?" to Topic.Who,
                TO_MINES to Topic.Mines,
                "Can you show me the way to Lumbridge Castle cellar?" to Topic.Castle,
                "I'm fine, thanks." to Topic.Bye,
            )
        ) {
            Topic.Who -> {
                chatPlayer(quiz, "Who are you?")
                // UNVERIFIED: this answer and the goodbye below come from the wiki's transcript.
                chatNpc(
                    neutral,
                    "The council posted me here to guard this new tunnel. I can also give you " +
                        "directions through the tunnels. A hero like you is always welcome in our " +
                        "mines!",
                )
            }
            Topic.Mines -> {
                chatPlayer(quiz, TO_MINES)
                chatNpc(happy, "Of course! You're always welcome in our mines!")
                access.guideTo(MINES, DARTOG)
            }
            Topic.Castle -> {
                chatPlayer(quiz, "Can you show me the way to Lumbridge Castle cellar?")
                chatNpc(happy, "Of course!")
                access.guideTo(CASTLE, DARTOG)
            }
            else -> chatPlayer(neutral, "I'm fine, thanks.")
        }
    }

    private suspend fun Dialogue.mistag() {
        chatNpc(neutral, "Hello, friend?")
        val topics = buildList {
            add("Can I sell you some ore?" to Topic.Ore)
            add("Why do the Dorgeshuun live underground?" to Topic.History)
            add("What happened to your arm?" to Topic.Arm)
            add("Can you show me the way out of the mines?" to Topic.Castle)
            if (player.lostTribe >= DORGESHUUN_COMPLETE) {
                add(TO_WATERMILL to Topic.Watermill)
            }
        }
        when (menu(topics)) {
            Topic.Ore -> buyOre()
            Topic.History -> history()
            Topic.Arm -> {
                chatPlayer(quiz, "What happened to your arm?")
                chatNpc(sad, "I lost it in a mining accident a few years ago.")
                chatNpc(
                    neutral,
                    "This area is very unstable. That's why we put markers on the wall showing the " +
                        "safest path.",
                )
            }
            Topic.Castle -> {
                chatPlayer(quiz, "Can you show me the way out of the mines?")
                chatNpc(happy, "Certainly. Come back soon!")
                access.guideTo(CASTLE, MISTAG)
            }
            else -> {
                chatPlayer(quiz, TO_WATERMILL)
                chatNpc(happy, "Certainly. Come back soon!")
                access.guideTo(WATERMILL_FROM_MINES, MISTAG)
            }
        }
    }

    private suspend fun Dialogue.buyOre() {
        chatPlayer(quiz, "Can I sell you some ore?")
        val iron = player.inv.count(IRON_ORE)
        val silver = player.inv.count(SILVER_ORE)
        if (iron + silver == 0) {
            chatNpc(
                happy,
                "Certainly. I will buy any iron or silver ore you mine. Speak to me again when you " +
                    "have some.",
            )
            return
        }
        chatNpc(
            neutral,
            "I will give you ${mistagOrePrice(iron, silver)} gold pieces for the ore you are " +
                "carrying.",
        )
        if (menu("Okay" to true, "No" to false)) {
            chatPlayer(neutral, "Okay.")
            access.sellOreToMistag(objRepo, iron, silver)
        } else {
            chatPlayer(neutral, "No.")
        }
    }

    private suspend fun Dialogue.history() {
        chatPlayer(quiz, "Why do the Dorgeshuun live underground?")
        chatNpc(
            neutral,
            "Our ancient legends say that goblins were created by an evil god in order to fight in a " +
                "huge war. This god sent the Dorgeshuun tribe to fight a battle where all would die.",
        )
        chatNpc(
            neutral,
            "But our ancestors escaped by hiding in a deep hole in the ground where our god could " +
                "not find us. Eventually an earthquake sealed the hole and they were forever safe.",
        )
        val warIsOver =
            menu(
                "The war is over now, so you can return to the surface." to true,
                "What was the name of your god?" to false,
            )
        if (warIsOver) {
            chatPlayer(happy, "The war is over now, so you can return to the surface.")
            chatNpc(
                sad,
                "Even if the gods are no longer at war, I find it hard to believe that a tribe of " +
                    "peaceful goblins would be safe above. I have heard of humans coming down into " +
                    "the caves to slaughter our people!",
            )
            chatNpc(
                happy,
                "But even if we could return, we would not want to. We are adapted to living " +
                    "underground, and we have built a home for ourselves that we do not want to leave.",
            )
        } else {
            chatPlayer(quiz, "What was the name of your god?")
            chatNpc(
                shifty,
                "Our ancestors did not speak his name, thinking that to do so would attract his " +
                    "attention. His name has been unspoken for so long that it is now entirely " +
                    "forgotten.",
            )
            chatNpc(
                neutral,
                "That is for the best. We have survived perfectly well without gods, and we do not " +
                    "want a return to the old ways.",
            )
        }
    }

    private enum class Topic {
        Who,
        Mines,
        Castle,
        Watermill,
        Ore,
        History,
        Arm,
        Later,
        Bye,
    }

    private companion object {
        private val MINES = CoordGrid(3309, 9613, 0)
        private val CASTLE = CoordGrid(3235, 9610, 0)
        private val WATERMILL_FROM_CASTLE = CoordGrid(3242, 9648, 0)
        private val WATERMILL_FROM_MINES = CoordGrid(3245, 9645, 0)

        private const val KAZGAR = "Kazgar shows you the way through the tunnels."
        private const val MISTAG = "Mistag shows you the way through the tunnels."
        private const val DARTOG = "Dartog shows you the way through the tunnels."

        private const val TO_MINES = "Can you show me the way to the mines?"
        private const val TO_WATERMILL = "Can you show me the way to the water mill cellar?"
    }
}

/** Mistag pays 80% of an ore's value, 13.6 coins for iron and 60 for silver, rounded down. */
public fun mistagOrePrice(iron: Int, silver: Int): Int = (iron * 136 + silver * 600) / 10

public fun ProtectedAccess.sellOreToMistag(
    objRepo: ObjRepository,
    iron: Int,
    silver: Int,
): Boolean {
    val taken =
        player.invTransaction(inv) {
            val target = select(inv)
            if (iron > 0) delete(target, IRON_ORE.asRSCM(RSCMType.OBJ), iron)
            if (silver > 0) delete(target, SILVER_ORE.asRSCM(RSCMType.OBJ), silver)
        }
    if (!taken.success) {
        return false
    }
    player.invAddOrDrop(objRepo, "obj.coins", mistagOrePrice(iron, silver))
    return true
}
