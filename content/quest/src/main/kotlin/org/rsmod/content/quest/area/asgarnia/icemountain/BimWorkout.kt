package org.rsmod.content.quest.area.asgarnia.icemountain

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MesAnimType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.invtx.invTakeFee
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.table.MusicRow
import org.rsmod.content.quest.area.asgarnia.icemountain.BimWorkoutScene.MONTAGE
import org.rsmod.content.quest.area.asgarnia.icemountain.BimWorkoutScene.PALACE
import org.rsmod.content.quest.area.asgarnia.icemountain.BimWorkoutScene.PALACE_NORTH_VIEW
import org.rsmod.content.quest.area.asgarnia.icemountain.BimWorkoutScene.PALACE_SOUTH_VIEW
import org.rsmod.content.quest.area.asgarnia.icemountain.BimWorkoutScene.VARROCK
import org.rsmod.content.quest.area.asgarnia.icemountain.BimWorkoutScene.VARROCK_VIEW
import org.rsmod.content.quest.area.asgarnia.icemountain.BimWorkoutScene.VILLAGE
import org.rsmod.content.quest.area.asgarnia.icemountain.BimWorkoutScene.VILLAGE_EAST_VIEW
import org.rsmod.content.quest.area.asgarnia.icemountain.BimWorkoutScene.VILLAGE_WEST_VIEW
import org.rsmod.game.entity.Npc
import org.rsmod.game.map.Direction
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid

class BimWorkout
@Inject
constructor(private val scenes: BimScenes, private val worldRepo: WorldRepository) {
    /**
     * Plays the training montage. [fee] is taken here, once, when the session is sure to go ahead.
     * Returns `false` if it could not.
     */
    suspend fun play(access: ProtectedAccess, fee: Int = 0): Boolean {
        val set = scenes.open(access.player, MONTAGE, ATLAS_HALL) ?: return false
        if (fee > 0 && !access.player.invTakeFee(fee)) {
            scenes.close(access.player)
            return false
        }
        if (fee > 0) {
            access.player.bimWorkoutCount += 1
        }
        with(access) {
            with(set) {
                perform(scenes) {
                    fadeOut()
                    delay(3)
                    marketWarmUp(set)
                    val atlas = pushUps(set)
                    punches(set, atlas)
                    villageRun(set)
                    morePushUps(set)
                    palaceRun(set)
                    finish(set, firstSession = fee == 0)
                    emptyBox()
                    fadeOut()
                    delay(2)
                    leave(scenes, ATLAS_HALL)
                    delay(3)
                }
            }
            ifCloseChat()
            fadeIn()
            closeFadeOverlay(cycles = 2)
        }
        return true
    }

    private suspend fun ProtectedAccess.marketWarmUp(set: BimSet) =
        with(set) {
            val shot = BimShot(ticks = 57)
            hideHud()
            show(VARROCK, VARROCK_VIEW, CoordGrid(3250, 3398))
            musicPlay(MusicRow.all().first { it.displayname == "Barbarian Workout" })

            lateinit var hobo: Npc
            lateinit var rat: Npc
            lateinit var aubury: Npc
            lateinit var man: Npc
            lateinit var runner: Npc
            lateinit var woman: Npc

            shot.at(2) {
                hobo =
                    cast(
                        "npc.bim_hobo_cutscene",
                        CoordGrid(3248, 3397),
                        direction = Direction.South,
                    )
                rat = cast("npc.bim_rat", CoordGrid(3252, 3396), direction = Direction.South)
                aubury = cast("npc.bim_aubury", CoordGrid(3253, 3400), direction = Direction.South)
                man = cast("npc.bim_man", CoordGrid(3241, 3406), direction = Direction.South)
                cut(BimCamera(CoordGrid(3250, 3392), 500, CoordGrid(3250, 3398), 350))
                fadeIn()
            }
            shot.at(3) { aubury.follow(listOf(CoordGrid(3253, 3401), CoordGrid(3254, 3402))) }
            shot.at(4) {
                atlasSays {
                    "If you want to become a ${gendered("strongman", "strongwoman")}, you " +
                        "need to get into shape!"
                }
            }
            shot.at(6) { anim("seq.emote_run_on_spot") }
            shot.at(9) {
                aubury.follow(
                    listOf(
                        CoordGrid(3253, 3401),
                        CoordGrid(3252, 3400),
                        CoordGrid(3252, 3399),
                    ),
                )
            }
            shot.at(10) { anim("seq.emote_starjump_5") }
            shot.at(16) { rat.follow(listOf(CoordGrid(3253, 3397), CoordGrid(3254, 3398))) }
            shot.at(18) { ifCloseChat() }
            shot.at(19) {
                lookCamera(CoordGrid(3248, 3400), height = 280, rate = 1)
                travel(MoveSpeed.Walk, listOf(CoordGrid(3246, 3402), CoordGrid(3243, 3402)))
            }
            shot.at(21) { cut(BimCamera(CoordGrid(3243, 3413), 670, CoordGrid(3243, 3402), 250)) }
            shot.at(24) { aubury.follow(listOf(CoordGrid(3252, 3401))) }
            shot.at(25) {
                atlasSays { "It's not all about strength! You need to get some cardio in, too." }
            }
            shot.at(28) { aubury.follow(listOf(CoordGrid(3252, 3399))) }
            shot.at(30) {
                runner = cast("npc.bim_man_2", CoordGrid(3245, 3417))
                runner.follow(listOf(CoordGrid(3245, 3406)))
            }
            shot.at(31) {
                rat.follow(
                    listOf(
                        CoordGrid(3256, 3399),
                        CoordGrid(3257, 3400),
                        CoordGrid(3254, 3397),
                    ),
                )
            }
            shot.at(33) {
                travel(
                    MoveSpeed.Run,
                    listOf(
                        CoordGrid(3243, 3428),
                        CoordGrid(3242, 3429),
                        CoordGrid(3222, 3429),
                    ),
                )
            }
            shot.at(36) {
                ifCloseChat()
                moveCamera(CoordGrid(3243, 3435), height = 430, rate = 3)
            }
            shot.at(37) { dismiss(rat) }
            shot.at(38) { dismiss(hobo) }
            shot.at(39) {
                dismiss(aubury)
                woman = cast("npc.bim_woman", CoordGrid(3228, 3431))
            }
            shot.at(42) { dismiss(man, runner) }
            shot.at(45) { cut(BimCamera(CoordGrid(3250, 3429), 430, CoordGrid(3243, 3429), 400)) }
            shot.at(46) {
                lookCamera(CoordGrid(3222, 3429), height = 400, rate = 3)
                moveCamera(CoordGrid(3229, 3429), height = 430, rate = 3)
            }
            shot.at(47) { woman.follow(listOf(CoordGrid(3230, 3431))) }
            shot.at(49) { throwTomato(set, woman) }
            shot.at(50) {
                cast("npc.bim_man", CoordGrid(3219, 3432), direction = Direction.South)
                cast("npc.bim_baraek", CoordGrid(3218, 3437), direction = Direction.East)
            }
            shot.at(55) { fadeOut(QUICK_FADE) }
            shot.play { delay(1) }
            strikeCast()
        }

    private fun throwTomato(set: BimSet, thrower: Npc) =
        with(set) {
            val target = set[CoordGrid(3237, 3429)]
            thrower.say("Catch!")
            thrower.look(CoordGrid(3237, 3429))
            thrower.anim("seq.human_throw")
            thrower.spotanim("spotanim.rotten_tomato_launch", height = 96)
            worldRepo.soundArea(target, "synth.thrown")
            worldRepo.soundArea(target, "synth.grease_hit", delay = TOMATO_LANDS)
            worldRepo.spotanimMap(
                SpotanimType("spotanim.rotten_splash".asRSCM(RSCMType.SPOTANIM)),
                target,
                delay = TOMATO_LANDS,
            )
            worldRepo.projAnim(
                ProjAnim(
                    spotanim = "spotanim.rotten_tomato_travel".asRSCM(RSCMType.SPOTANIM),
                    startHeight = 163,
                    endHeight = 0,
                    startTime = 28,
                    endTime = TOMATO_LANDS,
                    angle = 15,
                    progress = 32,
                    sourceIndex = 0,
                    targetIndex = 0,
                    startCoord = thrower.coords,
                    endCoord = target,
                ),
            )
        }

    private suspend fun ProtectedAccess.pushUps(set: BimSet): Npc =
        with(set) {
            val shot = BimShot(ticks = 21)
            lateinit var atlas: Npc
            show(VILLAGE, VILLAGE_EAST_VIEW, PUSH_UP_SPOT)
            face(PUSH_UP_EYE)
            shot.at(1) {
                cast(FEMALE, CoordGrid(3074, 3420), facing = PUSH_UP_SPOT)
                atlas = cast(ATLAS, CoordGrid(3074, 3424), facing = PUSH_UP_SPOT)
                cut(PUSH_UP_CAMERA)
                anim("seq.bim_pushups")
                fadeIn()
            }
            for (count in 1..9) {
                shot.at(1 + 2 * count) { atlas.say("$count...") }
            }
            shot.at(7, 13, 19) { atlas.anim("seq.emote_cheer") }
            shot.at(13) { ifCloseChat() }
            shot.at(19) { fadeOut(QUICK_FADE) }
            shot.play { delay(1) }
            atlas
        }

    private suspend fun ProtectedAccess.punches(set: BimSet, atlas: Npc) =
        with(set) {
            val shot = BimShot(ticks = 21)
            resetAnim()
            enter(CoordGrid(3078, 3435), facing = CoordGrid(3079, 3435))
            atlas.jump(CoordGrid(3079, 3435))
            atlas.look(CoordGrid(3078, 3435))
            cut(BimCamera(CoordGrid(3078, 3431), 290, CoordGrid(3078, 3438), 280))
            fadeIn()
            atlasSays(shouting = true) {
                "You need to be tough to be a ${gendered("strongman", "strongwoman")}! " +
                    "Show me what you've got! Come on!"
            }
            shot.at(1, 3, 5, 7, 9, 11, 13, 15, 17, 19) {
                atlas.anim("seq.human_unarmedpunch")
                anim("seq.human_unarmedblock")
                soundSynth("synth.2h_slash")
            }
            shot.at(3, 7, 11, 15) { say("Eugh...") }
            shot.at(19) { fadeOut(QUICK_FADE) }
            shot.play { delay(1) }
        }

    private suspend fun ProtectedAccess.villageRun(set: BimSet) =
        with(set) {
            val shot = BimShot(ticks = 32)
            strikeCast()
            resetAnim()
            enter(CoordGrid(3074, 3417))
            camReset()
            cut(BimCamera(CoordGrid(3069, 3411), 600, CoordGrid(3069, 3422), 280))
            fadeIn()
            shot.at(1) { travel(MoveSpeed.Run, listOf(CoordGrid(3040, 3417))) }
            shot.at(4) {
                atlasSays {
                    "Every ${gendered("strongman", "strongwoman")} was once a " +
                        "beginner who refused to give up."
                }
            }
            shot.at(5) {
                moveCamera(CoordGrid(3043, 3411), height = 400, rate = 3)
                lookCamera(CoordGrid(3066, 3417), height = 0, rate = 1)
            }
            for (tick in 6..16) {
                val x = 3064 - 2 * (tick - 6)
                shot.at(tick) { lookCamera(CoordGrid(x, 3417), height = 0, rate = 1) }
            }
            shot.at(17) {
                ifCloseChat()
                lookCamera(CoordGrid(3039, 3417), height = 0, rate = 1, rate2 = 0)
            }
            shot.at(19) {
                pan(VILLAGE, VILLAGE_WEST_VIEW)
                travel(MoveSpeed.Run, listOf(CoordGrid(3028, 3429), CoordGrid(3014, 3429)))
                moveCamera(CoordGrid(3033, 3427), height = 400, rate = 1)
            }
            shot.at(22) {
                moveCamera(CoordGrid(3033, 3432), height = 600, rate = 3)
                lookCamera(CoordGrid(3013, 3428), height = 0, rate = 1, rate2 = 0)
            }
            shot.at(25) { lookCamera(CoordGrid(3000, 3432), height = 0, rate = 1, rate2 = 0) }
            shot.at(30) { fadeOut() }
            shot.play { delay(1) }
        }

    private suspend fun ProtectedAccess.morePushUps(set: BimSet) =
        with(set) {
            val shot = BimShot(ticks = 29)
            show(VILLAGE, VILLAGE_EAST_VIEW, PUSH_UP_SPOT)
            face(CoordGrid(3076, 3424))
            lateinit var atlas: Npc
            shot.at(1) {
                atlas = villagers(set)
                cut(PUSH_UP_CAMERA)
                anim("seq.bim_pushups")
                atlasSays(shouting = true) { "You need to push yourself!" }
                fadeIn()
            }
            for (count in 91..100) {
                shot.at(4 + 2 * (count - 91)) { atlas.say("$count...") }
            }
            shot.at(4, 10, 16, 22) { atlas.anim("seq.emote_yes") }
            shot.at(12) { ifCloseChat() }
            shot.at(22) { anim("seq.bim_pushups_stand") }
            shot.at(27) { fadeOut(QUICK_FADE) }
            shot.play { delay(1) }
        }

    private suspend fun ProtectedAccess.palaceRun(set: BimSet) =
        with(set) {
            val shot = BimShot(ticks = 44)
            strikeCast()
            resetAnim()
            show(PALACE, PALACE_SOUTH_VIEW, CoordGrid(3211, 3399))
            val dog = cast("npc.bim_dog_stray", CoordGrid(3210, 3405), direction = Direction.South)

            lateinit var man: Npc
            lateinit var baraek: Npc
            lateinit var captain: Npc
            lateinit var guard: Npc
            lateinit var archer: Npc

            shot.at(1) {
                atlasSays(shouting = true) {
                    "Always strive to be the best that you can be! That is the " +
                        "${gendered("strongman", "strongwoman")} way."
                }
                cut(BimCamera(CoordGrid(3211, 3394), 300, CoordGrid(3211, 3399), 280))
                moveCamera(CoordGrid(3211, 3422), height = 300, rate = 3)
                lookCamera(CoordGrid(3211, 3432), height = 280, rate = 3, rate2 = 0)
                fadeIn()
                travel(
                    MoveSpeed.Run,
                    listOf(
                        CoordGrid(3211, 3417),
                        CoordGrid(3212, 3418),
                        CoordGrid(3212, 3467),
                    ),
                )
            }
            shot.at(9) {
                man = cast("npc.bim_man", CoordGrid(3219, 3432), direction = Direction.South)
            }
            shot.at(10) { ifCloseChat() }
            shot.at(11) {
                dismiss(dog)
                baraek = cast("npc.bim_baraek", CoordGrid(3218, 3435), direction = Direction.West)
            }
            shot.at(12) {
                baraek.follow(listOf(CoordGrid(3216, 3433), CoordGrid(3215, 3433)))
                palaceGates(set)
            }
            shot.at(17) {
                pan(PALACE, PALACE_NORTH_VIEW)
                palaceGates(set)
            }
            shot.at(19) { cut(BimCamera(CoordGrid(3212, 3442), 500, CoordGrid(3212, 3432), 280)) }
            shot.at(20) {
                baraek.follow(
                    listOf(
                        CoordGrid(3216, 3434),
                        CoordGrid(3217, 3433),
                        CoordGrid(3219, 3433),
                    ),
                )
            }
            shot.at(24) {
                captain =
                    cast(
                        "npc.bim_fai_varrock_guard02_f",
                        CoordGrid(3216, 3462),
                        direction = Direction.SouthEast,
                    )
                guard =
                    cast(
                        "npc.bim_fai_varrock_guard02",
                        CoordGrid(3213, 3461),
                        direction = Direction.West,
                    )
                archer =
                    cast(
                        "npc.bim_fai_varrock_guard02_variant02",
                        CoordGrid(3206, 3461),
                        direction = Direction.West,
                    )
                moveCamera(CoordGrid(3212, 3447), height = 500, rate = 2)
                lookCamera(CoordGrid(3212, 3462), height = 400, rate = 232)
            }
            shot.at(25) { dismiss(man, baraek) }
            shot.at(26) { guard.follow(listOf(CoordGrid(3214, 3462), CoordGrid(3214, 3464))) }
            shot.at(27) {
                captain.follow(
                    listOf(
                        CoordGrid(3215, 3463),
                        CoordGrid(3215, 3465),
                        CoordGrid(3213, 3465),
                    ),
                )
            }
            shot.at(29) {
                moveCamera(CoordGrid(3217, 3461), height = 700, rate = 3)
                lookCamera(CoordGrid(3212, 3464), height = 650, rate = 3)
            }
            shot.at(31) {
                guard.follow(
                    listOf(
                        CoordGrid(3213, 3463),
                        CoordGrid(3212, 3462),
                        CoordGrid(3213, 3462),
                        CoordGrid(3213, 3463),
                    ),
                )
            }
            shot.at(33) {
                archer.follow(
                    listOf(
                        CoordGrid(3206, 3464),
                        CoordGrid(3205, 3465),
                        CoordGrid(3204, 3466),
                    ),
                )
            }
            shot.at(38) { anim("seq.emote_cheer", delay = 2) }
            shot.at(42) { fadeOut(colour = WHITE) }
            shot.play { delay(1) }
        }

    private fun ProtectedAccess.palaceGates(set: BimSet) =
        with(set) {
            lookCamera(CoordGrid(3212, 3447), height = 280, rate = 1, rate2 = 0)
            moveCamera(CoordGrid(3211, 3422), height = 600, rate = 3)
        }

    private suspend fun ProtectedAccess.finish(set: BimSet, firstSession: Boolean) =
        with(set) {
            strikeCast()
            resetAnim()
            show(VILLAGE, VILLAGE_EAST_VIEW, PUSH_UP_SPOT)
            villagers(set)
            face(CoordGrid(3074, 3424))
            delay(1)
            cut(PUSH_UP_CAMERA)
            fadeIn(colour = WHITE)
            delay(2)
            if (player.bimCheckal == BimCheckal.TRAINING) {
                player.bimCheckal = BimCheckal.TRAINED
            }
            player.emoteFlex = 1
            startDialogue {
                atlas(
                    happy,
                    "I'm very proud of you. You've shown grit, determination and an iron will. " +
                        "You are a true ${gendered("strongman", "strongwoman")} at heart.",
                )
                chatPlayer(neutral, "That was exhausting... I've never worked so hard in my life!")
                atlas(
                    happy,
                    "And for that, I am proud. Now, show us what you're made of and flex those " +
                        "muscles!",
                )
            }
            emptyBox()
            face(PUSH_UP_EYE)
            anim("seq.emote_flex")
            delay(6)
            if (firstSession) {
                mesbox("You have unlocked the <col=ef1020>flex</col> emote!")
                startDialogue {
                    atlas(
                        happy,
                        "My work is done. Return to Checkal and show him your new-found muscles.",
                    )
                }
            }
        }

    private fun villagers(set: BimSet): Npc =
        with(set) {
            cast("npc.bim_barbarian_male", CoordGrid(3073, 3421), facing = PUSH_UP_SPOT)
            cast("npc.bim_barbarian_male_2", CoordGrid(3073, 3422), facing = PUSH_UP_SPOT)
            cast(FEMALE, CoordGrid(3074, 3420), facing = PUSH_UP_SPOT)
            cast("npc.bim_barbarian_female_2", CoordGrid(3073, 3420), facing = PUSH_UP_SPOT)
            cast(ATLAS, CoordGrid(3074, 3424), facing = PUSH_UP_SPOT)
        }

    private suspend fun ProtectedAccess.atlasSays(
        shouting: Boolean = false,
        text: Dialogue.() -> String,
    ) = startDialogue {
        chatNpcSpecificNp("Atlas", ATLAS, if (shouting) angry else neutral, text())
    }

    private suspend fun Dialogue.atlas(mood: MesAnimType, text: String) {
        chatNpcSpecific("Atlas", ATLAS, mood, text)
    }

    private companion object {
        const val ATLAS = "npc.bim_cutscene_atlas"
        const val FEMALE = "npc.bim_barbarian_female"
        const val TOMATO_LANDS = 81

        val ATLAS_HALL = CoordGrid(3075, 3439)
        val PUSH_UP_SPOT = CoordGrid(3076, 3423)
        val PUSH_UP_EYE = CoordGrid(3079, 3425)
        val PUSH_UP_CAMERA = BimCamera(PUSH_UP_EYE, 300, CoordGrid(3075, 3423), 280)
    }
}
