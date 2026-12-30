package org.rsmod.content.quest.area.corsaircove

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.table.QuestRow
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

/** Looking for Colin's mermaid: an ogre standing in an endless sea, seen through the telescope. */
class TelescopeScene @Inject constructor(private val scenes: CurseScenes) {
    suspend fun ProtectedAccess.useTelescope() {
        arriveDelay()
        val stage = player.curseStage
        when {
            stage < CurseStage.AT_THE_COVE || stage >= CurseStage.COMPLETE ->
                mes("Nothing interesting happens.")
            stage >= CurseStage.HEARD_OF_DINNER ->
                mesbox(
                    "You don't feel you need to see the sea any closer up. It's right in front " +
                        "of you already."
                )
            player.curseColin == CurseColin.INTERVIEWED -> findMermaid()
            player.curseColin > CurseColin.INTERVIEWED ->
                startDialogue {
                    chatPlayer(
                        laugh,
                        "I've seen enough of that ogre already. Colin might be relieved to hear " +
                            "it wasn't a mermaid.",
                    )
                }
            else -> mes("Nothing interesting happens.")
        }
    }

    private suspend fun ProtectedAccess.findMermaid() {
        val exit = player.coords
        faceSquare(TELESCOPE)
        startDialogue { chatPlayer(confused, "Let's see if I can find that mermaid he saw...") }
        anim("seq.human_use_wom_telecope")
        with(scenes) {
            restoringMusic {
                hushMusic()
                emptyBox()
                fadeOut()
                delay(2)
                if (perform(SEA, exit) { spotOgre(this, exit) }) {
                    delay(2)
                    player.curseColin = CurseColin.TELESCOPE_USED
                    startDialogue { chatPlayer(laugh, thatsNoMermaid()) }
                }
            }
        }
    }

    private suspend fun ProtectedAccess.spotOgre(set: CurseSet, exit: CoordGrid) {
        val corner = set.region.southWest
        with(set) {
            hideHud()
            player.npcViewDistance = OGRE_VIEW_DISTANCE
            enterCopy(corner)
            delay(1)
            jingle("jingle.brain_op_jingle")
            delay(1)
            castInCopy("npc.corscurs_ogre", corner.translate(22, 33), Direction.South)
            camMoveToV3(corner.translate(24, 5), EYE_HEIGHT, SNAP, SNAP_EASE)
            camLookAtV3(corner.translate(24, 30), LOOK_HEIGHT, SNAP, SNAP_EASE)
            delay(1)
            ifOpenOverlay("interface.wom_telescope", FULL_SCREEN)
            camMoveToV3(corner.translate(24, 10), EYE_HEIGHT, rate = 1, rate2 = 1)
            delay(6)
            jingle("jingle.ogre_boat_journey")
            delay(2)
            startDialogue { access.chatPlayerNoContinue(laugh, thatsNoMermaid()) }
            delay(7)
            blackOut()
            delay(1)
            with(scenes) { bringBack(exit) }
            fadeIn()
        }
    }

    private fun ProtectedAccess.thatsNoMermaid(): String =
        "That doesn't look anything like a mermaid.<br>" +
            if (metBugs()) {
                "That's Bugs, the son of that chompy hunter, Rantz!"
            } else {
                "That's an ogre!"
            }

    private companion object {
        const val FULL_SCREEN = "component.toplevel_osrs_stretch:overlay_atmosphere"
        const val EYE_HEIGHT = 400
        const val LOOK_HEIGHT = 300
        const val SNAP = 232
        const val SNAP_EASE = 100
        const val SEA_ZONES = 6

        /** The ogre stands further from the player's own tile than npcs are normally sent. */
        const val OGRE_VIEW_DISTANCE = 48

        val TELESCOPE = CoordGrid(2528, 2835, 1)

        val SEA: RegionTemplate =
            RegionTemplate.create {
                for (x in 0 until SEA_ZONES) {
                    for (z in 0 until SEA_ZONES) {
                        this[x, z, 0] = ZoneKey(316, 352, 0)
                    }
                }
            }
    }
}

/** Read from saved progress, so that nobody claims to know an ogre they have never met. */
internal fun ProtectedAccess.metBugs(): Boolean =
    vars["varp.chompybird"] >= QuestRow.getRow("dbrow.quest_bigchompybirdhunting").endstate
