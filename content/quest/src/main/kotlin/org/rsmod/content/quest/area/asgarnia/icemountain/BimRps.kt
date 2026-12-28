package org.rsmod.content.quest.area.asgarnia.icemountain

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Npc
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

enum class BimSign(val label: String) {
    Rock("rock"),
    Paper("paper"),
    Scissors("scissors"),
    ;

    /** The sign this one beats. */
    val beats: BimSign
        get() =
            when (this) {
                Rock -> Scissors
                Paper -> Rock
                Scissors -> Paper
            }

    /** The sign that beats this one. */
    val losesTo: BimSign
        get() = entries.first { it.beats == this }
}

/** The best of three upstairs in the Rising Sun Inn. Burntof wins every round and loses anyway. */
class BimRps @Inject constructor(private val scenes: BimScenes) {
    suspend fun play(access: ProtectedAccess) =
        with(access) {
            val set = scenes.open(player, INN, BAR) ?: return
            with(set) {
                perform(scenes) {
                    emptyBox()
                    fadeOut()
                    delay(3)
                    hideHud()
                    midiSong("midi.arrival")
                    enter(PLAYER_SEAT, facing = BURNTOF_SEAT)
                    val burntof = cast(BURNTOF, BURNTOF_SEAT, facing = PLAYER_SEAT)
                    delay(1)
                    cut(CAMERA)
                    fadeIn()
                    delay(1)
                    startDialogue {
                        explainRules()
                        firstRound(burntof)
                        secondRound(burntof)
                        thirdRound(burntof)
                    }
                    serveBeer(set, burntof)
                    leave(scenes, BAR)
                    delay(3)
                }
            }
            fadeIn()
            startDialogue {
                recruitedLine(
                    "That was interesting, but that's Burntof recruited. On to the next person.",
                )
            }
            closeFadeOverlayNow()
        }

    private suspend fun Dialogue.explainRules() {
        burntof(
            "The rulesh are ash followsh. We both pick a shign to show and then shay 'rock, " +
                "paper, shcissors.' After schissors, we show our shigns.",
        )
        burntof("Thish ish a besht of three game. Nowsh, pick what you are going to shhhow.")
    }

    private suspend fun Dialogue.firstRound(burntof: Npc) {
        val sign = throwSigns(burntof, round = 1) { it.losesTo }
        burntof("Looksh like you win the firsht round.")
        chatPlayer(quiz, "But...? I put out ${sign.label}?")
        burntof("Yesh, and I put out *hic* ${sign.beats.label}... I think.")
        chatPlayer(quiz, "Okay then... I guess the first round goes to me.")
    }

    private suspend fun Dialogue.secondRound(burntof: Npc) {
        val sign = throwSigns(burntof, round = 2) { it.beats }
        chatPlayer(happy, "I won! That's two rounds to me, so you have to help.")
        burntof("Hooold it right there *hic* bud, I thinksh I won that round...")
        chatPlayer(quiz, "But ${sign.label} beats ${sign.beats.label}?")
        burntof("Yesh, that is correct, but you chose ${sign.beats.beats.label}. So I win.")
        chatPlayer(angry, "Whatever, let's just play the last round.")
    }

    private suspend fun Dialogue.thirdRound(burntof: Npc) {
        val sign = throwSigns(burntof, round = 3) { it.losesTo }
        burntof("Well, it looksh like I win, sho I don't have to help you out.")
        mesbox("You quickly change your sign to ${sign.losesTo.losesTo.label}.")
        chatPlayer(shifty, "Are you okay Burntof? I clearly beat you. Check my hand again.")
        player.bimBurntof = BimBurntof.RECRUITED
        BimRecruiting.advance(player)
        chatNpcSpecific(
            "Burntof",
            BURNTOF,
            shocked,
            "Merlinsh beard! You did. A deal'sh a deal, I'll help you out.",
        )
        burntof("But I think I'll need one more drink before I hitsh the road.")
        burntof("Tina! Bring me another beer pleash.")
    }

    private suspend fun Dialogue.throwSigns(
        burntof: Npc,
        round: Int,
        reply: (BimSign) -> BimSign,
    ): BimSign {
        val sign =
            menu(
                "Rock." to BimSign.Rock,
                "Paper." to BimSign.Paper,
                "Scissors." to BimSign.Scissors,
                title = "Round $round: What sign will you show?",
            )
        with(access) {
            emptyBox()
            say("Rock, paper, scissors!")
            anim("seq.rps_human")
            burntof.say("Rock, paper, uhm... scissors!")
            burntof.anim("seq.dwarf_rps")
            delay(5)
        }
        mesbox("Burntof chose ${reply(sign).label}.")
        return sign
    }

    private suspend fun ProtectedAccess.serveBeer(set: BimSet, burntof: Npc) =
        with(set) {
            val tina = cast(TINA, TINA_POST, direction = Direction.South)
            face(TINA_POST)
            startDialogue {
                chatNpcSpecific(
                    "Tina",
                    TINA,
                    happy,
                    "Sure thing Burntof, I'll be right there!",
                )
            }
            emptyBox()
            tina.follow(listOf(CoordGrid(2955, 3373, 1)))
            delay(2)
            tina.follow(listOf(CoordGrid(2955, 3371, 1), TINA_SERVES))
            delay(5)
            face(TINA_SERVES)
            burntof.look(TINA_SERVES)
            tina.look(BURNTOF_SEAT)
            startDialogue {
                chatNpcSpecific("Tina", TINA, happy, "Here you go.")
                face(BURNTOF_SEAT)
                burntof("Thanksh Tina.")
            }
            delay(1)
            emptyBox()
            soundSynth("synth.liquid")
            delay(3)
            fadeOut()
            delay(2)
        }

    private suspend fun Dialogue.burntof(text: String) {
        chatNpcSpecific("Burntof", BURNTOF, drunk, text)
    }

    private companion object {
        const val BURNTOF = "npc.bim_cutscene_burntof"
        const val TINA = "npc.bim_cutscene_tina"

        val INN: RegionTemplate =
            RegionTemplate.create {
                copyAllLevels(368, 420) {
                    regionZoneX = 6
                    regionZoneZ = 6
                    zoneWidth = 4
                    zoneLength = 3
                }
            }

        val BAR = CoordGrid(2956, 3368)
        val PLAYER_SEAT = CoordGrid(2956, 3369, 1)
        val BURNTOF_SEAT = CoordGrid(2956, 3370, 1)
        val TINA_POST = CoordGrid(2956, 3373, 1)
        val TINA_SERVES = CoordGrid(2956, 3371, 1)
        val CAMERA =
            BimCamera(CoordGrid(2961, 3369, 1), 400, CoordGrid(2955, 3369, 1), 180)
    }
}
