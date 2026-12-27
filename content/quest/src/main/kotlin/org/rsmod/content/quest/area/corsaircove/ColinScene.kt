package org.rsmod.content.quest.area.corsaircove

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

/** Colin's flashback of the night he spotted his mermaid through Ithoi's telescope. */
class ColinScene @Inject constructor(private val scenes: CurseScenes) {
    suspend fun play(dialogue: Dialogue) {
        with(dialogue) {
            with(scenes) {
                access.restoringMusic {
                    access.hushMusic()
                    access.fadeOut()
                    chatNpcSpecificNp(
                        COLIN,
                        COLIN_TYPE,
                        neutral,
                        "I was using Ithoi's telescope...",
                    )
                    delay(2)
                    val exit = player.coords
                    if (access.perform(HUT, exit) { flashback(this, exit) }) {
                        delay(1)
                        player.curseColin = CurseColin.INTERVIEWED
                        chatNpcSpecific(
                            COLIN,
                            COLIN_TYPE,
                            sad,
                            "Perhaps you can find the mermaid and tell her I'm very sorry I was " +
                                "rude to her. Then maybe she'll lift the curse.",
                        )
                    }
                }
            }
        }
    }

    private suspend fun Dialogue.flashback(set: CurseSet, exit: CoordGrid) =
        with(access) {
            with(set) {
                hideHud()
                vanish()
                enter(PLAYER)
                val colin = cast(COLIN_TYPE, DOORWAY, Direction.East)
                delay(2)
                cut(CurseCamera(CoordGrid(2527, 2824, 1), 700, CoordGrid(2527, 2839, 1), 350))
                delay(1)
                fadeOverlay(BLACK, OPAQUE, NIGHT, DIM, NIGHT_FADE)
                moveCamera(CoordGrid(2527, 2828, 1), 700)
                jingle("jingle.brain_op_jingle")
                colinSays(laugh, "Such a beautiful night!")
                colin.stroll(TELESCOPE)
                delay(2)
                colinSays(happy, "What lands lie beyond the dim horizon, I wonder...")
                colin.look(SEA)
                colin.anim("seq.human_use_wom_telecope")
                delay(3)
                cut(CLOSE)
                colinSays(confused, "Eh?")
                delay(1)
                colin.anim("seq.emote_think")
                colinSays(confused, "What was that?<br>I'd better have another look.")
                moveCamera(CoordGrid(2523, 2830, 1), 700)
                delay(1)
                colin.become(COLIN_AT_TELESCOPE)
                colin.anim("seq.human_use_wom_telecope_start")
                delay(2)
                colinSays(shocked, "Is that what I think it is?")
                delay(1)
                colinSays(
                    shocked,
                    "It's so dark out there, but I think...<br>... yes, I'm quite sure...",
                )
                delay(2)
                colin.resetTransmog()
                colin.anim("seq.human_use_wom_telecope_end")
                moveCamera(CoordGrid(2523, 2831, 1), 650)
                jingle("jingle.first_sunshine")
                colinSays(happy, "... yes, it's a mermaid! She's beautiful!")
                cut(CALLING)
                delay(1)
                colin.anim("seq.emote_wave")
                colinSays(quiz, "Hello?")
                delay(2)
                colin.anim("seq.emote_beckon")
                colinSays(quiz, "Can you hear me?")
                delay(2)
                colin.anim("seq.emote_cheer")
                jingle("jingle.refrain_start")
                colinSays(happy, "You're the most lovely person I've ever seen!")
                delay(2)
                colin.anim("seq.human_use_wom_telecope")
                cut(CLOSE)
                delay(3)
                colinSays(
                    happy,
                    "I can see you moving your arms, but it's very dark.<br>Are you waving to me?",
                )
                delay(2)
                colin.anim("seq.emote_wave")
                cut(CALLING)
                delay(4)
                colin.anim("seq.emote_blow_kiss")
                soundSynth("synth.kiss", delay = 5)
                colinSays(happy, "<col=0000ff>*kiss*</col>")
                delay(4)
                colinSays(quiz, "Hello?")
                delay(2)
                colin.become(COLIN_AT_TELESCOPE)
                colin.anim("seq.human_use_wom_telecope_start")
                cut(CLOSE)
                delay(3)
                colinSays(sad, "Oh, no, I think she's gone away.<br>Did I put her off?")
                colinSays(
                    confused,
                    "Maybe she doesn't like strangers shouting about her appearance and " +
                        "blowing kisses at her. That might have been rude of me.",
                )
                moveCamera(CoordGrid(2516, 2827, 1), 1300, rate = 2)
                fadeOverlay(NIGHT, DIM, BLACK, OPAQUE, NIGHT_FADE)
                jingle("jingle.grim_wrong_answer")
                colinSays(
                    sad,
                    "I hope she's not angry.<br>Ithoi says mermaids can be dangerous.",
                )
                blackOut()
                delay(1)
                with(scenes) { bringBack(exit) }
                delay(1)
                fadeIn()
            }
        }

    private suspend fun Dialogue.colinSays(mood: MesAnimType, text: String) {
        chatNpcSpecific(COLIN, COLIN_TYPE, mood, text)
        access.emptyBox()
    }

    private companion object {
        const val COLIN = "Cabin Boy Colin"
        const val COLIN_TYPE = "npc.corscurs_cabinboy"
        const val COLIN_AT_TELESCOPE = "npc.corscurs_cabinboy_telescope"

        const val NIGHT = 54
        const val DIM = 150
        const val NIGHT_FADE = 60
        const val BLACK = 0
        const val OPAQUE = 0

        val PLAYER = CoordGrid(2528, 2841, 1)
        val DOORWAY = CoordGrid(2527, 2836, 1)
        val TELESCOPE = CoordGrid(2528, 2836, 1)
        val SEA = CoordGrid(2528, 2835, 1)
        val CLOSE =
            CurseCamera(CoordGrid(2523, 2831, 1), 650, CoordGrid(2540, 2844, 1), 350)

        val CALLING =
            CurseCamera(CoordGrid(2524, 2834, 1), 400, CoordGrid(2540, 2839, 1), 350)

        val HUT: RegionTemplate =
            RegionTemplate.create {
                copyAllLevels(copyZoneX = 313, copyZoneZ = 353) {
                    zoneWidth = 6
                    zoneLength = 7
                }
            }
    }
}
