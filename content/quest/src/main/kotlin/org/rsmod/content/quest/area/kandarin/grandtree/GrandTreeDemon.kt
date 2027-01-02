package org.rsmod.content.quest.area.kandarin.grandtree

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.death.NpcDeath
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.npc.owner.isSpawnOwnedBy
import org.rsmod.api.npc.owner.ownedBy
import org.rsmod.api.player.cinematic.CameraMode
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_DEMON_DEAD
import org.rsmod.content.quest.area.kandarin.grandtree.GrandTreeQuest.Companion.STAGE_TRAPDOOR_OPEN
import org.rsmod.content.quest.area.misthalin.SceneCamera
import org.rsmod.content.quest.area.misthalin.SceneRegion
import org.rsmod.content.quest.area.misthalin.SceneSnapRate
import org.rsmod.content.quest.area.misthalin.SceneTiming
import org.rsmod.content.quest.area.misthalin.lockedScene
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Glough's ambush below his watchtower: an instanced cutscene, then the fight in the open. */
@Singleton
class GrandTreeDemon
@Inject
constructor(
    private val tree: GrandTreeQuest,
    private val npcRepo: NpcRepository,
    private val npcList: NpcList,
    private val playerList: PlayerList,
    private val regionRepo: RegionRepository,
    private val npcDeath: NpcDeath,
    private val clock: MapClock,
    private val worldQueues: WorldQueueList,
    private val aiPlayerInteractions: AiPlayerInteractions,
) : PluginScript() {
    private val sceneRegions = HashMap<Long, Region>()

    override fun ScriptContext.startup() {
        onOpNpc1(GLOUGH) { startDialogue(it.npc) { chatNpc(angry, "Just die, human!") } }
        onNpcQueue(checkNotNull(ServerCacheManager.getNpc(DEMON)), "queue.death") { fall() }
        onPlayerQueue(SLAIN_QUEUE) { tree.advance(this, STAGE_TRAPDOOR_OPEN, STAGE_DEMON_DEAD) }
        onPlayerQueue(SCOLDED_QUEUE) { scold() }
        onEvent<SessionStateEvent.PrepareLogin> { restoreLeftScene(player) }
        onPlayerLogin { player.uuid?.let(sceneRegions::remove)?.let(regionRepo::unprotect) }
    }

    suspend fun ProtectedAccess.meetDemon() {
        anim("seq.human_pickupfloor", delay = 15)
        delay(1)
        clearAmbush(player)
        val region = regionRepo.add(TUNNEL)
        region?.let(regionRepo::protect)
        val scene = SceneRegion(region)
        val actors = mutableListOf<Npc>()
        var seen = false
        var ambushed = false
        player.grandTreeReturnTile = PLATFORM.packed
        player.uuid?.let { uuid -> region?.let { sceneRegions[uuid] = it } }
        try {
            lockedScene(
                vantage = scene[ARRIVAL],
                faceAt = scene[LADDER],
                camera = scene.map(ARRIVAL_CAMERA),
                teardown = {
                    for (actor in actors) {
                        if (actor.isSlotAssigned) npcRepo.del(actor, Int.MAX_VALUE)
                    }
                    camShakeResetAll()
                    telejump(if (seen) ARRIVAL else PLATFORM)
                    if (!seen) player.queue(SCOLDED_QUEUE, 1)
                },
                timing = SCENE_TIMING,
                beforeExitReveal = {
                    ambush(player)
                    ambushed = true
                },
            ) {
                ambushScene(scene, actors)
                seen = true
            }
        } finally {
            if (seen && !ambushed) ambush(player)
            player.grandTreeReturnTile = 0
            player.uuid?.let(sceneRegions::remove)
            region?.let(regionRepo::unprotect)
        }
        val demon = npcList.ownedBy(player).firstOrNull { it.isType(DEMON) } ?: return
        demon.opPlayer2(player, aiPlayerInteractions)
    }

    private suspend fun ProtectedAccess.ambushScene(scene: SceneRegion, actors: MutableList<Npc>) {
        val glough = Npc(GLOUGH, scene[GLOUGH_ENTRY])
        npcRepo.add(glough, SCENE_TICKS)
        actors += glough
        glough.noneMode()
        say("Hello?")
        camMoveTo(scene[CREEP_EYE], height = 500, rate = 2, rate2 = 2)
        delay(5)
        say("Anybody?")
        glough.walk(scene[GLOUGH_FRONT])
        delay(GLOUGH_WALK_TICKS)
        say("Glough?")
        delay(3)
        snapCamera(scene.map(CONFRONT_CAMERA))
        stroll(scene[GLOUGH_FRONT].translateX(1))
        closeFadeOverlayNow()
        // An open chatbox halts a walking player who has anything queued.
        player.forcedRoute = true
        try {
            confront(glough)
        } finally {
            player.forcedRoute = false
        }
        val demon = Npc(DEMON, scene[DEMON_ENTRY])
        npcRepo.add(demon, SCENE_TICKS)
        actors += demon
        demon.noneMode()
        demon.anim("seq.demon_attack", delay = ROAR_DELAY)
        snapCamera(scene.map(DEMON_CAMERA))
        camShake(CamShakeAxis.LEFT_RIGHT, 6, 6, 2)
        soundSynth("synth.demon_attack", delay = ROAR_DELAY)
        worldQueues.add(1) { if (demon.isSlotAssigned) demon.walk(scene[DEMON_STEP]) }
        startDialogue { chatNpcSpecificNp(GLOUGH_TITLE, GLOUGH, laugh, LITTLE_FRIEND) }
        delay(4)
        glough.noneMode()
        glough.walk(scene[GLOUGH_EXIT])
        startDialogue { chatNpcSpecific(GLOUGH_TITLE, GLOUGH, laugh, LITTLE_FRIEND) }
    }

    private suspend fun ProtectedAccess.confront(glough: Npc) {
        startDialogue(glough, faceFar = true) {
            chatPlayer(quiz, "Glough?")
            chatNpc(
                angry,
                "You really are becoming a headache! Well, at least now you can die knowing you " +
                    "were right, it will save me having to hunt you down like all the other " +
                    "human filth of Gielinor!",
            )
            chatPlayer(angry, "You're crazy, Glough!")
            chatNpc(
                angry,
                "Bah! Well, soon you'll see, the gnomes are ready to fight, in three weeks this " +
                    "tree will be dead wood, in ten weeks it will be 30 battleships! Finally we " +
                    "will rid the world of the disease called humanity!",
            )
            chatPlayer(angry, "What makes you think I'll let you get away with it?")
        }
    }

    private fun ProtectedAccess.snapCamera(camera: SceneCamera) {
        camMoveTo(camera.eye, camera.eyeHeight, SceneSnapRate, SceneSnapRate)
        camLookAt(camera.lookAt, camera.lookAtHeight, SceneSnapRate, SceneSnapRate)
    }

    private fun ambush(player: Player) {
        for ((type, coords) in listOf(GLOUGH to GLOUGH_POST, DEMON to DEMON_POST)) {
            val npc = Npc(type, coords)
            npc.respawns = false
            npcRepo.add(npc, FIGHT_TICKS)
            npc.assignSpawnOwner(player, clock.cycle)
            if (type == GLOUGH) npc.noneMode()
        }
    }

    private fun clearAmbush(player: Player) {
        val left = npcList.ownedBy(player).filter { it.isType(GLOUGH) || it.isType(DEMON) }
        for (npc in left.toList()) npcRepo.del(npc, Int.MAX_VALUE)
    }

    private suspend fun StandardNpcAccess.fall() {
        val owner = playerList.firstOrNull { npc.isSpawnOwnedBy(it) }
        owner?.strongQueue(SLAIN_QUEUE, 1)
        val glough = owner?.let { npcList.ownedBy(it).firstOrNull { ally -> ally.isType(GLOUGH) } }
        if (glough != null) {
            worldQueues.add(1) { if (glough.isSlotAssigned) glough.say("Mummy!") }
            worldQueues.add(GLOUGH_LEAVE_TICKS) {
                if (glough.isSlotAssigned) npcRepo.del(glough, Int.MAX_VALUE)
            }
        }
        npcDeath.deathNoDrops(this)
    }

    // UNVERIFIED: Glough's rebuke follows an interrupted scene, back on the platform (guess).
    private suspend fun ProtectedAccess.scold() {
        startDialogue {
            chatNpcSpecific(
                GLOUGH_TITLE,
                GLOUGH,
                angry,
                "Pay attention when I'm talking to you!",
            )
        }
    }

    private fun restoreLeftScene(player: Player) {
        val saved = player.grandTreeReturnTile
        if (saved == 0) return
        player.coords = CoordGrid(saved)
        player.grandTreeReturnTile = 0
        Cinematic.setHideToplevel(player, hide = false)
        Cinematic.setHideHealthHud(player, hide = false)
        Cinematic.setCameraMode(player, CameraMode.Normal)
        Cinematic.setMaxDrawDistance(player, enabled = false)
        Cinematic.restoreAcceptAid(player)
        VarPlayerIntMapSetter.set(player, "varbit.minimap_state", 0)
    }

    private companion object {
        const val GLOUGH = "npc.grandtree_glough_battle"
        const val GLOUGH_TITLE = "Glough"
        const val DEMON = "npc.grandtree_blackdemon"
        const val SLAIN_QUEUE = "queue.grand_tree_demon_slain"
        const val SCOLDED_QUEUE = "queue.grand_tree_scolded"
        const val LITTLE_FRIEND = "Fool... meet my little friend!"

        const val GLOUGH_WALK_TICKS = 9
        const val GLOUGH_LEAVE_TICKS = 5
        const val ROAR_DELAY = 90
        const val SCENE_TICKS = 1000
        const val FIGHT_TICKS = 850

        val SCENE_TIMING =
            SceneTiming(
                fadeOutTicks = 3,
                blackTicks = 3,
                exitFadeOutTicks = 3,
                exitBlackTicks = 2,
                exitFadeInTicks = 1,
                keepEntryOverlay = true,
            )

        val TUNNEL: RegionTemplate =
            RegionTemplate.create {
                copy(306, 1229, 0) {
                    regionZoneX = 4
                    regionZoneZ = 4
                    zoneWidth = 8
                    zoneLength = 8
                }
            }

        val PLATFORM = CoordGrid(2487, 3465, 2)
        val ARRIVAL = CoordGrid(2491, 9864, 0)
        val LADDER = CoordGrid(2492, 9864, 0)
        val CREEP_EYE = CoordGrid(2475, 9864, 0)

        val GLOUGH_ENTRY = CoordGrid(2476, 9866, 0)
        val GLOUGH_FRONT = CoordGrid(2485, 9864, 0)
        val GLOUGH_EXIT = CoordGrid(2485, 9860, 0)
        val GLOUGH_POST = CoordGrid(2487, 9858, 0)

        val DEMON_ENTRY = CoordGrid(2476, 9864, 0)
        val DEMON_STEP = CoordGrid(2477, 9864, 0)
        val DEMON_POST = CoordGrid(2478, 9866, 0)

        val ARRIVAL_CAMERA =
            SceneCamera(
                eye = CoordGrid(2488, 9864, 0),
                eyeHeight = 300,
                lookAt = CoordGrid(2489, 9864, 0),
                lookAtHeight = 225,
            )
        val CONFRONT_CAMERA =
            SceneCamera(
                eye = CoordGrid(2488, 9855, 0),
                eyeHeight = 2000,
                lookAt = CoordGrid(2485, 9864, 0),
                lookAtHeight = 225,
            )
        val DEMON_CAMERA =
            SceneCamera(
                eye = CoordGrid(2487, 9866, 0),
                eyeHeight = 600,
                lookAt = CoordGrid(2475, 9863, 0),
                lookAtHeight = 300,
            )
    }
}
