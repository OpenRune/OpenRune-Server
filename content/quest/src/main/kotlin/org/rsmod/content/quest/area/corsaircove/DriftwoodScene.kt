package org.rsmod.content.quest.area.corsaircove

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.map.Direction
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid

/** Smoking Ithoi out of his sickbed by setting fire to the driftwood under his hut. */
class DriftwoodScene
@Inject
constructor(private val scenes: CurseScenes, private val worldRepo: WorldRepository) {
    suspend fun ProtectedAccess.lightDriftwood() {
        arriveDelay()
        val stage = player.curseStage
        when {
            stage == CurseStage.ITHOI_CHALLENGED -> burnDriftwood()
            stage > CurseStage.ITHOI_CHALLENGED ->
                startDialogue { chatPlayer(sad, "It's too wet.") }
            stage >= CurseStage.AT_THE_COVE ->
                startDialogue {
                    chatPlayer(
                        neutral,
                        "Maybe I should try to get more information out of him before trying to " +
                            "make his hut catch fire.",
                    )
                }
            else -> mes("Nothing interesting happens.")
        }
    }

    private suspend fun ProtectedAccess.burnDriftwood() {
        val exit = player.coords
        faceSquare(DRIFTWOOD)
        mesboxNp("You light the driftwood...")
        delay(1)
        anim("seq.human_createfire")
        delay(2)
        resetAnim()
        player.curseStage = CurseStage.DRIFTWOOD_BURNING
        soundSynth("synth.fire_lit")
        try {
            fadeOut(QUICK_FADE)
            delay(1)
            val shown = with(scenes) { perform(HUT, exit) { smokeOut(this) } }
            if (shown) {
                startDialogue { chatPlayer(shocked, NOT_SICK) }
            }
        } finally {
            if (player.curseStage == CurseStage.DRIFTWOOD_BURNING) {
                player.curseStage = CurseStage.ITHOI_CHALLENGED
            }
            closeFadeOverlayNow()
        }
    }

    private suspend fun ProtectedAccess.smokeOut(set: CurseSet) =
        with(set) {
            hideHud()
            vanish()
            enter(CoordGrid(2530, 2841, 1))
            val sick = cast("npc.corscurs_navigator_sick", IthoiFight.POST, Direction.South)
            delay(2)
            cut(CurseCamera(CoordGrid(2529, 2835, 1), 200, CoordGrid(2529, 2841, 1), 170))
            soundSynth("synth.fire_crackling_med")
            delay(1)
            fadeIn()
            moveCamera(CoordGrid(2529, 2837, 1), 200)
            delay(2)
            sick.say("Arrr... uh-oh!")
            delay(2)
            fadeOut(QUICK_FADE)
            delay(1)
            resetTransmog()
            enter(PLAYER, facing = FIRE)
            dismiss(sick)
            delay(1)
            cut(CurseCamera(CoordGrid(2531, 2841), 300, CoordGrid(2531, 2835), 240))
            delay(1)
            val ithoi = cast("npc.corscurs_navigator_running", RUN_START, Direction.East)
            fadeIn()
            for (tile in RUN_IN) {
                delay(1)
                ithoi.step(tile)
            }
            delay(3)
            ithoi.say("Arrr!")
            delay(1)
            douseFire(set, ithoi)
            for (tile in RUN_OUT) {
                delay(1)
                ithoi.step(tile)
                if (tile == RUN_OUT.first()) {
                    moveCamera(CoordGrid(2531, 2840), 300)
                }
            }
            fadeOut(QUICK_FADE)
            delay(1)
            with(scenes) { bringBack(PLAYER) }
            faceSquare(DRIFTWOOD)
            delay(1)
            fadeIn()
        }

    private suspend fun ProtectedAccess.douseFire(set: CurseSet, ithoi: Npc) =
        with(set) {
            ithoi.look(FIRE)
            ithoi.spotanim("spotanim.waterbolt_casting", height = 92)
            ithoi.anim("seq.human_caststrike")
            soundSynth("synth.waterbolt_cast_and_fire")
            worldRepo.projAnim(waterBolt(ithoi, set[FIRE]))
            delay(2)
            player.curseStage = CurseStage.ITHOI_EXPOSED
            spotanimMap(worldRepo, "spotanim.waterbolt_impact", set[FIRE], height = 10)
            soundSynth("synth.waterbolt_hit")
            soundSynth("synth.steam_high", delay = 10)
            startDialogue { access.chatPlayerNoContinue(shocked, NOT_SICK) }
        }

    private fun waterBolt(ithoi: Npc, fire: CoordGrid) =
        ProjAnim(
            spotanim = "spotanim.waterbolt_travel".asRSCM(RSCMType.SPOTANIM),
            startHeight = 172,
            endHeight = 10,
            startTime = 51,
            endTime = 56,
            angle = 8,
            progress = 64,
            sourceIndex = 0,
            targetIndex = 0,
            startCoord = ithoi.coords,
            endCoord = fire,
        )

    private companion object {
        const val NOT_SICK =
            "Well, I guess that proves he's well enough to get up! And apparently he knows some " +
                "magic too."

        val DRIFTWOOD = CoordGrid(2530, 2837)
        val FIRE = CoordGrid(2531, 2837)
        val PLAYER = CoordGrid(2529, 2838)
        val RUN_START = CoordGrid(2529, 2833)
        val RUN_IN =
            listOf(
                CoordGrid(2530, 2833),
                CoordGrid(2532, 2833),
                CoordGrid(2532, 2835),
                CoordGrid(2532, 2836),
            )
        val RUN_OUT = listOf(CoordGrid(2532, 2835), CoordGrid(2532, 2833), CoordGrid(2529, 2833))

        val HUT: RegionTemplate =
            RegionTemplate.create {
                copyAllLevels(copyZoneX = 313, copyZoneZ = 352) {
                    zoneWidth = 6
                    zoneLength = 7
                }
            }
    }
}
