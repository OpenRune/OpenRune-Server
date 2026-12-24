package org.rsmod.content.quest.area.asgarnia.icemountain

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MesAnimType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

/** Willow showing her true colours, and the guardian waking up before she can act on it. */
class BimBetrayalScene
@Inject
constructor(
    private val scenes: BimScenes,
    private val worldRepo: WorldRepository,
    private val fight: BimGuardian,
) {
    /** Replays the scene for a player who got as far as Marley's all-clear and then left. */
    suspend fun play(access: ProtectedAccess) {
        with(access) {
            val set = scenes.open(player, BimRuins.INTERIOR, BimRuins.OUTSIDE) ?: return
            with(set) {
                perform(scenes) {
                    fadeOut()
                    delay(2)
                    hideHud()
                    run(access, set)
                }
            }
        }
    }

    suspend fun run(access: ProtectedAccess, set: BimSet) {
        with(access) {
            with(set) {
                enter(BimRuins.CHAMBER)
                resetTransmog()
                rebuildAppearance()
                sealChamber()
                delay(1)
                val crew = gatherCrew(set)
                face(WILLOW_SPOT)
                resetAnim()
                cut(BimCamera(CoordGrid(2952, 5761), 200, CoordGrid(2952, 5768), 50))
                playRuinsMusic()
                delay(2)
                fadeIn()
                moveCamera(CoordGrid(2952, 5763), height = 800, rate = 2)
                lookCamera(CoordGrid(2952, 5771), height = 50, rate = 1)
                delay(2)
                startDialogue {
                    argue(set, crew)
                    threaten(set, crew)
                }
                quake(set, crew)
                awaken(set, crew)
                strikeCast()
                emptyBox()
                delay(2)
                showHud()
                delay(3)
                fight.start(set)
                playRuinsMusic()
                fadeIn()
                ifCloseChat()
                delay(1)
                fight.attack(set)
                delay(1)
                closeFadeOverlayNow()
            }
        }
    }

    private suspend fun Dialogue.argue(set: BimSet, crew: Crew) {
        with(set) {
            youHeld(
                shocked,
                "Wow, this place is amazing. I can't believe this was hidden away.",
            )
            chatPlayer(quiz, "I wonder how long it's been left untouched for.")
            willowHeld(
                angry,
                "You're impressed? There's nothing here but dust and fallen rocks.",
            ) {
                access.moveCamera(CoordGrid(2959, 5768), height = 800, rate = 2)
            }
            crew.burntof.say("Yaaa*hic*aawn")
            youHeld(
                happy,
                "You don't find it exciting? As an archaeologist, I thought you would be " +
                    "thrilled at this discovery?",
            )
            crew.burntof.follow(listOf(CoordGrid(2949, 5773), CoordGrid(2949, 5775)))
            willowHeld(
                angry,
                "Thrilled? What's there to be excited about? I don't see any gold, diamonds, " +
                    "rare gems or piles of lost treasure!",
            )
            crew.burntof.say("Hmm...")
            crew.burntof.look(CoordGrid(2947, 5775))
            access.moveCamera(CoordGrid(2952, 5763), height = 800, rate = 2)
            access.lookCamera(CoordGrid(2952, 5773), height = 70, rate = 1)
            youHeld(
                quiz,
                "It's not about the money though, right? We've potentially discovered the long " +
                    "lost ruins of an ancient civilisation!",
            )
            crew.burntof.follow(listOf(CoordGrid(2951, 5777), CoordGrid(2951, 5778)))
            willowHeld(
                angry,
                "Of course it's about the money. It's always been about money, you fool.",
            )
            youHeld(neutral, "I don't understand...")
        }
    }

    private suspend fun Dialogue.threaten(set: BimSet, crew: Crew) {
        with(set) {
            crew.burntof.say("Theshe markings look familiar...")
            crew.burntof.look(CoordGrid(2951, 5779))
            willowHeld(
                neutral,
                "We're not a team of archaeologist, you idiot. We're grave robbers looking for " +
                    "their next score.",
            )
            youHeld(
                neutral,
                "So this entire time, you've just been using me to help break into these ruins " +
                    "in hopes of finding someone else's treasures.",
            )
            willowHeld(
                neutral,
                "Yep, and you were surprisingly easy to convince. I'll admit, you have been a " +
                    "tremendous help, ${player.displayName}.",
            )
            crew.burntof.follow(listOf(CoordGrid(2951, 5775)))
            willowHeld(
                neutral,
                "But your usefulness has come to an end I'm afraid. I can't simply let you leave " +
                    "here.",
            )
            youHeld(worried, "Why not?")
            crew.burntof.say("I've sheen thish before...")
            crew.burntof.follow(listOf(CoordGrid(2950, 5775)))
            willowHeld(
                neutral,
                "I can't risk you running to the authorities and telling them about our little " +
                    "gang. We're wanted in quite a few large cities across Gielinor.",
            ) {
                crew.burntof.follow(listOf(LOOSE_TILE))
            }
            willow(
                neutral,
                "I'm afraid this is the end of the road for you, ${player.displayName}. This " +
                    "ruin is about to become your tomb.",
            )
            access.face(LOOSE_TILE)
            access.soundSynth("synth.lever")
            burntof(drunk, "*hic* Woops...")
            access.face(WILLOW_SPOT)
            crew.willow.look(LOOSE_TILE)
            access.moveCamera(CoordGrid(2946, 5768), height = 700, rate = 5)
            access.lookCamera(CoordGrid(2953, 5774), height = 100, rate = 5)
            willow(shocked, "What was that noise?")
            access.delay(1)
            access.face(LOOSE_TILE)
            crew.checkal.look(LOOSE_TILE)
            crew.marley.look(LOOSE_TILE)
            crew.burntof.look(WILLOW_SPOT)
            burntof(drunk, "Uh... it wasn't me!")
        }
    }

    private suspend fun ProtectedAccess.quake(set: BimSet, crew: Crew) =
        with(set) {
            emptyBox()
            fallingRock(set, CoordGrid(2957, 5772), delay = 160)
            fallingRock(set, CoordGrid(2956, 5776), delay = 0)
            fallingRock(set, CoordGrid(2953, 5777), delay = 180)
            fallingRock(set, CoordGrid(2950, 5775), delay = 50)
            fallingRock(set, CoordGrid(2950, 5772), delay = 90)
            shake(50)
            soundSynth("synth.bim_dungeon_rumble")
            delay(4)
            fallingRock(set, CoordGrid(2956, 5776), delay = 0)
            fallingRock(set, CoordGrid(2950, 5772), delay = 50)
            fallingRock(set, CoordGrid(2950, 5775), delay = 90)
            shake(20)
            delay(4)
            face(WILLOW_SPOT)
            startDialogue { willow(worried, "Whats happening?!") }
            emptyBox()
            fallingRock(set, CoordGrid(2957, 5772), delay = 50)
            fallingRock(set, CoordGrid(2953, 5777), delay = 0)
            shake(5)
            delay(4)
            camReset()
            cut(BimCamera(CoordGrid(2946, 5768), 700, CoordGrid(2953, 5774), 100))
            startDialogue {
                willow(shocked, "It feels like the quaking has finally stopped...")
            }
            dismiss(crew.boulder)
        }

    private suspend fun ProtectedAccess.awaken(set: BimSet, crew: Crew) =
        with(set) {
            val awakened =
                cast(
                    "npc.bim_golem_guardian_cutscene",
                    BimRuins.GUARDIAN_POST,
                    facing = BimRuins.CHAMBER,
                    direction = Direction.South,
                )
            awakened.anim("seq.ancient_guardian_awaken")
            emptyBox()
            moveCamera(CoordGrid(2948, 5771), height = 700, rate = 1)
            lookCamera(CoordGrid(2953, 5778), height = 100, rate = 1)
            shake(5)
            soundSynth("synth.bim_ancient_guardian_awaken")
            delay(2)
            player.bimStage = BimStage.GUARDIAN_FIGHT
            player.bimCheckal = BimCheckal.INSIDE
            player.bimBurntof = BimBurntof.INSIDE
            player.bimMarley = BimMarley.INSIDE
            camReset()
            moveCamera(CoordGrid(2948, 5771), height = 700, rate = 232)
            lookCamera(BimRuins.GUARDIAN_POST, height = 150, rate = 2)
            delay(3)
            crew.willow.look(BimRuins.GUARDIAN_POST)
            startDialogue {
                willow(worried, "Holy Zamorak! What is that thing?! Checkal, take it down!")
                checkal(worried, "I'm a muscle man, not a fighter.")
                marley(worried, "I think we should get out of here, Willow!")
                willow(worried, "You're right, Marley. Burntof, we're leaving!")
            }
            emptyBox()
            fadeOut(QUICK_FADE)
            delay(2)
            startDialogue {
                chatPlayer(
                    neutral,
                    "I can't believe they ran so quickly. I suppose I should take care of this " +
                        "thing.",
                )
            }
        }

    private fun gatherCrew(set: BimSet): Crew =
        with(set) {
            Crew(
                checkal =
                    cast(BimCast.CHECKAL, CoordGrid(2956, 5770), WILLOW_SPOT, Direction.West),
                marley = cast(BimCast.MARLEY, CoordGrid(2952, 5772), PLAYER_SPOT, Direction.South),
                willow = cast(BimCast.WILLOW, WILLOW_SPOT, PLAYER_SPOT, Direction.South),
                burntof =
                    cast(BimCast.BURNTOF, CoordGrid(2950, 5772), PLAYER_SPOT, Direction.South),
                boulder =
                    cast(
                        "npc.bim_golem_boss_inactive_cutscene",
                        BimRuins.GUARDIAN_POST,
                        CoordGrid(2952, 5777),
                        Direction.South,
                    ),
            )
        }

    private fun fallingRock(set: BimSet, tile: CoordGrid, delay: Int) {
        worldRepo.spotanimMap(
            SpotanimType("spotanim.rockfall".asRSCM(RSCMType.SPOTANIM)),
            set[tile],
            delay = delay,
        )
    }

    /** The line shows for two ticks before it can be clicked away, so nobody skips a beat. */
    private suspend fun Dialogue.willowHeld(
        mood: MesAnimType,
        text: String,
        onPrompt: () -> Unit = {},
    ) {
        chatNpcSpecificNp("Willow", BimCast.WILLOW, mood, text)
        access.delay(2)
        onPrompt()
        willow(mood, text)
    }

    private suspend fun Dialogue.youHeld(mood: MesAnimType, text: String) {
        access.chatPlayerNoContinue(mood, text)
        access.delay(2)
        chatPlayer(mood, text)
    }

    private class Crew(
        val checkal: Npc,
        val marley: Npc,
        val willow: Npc,
        val burntof: Npc,
        val boulder: Npc,
    )

    private companion object {
        val PLAYER_SPOT = CoordGrid(2953, 5770)
        val WILLOW_SPOT = CoordGrid(2953, 5771)
        val LOOSE_TILE = CoordGrid(2953, 5775)
    }
}
