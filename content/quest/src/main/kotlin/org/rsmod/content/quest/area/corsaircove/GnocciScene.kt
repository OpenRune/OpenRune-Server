package org.rsmod.content.quest.area.corsaircove

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.game.entity.Npc
import org.rsmod.game.map.Direction
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid

/** Gnocci's flashback of the doll he fished up, and buried on the beach. */
class GnocciScene
@Inject
constructor(private val scenes: CurseScenes, private val worldQueues: WorldQueueList) {
    suspend fun play(dialogue: Dialogue) {
        with(dialogue) {
            with(scenes) {
                access.restoringMusic {
                    access.hushMusic()
                    access.fadeOut()
                    chatNpcSpecificNp(GNOCCI, GNOCCI_TYPE, neutral, "I was fishing...")
                    delay(2)
                    val exit = player.coords
                    if (access.perform(SHORE, exit) { flashback(this, exit) }) {
                        chatNpcSpecific(GNOCCI, GNOCCI_TYPE, sad, BURIED_HER)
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
                val gnocci = cast(FISHING, FISHING_SPOT, Direction.South)
                delay(2)
                cut(CurseCamera(CoordGrid(2499, 2833), 800, CoordGrid(2505, 2837), 200))
                delay(1)
                fadeIn()
                moveCamera(CoordGrid(2503, 2830), 280, rate = 3)
                jingle("jingle.brain_op_jingle")
                fish(gnocci, set)
                gnocciSays(happy, "Let's see what I can find for the boys tonight.")
                gnocciSays(happy, "C'mon little lobsters, come to Gnocci!")
                gnocciSays(mesanim(CHANT), "Obby-lobby obby-lobby oi oi oi!")
                fadeOut(QUICK_FADE)
                delay(1)
                resetTransmog()
                chatPlayer(shifty, "'obby-lobby' - what?")
                vanish()
                gnocciSays(
                    angry,
                    "It's a traditional lobster-fishing chant handed down by my ancestors. " +
                        "Don't interrupt.",
                )
                jingle("jingle.brain_op_jingle")
                fadeIn()
                gnocciSays(
                    sad,
                    "C'mon little lobsters.<br>We don't want to keep the Captain waiting!<br>" +
                        "He'll get angry with me again.",
                )
                delay(1)
                cut(CurseCamera(CoordGrid(2504, 2841), 220, CoordGrid(2505, 2835), 170))
                delay(1)
                gnocci.become(GNOCCI_TYPE)
                gnocci.anim("seq.dust_hands_play")
                gnocciSays(quiz, "Ooh, what's this?<br>This isn't a lobster.")
                moveCamera(CoordGrid(2505, 2839), 220)
                delay(2)
                gnocci.anim("seq.dust_hands_play", delay = 30)
                gnocciSays(
                    confused,
                    "Looks more like a child's toy.<br>But - no, it can't be...",
                )
                gnocciSays(shocked, "Is it moving?")
                gnocci.look(CoordGrid(2505, 2841))
                gnocciSays(worried, "She's moving!<br>SHE'S POSSESSED!<br>HELP!")
                delay(1)
                gnocci.anim("seq.emote_panic_flap")
                jingle("jingle.brain_fainting_jingle")
                soundSynth(CLOCKWORK, loops = 7, delay = 15)
                delay(1)
                runClientScript(DOLL_JUMPS_OUT)
                delay(6)
                gnocci.jump(BURIAL_SPOT)
                gnocci.become(DIGGING)
                gnocci.look(CoordGrid(2504, 2839))
                cut(CurseCamera(CoordGrid(2510, 2835), 350, CoordGrid(2504, 2840), 200))
                delay(2)
                gnocci.anim("seq.human_dig")
                soundSynth("synth.digspade")
                delay(2)
                for ((index, tile) in ESCAPE.withIndex()) {
                    gnocci.step(tile)
                    if (index == 1) {
                        chatNpcSpecificNp(GNOCCI, GNOCCI_TYPE, sad, BURIED_HER)
                    }
                    if (index < ESCAPE.lastIndex) {
                        delay(1)
                    }
                }
                jingle("jingle.grim_wrong_answer")
                fadeOut()
                delay(2)
                with(scenes) { bringBack(exit) }
                player.curseGnocci = CurseGnocci.INTERVIEWED
                fadeIn()
            }
        }

    private fun fish(gnocci: Npc, set: CurseSet) {
        if (gnocci in set && gnocci.transmog == null) {
            gnocci.anim(LOBSTER_FISHING)
            worldQueues.add(FISHING_TICKS) { fish(gnocci, set) }
        }
    }

    private suspend fun Dialogue.gnocciSays(mood: MesAnimType, text: String) {
        chatNpcSpecific(GNOCCI, GNOCCI_TYPE, mood, text)
        access.emptyBox()
    }

    companion object {
        const val CLOCKWORK = "synth.poh_clockwork"

        val BURIAL_SPOT = CoordGrid(2505, 2839)

        private const val GNOCCI = "Gnocci the Cook"
        private const val GNOCCI_TYPE = "npc.corscurs_cook"
        private const val FISHING = "npc.corscurs_cook_fishing"
        private const val DIGGING = "npc.corscurs_cook_digging"
        private const val LOBSTER_FISHING = "seq.human_lobster"
        private const val FISHING_TICKS = 4
        private const val CHANT = "mesanim.corsair_curse_chant"
        private const val DOLL_JUMPS_OUT = 2085
        private const val BURIED_HER =
            "I buried Her in the sand, by that tree, to the west.<br>But I still feel Her eyes " +
                "staring into my soul.<br>Please find Her, and kill the demon inside!"

        private val PLAYER = CoordGrid(2500, 2840)
        private val FISHING_SPOT = CoordGrid(2505, 2836)
        private val ESCAPE =
            listOf(
                CoordGrid(2507, 2839),
                CoordGrid(2509, 2839),
                CoordGrid(2511, 2839),
                CoordGrid(2513, 2839),
            )

        private val SHORE: RegionTemplate =
            RegionTemplate.create {
                copyAllLevels(copyZoneX = 311, copyZoneZ = 352) {
                    zoneWidth = 5
                    zoneLength = 6
                }
            }
    }
}
