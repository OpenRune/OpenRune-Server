package org.rsmod.content.quest.area.corsaircove

import dev.openrune.ServerCacheManager
import dev.openrune.types.MoveRestrict
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.dialogue.mesanims
import org.rsmod.api.player.hook.SpadeDigHook
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.content.quest.manager.Quest
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

internal class CorsairCurseScenery(
    private val quest: Quest,
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val collision: CollisionFlagMap,
    private val worldRepo: WorldRepository,
    private val cutscene: CorsairCurseCutscene,
    private val music: MusicPlayer,
) : SpadeDigHook {

    override fun claims(player: Player): Boolean {
        val stage = quest.getQuestStage(player)
        if (stage != CorsairCurseStage.AtTheCove && stage != CorsairCurseStage.TheoriesRuledOut) {
            return false
        }
        return player.coords.level == DigTile.level &&
            player.coords in dollDigTiles() &&
            player.vars["varbit.corscurs_cook"] == CorsairCurseCounts.GnocciInterviewed
    }

    override suspend fun ProtectedAccess.beforeDig(): Boolean {
        if (!claims(player)) {
            return true
        }
        faceSquare(CorsairCurseRefs.SandCoords)
        var searched = false
        startDialogue {
            chatPlayer(worried, "Okay, he said he buried the possessed doll in the sand...")
            searched =
                choice2(
                    "Search for the possessed doll and face the consequences.",
                    true,
                    "Leave the thing alone.",
                    false,
                )
        }
        if (!searched) {
            startDialogue { chatPlayer(neutral, "Actually, it sounds scary.") }
            return false
        }
        anim(DigAnim)
        soundSynth(CorsairCurseRefs.DigSound)
        delay(1)
        digForDoll()
        return false
    }

    override suspend fun ProtectedAccess.dig() {
        if (corscursCook == CorsairCurseCounts.GnocciInterviewed) {
            digForDoll()
        }
    }

    fun ScriptContext.register() {
        onOpLoc1(CorsairCurseRefs.Telescope) { useTelescope() }

        onOpLocU(CorsairCurseRefs.Driftwood, CorsairCurseRefs.Tinderbox) { lightDriftwood() }
        onOpLocU(CorsairCurseRefs.DriftwoodDry, CorsairCurseRefs.Tinderbox) { lightDriftwood() }
        onOpLocU(CorsairCurseRefs.DriftwoodDamp, CorsairCurseRefs.Tinderbox) { lightDriftwood() }

        onOpLoc1(CorsairCurseRefs.SpareTinderbox) { takeTinderbox(it.loc) }
        onOpLoc1(CorsairCurseRefs.SandWithSpade) { takeSpade(it.loc) }
    }

    private suspend fun ProtectedAccess.useTelescope() {
        arriveDelay()

        val stage = quest.getQuestStage(player)
        if (stage >= CorsairCurseStage.Complete) {
            return
        }
        if (stage >= CorsairCurseStage.TockToldOfDinner) {
            mesbox(SeaNoCloser)
            return
        }
        when {
            corscursCabinBoy == CorsairCurseCounts.ColinInterviewed -> observeTheOgre()
            corscursCabinBoy >= CorsairCurseCounts.ColinTelescopeSeen -> {
                startDialogue {
                    chatPlayer(
                        laugh,
                        "I've seen enough of that ogre already. Colin might be relieved to hear " +
                            "it wasn't a mermaid.",
                    )
                }
            }
            else -> mes(NoReasonToLook)
        }
    }

    private suspend fun ProtectedAccess.observeTheOgre() {
        startDialogue { chatPlayer(confused, "Let's see if I can find that mermaid he saw...") }

        anim(CorsairCurseRefs.TelescopeAnim)
        music.stopForCutscene(player, TelescopeMusicFade)
        val line =
            if (player.hasCompletedBigChompy()) {
                "That doesn't look anything like a mermaid.<br>That's Bugs, the son of that chompy " +
                    "hunter, Rantz!"
            } else {
                OgreRevealLine
            }

        cutscene.telescopeView(this, line)

        corscursCabinBoy = CorsairCurseCounts.ColinTelescopeSeen
        startDialogue {
            chatPlayer(laugh, line)
        }

        player.ui.removeQueuedCloseSub(
            ServerCacheManager.fromComponent("component.chatbox:chatmodal")
        )
        delay(1)

        ifCloseChat()
        closeFadeOverlayNow()
        music.restoreAfterCutscene(player)
        checkTheoriesRuledOut()
    }

    private suspend fun ProtectedAccess.digForDoll() {
        corscursCook = CorsairCurseCounts.GnocciDollDug

        val line =
            if (statBase(CraftingStat) >= CraftingLevelForClockwork) {
                "That's not possessed.<br>That sounds more like clockwork.<br>In fact I've got the " +
                    "Crafting level to make those."
            } else {
                "That's not possessed.<br>That sounds more like clockwork."
            }

        val doll = spawnDoll()
        soundSynth(CorsairCurseRefs.ClockworkSound)

        for ((index, dest) in DollRoute.withIndex()) {
            delay(1)

            faceSquare(doll.coords)
            doll.teleport(collision, dest)
            soundSynth(CorsairCurseRefs.ClockworkSound)

            if (index == DollLineIndex) {
                chatPlayerNoContinue(mesanims.confused, line)
            }
        }

        doll.walk(DollFinalStep)
        delay(2)

        resetAnim()

        despawnDoll(doll)
        spotanimMap(worldRepo, CorsairCurseRefs.SplashSpotanim, DollSplashCoords)
        soundSynth(CorsairCurseRefs.SplashSound)

        chatPlayer(mesanims.confused, line)
    }

    private fun spawnDoll(): Npc {
        val doll = Npc(CorsairCurseRefs.DollMulti, GnocciScene.BurialMark)
        doll.respawnDir = Direction.NorthEast
        npcRepo.add(doll, DollLifespanTicks)
        doll.noneMode()
        doll.moveRestrict = MoveRestrict.Normal
        doll.faceSquare(DollRoute[DollLineIndex])
        return doll
    }

    private fun despawnDoll(doll: Npc) {
        if (!doll.isSlotAssigned) {
            return
        }
        npcRepo.del(doll, Int.MAX_VALUE)
    }

    private suspend fun ProtectedAccess.lightDriftwood() {
        arriveDelay()

        val stage = quest.getQuestStage(player)
        if (stage >= CorsairCurseStage.IthoiExposed) {
            mes(TooWetToLight)
            return
        }
        if (stage != CorsairCurseStage.IthoiChallenged) {
            if (stage >= CorsairCurseStage.AtTheCove &&
                stage < CorsairCurseStage.IthoiChallenged
            ) {
                startDialogue {
                    chatPlayer(
                        neutral,
                        "Maybe I should try to get more information out of him before trying " +
                            "to make his hut catch fire.",
                    )
                }
            }
            return
        }

        anim(LightFireAnim)
        mesboxNp("You light the driftwood...")

        delay(FireCatchTicks)
        resetAnim()
        quest.setQuestStage(this, CorsairCurseStage.DriftwoodBurning)
        soundSynth(CorsairCurseRefs.FireLitSound)

        // The stage write extinguishes the pile through its multiloc; it belongs inside the scene beat.
        cutscene.driftwoodScene(this) { quest.setQuestStage(this, CorsairCurseStage.IthoiExposed) }

        startDialogue {
            chatPlayer(
                shocked,
                "Well, I guess that proves he's well enough to get up! And apparently he knows " +
                    "some magic too.",
                onPage = { syncMinimapState() },
            )
        }
        closeFadeOverlayNow()
    }

    private suspend fun ProtectedAccess.takeTinderbox(loc: BoundLocInfo) {
        if (loc.coords != CorsairCurseRefs.SpareTinderboxCoords) {
            return
        }
        arriveDelay()
        if (inv.count(CorsairCurseRefs.Tinderbox) > 0) {
            return
        }
        if (inv.isFull()) {
            mes(NoInventorySpace)
            return
        }

        anim(TakeAnim)
        delay(1)
        if (inv.count(CorsairCurseRefs.Tinderbox) > 0) {
            return
        }

        if (invAdd(inv, CorsairCurseRefs.Tinderbox, 1).failure) {
            mes(NoInventorySpace)
            return
        }
        soundSynth(CorsairCurseRefs.TakeTinderboxSound)
    }

    private suspend fun ProtectedAccess.takeSpade(loc: BoundLocInfo) {
        if (loc.coords != CorsairCurseRefs.SandWithSpadeCoords) {
            return
        }
        arriveDelay()
        if (inv.count(CorsairCurseRefs.Spade) > 0) {
            return
        }
        if (inv.isFull()) {
            mes(NoInventorySpace)
            return
        }

        anim(TakeSpadeAnim)

        if (invAdd(inv, CorsairCurseRefs.Spade, 1).failure) {
            mes(NoInventorySpace)
            return
        }
        soundSynth(CorsairCurseRefs.TakeSpadeSound)
        locRepo.change(loc, CorsairCurseRefs.SandWithoutSpade, duration = SpadeRespawnTicks)
    }

    private fun dollDigTiles(): List<CoordGrid> =
        buildList {
            for (dx in -DigRadius..DigRadius) {
                for (dz in -DigRadius..DigRadius) {
                    add(CoordGrid(DigTile.x + dx, DigTile.z + dz, DigTile.level))
                }
            }
        }

    private companion object {
        private val DigTile: CoordGrid = CoordGrid(2503, 2839, 0)
        private const val DigRadius = 3

        private const val NoReasonToLook = "I have no reason to do that."

        private const val TooWetToLight = "The driftwood is too wet to light."

        private const val NoInventorySpace = "You don't have enough inventory space."

        private const val SeaNoCloser =
            "You don't feel you need to see the sea any closer up. It's right in front of you " +
                "already."

        private const val TelescopeMusicFade = 50

        private const val TakeAnim = "seq.human_pickupfloor"

        private const val TakeSpadeAnim = "seq.human_pickuptable"

        private const val LightFireAnim = "seq.human_createfire"

        private const val DigAnim = "seq.human_dig"

        private val DollRoute: List<CoordGrid> =
            listOf(
                CoordGrid(2505, 2840, 0),
                CoordGrid(2506, 2841, 0),
                CoordGrid(2507, 2842, 0),
                CoordGrid(2508, 2842, 0),
                CoordGrid(2509, 2841, 0),
                CoordGrid(2509, 2840, 0),
                CoordGrid(2509, 2839, 0),
                CoordGrid(2509, 2838, 0),
            )

        private val DollFinalStep: CoordGrid = CoordGrid(2509, 2839, 0)

        private val DollSplashCoords: CoordGrid = CoordGrid(2509, 2838, 0)

        private const val DollLineIndex = 2

        private const val DollLifespanTicks = 100

        private const val FireCatchTicks = 2

        private const val SpadeRespawnTicks = 13

        private const val CraftingStat = "stat.crafting"

        private const val CraftingLevelForClockwork = 18
    }
}
