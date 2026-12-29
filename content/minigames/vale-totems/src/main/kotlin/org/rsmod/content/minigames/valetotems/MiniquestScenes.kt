package org.rsmod.content.minigames.valetotems

import dev.openrune.types.MoveRestrict
import jakarta.inject.Inject
import jakarta.inject.Singleton
import net.rsprot.protocol.game.outgoing.camera.util.CameraEaseFunction
import org.rsmod.api.instances.InstanceAttributes
import org.rsmod.api.player.output.Camera
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.table.ValeTotemsSpiritsRow
import org.rsmod.content.quest.area.misthalin.SceneCamera
import org.rsmod.content.quest.area.misthalin.SceneRegion
import org.rsmod.content.quest.area.misthalin.lockedScene
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid

/** The miniquest's cutscenes. Tiles, cameras and delays were read off a live recording. */
@Singleton
class MiniquestScenes
@Inject
constructor(
    private val sites: TotemSites,
    private val regionRepo: RegionRepository,
    private val npcRepo: NpcRepository,
    private val worldRepo: WorldRepository,
) {
    private val site
        get() = sites.miniquestSite

    suspend fun entWorships(access: ProtectedAccess, onWorship: () -> Unit) {
        access.entVisit(
            onlookers = listOf(RANULPH to RANULPH_WATCHING),
            onWorship = onWorship,
        )
    }

    suspend fun entLeavesOfferings(access: ProtectedAccess, onOfferings: () -> Unit) {
        access.entVisit(
            onlookers = listOf(RANULPH to RANULPH_WATCHING, ISADORA to ISADORA_WATCHING),
            onLeave = { scene ->
                onOfferings()
                spotanimMap(worldRepo, OFFERINGS_SPOT, scene[site.row.offeringsTile])
            },
        )
    }

    suspend fun ranulphBreaksTotem(access: ProtectedAccess, onBreak: () -> Unit) {
        lateinit var ranulph: Npc
        access.privateScene(
            start = PLAYER_APPROACH.first(),
            camera = SceneCamera(CAMERA_EYE, 540, site.row.totem, 539, rate2 = CAMERA_RATE),
            setup = { scene, cast ->
                walk(scene[PLAYER_APPROACH.last()])
                ranulph = cast.spawn(RANULPH, scene[RANULPH_APPROACH.first()])
                ranulph.walk(scene[RANULPH_APPROACH.last()])
            },
        ) { scene ->
            delay(2)
            startDialogue {
                chatPlayer(happy, "It's a beautiful totem.")
                chatNpcSpecific("Ranulph", RANULPH, happy, "Indeed! Look at this bit!")
            }
            mesboxNp(" ")
            ranulph.anim("seq.human_pickpocket")
            delay(1)
            onBreak()
            spotanimMap(worldRepo, COLLAPSE_SPOT, scene[site.row.totem])
            soundSynth("synth.rag_placelogs")
            soundSynth("synth.wotf_struggling_sapling_sapling_die")
            delay(5)
        }
    }

    private suspend fun ProtectedAccess.entVisit(
        onlookers: List<Pair<String, CoordGrid>>,
        onWorship: () -> Unit = {},
        onLeave: ProtectedAccess.(SceneRegion) -> Unit = {},
    ) {
        lateinit var ent: Npc
        privateScene(
            start = PLAYER_WATCHING,
            camera = SceneCamera(CAMERA_EYE, 570, site.row.totem, 569, rate2 = CAMERA_RATE),
            setup = { scene, cast ->
                for ((type, tile) in onlookers) {
                    cast.spawn(type, scene[tile]).faceSquare(scene[site.row.totem])
                }
                ent = cast.spawn(ENT, scene[ENT_ARRIVAL.first()])
                ent.walk(ENT_ARRIVAL.drop(1).map(scene::get), MoveRestrict.NoClip)
            },
        ) { scene ->
            delay(4)
            ent.faceSquare(scene[site.row.totem])
            delay(1)
            ent.anim("seq.npc_ent_worship_02")
            onWorship()
            delay(2)
            Camera.camMoveToCycles(
                player,
                scene[CAMERA_PULL_BACK],
                height = 570,
                cycles = 120,
                easing = CameraEaseFunction.EASE_IN_OUT_SINE,
                ignoreTerrain = true,
            )
            ent.walk(ENT_DEPARTURE.map(scene::get), MoveRestrict.NoClip)
            delay(1)
            onLeave(scene)
            delay(6)
        }
    }

    private suspend fun ProtectedAccess.privateScene(
        start: CoordGrid,
        camera: SceneCamera,
        setup: ProtectedAccess.(SceneRegion, Cast) -> Unit,
        body: suspend ProtectedAccess.(SceneRegion) -> Unit,
    ) {
        val region = regionRepo.add(TEMPLATE)
        region?.let(regionRepo::protect)
        val scene = SceneRegion(region)
        val cast = Cast()
        try {
            lockedScene(
                vantage = scene[start],
                faceAt = scene[site.row.totem],
                camera = scene.map(camera),
                returnTo = PLAYER_WATCHING,
                underFade = {
                    player.attr[InstanceAttributes.LOGIN_EXIT_COORD] = PLAYER_WATCHING.packed
                    val spirits = ValeTotemsSpiritsRow.all().associateBy { it.stage }
                    for ((slot, stage) in site.spirits(player).withIndex()) {
                        val type = spirits.getValue(stage).cutsceneNpcGameval
                        cast.spawn(type, scene[SPIRIT_TILES[slot]], wander = true)
                    }
                    setup(scene, cast)
                },
                teardown = cast::clear,
            ) {
                body(scene)
            }
        } finally {
            player.attr.remove(InstanceAttributes.LOGIN_EXIT_COORD)
            cast.clear()
            region?.let(regionRepo::unprotect)
        }
    }

    private inner class Cast {
        private val npcs = ArrayList<Npc>()

        fun spawn(type: String, tile: CoordGrid, wander: Boolean = false): Npc {
            val npc = Npc(type, tile)
            npcRepo.add(npc, SCENE_LIFESPAN)
            if (!wander) npc.noneMode()
            npcs += npc
            return npc
        }

        fun clear() {
            npcs.filter { it.isSlotAssigned }.forEach { npcRepo.del(it, Int.MAX_VALUE) }
            npcs.clear()
        }
    }

    private companion object {
        const val RANULPH = "npc.ent_totems_intro_ranulph_cs"
        const val ISADORA = "npc.ent_totems_intro_child_cutscene"
        const val ENT = "npc.ent_totems_ent_cs"
        const val OFFERINGS_SPOT = "spotanim.vfx_ent_auburn_reward_spawn_01"
        const val COLLAPSE_SPOT = "spotanim.forestry_sapling_spawn"
        const val SCENE_LIFESPAN = 400
        const val CAMERA_RATE = 100

        val PLAYER_WATCHING = CoordGrid(1366, 3368)
        val RANULPH_WATCHING = CoordGrid(1367, 3368)
        val ISADORA_WATCHING = CoordGrid(1368, 3368)
        val PLAYER_APPROACH = listOf(CoordGrid(1371, 3370), CoordGrid(1371, 3373))
        val RANULPH_APPROACH = listOf(CoordGrid(1370, 3369), CoordGrid(1370, 3373))
        val SPIRIT_TILES =
            listOf(CoordGrid(1371, 3378), CoordGrid(1372, 3376), CoordGrid(1367, 3378))
        val ENT_ARRIVAL =
            listOf(
                CoordGrid(1375, 3377),
                CoordGrid(1375, 3375),
                CoordGrid(1372, 3372),
                CoordGrid(1370, 3372),
            )
        val ENT_DEPARTURE =
            listOf(CoordGrid(1368, 3370), CoordGrid(1368, 3366), CoordGrid(1366, 3364))
        val CAMERA_EYE = CoordGrid(1369, 3366)
        val CAMERA_PULL_BACK = CoordGrid(1366, 3361)

        val TEMPLATE =
            RegionTemplate.create {
                copyAllLevels(164, 415) {
                    zoneWidth = 13
                    zoneLength = 13
                }
            }
    }
}
