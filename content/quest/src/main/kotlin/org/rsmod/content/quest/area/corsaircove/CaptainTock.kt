package org.rsmod.content.quest.area.corsaircove

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Captain Tock ashore: asking for help at the crossroads, and on his throne afterwards. */
class CaptainTock
@Inject
constructor(private val quest: CorsairCurse, private val scenes: CurseScenes) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.corsair_captain_crossroads") { startDialogue(it.npc) { crossroads() } }
        onOpNpc1("npc.corsair_captain_throne") { startDialogue(it.npc) { throne() } }
        onOpNpc1("npc.corsair_captain_throne_child") { startDialogue(it.npc) { throne() } }
    }

    private suspend fun Dialogue.throne() {
        tockChat(
            happy,
            "Arrr, 'tis the young $ladOrLass who helped save my crew from that scoundrel, " +
                "Ithoi! How be ye this fine day?",
        )
        while (true) {
            when (choice3(FINE, 1, WHAT_TO_DO, 2, GOODBYE, 3)) {
                1 -> {
                    chatPlayer(happy, FINE)
                    tockChat(
                        happy,
                        "Arrr, ye looks fine. Stiff in the spine, firm in the mind an' long in " +
                            "the leg. 'Tis good to see ye again.",
                    )
                }
                2 -> {
                    chatPlayer(quiz, WHAT_TO_DO)
                    tockChat(
                        happy,
                        "Well, ye could maybe explore the ogre caves. Arsen says the ogres be " +
                            "fearsome, though, so watch yer step. An' there be places for ye to " +
                            "train yer skills, over to the west.",
                    )
                    chatPlayer(neutral, "Thanks.")
                    return
                }
                else -> {
                    chatPlayer(neutral, GOODBYE)
                    return
                }
            }
        }
    }

    suspend fun Dialogue.crossroads() {
        when (player.curseStage) {
            CurseStage.NOT_STARTED -> tockOpener()
            CurseStage.STARTED -> setSail()
            else -> tockChat(neutral, TOCK_SHIP_LINE)
        }
    }

    private suspend fun Dialogue.tockOpener() {
        tockChat(sad, "Ahoy, young $ladOrLass.")
        tockChat(
            sad,
            "Ahoy, young $ladOrLass. Might ye be able to help me, perhaps? I be in a spot of " +
                "bother.",
        )

        while (true) {
            when (choice3("Who are you?", 1, "What kind of help do you need?", 2, TOCK_REFUSE, 3)) {
                1 -> tockWhoAreYou()
                2 -> {
                    tockExplainsTheCurse()
                    return
                }
                else -> {
                    chatPlayer(bored, TOCK_REFUSE)
                    tockChat(sad, "Arrr. Some other time, perhaps...")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.tockWhoAreYou() {
        chatPlayer(quiz, "Who are you?")
        tockChat(
            happy,
            "I be the Corsair Captain! Captain of the Corsairs of Corsair Cove! My gallant band " +
                "of corsairs are famed in song and story among all seafarers.",
        )
        when (choice2(NEVER_HEARD, 1, TELL_ME_MORE, 2)) {
            1 -> {
                chatPlayer(neutral, NEVER_HEARD)
                tockChat(
                    neutral,
                    "Arrr... well, ye can boast of yer ignorance if ye likes, but it don't make " +
                        "ye sound smarter.",
                )
                chatPlayer(angry, "...")
                tockChat(
                    neutral,
                    "Well, as I were saying, young $ladOrLass, I be in a spot of bother, and I " +
                        "thought ye might be able to help.",
                )
            }
            else -> {
                chatPlayer(happy, TELL_ME_MORE)
                tockChat(
                    neutral,
                    "Well, as I were saying, young $ladOrLass, I be in a spot of bother, and I " +
                        "thought ye might be able to help.",
                )
            }
        }
    }

    private suspend fun Dialogue.tockExplainsTheCurse() {
        chatPlayer(quiz, "What kind of help do you need?")
        tockChat(
            sad,
            "It be about my crew. They be a lazy bunch at times, but they be stout in the heart " +
                "and strong in the arm, and they don't deserve what's happened to them...",
        )
        tockChat(
            shifty,
            "It be a curse! A curse has been laid upon my crew! That's the only thing it can be.",
        )
        tockChat(
            sad,
            "So I need a young $ladOrLass such as yerself to find a way to lift the curse. " +
                "Will ye help me?",
        )

        if (player.combatLevel < RECOMMENDED_COMBAT) {
            mesbox(
                "Before starting this quest, be aware that your combat level is lower than the " +
                    "recommended level of $RECOMMENDED_COMBAT."
            )
        }

        val accept = choice2("Yes.", true, "No.", false, title = "Start The Corsair Curse quest?")
        if (!accept) {
            chatPlayer(bored, TOCK_REFUSE)
            tockChat(sad, "Arrr. Some other time, perhaps...")
            return
        }

        quest.start(access)

        chatPlayer(happy, "Sure, I'll try to help with your curse.")
        tockChat(
            happy,
            "Arrr! Thanks, young $ladOrLass. And a worthy $ladOrLass ye must surely be, brave in " +
                "the heart and stiff in the spine.",
        )

        setSail()
    }

    private suspend fun Dialogue.setSail() {
        chatNpcSpecificNp("Captain Tock", CAPTAIN_TOCK, neutral, TOCK_SHIP_LINE)
        try {
            access.showShip()
            tockChat(neutral, TOCK_SHIP_LINE)
            chatPlayer(
                happy,
                "West of Rimmington, you say?<br>Okay, I'll meet you on board your ship there.",
            )
            player.curseStage = CurseStage.TOCK_SAILED_AHEAD
            access.soundSynth("synth.royal_footsteps")
            mesbox("Captain Tock swaggers off towards Rimmington.")
        } finally {
            access.closeFadeOverlayNow()
        }
    }

    private suspend fun ProtectedAccess.showShip() {
        val exit = player.coords
        fadeOut(QUICK_FADE)
        delay(1)
        with(scenes) {
            visit(exit) {
                hideHud()
                vanish()
                telejump(OVERLOOK)
                delay(1)
                camMoveToV3(CoordGrid(2943, 3224), HIGH, SNAP, SNAP_EASE)
                camLookAtV3(CoordGrid(2928, 3224), LOW, SNAP, SNAP_EASE)
                delay(1)
                camMoveToV3(CoordGrid(2926, 3224), HIGH, rate = 6, rate2 = 0)
                camLookAtV3(CoordGrid(2911, 3224), LOW, rate = 6, rate2 = 0)
                fadeIn()
                delay(9)
                camLookAtV3(CoordGrid(2911, 3227), LOW, rate = 1, rate2 = 0)
                delay(9)
                fadeOut(QUICK_FADE)
                delay(1)
                bringBack(exit)
                delay(1)
                fadeIn()
            }
        }
    }

    private companion object {
        const val FINE = "I'm fine, thanks."
        const val WHAT_TO_DO = "What is there to do here?"
        const val GOODBYE = "Eh, goodbye."
        const val NEVER_HEARD = "I've never heard of you."
        const val TELL_ME_MORE = "That's very interesting; do tell me more."
        const val TOCK_REFUSE = "No, I'm not available."
        const val TOCK_SHIP_LINE =
            "Now, I've a ship moored west of Rimmington. Come and meet me on board, and we'll " +
                "set off to Corsair Cove."
        const val RECOMMENDED_COMBAT = 20

        const val HIGH = 800
        const val LOW = 100
        const val SNAP = 232
        const val SNAP_EASE = 100

        val OVERLOOK = CoordGrid(2918, 3231)
    }
}
