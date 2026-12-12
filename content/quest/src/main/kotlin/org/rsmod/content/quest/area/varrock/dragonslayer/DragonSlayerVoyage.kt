package org.rsmod.content.quest.area.varrock.dragonslayer

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.content.quest.area.misthalin.SceneCamera
import org.rsmod.content.quest.area.misthalin.lockedScene
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.STAGE_CRANDOR
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.STAGE_NED_HIRED
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.shipFullyFixed
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.shipOneThird
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.shipTwoThirds
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

/**
 * The voyage to Crandor: Ned sails the Lady Lumbridge out, Elvarg sets the deck alight and the
 * ship runs aground. Played in a private copy of the ship-at-sea map, laid out as Jagex lays it
 * out (the five ship zones in the middle of an 8x8 sea). The stage moves to Crandor before the
 * scene starts, so a player who logs out mid-voyage still wakes up on the beach.
 */
class DragonSlayerVoyage
@Inject
constructor(
    private val quest: DragonSlayerQuest,
    private val regionRepo: RegionRepository,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
) {
    suspend fun sail(access: ProtectedAccess) {
        val player = access.player
        val firstVoyage = quest.stage(player) == STAGE_NED_HIRED
        player.shipOneThird = 0
        player.shipTwoThirds = 0
        player.shipFullyFixed = 0
        if (firstVoyage) {
            quest.setStage(access, STAGE_CRANDOR)
        }
        val region = regionRepo.add(TEMPLATE)
        region?.let(regionRepo::protect)
        val scene = VoyageScene(region)
        val crew = mutableListOf<Npc>()
        try {
            access.midiSong(SAILING_MUSIC)
            access.ifOpenMain(CHART)
            access.delay(CHART_TICKS)
            access.ifClose()
            access.lockedScene(
                vantage = scene[PLAYER_TILE],
                faceAt = scene[NED_TILE],
                camera = SceneCamera(scene[OPENING_EYE], 100, scene[OPENING_LOOK], 25),
                returnTo = CRANDOR_BEACH,
                underFade = {
                    crew += spawn(NED_CUTSCENE, scene[NED_TILE], scene[NED_TILE].translateX(1))
                    if (firstVoyage) {
                        crew += spawn(JENKINS_CUTSCENE, scene[JENKINS_TILE], scene[JENKINS_TILE].translateZ(-1))
                    }
                },
                teardown = { crew.forEach { if (it.isSlotAssigned) npcRepo.del(it, Int.MAX_VALUE) } },
            ) {
                voyage(scene, crew.first(), crew.firstOrNull { it.isType(JENKINS_CUTSCENE) })
            }
            access.camMoveToV3(BEACH_EYE, height = 300, rate = SNAP, rate2 = SNAP)
            access.camLookAtV3(CRANDOR_BEACH, height = 200, rate = SNAP, rate2 = SNAP)
            access.startDialogue {
                mesbox("You are knocked unconscious and later awake on an ash-strewn beach.")
            }
            access.camReset()
        } finally {
            region?.let(regionRepo::unprotect)
        }
    }

    private fun spawn(type: String, coords: CoordGrid, facing: CoordGrid): Npc {
        val npc = Npc(type, coords)
        npcRepo.add(npc, CREW_LIFESPAN)
        npc.movementLocked = true
        npc.faceSquare(facing)
        return npc
    }

    private suspend fun ProtectedAccess.voyage(scene: VoyageScene, ned: Npc, jenkins: Npc?) {
        faceSquare(ned.coords)
        camLookAtV3(scene[OPENING_LOOK], height = 25, rate = SNAP, rate2 = SNAP)
        camMoveToV3(scene[OPENING_EYE], height = 100, rate = SNAP, rate2 = SNAP)
        camMoveToV3(scene[OPENING_DRIFT], height = 100, rate = DRIFT, rate2 = DRIFT)
        camShake(CamShakeAxis.UP_DOWN, 0, ROCKING_AMPLITUDE, ROCKING_RATE)
        startDialogue {
            chatNpcSpecific(CAPTAIN_NED, NED_CUTSCENE, happy, "Ah, it's good to feel the salt spray on my face once again!")
        }
        camMoveToV3(scene[CREW_EYE], height = 100, rate = DRIFT, rate2 = DRIFT)
        camLookAtV3(scene[NED_TILE], height = 25, rate = DRIFT, rate2 = DRIFT)
        startDialogue {
            chatNpcSpecific(
                CAPTAIN_NED,
                NED_CUTSCENE,
                neutral,
                "And this is a mighty fine ship. She don't look much, but she handles like a dream.",
            )
        }
        camMoveToV3(scene[QUESTION_EYE], height = 300, rate = DRIFT, rate2 = DRIFT)
        camLookAtV3(scene[NED_TILE], height = 100, rate = DRIFT, rate2 = DRIFT)
        startDialogue {
            chatPlayer(quiz, "How much longer until we reach Crandor?")
            chatNpcSpecific(
                CAPTAIN_NED,
                NED_CUTSCENE,
                happy,
                "Not long now! According to the chart, we'd be able to see Crandor if it wasn't for " +
                    "those clouds on the horizon.",
            )
        }
        midiSong(STORM_MUSIC)
        ifOpenOverlay(CLOUDS)
        soundSynth(THUNDER)
        startDialogue { mesbox("Clouds surround the ship.") }
        if (jenkins != null) {
            faceSquare(jenkins.coords)
            camShakeReset(CamShakeAxis.UP_DOWN)
            camLookAtV3(scene[STORM_LOOK], height = 300, rate = SNAP, rate2 = SNAP)
            camMoveToV3(scene[STORM_EYE], height = 1500, rate = SNAP, rate2 = SNAP)
            camMoveToV3(scene[STORM_DRIFT], height = 1500, rate = DRIFT, rate2 = DRIFT)
            ifCloseSub(CLOUDS)
            jenkins.movementLocked = false
            jenkins.walk(scene[JENKINS_BESIDE_NED])
            startDialogue {
                chatNpcSpecific(
                    JENKINS_NAME,
                    JENKINS_CUTSCENE,
                    sad,
                    "Looks like there's a storm coming up, cap'n. Soon we won't be able to see " +
                        "anything!",
                )
            }
            jenkins.movementLocked = true
            jenkins.faceSquare(ned.coords)
            ned.faceSquare(jenkins.coords)
        } else {
            ifCloseSub(CLOUDS)
        }
        faceSquare(ned.coords)
        startDialogue {
            chatNpcSpecific(CAPTAIN_NED, NED_CUTSCENE, sad, "Oh, well. The weather had been so good up until now.")
        }
        mesboxNp(" ")
        ifOpenOverlay(ELVARG_PASS)
        soundSynth(FLAP_WINGS)
        delay(1)
        ifCloseSub(ELVARG_PASS)
        startDialogue {
            chatPlayer(shocked, "Did you see that?")
            chatNpcSpecific(CAPTAIN_NED, NED_CUTSCENE, quiz, "See what?")
            chatPlayer(neutral, "I thought I saw something up above us.")
        }
        firstStrafe(scene, ned, jenkins)
        ned.faceSquare(coords)
        startDialogue { chatNpcSpecific(CAPTAIN_NED, NED_CUTSCENE, worried, "It's the dragon!") }
        mesboxNp(" ")
        soundSynth(DRAGON_SCREAM)
        ifOpenOverlay(ELVARG_SWOOP)
        delay(2)
        locRepo.add(scene[SPREAD_FIRE], FIRE_2X2, FIRE_TICKS, LocAngle.West, LocShape.CentrepieceStraight)
        delay(1)
        ifCloseSub(ELVARG_SWOOP)
        secondStrafe(scene, ned, jenkins)
        startDialogue { chatNpcSpecific(CAPTAIN_NED, NED_CUTSCENE, worried, "We're going to sink!") }
        camMoveToV3(scene[SINKING_EYE], height = 600, rate = SNAP, rate2 = SNAP)
        camLookAtV3(scene[NED_TILE], height = 100, rate = SNAP, rate2 = SNAP)
        camMoveToV3(scene[SINKING_DRIFT], height = 400, rate = DRIFT, rate2 = DRIFT)
        camShake(CamShakeAxis.UP_DOWN, 0, ROCKING_AMPLITUDE, ROCKING_RATE)
        faceSquare(scene[LAND_AHEAD])
        startDialogue { chatPlayer(shocked, "Look! Land ahead!") }
        ned.faceSquare(scene[LAND_AHEAD])
        camMoveToV3(scene[SINKING_DRIFT], height = 400, rate = CRASH_DRIFT, rate2 = CRASH_DRIFT)
        startDialogue { chatNpcSpecific(CAPTAIN_NED, NED_CUTSCENE, worried, "We're going to crash!") }
        mesboxNp("<col=800000>CRASH!")
        camShake(CamShakeAxis.LEFT_RIGHT, CRASH_SHAKE, 0, 0)
        soundSynth(CRASH_SOUND)
        delay(CRASH_TICKS)
    }

    /** Three fireballs walk across the bow; the deck catches a tick after each lands. */
    private suspend fun ProtectedAccess.firstStrafe(scene: VoyageScene, ned: Npc, jenkins: Npc?) {
        camMoveToV3(scene[FIRST_STRAFE_EYE], height = 300, rate = SNAP, rate2 = SNAP)
        camLookAtV3(scene[FIRST_STRAFE_LOOK], height = 100, rate = SNAP, rate2 = SNAP)
        camMoveToV3(scene[FIRST_STRAFE_DRIFT], height = 300, rate = DRIFT, rate2 = DRIFT)
        soundSynth(DRAGON_BREATH)
        strafe(scene, FIRST_STRAFE)
        delay(1)
        lookAtStrafe(scene[FIRST_STRAFE_LOOK], ned, jenkins)
        delay(1)
        ned.anim(PANIC)
        jenkins?.anim(PANIC_FLAP)
        igniteInTurn(scene, FIRST_STRAFE)
    }

    /** Five fireballs sweep the stern; Jenkins is caught by the fourth. */
    private suspend fun ProtectedAccess.secondStrafe(scene: VoyageScene, ned: Npc, jenkins: Npc?) {
        camMoveToV3(scene[SECOND_STRAFE_EYE], height = 300, rate = SNAP, rate2 = SNAP)
        camLookAtV3(scene[SECOND_STRAFE_LOOK], height = 100, rate = SNAP, rate2 = SNAP)
        camMoveToV3(scene[SECOND_STRAFE_DRIFT], height = 300, rate = DRIFT, rate2 = DRIFT)
        camShake(CamShakeAxis.UP_DOWN, 0, STRAFE_AMPLITUDE, ROCKING_RATE)
        strafe(scene, SECOND_STRAFE)
        delay(1)
        lookAtStrafe(scene[SECOND_STRAFE_LOOK], ned, jenkins)
        ned.anim(PANIC_FLAP)
        jenkins?.anim(PANIC)
        for ((index, fireball) in SECOND_STRAFE.withIndex()) {
            locRepo.add(scene[fireball.target], FIRE_1X1, FIRE_TICKS, LocAngle.West, LocShape.CentrepieceStraight)
            if (jenkins != null && index == JENKINS_SCARED_AFTER) {
                jenkins.anim(JENKINS_SCARED, delay = JENKINS_SCARED_DELAY)
            }
            if (jenkins != null && index == JENKINS_DIES_AFTER) {
                jenkins.anim(JENKINS_DEATH)
                soundSynth(HUMAN_HIT)
                soundSynth(HUMAN_DEATH)
            }
            delay(1)
        }
        if (jenkins != null && jenkins.isSlotAssigned) {
            npcRepo.del(jenkins, Int.MAX_VALUE)
        }
        locRepo.add(scene[STERN_FIRE], FIRE_2X2, FIRE_TICKS, LocAngle.West, LocShape.CentrepieceStraight)
    }

    private fun ProtectedAccess.lookAtStrafe(target: CoordGrid, ned: Npc, jenkins: Npc?) {
        faceSquare(target)
        ned.faceSquare(target)
        jenkins?.faceSquare(target)
    }

    private fun ProtectedAccess.strafe(scene: VoyageScene, fireballs: List<Fireball>) {
        val projectile = FIREBALL.asRSCM(RSCMType.SPOTANIM)
        for ((index, fireball) in fireballs.withIndex()) {
            val start = index * FIREBALL_SPACING
            val land = start + FIREBALL_FLIGHT
            worldRepo.projAnim(
                ProjAnim(
                    spotanim = projectile,
                    startHeight = FIREBALL_HEIGHT,
                    endHeight = 0,
                    startTime = start,
                    endTime = land,
                    angle = 0,
                    progress = 0,
                    sourceIndex = 0,
                    targetIndex = 0,
                    startCoord = scene[fireball.source],
                    endCoord = scene[fireball.target],
                )
            )
            spotanimMap(worldRepo, FIRE_SPOTANIM, scene[fireball.target], delay = land)
            soundSynth(BURNING_FIRE, delay = land)
        }
    }

    private suspend fun ProtectedAccess.igniteInTurn(scene: VoyageScene, fireballs: List<Fireball>) {
        for (fireball in fireballs) {
            locRepo.add(scene[fireball.target], FIRE_1X1, FIRE_TICKS, LocAngle.West, LocShape.CentrepieceStraight)
            delay(1)
        }
    }

    /** Maps a ship-at-sea tile into this player's copy, keeping the template's layout. */
    private class VoyageScene(private val region: Region?) {
        operator fun get(coords: CoordGrid): CoordGrid {
            if (region == null) {
                return coords
            }
            val dx = coords.x - SHIP_SOUTH_WEST.x + SHIP_OFFSET_TILES
            val dz = coords.z - SHIP_SOUTH_WEST.z + SHIP_OFFSET_TILES
            return CoordGrid(region.southWest.x + dx, region.southWest.z + dz, coords.level)
        }
    }

    private data class Fireball(val source: CoordGrid, val target: CoordGrid)

    private companion object {
        val SHIP_SOUTH_WEST = CoordGrid(2056, 5512, 0)
        const val SHIP_OFFSET_ZONES = 3
        const val SHIP_OFFSET_TILES = SHIP_OFFSET_ZONES * 8
        const val SEA_ZONES = 8
        const val LEVELS = 4

        val SHIP_ZONES =
            listOf(
                CoordGrid(2056, 5512, 0),
                CoordGrid(2056, 5520, 0),
                CoordGrid(2064, 5512, 0),
                CoordGrid(2064, 5520, 0),
                CoordGrid(2072, 5512, 0),
            )
        val OPEN_SEA = CoordGrid(2072, 5520, 0)

        val TEMPLATE: RegionTemplate =
            RegionTemplate.create {
                val ship = SHIP_ZONES.associateBy { (it.x - SHIP_SOUTH_WEST.x) / 8 to (it.z - SHIP_SOUTH_WEST.z) / 8 }
                for (level in 0 until LEVELS) {
                    for (zoneX in 0 until SEA_ZONES) {
                        for (zoneZ in 0 until SEA_ZONES) {
                            val local = (zoneX - SHIP_OFFSET_ZONES) to (zoneZ - SHIP_OFFSET_ZONES)
                            val source = ship[local] ?: OPEN_SEA
                            this[zoneX, zoneZ, level] = ZoneKey.from(CoordGrid(source.x, source.z, level))
                        }
                    }
                }
            }

        val PLAYER_TILE = CoordGrid(2066, 5516, 1)
        val NED_TILE = CoordGrid(2066, 5517, 1)
        val JENKINS_TILE = CoordGrid(2063, 5518, 1)
        val JENKINS_BESIDE_NED = CoordGrid(2066, 5518, 1)
        val LAND_AHEAD = CoordGrid(2072, 5517, 1)

        val OPENING_LOOK = CoordGrid(2069, 5517, 1)
        val OPENING_EYE = CoordGrid(2077, 5518, 1)
        val OPENING_DRIFT = CoordGrid(2074, 5516, 1)
        val CREW_EYE = CoordGrid(2073, 5516, 1)
        val QUESTION_EYE = CoordGrid(2069, 5513, 1)
        val STORM_LOOK = CoordGrid(2064, 5520, 1)
        val STORM_EYE = CoordGrid(2074, 5525, 1)
        val STORM_DRIFT = CoordGrid(2064, 5525, 1)
        val FIRST_STRAFE_EYE = CoordGrid(2072, 5517, 1)
        val FIRST_STRAFE_LOOK = CoordGrid(2062, 5515, 1)
        val FIRST_STRAFE_DRIFT = CoordGrid(2072, 5520, 1)
        val SECOND_STRAFE_EYE = CoordGrid(2068, 5518, 1)
        val SECOND_STRAFE_LOOK = CoordGrid(2062, 5518, 1)
        val SECOND_STRAFE_DRIFT = CoordGrid(2074, 5526, 1)
        val SINKING_EYE = CoordGrid(2074, 5526, 1)
        val SINKING_DRIFT = CoordGrid(2064, 5518, 1)
        val SPREAD_FIRE = CoordGrid(2064, 5516, 1)
        val STERN_FIRE = CoordGrid(2062, 5517, 1)

        val FIRST_STRAFE =
            listOf(
                Fireball(CoordGrid(2076, 5526, 1), CoordGrid(2065, 5516, 1)),
                Fireball(CoordGrid(2073, 5526, 1), CoordGrid(2064, 5516, 1)),
                Fireball(CoordGrid(2078, 5526, 1), CoordGrid(2063, 5516, 1)),
            )
        val SECOND_STRAFE =
            listOf(
                Fireball(CoordGrid(2057, 5522, 1), CoordGrid(2063, 5518, 1)),
                Fireball(CoordGrid(2060, 5522, 1), CoordGrid(2064, 5518, 1)),
                Fireball(CoordGrid(2063, 5522, 1), CoordGrid(2065, 5518, 1)),
                Fireball(CoordGrid(2066, 5522, 1), CoordGrid(2066, 5518, 1)),
                Fireball(CoordGrid(2068, 5522, 1), CoordGrid(2067, 5518, 1)),
            )

        val CRANDOR_BEACH = CoordGrid(2849, 3238, 0)
        val BEACH_EYE = CoordGrid(2854, 3241, 0)

        const val NED_CUTSCENE = "npc.dragonslayer_ned_cutscene"
        const val JENKINS_CUTSCENE = "npc.dragonslayer_jenkins_cutscene"
        const val CAPTAIN_NED = "Captain Ned"
        const val JENKINS_NAME = "Cabin Boy Jenkins"
        const val CREW_LIFESPAN = 500

        const val CHART = "interface.dragon_slayer_qip_cr_journey"
        const val CHART_TICKS = 5
        const val CLOUDS = "interface.dragon_slayer_qip_clouds"
        const val ELVARG_PASS = "interface.dragon_slayer_qip_elvarg"
        const val ELVARG_SWOOP = "interface.dragon_slayer_qip_elvarg_fly"
        const val FIRE_1X1 = "loc.dragon_slayer_qip_fire_1x1"
        const val FIRE_2X2 = "loc.dragon_slayer_qip_fire_2x2"
        const val FIRE_TICKS = 300
        const val FIRE_SPOTANIM = "spotanim.dragon_slayer_qip_fire_spotanim"
        const val FIREBALL = "spotanim.dragon_slayer_qip_fireball_projectile"
        const val FIREBALL_HEIGHT = 1000
        const val FIREBALL_FLIGHT = 55
        const val FIREBALL_SPACING = 30
        const val PANIC = "seq.emote_panic"
        const val PANIC_FLAP = "seq.emote_panic_flap"
        const val JENKINS_SCARED = "seq.dragon_slayer_qip_jen_scared"
        const val JENKINS_SCARED_DELAY = 6
        const val JENKINS_SCARED_AFTER = 1
        const val JENKINS_DIES_AFTER = 3
        const val JENKINS_DEATH = "seq.human_death"

        const val SNAP = 232
        const val DRIFT = 1
        const val CRASH_DRIFT = 2
        const val ROCKING_AMPLITUDE = 10
        const val STRAFE_AMPLITUDE = 5
        const val ROCKING_RATE = 8
        const val CRASH_SHAKE = 20
        const val CRASH_TICKS = 3

        const val SAILING_MUSIC = "midi.crest_of_a_wave"
        const val STORM_MUSIC = "midi.wet_and_wild"
        const val THUNDER = "synth.dragonslayer_thunder"
        const val FLAP_WINGS = "synth.dragonslayer_flapwings"
        const val DRAGON_SCREAM = "synth.dragonslayer_dragonscream"
        const val DRAGON_BREATH = "synth.dragonslayer_dragonbreath"
        const val BURNING_FIRE = "synth.dragonslayer_burningfire"
        const val HUMAN_HIT = "synth.human_hit"
        const val HUMAN_DEATH = "synth.human_death"
        const val CRASH_SOUND = "synth.dragonslayer_crash_ship"
    }
}
