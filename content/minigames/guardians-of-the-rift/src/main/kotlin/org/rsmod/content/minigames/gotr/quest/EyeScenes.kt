package org.rsmod.content.minigames.gotr.quest

import jakarta.inject.Inject
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.table.MusicRow
import org.rsmod.content.quest.area.misthalin.SceneRegion
import org.rsmod.content.quest.area.misthalin.beginScene
import org.rsmod.content.quest.area.misthalin.lockedScene
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid

/** The scenes that are not a fight: the incantation, the arrival in the temple and the vision. */
class EyeScenes
@Inject
constructor(
    private val eye: TempleOfTheEye,
    private val regions: EyeRegions,
    private val riftScenes: RiftScenes,
    private val lessons: LessonTemples,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val music: MusicPlayer,
) {
    /** The incantation opens the portal below the tower, and everyone goes through it. */
    internal suspend fun castIncantation(access: ProtectedAccess) {
        regions.withCopies(access, EyeMap.BASEMENT, EyeMap.QUIET_TEMPLE) { copies ->
            val (basement, temple) = copies.map(::SceneRegion)
            val cast = EyeCast(npcRepo)
            var casters = emptyList<Npc>()
            access.lockedScene(
                vantage = basement[3102, 9570],
                faceAt = basement[3104, 9572],
                camera = basement.map(BASEMENT_CAMERA),
                underFade = {
                    casters = castAtPortal(cast, basement)
                    access.midiSong("midi.vision")
                },
                teardown = {
                    cast.clear()
                    if (eye.stage(access.player) >= EyeStage.PORTAL_OPEN) {
                        lookAround(access, temple)
                    } else {
                        access.telejump(EyeMap.TOWER_BASEMENT)
                    }
                },
            ) {
                openPortal(basement, casters)
                eye.reach(this, EyeStage.PORTAL_OPEN)
                mesboxNp(" ")
                beginScene(
                    vantage = temple[2400, 5630],
                    faceAt = temple[2400, 5631],
                    camera = temple.map(ARRIVAL_CAMERA),
                    underFade = { setUpArrival(this, temple, cast) },
                )
                arriveInTemple(temple, cast)
            }
        }
    }

    /** The arrival on its own, for a player who was interrupted after the incantation. */
    internal suspend fun arrive(access: ProtectedAccess) {
        regions.withCopies(access, EyeMap.QUIET_TEMPLE) { copies ->
            val temple = SceneRegion(copies.single())
            val cast = EyeCast(npcRepo)
            access.lockedScene(
                vantage = temple[2400, 5630],
                faceAt = temple[2400, 5631],
                camera = temple.map(ARRIVAL_CAMERA),
                underFade = { setUpArrival(access, temple, cast) },
                teardown = {
                    cast.clear()
                    lookAround(access, temple)
                },
            ) {
                arriveInTemple(temple, cast)
            }
        }
    }

    /** The marks on the floor show the player the past, and then the rift is opened. */
    internal suspend fun seeVision(access: ProtectedAccess): Boolean =
        regions.withCopies(
            access,
            EyeMap.PAST_TEMPLE,
            EyeMap.QUIET_TEMPLE,
            EyeMap.BESIEGED_TEMPLE,
        ) { copies ->
            val (past, today, besieged) = copies
            val vision = SceneRegion(past)
            val temple = SceneRegion(today)
            val cast = EyeCast(npcRepo)
            access.lockedScene(
                vantage = vision[2400, 5738],
                faceAt = vision[2400, 5737],
                camera = vision.map(VISION_CAMERA),
                underFade = { access.midiSong("midi.silence") },
                teardown = {
                    cast.clear()
                    leaveOpening(access, temple, besieged)
                },
            ) {
                watchVision(vision, cast)
                eye.reach(this, EyeStage.VISION_SEEN)
                mesboxNp(" ")
                lateinit var party: RiftScenes.Party
                beginScene(
                    vantage = temple[RiftScenes.VANTAGE],
                    faceAt = temple[2398, 5670],
                    camera = temple.map(RiftScenes.OPENING_CAMERA),
                    underFade = { party = riftScenes.gather(this, temple, cast) },
                )
                riftScenes.openRift(this, temple, party, cast)
            }
        }

    /** The rift is opened without the vision, for a player who was interrupted in between. */
    internal suspend fun openRift(access: ProtectedAccess): Boolean =
        regions.withCopies(access, EyeMap.QUIET_TEMPLE, EyeMap.BESIEGED_TEMPLE) { copies ->
            val (today, besieged) = copies
            val temple = SceneRegion(today)
            val cast = EyeCast(npcRepo)
            lateinit var party: RiftScenes.Party
            access.lockedScene(
                vantage = temple[RiftScenes.VANTAGE],
                faceAt = temple[2398, 5670],
                camera = temple.map(RiftScenes.OPENING_CAMERA),
                underFade = { party = riftScenes.gather(access, temple, cast) },
                teardown = {
                    cast.clear()
                    leaveOpening(access, temple, besieged)
                },
            ) {
                riftScenes.openRift(this, temple, party, cast)
            }
        }

    /** To the lesson that follows, or back to the others if the scene did not get to its end. */
    private fun leaveOpening(access: ProtectedAccess, temple: SceneRegion, besieged: Region) {
        if (eye.stage(access.player) >= EyeStage.RIFT_OPEN) {
            lessons.open(besieged, access.player)
            access.telejump(SceneRegion(besieged)[LESSON_START])
        } else {
            lookAround(access, temple)
        }
    }

    private fun lookAround(access: ProtectedAccess, temple: SceneRegion) {
        access.resetTransmog()
        openTemple(access, temple)
        access.telejump(temple[LOOKING_AROUND])
    }

    /** The people who look around in the temple until the player has spoken to all of them. */
    internal fun openTemple(access: ProtectedAccess, temple: SceneRegion) {
        for ((type, tile) in EXPLORERS) {
            val npc = Npc(type, temple[tile])
            npcRepo.add(npc, Int.MAX_VALUE)
            npc.faceSquare(temple[tile.translateZ(-1)])
        }
        music.play(access.player, MusicRow.getRow(RiftScenes.TEMPLE_MUSIC))
    }

    private fun castAtPortal(cast: EyeCast, basement: SceneRegion): List<Npc> {
        cast.enter("npc.tote_traiborn_cutscene", basement[3106, 9570], basement[3105, 9571])
        cast.enter("npc.tote_sedridor_cutscene", basement[3104, 9570], basement[3104, 9571])
        return listOf(
            cast.enter("npc.tote_felix_cutscene", basement[3104, 9572], basement[3104, 9573]),
            cast.enter("npc.tote_cordelia_cutscene", basement[3105, 9572], basement[3104, 9573]),
            cast.enter("npc.tote_persten_cutscene", basement[3106, 9573], basement[3105, 9574]),
            cast.enter("npc.tote_tamara_cutscene", basement[3103, 9572], basement[3104, 9573]),
        )
    }

    private suspend fun ProtectedAccess.openPortal(basement: SceneRegion, casters: List<Npc>) {
        startDialogue {
            persten(happy, "Everyone ready?")
            felix(happy, "We won't let you down, Persten.")
            persten(happy, "Alright, with me!")
        }
        for (caster in casters) {
            caster.anim("seq.human_teleport_other_casting")
            caster.spotanim("spotanim.tote_portal_cast")
            caster.say("Saris! Val! Curak! Belito!")
        }
        soundSynth("synth.tele_other_cast")
        mesboxNp(" ")
        delay(2)
        locRepo.add(
            basement[3104, 9574],
            "loc.tote_portal_to_gotr_noop",
            Int.MAX_VALUE,
            LocAngle.East,
            LocShape.CentrepieceStraight,
        )
        soundSynth("synth.teleportblock_impact")
        delay(1)
        startDialogue {
            tamara(happy, "It worked!")
            cordelia(happy, "Well what are we waiting for? Let's go in!")
            sedridor(
                confused,
                "Go in? You three aren't going through that portal. We have no idea what's on " +
                    "the other side!",
            )
            sedridor(
                neutral,
                "I have given Persten and ${player.displayName} permission to go through. " +
                    "Until we know it's safe, no one else may enter.",
            )
            cordelia(angry, "You can't be serious!")
            tamara(
                sad,
                "Please let us help! We've all worked so hard for an opportunity like this!",
            )
            felix(happy, "And we have Persten to look after us!")
            sedridor(
                neutral,
                "No. You are only apprentices. You were here to help with the incantation, " +
                    "and you've done that now. You should go back to your studies.",
            )
            traiborn(
                happy,
                "Come now, Sedridor. The young thingummywuts have proven themselves to be " +
                    "more than capable. Let them have their party!",
            )
            persten(happy, "It's going to be quite something! You really should let them help!")
            sedridor(angry, "Quiet, Persten!")
            sedridor(
                quiz,
                "Let it be known that I consider this a bad idea. That said, they are your " +
                    "apprentices, Traiborn. If they have your permission, I won't stop them.",
            )
            persten(happy, "Alright! Ready to make history?")
            tamara(happy, "Let's go!")
        }
    }

    private fun setUpArrival(access: ProtectedAccess, temple: SceneRegion, cast: EyeCast) {
        cast.clear()
        access.transmog("npc.desert_treasure_invisible_npc")
        access.rebuildAppearance()
        music.unlockAndPlay(access.player, MusicRow.getRow(RiftScenes.TEMPLE_MUSIC))
        access.moveCamera(temple[2399, 5645], height = 550, rate = 1)
        access.turnCamera(temple[2399, 5626], height = 300, rate = 1)
    }

    private suspend fun ProtectedAccess.arriveInTemple(temple: SceneRegion, cast: EyeCast) {
        delay(7)
        val persten = appear(cast, "npc.tote_persten_cutscene", temple, 2398)
        delay(1)
        resetTransmog()
        rebuildAppearance()
        spotanim("spotanim.tote_teleport")
        soundSynth("synth.quick_teleport")
        delay(3)
        persten.walk(temple[2398, 5637])
        delay(2)
        walk(temple[2400, 5637])
        delay(2)
        val felix = appear(cast, "npc.tote_felix_cutscene", temple, 2399)
        val cordelia = appear(cast, "npc.tote_cordelia_cutscene", temple, 2400, isSilent = true)
        delay(2)
        val tamara = appear(cast, "npc.tote_tamara_cutscene", temple, 2398)
        felix.walk(temple[2399, 5635])
        cordelia.walk(temple[2400, 5635])
        delay(1)
        tamara.walk(temple[2398, 5635])
        delay(7)
        startDialogue {
            persten(confused, "Well this is... unexpected.")
            cordelia(confused, "Where are we?")
            felix(confused, "Are we... underwater?")
        }

        mesboxNp(" ")
        lookNorth(temple, eyeHeight = 550, lookHeight = 300)
        delay(3)
        lookNorth(temple, eyeHeight = 1100, lookHeight = 100)
        delay(21)
        cutTo(temple.map(LOCATOR_CAMERA))
        startDialogue {
            tamara(happy, "Let me cast a locator spell!")
        }
        tamara.anim("seq.human_castsuperheatitem")
        tamara.spotanim("spotanim.tote_locate_cast", height = 92)
        soundSynth("synth.teleportblock_cast", delay = 25)
        mesboxNp(" ")
        delay(3)
        startDialogue {
            tamara(happy, "It seems we're deep below the sea, just south of Morytania!")
            persten(happy, "Fascinating...")
            persten(happy, "Come, let's look around.")
        }
        persten.walk(temple[2398, 5642])
        mesboxNp(" ")
        delay(1)
        eye.reach(this, EyeStage.EXPLORE_TEMPLE)
    }

    private fun ProtectedAccess.appear(
        cast: EyeCast,
        type: String,
        temple: SceneRegion,
        x: Int,
        isSilent: Boolean = false,
    ): Npc {
        val npc = cast.enter(type, temple[x, 5630], temple[x, 5631])
        npc.spotanim("spotanim.tote_teleport")
        if (!isSilent) soundSynth("synth.quick_teleport")
        return npc
    }

    private fun ProtectedAccess.lookNorth(temple: SceneRegion, eyeHeight: Int, lookHeight: Int) {
        moveCamera(temple[2399, 5645], eyeHeight, rate = 2)
        turnCamera(temple[2399, 5668], lookHeight, rate = 2)
    }

    private suspend fun ProtectedAccess.watchVision(vision: SceneRegion, cast: EyeCast) {
        delay(5)
        moveCamera(vision[2389, 5734], height = 760, rate = 1)
        turnCamera(vision[2403, 5728], height = 560, rate = 1)
        walk(vision[2400, 5731])
        delay(13)
        startDialogue {
            chatNpcSpecific(
                "First Mysterious Voice",
                "npc.tote_voice_1",
                neutral,
                "Saradomin be with you.",
            )
            chatNpcSpecific(
                "Second Mysterious Voice",
                "npc.tote_voice_2",
                neutral,
                "And with you, Zachariah. So, it's really true?",
            )
            zachariah(
                neutral,
                "Indeed it is, Aliya, and he has given us the task of protecting it.",
            )
            aliya(quiz, "What would he have me do?")
            zachariah(
                neutral,
                "You must build a sanctuary for the Eye. The forces of chaos already seek to " +
                    "reobtain it, as do countless others.",
            )
            aliya(quiz, "I will keep it safe, no matter the cost. And you?")
            zachariah(
                neutral,
                "Zamorak has tasked his collector with finding the Eye. I will hunt him down " +
                    "before he does, along with any others who would try to claim it.",
            )
            aliya(quiz, "Then I wish you luck, brother.")
            zachariah(
                neutral,
                "There is one last thing, Aliya. You must keep the Eye secret from all " +
                    "others, even our own. The fewer people that know the truth, the better.",
            )
            aliya(quiz, "On my honour as a justiciar, it will be done.")
            zachariah(neutral, "Good. Saradomin be with you, sister.")
            chatPlayer(confused, "What the...")
            persten(confused, "${player.displayName}?")
        }
        // The temple of today lies a level above that of the past, 72 tiles further south.
        telejump(vision[2399, 5659])
        val persten = cast.enter("npc.tote_persten_cutscene", vision[2400, 5659], coords)
        faceSquare(persten.coords)
        cutTo(vision.map(PRESENT_CAMERA))
        music.play(player, MusicRow.getRow(RiftScenes.TEMPLE_MUSIC))
        startDialogue {
            chatPlayer(shocked, "Jas!")
            persten(confused, "What did you say?")
            chatPlayer(confused, "I... I don't know.")
            persten(confused, "Did you just say... 'Jas'?")
            chatPlayer(
                confused,
                "I can't remember. When I looked at the marks on the floor I had this... " +
                    "vision, but it's all unclear.",
            )
            persten(confused, "Curious...")
            persten(happy, "Well, time to see what the others have found!")
        }
    }

    private companion object {
        val LOOKING_AROUND = CoordGrid(2399, 5639)
        val LESSON_START = CoordGrid(2463, 5733)

        val BASEMENT_CAMERA =
            camera(CoordGrid(3107, 9563), 550, CoordGrid(3104, 9573), 250)
        val ARRIVAL_CAMERA =
            camera(CoordGrid(2399, 5636), 550, CoordGrid(2399, 5626), 300)
        val LOCATOR_CAMERA =
            camera(CoordGrid(2391, 5641), 720, CoordGrid(2403, 5634), 480)
        val VISION_CAMERA =
            camera(CoordGrid(2389, 5734), 760, CoordGrid(2403, 5739), 560)
        val PRESENT_CAMERA =
            camera(CoordGrid(2388, 5662), 879, CoordGrid(2402, 5656), 679)

        val EXPLORERS =
            listOf(
                "npc.tote_felix_temple" to CoordGrid(2401, 5644),
                "npc.tote_tamara_temple" to CoordGrid(2384, 5657),
                "npc.tote_persten_temple" to CoordGrid(2400, 5667),
                "npc.tote_cordelia_temple" to CoordGrid(2398, 5676),
            )
    }
}
