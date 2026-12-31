package org.rsmod.content.minigames.mixology

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class EntranceScript @Inject constructor() : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(STAIRS_DOWN) { descend() }
        onOpLoc1(STAIRS_UP) {
            arriveDelay()
            fadeTeleport(LAB_LANDING_UP)
        }
        onOpNpc1(CLANILA) { startDialogue(it.npc) { smallTalk() } }
    }

    private suspend fun ProtectedAccess.descend() {
        arriveDelay()
        if (!player.introductionComplete && !clanilaAdmits()) {
            return
        }
        fadeTeleport(LAB_LANDING_DOWN)
    }

    private suspend fun ProtectedAccess.clanilaAdmits(): Boolean {
        var admitted = false
        startDialogue {
            clanila(angry, "Hey! Where do you think you're going?")
            chatPlayer(neutral, "I wanted to see what was down these stairs.")
            clanila(
                neutral,
                "We are the Alchemical Society and those stairs lead to our lab and production " +
                    "facilities.",
            )
            when {
                player.statBase("stat.herblore") < REQUIRED_HERBLORE -> {
                    chatPlayer(sad, "Oh... I think its best that I stay away then.")
                    mesbox("A Herblore level of $REQUIRED_HERBLORE is required to enter the lab.")
                }
                !QuestRequirements.hasCompleted(player, CHILDREN_OF_THE_SUN) -> {
                    chatPlayer(sad, "Oh... I think its best that I stay away then.")
                    mesbox("You need to have completed the Children of the Sun quest to enter.")
                }
                else -> {
                    chatPlayer(
                        happy,
                        "I'm actually quite skilled in Herblore. Would it be possible for me to " +
                            "join?",
                    )
                    clanila(
                        happy,
                        "You are? Well, we're always looking for new members, provided they have " +
                            "the aptitude needed. In that case, head on in and talk to Supervisor " +
                            "Lalo. He'll show you how everything works.",
                    )
                    player.introductionComplete = true
                    admitted = true
                }
            }
        }
        return admitted
    }

    private suspend fun Dialogue.smallTalk() {
        clanila(neutral, "Welcome to the Alchemical Society. What can I help you with?")
        var leaving = "Nothing. I'll be going now."
        while (true) {
            val topic =
                choice4(
                    "What is this place?",
                    1,
                    "What do you do around here?",
                    2,
                    "Can I buy some potions?",
                    3,
                    leaving,
                    4,
                )
            when (topic) {
                1 -> aboutPlace()
                2 -> aboutWork()
                3 -> aboutPotions()
                else -> {
                    chatPlayer(neutral, leaving)
                    return
                }
            }
            leaving = "Thanks! I'd better be going now."
        }
    }

    private suspend fun Dialogue.aboutPlace() {
        chatPlayer(quiz, "What is this place?")
        clanila(
            neutral,
            "This is the main facility of the Alchemical Society. We're an organisation who " +
                "fuse the forgotten teachings of the Old Ones with traditional Gielinorian " +
                "Herblore practices.",
        )
        clanila(
            neutral,
            "The lab under our feet allows us to fund our research by producing useful " +
                "products for the kingdom.",
        )
        chatPlayer(quiz, "So you do things differently to the druids of the mainland?")
        clanila(
            neutral,
            "In a way, but we very much respect Herblore as a profession and recognise that " +
                "whatever your druids do definitely works. Our goal is to advance the study of " +
                "Herblore, not replace it.",
        )
        clanila(
            neutral,
            "Anyway, I'm a little busy at the moment, but I'm sure some of the other lab " +
                "assistants would love to tell you more!",
        )
    }

    private suspend fun Dialogue.aboutWork() {
        chatPlayer(quiz, "What do you do around here?")
        clanila(
            neutral,
            "When I'm not working in the lab, I'm normally somewhere around here researching " +
                "or administrating our orders. There's an awful lot of paperwork to get through!",
        )
    }

    private suspend fun Dialogue.aboutPotions() {
        chatPlayer(quiz, "Can I buy some potions?")
        clanila(
            neutral,
            "We're not really a shop, so our products are not available to buy directly. " +
                "Everything we make gets shipped wholesale around the kingdom.",
        )
        clanila(
            neutral,
            "You look like the adventuring type anyway. I can't imagine our products would be " +
                "of much use to you.",
        )
    }

    private suspend fun Dialogue.clanila(mesanim: MesAnimType, text: String) {
        chatNpcSpecific("Clanila", CLANILA, mesanim, text)
    }

    private suspend fun ProtectedAccess.fadeTeleport(destination: CoordGrid) {
        fadeOverlay(
            startColour = 0,
            startTransparency = 255,
            endColour = 0,
            endTransparency = 0,
            clientDuration = FADE_CYCLES,
        )
        delay(2)
        telejump(destination)
        delay(1)
        fadeOverlay(
            startColour = 0,
            startTransparency = 0,
            endColour = 0,
            endTransparency = 255,
            clientDuration = FADE_CYCLES,
        )
        closeFadeOverlay(cycles = 2)
    }

    private companion object {
        const val STAIRS_DOWN = "loc.mm_lab_stairs_entry"
        const val STAIRS_UP = "loc.mm_lab_stairs"
        const val CLANILA = "npc.mm_lab_tech_02"
        const val CHILDREN_OF_THE_SUN = "quest_childrenofthesun"
        const val REQUIRED_HERBLORE = 60
        const val FADE_CYCLES = 50

        val LAB_LANDING_DOWN = CoordGrid(1388, 9313, 0)
        val LAB_LANDING_UP = CoordGrid(1388, 2918, 0)
    }
}
