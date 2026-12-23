package org.rsmod.content.minigames.gotr.quest

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.table.MusicRow
import org.rsmod.content.minigames.gotr.CREATURE_BAR
import org.rsmod.content.minigames.gotr.showDamage
import org.rsmod.content.minigames.gotr.showHealth
import org.rsmod.content.quest.area.misthalin.SceneCamera
import org.rsmod.content.quest.area.misthalin.SceneRegion
import org.rsmod.content.quest.area.misthalin.lockedScene
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

/** The rift to the Scar: how Persten opens it and how the Great Guardian closes it again. */
class RiftScenes
@Inject
constructor(
    private val eye: TempleOfTheEye,
    private val regions: EyeRegions,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val music: MusicPlayer,
    private val random: GameRandom,
    private val collision: CollisionFlagMap,
) {
    internal class Party(val persten: Npc, val tamara: Npc, val cordelia: Npc, val felix: Npc)

    internal fun gather(access: ProtectedAccess, temple: SceneRegion, cast: EyeCast): Party {
        cast.clear()
        music.play(access.player, MusicRow.getRow(TEMPLE_MUSIC))
        return Party(
            persten = cast.enter(PERSTEN, temple[2399, 5672], temple[2399, 5671]),
            tamara = cast.enter(TAMARA, temple[2400, 5669], temple[2400, 5670]),
            cordelia = cast.enter(CORDELIA, temple[2397, 5670], temple[2398, 5671]),
            felix = cast.enter(FELIX, temple[2401, 5670], temple[2400, 5671]),
        )
    }

    internal suspend fun openRift(
        access: ProtectedAccess,
        temple: SceneRegion,
        party: Party,
        cast: EyeCast,
    ) =
        with(access) {
            startDialogue {
                persten(happy, "Right, what have we discovered?")
                cordelia(
                    neutral,
                    "That large hole behind you is radiating a strange energy. I'm still " +
                        "trying to work out what it is.",
                )
                persten(happy, "Need a hand with that?")
                cordelia(angry, "No, I can work it out.")
                persten(happy, "You sure can! What else do we have?")
                tamara(happy, "There's some old rune guardians here with eye symbols on them.")
                persten(
                    happy,
                    "So this place was definitely used by wizards at one point. Amazing!",
                )
                felix(
                    happy,
                    "Not just any wizards, Saradominist wizards! There's some statues of an " +
                        "old Saradominist Justiciar called Aliya!",
                )
                persten(
                    happy,
                    "Remarkable! The justiciars haven't been around for thousands of years. " +
                        "That confirms my suspicions about the age of this place.",
                )
                felix(
                    happy,
                    "That's not all I found. Apparently, this place was once called the " +
                        "Temple of the Eye!",
                )
                cordelia(confused, "The Eye? What's the Eye?")
                tamara(
                    happy,
                    "I remember reading about something called the Eye back at the Wizards' " +
                        "Tower! I only came across mention of it once, but apparently it was " +
                        "a powerful artefact made by Saradomin himself!",
                )
                persten(confused, "Sorry... made by Saradomin, you say?")
                tamara(confused, "That's what the book said. Why?")
                persten(
                    happy,
                    "Oh, just checking! I get all caught up in the moment and mishear things " +
                        "sometimes.",
                )
                chatPlayer(confused, "This 'Eye'... did the book say what it looked like?")
                tamara(
                    sad,
                    "It didn't. It didn't actually have any other information on it. I tried " +
                        "to learn more from other books, but found nothing.",
                )
                felix(
                    sad,
                    "Anything else was probably lost when the first Wizards' Tower burnt down.",
                )
                cordelia(
                    happy,
                    "Of course! I've worked out what the energy from that hole is. It's " +
                        "abyssal energy!",
                )
                persten(happy, "Hmm... Yes... Brilliant!")
                chatPlayer(quiz, "Persten?")
                persten(
                    happy,
                    "Ah, sorry! Lost in thought again! It was for a good reason though. I " +
                        "think I've just about worked it all out!",
                )
                felix(
                    happy,
                    "Amazing as always, Persten! We're so lucky to be able to work with you.",
                )
                persten(
                    happy,
                    "Thank you! So, I reckon my theory that this is an old teleportation " +
                        "matrix was spot on! The wizards here must have used power from the " +
                        "Abyss to create portals to the runic altars.",
                )
                persten(
                    happy,
                    "Then, with the power from this 'Eye' and support from their rune " +
                        "guardians, they'd have been able to create runes at lightning speed!",
                )
                persten(
                    happy,
                    "The Eye must have had a huge impact on their work. They named the temple " +
                        "after it and fashioned a symbol based on it.",
                )
                tamara(
                    happy,
                    "And we're still using that symbol today! We just never knew why until " +
                        "now!",
                )
                felix(happy, "Should we report back to Sedridor?")
                persten(
                    happy,
                    "In a moment. I'm just going to cast a simple revealing spell first, just " +
                        "in case there's anything else hidden here.",
                )
            }
            revealHiddenMagic(temple, party.persten)
            startDialogue {
                tamara(worried, "What's happening?")
                persten(happy, "Don't worry! I'm sure everything is fine. Let me handle this.")
            }
            approachRift(temple, party.persten)
            startDialogue {
                persten(happy, "Huh... now that is a problem.")
            }
            pullIn(temple, party.persten, cast)
            startDialogue {
                felix(shocked, "Persten!")
            }
            val creatures = invade(temple, party.cordelia, cast)
            startDialogue {
                cordelia(angry, "You don't belong in this temple, accursed filth!")
            }
            smite(party.cordelia, creatures, cast)
            wakeGuardian(temple, cast)
            startDialogue {
                greatGuardian(
                    neutral,
                    "And so the rift to the Scar is open once more. Humans, fight with us. " +
                        "Let us hold back the Abyss!",
                )
            }
            player.lessonStep = LessonStep.ARRIVED
            eye.reach(this, EyeStage.RIFT_OPEN)
            mesboxNp(" ")
        }

    private suspend fun ProtectedAccess.revealHiddenMagic(temple: SceneRegion, persten: Npc) {
        persten.anim("seq.human_castsuperheatitem")
        persten.spotanim("spotanim.tote_reveal_cast", height = 92)
        soundSynth("synth.teleportblock_cast", delay = 25)
        mesboxNp(" ")
        delay(3)
        music.unlockAndPlay(player, MusicRow.getRow("dbrow.music_gotr_prep"))
        music.unlock(player, MusicRow.getRow(RIFT_MUSIC))
        soundSynth("synth.contact_rumble_long")
        for (strength in listOf(5, 4, 3)) {
            shake(strength)
            dropRocks(temple)
            delay(1)
        }
        dropRocks(temple)
    }

    private fun ProtectedAccess.shake(strength: Int) =
        camShake(CamShakeAxis.LEFT_RIGHT, strength, amplitude = 0, rate = 0)

    private fun dropRocks(temple: SceneRegion) =
        repeat(2) {
            val tile = temple[random.of(2391, 2407), random.of(5671, 5677)]
            val impact = random.of(10, 29)
            worldRepo.projAnim(
                ProjAnim(
                    spotanim = "spotanim.motherlode_rockfall".asRSCM(RSCMType.SPOTANIM),
                    startHeight = 900,
                    endHeight = 25,
                    startTime = 10,
                    endTime = impact,
                    angle = 0,
                    progress = 0,
                    sourceIndex = 0,
                    targetIndex = 0,
                    startCoord = tile.translate(random.pick(BESIDE), random.pick(BESIDE)),
                    endCoord = tile,
                )
            )
            val dust = effect("spotanim.castlewars_catapult_splash")
            worldRepo.spotanimMap(dust, tile, delay = impact)
            val source = temple[2398, random.of(5671, 5673)]
            worldRepo.soundArea(source, "synth.chinchompa_explode", radius = 10)
        }

    private suspend fun ProtectedAccess.approachRift(temple: SceneRegion, persten: Npc) {
        shake(2)
        moveCamera(temple[2399, 5667], height = 470, rate = 3)
        turnCamera(temple[2399, 5684], height = 270, rate = 1)
        mesboxNp(" ")
        persten.walk(temple[2399, 5676])
        delay(1)
        shake(1)
        delay(1)
        camShakeReset(CamShakeAxis.LEFT_RIGHT)
        delay(4)
        moveCamera(temple[2399, 5667], height = 710, rate = 3)
        turnCamera(temple[2399, 5684], height = 270, rate = 1)
        delay(3)
        addRift(temple)
        for (x in 2397..2399) addLoc(temple[x, 5684], "loc.fx_warp01_tube01", LocAngle.East)
        soundSynth("synth.portal_create")
        delay(2)
    }

    private fun addRift(temple: SceneRegion): LocInfo =
        addLoc(temple[2396, 5686], "loc.gotr_abyssal_rift", LocAngle.West)

    private fun addLoc(tile: CoordGrid, loc: String, angle: LocAngle): LocInfo =
        locRepo.add(tile, loc, Int.MAX_VALUE, angle, LocShape.CentrepieceStraight)

    private suspend fun ProtectedAccess.pullIn(temple: SceneRegion, persten: Npc, cast: EyeCast) {
        mesboxNp(" ")
        delay(1)
        persten.anim("seq.tote_flyback")
        PathingEntityCommon.exactMove(
            persten,
            start = persten.coords,
            end = temple[2399, 5687],
            delay1 = 0,
            delay2 = 30,
            dir = 0,
            collision,
        )
        soundSynth("synth.fire_teleport")
        delay(1)
        cast.leave(persten)
    }

    private suspend fun ProtectedAccess.invade(
        temple: SceneRegion,
        cordelia: Npc,
        cast: EyeCast,
    ): List<Npc> {
        mesboxNp(" ")
        val creatures = mutableListOf<Npc>()
        for (wave in WAVES) {
            for ((type, x, destZ) in wave) {
                val npc = cast.enter(type, temple[x, 5685], temple[x, 5684])
                npc.spotanim("spotanim.abyssal_demon_teleport")
                npc.walk(temple[x, destZ])
                creatures += npc
            }
            soundSynth("synth.quick_teleport")
            delay(1)
        }
        delay(3)
        moveCamera(temple[2399, 5667], height = 400, rate = 3)
        turnCamera(temple[2399, 5684], height = 270, rate = 1)
        cordelia.walk(temple[2399, 5672])
        delay(5)
        return creatures
    }

    private suspend fun ProtectedAccess.smite(
        cordelia: Npc,
        creatures: List<Npc>,
        cast: EyeCast,
    ) {
        cordelia.anim("seq.human_casting")
        soundSynth("synth.saradomin_strike", delay = 2)
        mesboxNp(" ")
        delay(1)
        for (npc in creatures) {
            npc.spotanim("spotanim.saradomin_lightning", delay = 22, height = 128)
        }
        delay(1)
        for (npc in creatures) {
            val isPyramid = npc.id == PYRAMID.asRSCM(RSCMType.NPC)
            npc.hitpoints = 0
            npc.showDamage(source = null, if (isPyramid) PYRAMID_DAMAGE else WALKER_DAMAGE)
            npc.showHealth(CREATURE_BAR)
        }
        soundSynth("synth.fourface_death", delay = 4)
        soundSynth("synth.abyssal_walker_death", delay = 4)
        delay(1)
        for (npc in creatures) {
            val isPyramid = npc.id == PYRAMID.asRSCM(RSCMType.NPC)
            npc.anim(if (isPyramid) "seq.abyssal_pyramid_death" else "seq.abyssal_walker_death")
        }
        delay(2)
        creatures.forEach(cast::leave)
        delay(2)
    }

    private suspend fun ProtectedAccess.wakeGuardian(temple: SceneRegion, cast: EyeCast) {
        cutTo(temple.map(GUARDIAN_CAMERA))
        delay(2)
        val guardian = cast.enter(GREAT_GUARDIAN, temple[2397, 5661], temple[2397, 5664])
        guardian.anim("seq.portal_guardian_spawn")
        soundSynth("synth.lore_summon")
        delay(3)
    }

    /** The charged Great Guardian closes the rift, which ends the player's time in the temple. */
    internal suspend fun closeRift(access: ProtectedAccess): Boolean =
        regions.withCopies(access, EyeMap.QUIET_TEMPLE) { copies ->
            val temple = SceneRegion(copies.single())
            val cast = EyeCast(npcRepo)
            lateinit var guardian: Npc
            lateinit var rift: LocInfo
            access.lockedScene(
                vantage = temple[VANTAGE],
                faceAt = temple[2398, 5668],
                camera = temple.map(GUARDIAN_CAMERA),
                returnTo = EyeMap.TOWER_BASEMENT,
                underFade = {
                    rift = addRift(temple)
                    guardian = gatherAroundGuardian(temple, cast)
                    music.play(access.player, MusicRow.getRow(RIFT_MUSIC))
                },
                teardown = cast::clear,
            ) {
                startDialogue {
                    greatGuardian(
                        neutral,
                        "Humans, I now have the power to close the rift. Brace yourselves!",
                    )
                }
                sealRift(temple, guardian, rift)
                startDialogue {
                    greatGuardian(neutral, "We are safe, for now.")
                    tamara(worried, "What was all that? What happened?")
                    greatGuardian(
                        neutral,
                        "That was a rift into an area of the Abyss known as the Scar.",
                    )
                    cordelia(
                        confused,
                        "The Scar? But I thought this was meant to be a teleportation matrix.",
                    )
                    greatGuardian(
                        neutral,
                        "You are mistaken. While it is true that teleportation magic is " +
                            "strong here, that is only a side effect of this temple's history.",
                    )
                    felix(confused, "What history?")
                    greatGuardian(
                        neutral,
                        "This temple was built to house a powerful artefact. Many sought to " +
                            "claim this artefact for themselves, including servants of the " +
                            "Fallen Empire.",
                    )
                    greatGuardian(
                        neutral,
                        "In their attempt to claim the artefact, they used magic they did not " +
                            "understand. The rift to the Scar was created as a result.",
                    )
                    chatPlayer(confused, "This artefact... you mean the Eye?")
                    greatGuardian(
                        neutral,
                        "You are correct. The Eye was removed after the battle, but not " +
                            "before the Justiciar of the Lion used it to seal the rift once " +
                            "more.",
                    )
                    greatGuardian(
                        neutral,
                        "She then created us, the Guardians of the Rift, to protect this " +
                            "place in the event the rift was ever reopened.",
                    )
                    felix(sad, "And we reopened it.")
                    cordelia(happy, "But it's been sealed again now! The danger is gone.")
                    greatGuardian(
                        neutral,
                        "Incorrect. Without the power of the Eye, we have no way to seal the " +
                            "rift permanently. It will soon reopen once more. You should " +
                            "leave before that happens.",
                    )
                    tamara(neutral, "No. This was our mistake. I'm staying to help fix it.")
                    felix(neutral, "Me too!")
                    cordelia(confused, "Well if you two are staying, I guess I will as well.")
                    greatGuardian(neutral, "Your support will be invaluable.")
                    tamara(
                        neutral,
                        "${player.displayName}, could you go back to the Wizards' Tower and " +
                            "let Sedridor know what happened here?",
                    )
                    chatPlayer(quiz, "Alright, if you're absolutely sure about this.")
                    felix(sad, "What about Persten? We have to help her.")
                    greatGuardian(
                        neutral,
                        "No part of the Abyss is more dangerous than the Scar. Your friend " +
                            "will have already been consumed.",
                    )
                    greatGuardian(
                        neutral,
                        "Now, the power of the Abyss grows. The rift will soon reopen once " +
                            "more. Those of you staying should prepare yourselves.",
                    )
                    chatPlayer(quiz, "Then I guess I'd better go and see Sedridor. Good luck.")
                }
                eye.reach(this, EyeStage.REPORT_TO_SEDRIDOR)
                mesboxNp(" ")
            }
        }

    private fun gatherAroundGuardian(temple: SceneRegion, cast: EyeCast): Npc {
        cast.enter(TAMARA, temple[2400, 5669], temple[2400, 5668])
        cast.enter(CORDELIA, temple[2397, 5670], temple[2397, 5669])
        val felix = cast.enter(FELIX, temple[2404, 5670], temple[2403, 5670])
        felix.walk(temple[2401, 5670])
        return cast.enter(GREAT_GUARDIAN, temple[2397, 5661], temple[2397, 5664])
    }

    private suspend fun ProtectedAccess.sealRift(
        temple: SceneRegion,
        guardian: Npc,
        rift: LocInfo,
    ) {
        mesboxNp(" ")
        guardian.anim("seq.portal_guardian_surge")
        for (step in 0 until BEAM_LENGTH) {
            val height = BEAM_START_HEIGHTS.getOrElse(step) { BEAM_HEIGHT }
            val tile = temple[2399, 5667 + step]
            val beam = effect("spotanim.fx_beam_attack01")
            worldRepo.spotanimMap(beam, tile, height, BEAM_DELAY + step)
        }
        worldRepo.spotanimMap(
            effect("spotanim.firewave_impact"),
            temple[2399, 5667 + BEAM_LENGTH],
            BEAM_HEIGHT,
            BEAM_DELAY + BEAM_LENGTH,
        )
        soundSynth("synth.gotr_guardian_close_rift_power_beam_04")
        delay(2)
        cutTo(temple.map(BEAM_CAMERA))
        delay(3)
        worldRepo.locAnim(rift, "seq.death_office_portal_death_loop")
        soundSynth("synth.gotr_death_portal_close_03")
        delay(4)
        locRepo.del(rift, Int.MAX_VALUE)
        delay(2)
        music.play(player, MusicRow.getRow(TEMPLE_MUSIC))
        delay(1)
        cutTo(temple.map(GUARDIAN_CAMERA))
    }

    private fun effect(name: String) = SpotanimType(name.asRSCM(RSCMType.SPOTANIM))

    internal companion object {
        const val TEMPLE_MUSIC = "dbrow.music_temple_of_the_eye"
        const val RIFT_MUSIC = "dbrow.music_gotr_minigame"

        val VANTAGE = CoordGrid(2398, 5669)
        val OPENING_CAMERA: SceneCamera =
            camera(CoordGrid(2395, 5662), 470, CoordGrid(2401, 5675), 270)

        private val GUARDIAN_CAMERA =
            camera(CoordGrid(2386, 5663), 970, CoordGrid(2408, 5667), 170)
        private val BEAM_CAMERA =
            camera(CoordGrid(2399, 5667), 820, CoordGrid(2399, 5684), 380)

        private const val PERSTEN = "npc.tote_persten_cutscene"
        private const val TAMARA = "npc.tote_tamara_cutscene"
        private const val CORDELIA = "npc.tote_cordelia_cutscene"
        private const val FELIX = "npc.tote_felix_cutscene"
        private const val GREAT_GUARDIAN = "npc.tote_great_guardian_noop"
        private const val PYRAMID = "npc.tote_abyssal_pyramid_cutscene"
        private const val WALKER = "npc.tote_abyssal_walker_cutscene"

        private const val PYRAMID_DAMAGE = 32
        private const val WALKER_DAMAGE = 44

        private const val BEAM_LENGTH = 19
        private const val BEAM_DELAY = 90
        private const val BEAM_HEIGHT = 242
        private val BEAM_START_HEIGHTS = listOf(122, 182)

        private val BESIDE = listOf(-1, 1)

        /** Who comes out of the rift on each tick, in which column, and how far they get. */
        private val WAVES =
            listOf(
                listOf(Triple(PYRAMID, 2400, 5677), Triple(WALKER, 2398, 5677)),
                listOf(Triple(PYRAMID, 2397, 5678)),
                listOf(Triple(WALKER, 2399, 5677)),
                listOf(Triple(WALKER, 2401, 5678), Triple(PYRAMID, 2398, 5679)),
            )
    }
}
