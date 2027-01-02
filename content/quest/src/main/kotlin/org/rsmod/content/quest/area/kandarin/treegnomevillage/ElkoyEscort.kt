package org.rsmod.content.quest.area.kandarin.treegnomevillage

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.ORB
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_COMPLETE
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_FIND_WARLORD
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_ORB_FOUND
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_WARLORD_DEAD
import org.rsmod.content.quest.util.fadeToBlack
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Elkoy stands on both sides of the maze and leads the player through it. */
class ElkoyEscort @Inject constructor(private val quest: TreeGnomeVillageQuest) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(ELKOY_OUTSIDE) { startDialogue(it.npc) { talkOutside() } }
        onOpNpc1(ELKOY_VILLAGE) { startDialogue(it.npc) { talkInside() } }
        onOpNpc3(ELKOY_OUTSIDE) { leadIn() }
        onOpNpc3(ELKOY_VILLAGE) { leadOut() }
    }

    private suspend fun Dialogue.talkOutside() {
        when (quest.stage(player)) {
            0 -> {
                chatPlayer(happy, "Hello there.")
                chatNpc(happy, "Hello, welcome to our maze. I'm Elkoy the tree gnome.")
                chatPlayer(neutral, "I haven't heard of your sort.")
                aboutGnomes()
            }
            STAGE_STARTED -> {
                theyHaveTheOrb()
                chatNpc(
                    sad,
                    "The orb, they have the orb. We're doomed. Do you need me to show you " +
                        "back to the village?",
                )
                offerWayIn()
            }
            STAGE_ORB_FOUND -> talkAboutOrbOutside()
            STAGE_FIND_WARLORD -> {
                chatPlayer(happy, "Hello Elkoy.")
                chatNpc(sad, "Did you hear?")
                chatNpc(
                    sad,
                    "Khazard's men have pillaged the village! They slaughtered many, and " +
                        "took the other orbs in an attempt to lead us out of the maze. When will " +
                        "the misery end?",
                )
                chatNpc(quiz, "Would you like me to show you the way to the village?")
                offerWayIn(decline = "No thanks Elkoy.", declined = "Ok then, take care.")
            }
            STAGE_WARLORD_DEAD -> {
                hero()
                chatNpc(
                    happy,
                    "You saved us by returning the orbs of protection. I'm humbled and wish " +
                        "you well.",
                )
                chatNpc(happy, "Would you like me to show you the way to the village?")
                offerWayIn(decline = "No thanks Elkoy.", declined = "Ok then, take care.")
            }
            STAGE_COMPLETE -> {
                chatPlayer(happy, "Hello Elkoy.")
                chatNpc(
                    happy,
                    "Hi there, I hope life is treating you well. Would you like me to show " +
                        "you the way to the village?",
                )
                offerWayIn(decline = "No thanks Elkoy.", declined = "Ok then, take care.")
            }
            else -> {
                if (quest.hasOrb(player)) {
                    talkAboutOrbOutside()
                } else {
                    chatPlayer(neutral, "Hello.")
                    chatNpc(
                        sad,
                        "You must retrieve the orb, or the gnome village is doomed. Do you " +
                            "need me to show you through the maze?",
                    )
                    offerWayIn()
                }
            }
        }
    }

    private suspend fun Dialogue.talkInside() {
        when (quest.stage(player)) {
            0 -> {
                chatPlayer(happy, "Hello there.")
                chatNpc(happy, "Hello, welcome to our village. I'm Elkoy the tree gnome.")
                chatPlayer(neutral, "I haven't heard of your sort before.")
                aboutGnomes()
            }
            STAGE_STARTED -> {
                theyHaveTheOrb()
                chatNpc(
                    sad,
                    "The orb, they have the orb. We're doomed. Do you need me to show you " +
                        "through the maze?",
                )
                offerWayOut()
            }
            STAGE_ORB_FOUND -> talkAboutOrbInside()
            STAGE_FIND_WARLORD -> {
                chatPlayer(happy, "Hello Elkoy.")
                chatNpc(sad, "Did you hear?")
                chatNpc(
                    sad,
                    "Khazard's men have pillaged the village! They slaughtered many, and " +
                        "took the other orbs in an attempt to lead us out of the maze. When will " +
                        "the misery end?",
                )
                offerWayOut(
                    accept = "Can you show me out of the village?",
                    decline = "I'm very sorry.",
                )
            }
            STAGE_WARLORD_DEAD -> {
                hero()
                chatNpc(
                    happy,
                    "You saved us by returning the orbs of protection. I'm humbled and wish " +
                        "you well. Would you like me to show you through the maze?",
                )
                offerWayOut()
            }
            STAGE_COMPLETE -> {
                chatPlayer(happy, "Hello Elkoy.")
                chatNpc(
                    happy,
                    "Hi there, I hope life is treating you well. Would you like me to show " +
                        "you the way out of the village?",
                )
                offerWayOut()
            }
            else -> {
                if (quest.hasOrb(player)) {
                    talkAboutOrbInside()
                } else {
                    chatPlayer(neutral, "Hello.")
                    chatNpc(
                        sad,
                        "You must retrieve the orb, or the gnome village is doomed. Do you " +
                            "need me to show you through the maze?",
                    )
                    offerWayOut()
                }
            }
        }
    }

    private suspend fun Dialogue.aboutGnomes() {
        chatNpc(
            neutral,
            "There's not many of us left. Once you could find tree gnomes anywhere in the " +
                "world, now we hide in small groups to avoid capture.",
        )
        chatPlayer(quiz, "Capture by whom?")
        chatNpc(
            sad,
            "Tree gnomes have been hunted for so called 'fun' since as long as I can " +
                "remember.",
        )
        chatNpc(
            neutral,
            "Our main threat nowadays are General Khazard's troops. They know no mercy, but " +
                "are also very dense. They'll never find their way through our maze.",
        )
        chatNpc(happy, "Have fun.")
    }

    private suspend fun Dialogue.theyHaveTheOrb() {
        chatPlayer(happy, "Hello Elkoy.")
        chatNpc(sad, "Oh my! Oh my!")
        chatPlayer(quiz, "What's wrong?")
    }

    private suspend fun Dialogue.hero() {
        chatPlayer(happy, "Hello Elkoy.")
        chatNpc(happy, "You truly are a hero.")
        chatPlayer(happy, "Thanks.")
    }

    private suspend fun Dialogue.talkAboutOrbOutside() {
        chatPlayer(happy, "Hello Elkoy.")
        chatNpc(shocked, "You're back! And the orb?")
        if (ORB !in player.inv) {
            chatPlayer(sad, "No, I'm afraid not.")
            chatNpc(
                sad,
                "Please, we must have the orb if we are to survive. Do you need me to show " +
                    "you through the maze?",
            )
            offerWayIn()
            return
        }
        chatPlayer(happy, "I have it here.")
        chatNpc(
            happy,
            "You're our saviour. Please return it to the village and we are all saved. Would " +
                "you like me to show you the way to the village?",
        )
        offerWayIn(
            decline = "No thanks Elkoy.",
            declined = "Please, we must have the orb if we are to survive.",
        )
    }

    private suspend fun Dialogue.talkAboutOrbInside() {
        if (ORB !in player.inv) {
            chatPlayer(happy, "Hello Elkoy.")
            chatNpc(shocked, "You're back! And the orb?")
            chatPlayer(sad, "No, I'm afraid not.")
            chatNpc(
                sad,
                "Please, we must have the orb if we are to survive. Do you need me to show " +
                    "you through the maze?",
            )
            offerWayOut()
            return
        }
        chatPlayer(happy, "Hello Elkoy. I have the orb.")
        chatNpc(happy, "Take it to King Bolren, I'm sure he'll be pleased to see you.")
        offerWayOut(accept = "Can you show me out of the village?", decline = "Okay.")
    }

    private suspend fun Dialogue.offerWayIn(
        decline: String = "Not now, thanks.",
        declined: String? = null,
    ) {
        if (choice2("Yes please.", true, decline, false)) {
            chatPlayer(happy, "Yes please.")
            access.leadIn()
            return
        }
        chatPlayer(neutral, decline)
        if (declined != null) chatNpc(neutral, declined)
    }

    private suspend fun Dialogue.offerWayOut(
        accept: String = "Yes please.",
        decline: String = "Not now, thanks.",
    ) {
        if (choice2(accept, true, decline, false)) {
            chatPlayer(happy, accept)
            access.leadOut()
            return
        }
        chatPlayer(neutral, decline)
    }

    private suspend fun ProtectedAccess.leadIn() {
        val welcome =
            when (quest.stage(player)) {
                STAGE_FIND_WARLORD ->
                    "Here we are. Despite what has happened here, I hope you feel welcome."
                STAGE_WARLORD_DEAD -> "Here we are. Feel free to have a look around."
                STAGE_COMPLETE -> "Here we are. Feel free to have a look around."
                else -> if (quest.hasOrb(player)) WELCOME_WITH_ORB else PLEA
            }
        guide(THROUGH_THE_MAZE, VILLAGE, welcome)
    }

    private suspend fun ProtectedAccess.leadOut() {
        val farewell =
            when (quest.stage(player)) {
                STAGE_FIND_WARLORD -> "Please help us find the orbs."
                STAGE_WARLORD_DEAD -> "Here we are. Have a safe journey."
                STAGE_COMPLETE -> "Here we are. Have a safe journey."
                else -> if (quest.hasOrb(player)) FAREWELL_WITH_ORB else PLEA
            }
        guide(THROUGH_THE_MAZE, MAZE_ENTRANCE, farewell)
    }

    /** The king's assistant takes the player straight to the battlefield side of the maze. */
    suspend fun ProtectedAccess.leadOutForKing(line: String, darkTicks: Int = DARK_TICKS) {
        guide(OUT_OF_THE_MAZE, MAZE_ENTRANCE, line, darkTicks)
    }

    private suspend fun ProtectedAccess.guide(
        text: String,
        dest: CoordGrid,
        line: String,
        darkTicks: Int = DARK_TICKS,
    ) {
        mesboxNp(text)
        try {
            fadeToBlack()
            telejump(dest, TeleportType.Exempt)
            delay(darkTicks)
            fadeOverlay(
                startColour = 0,
                startTransparency = 0,
                endColour = 0,
                endTransparency = 255,
                clientDuration = FADE_CLIENT_DURATION,
            )
            startDialogue { chatNpcSpecific(ELKOY_NAME, ELKOY_HEAD, happy, line) }
        } finally {
            closeFadeOverlay(cycles = 1)
        }
    }

    private companion object {
        const val ELKOY_OUTSIDE = "npc.elkoy"
        const val ELKOY_VILLAGE = "npc.elkoy_village"
        const val ELKOY_HEAD = "npc.elkoy_2ops"
        const val ELKOY_NAME = "Elkoy"
        const val THROUGH_THE_MAZE = "Elkoy guides you through the maze."
        const val OUT_OF_THE_MAZE = "Elkoy guides you out of the maze."
        const val PLEA = "Please help us get our orb back."
        const val WELCOME_WITH_ORB =
            "Here we are. Take the orb to King Bolren, I'm sure he'll be pleased to see you."
        const val FAREWELL_WITH_ORB = "Please return with our orb soon."
        const val DARK_TICKS = 5
        const val FADE_CLIENT_DURATION = 50

        val VILLAGE = CoordGrid(2515, 3159, 0)
        val MAZE_ENTRANCE = CoordGrid(2504, 3191, 0)
    }
}
