package org.rsmod.content.quest.area.asgarnia.icemountain

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.Direction
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid

/** Blowing open the entrance, then Marley clearing the way in alone. */
class BimEntranceScene
@Inject
constructor(
    private val scenes: BimScenes,
    private val worldRepo: WorldRepository,
    private val betrayal: BimBetrayalScene,
) {
    suspend fun play(access: ProtectedAccess) {
        with(access) {
            val outside = scenes.open(player, BimRuins.ENTRANCE, BimRuins.OUTSIDE) ?: return
            with(outside) {
                perform(scenes) {
                    emptyBox()
                    fadeOut()
                    delay(3)
                    blowUpEntrance(outside)
                    clearRubble(outside)
                    emptyBox()
                    fadeOut()
                    delay(2)
                }
            }
            val inside = scenes.open(player, BimRuins.INTERIOR, BimRuins.OUTSIDE)
            if (inside == null) {
                telejump(BimRuins.OUTSIDE, TeleportType.Exempt)
                showHud()
                closeFadeOverlayNow()
                return
            }
            with(inside) {
                perform(scenes) {
                    marleyGoesIn(inside)
                    betrayal.run(access, inside)
                }
            }
        }
    }

    private suspend fun ProtectedAccess.blowUpEntrance(set: BimSet) =
        with(set) {
            hideHud()
            midiSong("midi.alone")
            enter(CoordGrid(2995, 3495))
            delay(1)
            val crew = gatherCrew(set)
            face(SIGN_SPOT)
            cut(ENTRANCE_CAMERA)
            fadeIn()
            delay(2)
            startDialogue {
                willow(
                    neutral,
                    "Right, that's everyone gathered. Thank you, ${player.displayName}, for all " +
                        "your help.",
                )
                chatPlayer(happy, "Oh it was no pro...")
                willow(
                    neutral,
                    "Okay everyone, we've wasted enough time. Let's crack this door open. " +
                        "Burntof, you're up!",
                )
                willow(neutral, "Try not to blow the entire mountain up this time...")
                face(CoordGrid(2996, 3492))
                burntof(drunk, "Yesh ma'am, let'sh get this rock out the way.")
            }
            delay(1)
            emptyBox()
            crew.burntof.anim("seq.dwarf_bendover")
            crew.burntof.follow(listOf(CoordGrid(2997, 3493), CoordGrid(2998, 3493), FUSE_SPOT))
            delay(3)
            crew.burntof.look(ROCKS)
            crew.burntof.anim("seq.dwarf_bendover")
            delay(3)
            fadeOut(QUICK_FADE)
            delay(2)
            lightFuse(set, crew)
            runForCover(set, crew)
        }

    private suspend fun ProtectedAccess.lightFuse(set: BimSet, crew: Crew) =
        with(set) {
            face(FUSE_SPOT)
            crew.checkal.jump(CoordGrid(2993, 3500))
            crew.checkal.look(CoordGrid(2993, 3498))
            crew.willow.jump(CoordGrid(2997, 3488))
            crew.willow.look(CoordGrid(2994, 3493))
            crew.marley.jump(CoordGrid(2996, 3500))
            crew.marley.look(CoordGrid(2996, 3499))
            cut(BimCamera(CoordGrid(2989, 3501), 700, SIGN_SPOT, 350))
            soundSynth("synth.bim_dynamite_preparation_01")
            startDialogue {
                burntof(drunk, "Jusht got to plashe thish here...")
                crew.fuse = cast(FUSE, ROCKS).also { it.aiTimer(1) }
                soundSynth("synth.bim_dynamite_preparation_02")
                burntof(drunk, "... little bit of dyn-*hic*-amite here...")
                soundSynth("synth.bim_dynamite_preparation_03")
                burntof(drunk, "... and there we go!")
                soundSynth("synth.bim_dynamite_lighting_fuse_02")
                burntof(drunk, "Now we light the fushe!")
            }
            emptyBox()
            soundSynth("synth.bim_dynamite_hiss")
            fadeIn()
            delay(3)
            crew.burntof.look(CoordGrid(2995, 3495))
            startDialogue {
                burntof(drunk, "What are you doin' standin' there?!")
                chatPlayer(quiz, "What do you mean?")
                burntof(
                    drunk,
                    "Everyone'sh ran for cover ${gendered("lad", "lass")}. You'd best do the " +
                        "shame.",
                )
                chatPlayer(quiz, "Wait, what?!")
                delay(1)
                crew.burntof.follow(
                    listOf(CoordGrid(2997, 3493), CoordGrid(2994, 3490), CoordGrid(2994, 3489)),
                )
                soundSynth("synth.bim_dynamite_timer")
                burntof(drunk, "Clock'sh ticking ${gendered("lad", "lass")}!")
            }
        }

    private suspend fun ProtectedAccess.runForCover(set: BimSet, crew: Crew) =
        with(set) {
            emptyBox()
            say("Aaah!")
            travel(
                MoveSpeed.Run,
                listOf(
                    CoordGrid(2993, 3496),
                    CoordGrid(2993, 3499),
                    CoordGrid(2991, 3501),
                ),
            )
            delay(2)
            moveCamera(CoordGrid(2991, 3500), height = 800, rate = 1)
            lookCamera(SIGN_SPOT, height = 400, rate = 232)
            delay(4)
            face(CoordGrid(2997, 3493))
            explode(set, CoordGrid(2998, 3493))
            worldRepo.soundArea(
                set[CoordGrid(2996, 3493)],
                "synth.bim_wall_dynamite_explosions",
                delay = 5,
                radius = 15,
            )
            shake(75)
            delay(2)
            clear(CoordGrid(2998, 3493))
            explode(set, CoordGrid(2998, 3494))
            worldRepo.soundArea(
                set[CoordGrid(2995, 3492)],
                "synth.bim_wall_dynamite_explosions_p2",
                delay = 5,
                radius = 15,
            )
            delay(2)
            BLAST.forEach { explode(set, it) }
            delay(1)
            dismiss(checkNotNull(crew.fuse))
            fadeOut()
            delay(1)
            BLAST.forEach { clear(it) }
            delay(4)
            surveyDamage(set, crew)
        }

    private suspend fun ProtectedAccess.surveyDamage(set: BimSet, crew: Crew) =
        with(set) {
            enter(CoordGrid(2996, 3496), facing = CoordGrid(2996, 3494))
            crew.burntof.jump(CoordGrid(2995, 3491))
            crew.burntof.look(CoordGrid(2996, 3494))
            crew.willow.jump(CoordGrid(2997, 3492))
            crew.willow.look(CoordGrid(2995, 3493))
            crew.marley.jump(CoordGrid(2995, 3495))
            crew.marley.look(CoordGrid(2995, 3493))
            crew.checkal.jump(CoordGrid(2994, 3493))
            crew.checkal.look(CoordGrid(2995, 3491))
            place("loc.bim_door_cutscene", CoordGrid(2999, 3493), LocAngle.North)
            place("loc.bim_rubble_3", RUBBLE, LocAngle.North)
            camReset()
            cut(ENTRANCE_CAMERA)
            fadeIn()
            delay(2)
            startDialogue {
                marley(angry, "Bloomin' 'eck, Burntof!")
                checkal(neutral, "That was a tad too explosive I think.")
                chatPlayer(shocked, "My ears are still ringing!")
                face(CoordGrid(2995, 3491))
                burntof(drunk, "Quit yer moanin', it did the job didnae it?")
                face(CoordGrid(2997, 3492))
                willow(
                    neutral,
                    "He's right, the rock's been broken up. Checkal, it's your turn.",
                )
                face(CoordGrid(2994, 3493))
                crew.checkal.look(CoordGrid(2997, 3492))
                checkal(neutral, "Of course madam, I will get to work.")
            }
            digOut(set, crew)
        }

    private suspend fun ProtectedAccess.digOut(set: BimSet, crew: Crew) =
        with(set) {
            emptyBox()
            face(RUBBLE)
            crew.burntof.look(RUBBLE)
            crew.willow.look(RUBBLE)
            crew.marley.look(RUBBLE)
            crew.checkal.follow(listOf(CoordGrid(2995, 3494), CoordGrid(2997, 3494)))
            delay(3)
            crew.checkal.look(RUBBLE)
            delay(1)
            crew.checkal.anim("seq.human_pickupfloor")
            delay(2)
            crew.checkal.follow(listOf(CoordGrid(2994, 3494)))
            delay(3)
            crew.checkal.anim("seq.human_pickupfloor")
            delay(2)
            crew.checkal.follow(listOf(CoordGrid(2995, 3493), CoordGrid(2997, 3493)))
            delay(3)
            crew.checkal.anim("seq.human_pickupfloor")
            fadeOut(QUICK_FADE)
            delay(2)
            mesbox("Checkal sets to work clearing out the rubble...")
            clear(RUBBLE)
            emptyBox()
            fadeIn()
            delay(1)
            crew.checkal.look(CoordGrid(2997, 3492))
        }

    private suspend fun ProtectedAccess.clearRubble(set: BimSet) =
        with(set) {
            face(CoordGrid(2997, 3493))
            startDialogue {
                checkal(neutral, "The work is done, Willow. My apologies if it took too long.")
                face(CoordGrid(2997, 3492))
                willow(
                    neutral,
                    "Don't be sorry, Checkal. Gotta put those muscles to use somehow.",
                )
                willow(neutral, "Alright Marley, in you go. Let us know if you find anything.")
                face(CoordGrid(2995, 3495))
                marley(neutral, "Right, in I go. Wish me luck ${player.displayName}.")
                chatPlayer(neutral, "Try not to die...")
            }
        }

    private suspend fun ProtectedAccess.marleyGoesIn(set: BimSet) =
        with(set) {
            enter(CoordGrid(2952, 5763))
            transmog(BimCast.MARLEY)
            rebuildAppearance()
            clear(BimRuins.BAG, LocShape.CentrepieceDiagonal)
            place("loc.bim_exit_cutscene", BimRuins.EXIT, LocAngle.East)
            TRIPWIRES.forEach { place("loc.bim_tripwire", it) }
            delay(1)
            face(CoordGrid(2952, 5765))
            cut(BimCamera(CoordGrid(2954, 5771), 500, CoordGrid(2952, 5764), 250))
            fadeIn()
            delay(2)
            startDialogue {
                marley(quiz, "Right, let's see what hidden surprises you have in store for me.")
            }
            emptyBox()
            travel(MoveSpeed.Walk, listOf(CoordGrid(2952, 5764)))
            lookCamera(CoordGrid(2952, 5764), height = 250, rate = 1)
            moveCamera(CoordGrid(2954, 5772), height = 500, rate = 1)
            delay(1)
            face(CoordGrid(2951, 5765))
            delay(1)
            startDialogue { marley(quiz, "Hmm...") }
            emptyBox()
            anim("seq.human_pickpocket")
            soundSynth("synth.bim_disarm_trap")
            delay(1)
            startDialogue { marley(neutral, "That would have been nasty.") }
            stepOverTripwire(set)
            disarmTripwire(set)
        }

    private suspend fun ProtectedAccess.stepOverTripwire(set: BimSet) =
        with(set) {
            val near = TRIPWIRES.first()
            val past = CoordGrid(2952, 5767)
            emptyBox()
            travel(MoveSpeed.Walk, listOf(near))
            lookCamera(near, height = 250, rate = 1)
            moveCamera(CoordGrid(2954, 5773), height = 500, rate = 1)
            delay(1)
            startDialogue {
                marley(laugh, "Is that it? I thought this place would be better protected.")
            }
            emptyBox()
            exactMove(
                start = set[near],
                end = set[past],
                delay1 = 20,
                delay2 = 50,
                dir = FACE_NORTH,
                teleportType = TeleportType.Exempt,
            )
            anim("seq.regicide_stepover", delay = 20)
            delay(3)
        }

    private suspend fun ProtectedAccess.disarmTripwire(set: BimSet) =
        with(set) {
            face(TRIPWIRES.first())
            anim("seq.human_pickupfloor")
            soundSynth("synth.bim_disarm_trap_failure_01")
            startDialogue {
                marley(quiz, "Now to disarm it...")
                anim("seq.human_pickupfloor")
                soundSynth("synth.bim_disarm_trap_failure_02")
                marley(quiz, "Maybe this will work?")
                delay(1)
                anim("seq.human_pickupfloor")
                TRIPWIRES.forEach { clear(it) }
                soundSynth("synth.bim_disarm_trap_failure_03")
                soundSynth("synth.bim_disarm_trap")
                marley(quiz, "That got it!")
                face(BimRuins.INSIDE)
                player.bimStage = BimStage.INSIDE_CUTSCENE
                player.bimCheckal = BimCheckal.AT_ENTRANCE
                player.bimBurntof = BimBurntof.AT_ENTRANCE
                player.bimMarley = BimMarley.AT_ENTRANCE
                marley(neutral, "Alright guys! It's safe to come in! I think...")
            }
            emptyBox()
            fadeOut()
            delay(2)
        }

    private fun gatherCrew(set: BimSet): Crew =
        with(set) {
            Crew(
                checkal = cast(BimCast.CHECKAL, CoordGrid(2994, 3494), SIGN_SPOT, Direction.East),
                burntof = cast(BimCast.BURNTOF, CoordGrid(2996, 3492), SIGN_SPOT, Direction.North),
                willow =
                    cast(BimCast.WILLOW, SIGN_SPOT, CoordGrid(2996, 3494), Direction.West),
                marley = cast(BimCast.MARLEY, CoordGrid(2996, 3496), SIGN_SPOT, Direction.South),
            )
        }

    private fun explode(set: BimSet, tile: CoordGrid) {
        set.place("loc.barbassault_egg_explosion", tile)
    }

    private class Crew(val checkal: Npc, val burntof: Npc, val willow: Npc, val marley: Npc) {
        var fuse: Npc? = null
    }

    companion object {
        const val FUSE = "npc.bim_invisnpc"

        private const val FACE_NORTH = 1024

        private val SIGN_SPOT = CoordGrid(2997, 3494)
        private val FUSE_SPOT = CoordGrid(2998, 3494)
        private val ROCKS = CoordGrid(2999, 3494)
        private val RUBBLE = CoordGrid(2998, 3493)
        private val BLAST =
            listOf(CoordGrid(2998, 3492), CoordGrid(2998, 3493), CoordGrid(2998, 3494))
        private val TRIPWIRES = listOf(CoordGrid(2952, 5766), CoordGrid(2953, 5766))
        private val ENTRANCE_CAMERA = BimCamera(CoordGrid(2990, 3490), 600, SIGN_SPOT, 400)
    }
}

object BimCast {
    const val CHECKAL = "npc.bim_cutscene_checkal"
    const val BURNTOF = "npc.bim_cutscene_burntof"
    const val WILLOW = "npc.bim_cutscene_willow"
    const val MARLEY = "npc.bim_cutscene_marley"
}

internal suspend fun Dialogue.willow(mood: MesAnimType, text: String) {
    chatNpcSpecific("Willow", BimCast.WILLOW, mood, text)
}

internal suspend fun Dialogue.burntof(mood: MesAnimType, text: String) {
    chatNpcSpecific("Burntof", BimCast.BURNTOF, mood, text)
}

internal suspend fun Dialogue.marley(mood: MesAnimType, text: String) {
    chatNpcSpecific("Marley", BimCast.MARLEY, mood, text)
}

internal suspend fun Dialogue.checkal(mood: MesAnimType, text: String) {
    chatNpcSpecific("Checkal", BimCast.CHECKAL, mood, text)
}
