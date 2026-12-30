package org.rsmod.content.quest.area.corsaircove

import jakarta.inject.Inject
import org.rsmod.api.player.hook.SpadeDigHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

/** Digging up Gnocci's possessed doll, which turns out to be clockwork and walks into the sea. */
class DollDigHook
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val worldRepo: WorldRepository,
    private val collision: CollisionFlagMap,
) : SpadeDigHook {
    override fun claims(player: Player): Boolean =
        player.curseGnocci == CurseGnocci.INTERVIEWED &&
            player.coords.level == DIG_SITE.level &&
            player.coords.chebyshevDistance(DIG_SITE) <= DIG_RANGE

    override suspend fun ProtectedAccess.beforeDig(): Boolean {
        faceSquare(BURIAL_MARK)
        var searching = false
        startDialogue {
            chatPlayer(worried, "Okay, he said he buried the possessed doll in the sand...")
            searching =
                choice2(
                    "Search for the possessed doll and face the consequences.",
                    true,
                    "Leave the thing alone.",
                    false,
                )
            if (!searching) {
                chatPlayer(neutral, "Actually, it sounds scary.")
            }
        }
        if (searching) {
            anim("seq.human_dig")
            soundSynth("synth.digspade")
            delay(1)
            releaseDoll()
        }
        return false
    }

    override suspend fun ProtectedAccess.dig() = Unit

    private suspend fun ProtectedAccess.releaseDoll() {
        player.curseGnocci = CurseGnocci.DOLL_DUG
        val doll = Npc("npc.corscurs_doll_multi", GnocciScene.BURIAL_SPOT)
        doll.respawnDir = Direction.NorthEast
        npcRepo.add(doll, DOLL_LIFESPAN)
        doll.noneMode()
        try {
            walkIntoSea(doll)
        } finally {
            if (doll.isSlotAssigned) {
                npcRepo.del(doll, Int.MAX_VALUE)
            }
        }
        spotanimMap(worldRepo, "spotanim.watersplash", ROUTE.last())
        soundSynth("synth.watersplash")
        startDialogue { chatPlayer(confused, verdict()) }
    }

    private suspend fun ProtectedAccess.walkIntoSea(doll: Npc) {
        soundSynth(GnocciScene.CLOCKWORK)
        for ((step, tile) in ROUTE.withIndex()) {
            delay(1)
            faceSquare(doll.coords)
            doll.teleport(collision, tile)
            soundSynth(GnocciScene.CLOCKWORK)
            if (step == SPEAKING_STEP) {
                startDialogue { access.chatPlayerNoContinue(confused, verdict()) }
            }
        }
        delay(2)
    }

    private fun ProtectedAccess.verdict(): String {
        val clockwork = "That's not possessed.<br>That sounds more like clockwork."
        return if (player.statBase("stat.crafting") >= CLOCKWORK_LEVEL) {
            "$clockwork<br>In fact I've got the Crafting level to make those."
        } else {
            clockwork
        }
    }

    private companion object {
        const val DIG_RANGE = 3
        const val DOLL_LIFESPAN = 30
        const val SPEAKING_STEP = 2
        const val CLOCKWORK_LEVEL = 18

        val DIG_SITE = CoordGrid(2503, 2839)
        val BURIAL_MARK = CoordGrid(2504, 2839)
        val ROUTE =
            listOf(
                CoordGrid(2505, 2840),
                CoordGrid(2506, 2841),
                CoordGrid(2507, 2842),
                CoordGrid(2508, 2842),
                CoordGrid(2509, 2841),
                CoordGrid(2509, 2840),
                CoordGrid(2509, 2839),
                CoordGrid(2509, 2838),
            )
    }
}
