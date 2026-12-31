package org.rsmod.content.quest.area.varrock.childrenofthesun

import dev.openrune.ServerCacheManager
import dev.openrune.types.MoveRestrict
import jakarta.inject.Inject
import org.rsmod.api.instances.InstanceAttributes
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.PrivateLocs
import org.rsmod.api.player.output.locAddChangePrivate
import org.rsmod.api.player.output.locDelPrivate
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.table.MusicRow
import org.rsmod.content.quest.area.misthalin.SceneCamera
import org.rsmod.content.quest.area.misthalin.SceneFadeDuration
import org.rsmod.content.quest.area.misthalin.SceneFadeTicks
import org.rsmod.content.quest.area.misthalin.SceneRegion
import org.rsmod.content.quest.area.misthalin.lockedScene
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.loc.LocLayerConstants

internal interface CotsScenes {
    suspend fun delegation(access: ProtectedAccess)

    suspend fun eavesdrop(access: ProtectedAccess, onHeard: () -> Unit)

    suspend fun toRoof(access: ProtectedAccess)

    suspend fun interrogation(access: ProtectedAccess, onInterrogated: () -> Unit): Boolean
}

internal object CotsPlaces {
    val King = CoordGrid(3217, 3430)
    val Advisor = CoordGrid(3217, 3429)
    val Guards = listOf(CoordGrid(3217, 3428), CoordGrid(3217, 3431))
    val DelegationStart =
        listOf(
            CoordGrid(3233, 3430),
            CoordGrid(3233, 3429),
            CoordGrid(3234, 3430),
            CoordGrid(3234, 3429),
        )
    val DelegationStop =
        listOf(
            CoordGrid(3219, 3430),
            CoordGrid(3219, 3429),
            CoordGrid(3220, 3430),
            CoordGrid(3220, 3429),
        )
    val KnightsStart =
        listOf(
            CoordGrid(3232, 3430),
            CoordGrid(3232, 3429),
            CoordGrid(3234, 3430),
            CoordGrid(3234, 3429),
            CoordGrid(3236, 3430),
            CoordGrid(3236, 3429),
        )
    val KnightsStop =
        listOf(
            CoordGrid(3219, 3431),
            CoordGrid(3219, 3428),
            CoordGrid(3220, 3431),
            CoordGrid(3220, 3428),
            CoordGrid(3221, 3430),
            CoordGrid(3221, 3429),
        )
    val KnightsMid =
        listOf(
            CoordGrid(3220, 3430),
            CoordGrid(3220, 3429),
            CoordGrid(3220, 3430),
            CoordGrid(3220, 3429),
            CoordGrid(3221, 3430),
            CoordGrid(3221, 3429),
        )
    val TobynScene = CoordGrid(3211, 3437)
    val BagGuardStart = CoordGrid(3212, 3442)
    val BagGuardMid = CoordGrid(3212, 3437)
    val BagGuardStop = CoordGrid(3216, 3433)
    val SecondGuardStart = CoordGrid(3223, 3433)
    val SecondGuardMid = CoordGrid(3223, 3431)
    val SecondGuardStop = CoordGrid(3230, 3429)
    val DelegationVantage = CoordGrid(3225, 3427)
    val DelegationReturn = CoordGrid(3226, 3428)

    val DelegationCamera =
        SceneCamera(
            eye = CoordGrid(3213, 3433),
            eyeHeight = 460,
            lookAt = CoordGrid(3225, 3427),
            lookAtHeight = 260,
            rate = RecordedRate,
            rate2 = RecordedRate2,
        )
    val GuardCamera =
        SceneCamera(
            eye = CoordGrid(3216, 3434),
            eyeHeight = 390,
            lookAt = CoordGrid(3211, 3438),
            lookAtHeight = 190,
            rate = RecordedRate,
            rate2 = RecordedRate2,
        )
    val FollowCamera =
        SceneCamera(
            eye = CoordGrid(3223, 3434),
            eyeHeight = 390,
            lookAt = CoordGrid(3225, 3425),
            lookAtHeight = 190,
            rate = RecordedRate,
            rate2 = RecordedRate2,
        )

    val EavesdropStart = CoordGrid(3254, 3397)
    val EavesdropWindow = CoordGrid(3259, 3398)
    val EavesdropCamera =
        SceneCamera(
            eye = CoordGrid(3252, 3396),
            eyeHeight = 490,
            lookAt = CoordGrid(3260, 3400),
            lookAtHeight = 290,
            rate = RecordedRate,
            rate2 = RecordedRate2,
        )
    val BanditsCamera =
        SceneCamera(
            eye = CoordGrid(3263, 3395),
            eyeHeight = 340,
            lookAt = CoordGrid(3260, 3403),
            lookAtHeight = 300,
            rate = RecordedRate,
            rate2 = RecordedRate2,
        )
    val HideoutNoOps =
        listOf(
            SceneLoc(
                CoordGrid(3258, 3397),
                LocShapeGround,
                0,
                "loc.fai_varrock_dead_tree_noop",
            ),
            SceneLoc(
                CoordGrid(3259, 3400),
                LocShapeWall,
                2,
                "loc.vmq1_bandit_door_noop",
            ),
            SceneLoc(
                CoordGrid(3262, 3403),
                LocShapeGround,
                2,
                "loc.fai_varrock_ladder_noop",
            ),
        )
    val HideoutCutaway =
        listOf(
            SceneLoc(CoordGrid(3262, 3396), LocShapeWall, 3, InvisibleWall),
            SceneLoc(CoordGrid(3263, 3396), LocShapeWall, 3, InvisibleWall),
            SceneLoc(CoordGrid(3263, 3398), 4, 2, InvisibleDecor),
            SceneLoc(CoordGrid(3262, 3396), 5, 3, InvisibleDecor),
            SceneLoc(CoordGrid(3263, 3396), 5, 3, InvisibleDecor),
        )

    val RoofArrival = CoordGrid(3203, 3474, 2)
    val RoofTobyn = CoordGrid(3202, 3473, 2)
    val RoofItzla = CoordGrid(3204, 3473, 2)
    val RoofCell = CoordGrid(3201, 3470, 2)
    val CellBanditFacing = CoordGrid(3203, 3470, 2)
    val CellTobyn = CoordGrid(3203, 3473, 2)
    val CellTobynFacing = CoordGrid(3203, 3471, 2)
    val CellPlayerStart = CoordGrid(3204, 3473, 2)
    val CellPlayerSteps =
        listOf(CoordGrid(3205, 3472, 2), CoordGrid(3205, 3471, 2), CoordGrid(3204, 3471, 2))
    val CellItzlaSteps =
        listOf(CoordGrid(3205, 3473, 2), CoordGrid(3205, 3471, 2), CoordGrid(3204, 3470, 2))
    val CellItzlaFacing = CoordGrid(3184, 3470, 2)
    val CellCamera =
        SceneCamera(
            eye = CoordGrid(3207, 3471, 2),
            eyeHeight = 311,
            lookAt = CoordGrid(3197, 3469, 2),
            lookAtHeight = 300,
            rate = RecordedRate,
            rate2 = RecordedRate2,
        )
    val CellGate = CoordGrid(3205, 3471, 2)
    val CellGateClosed = SceneLoc(CellGate, LocShapeWall, 1, "loc.vmq1_prisondoor_noop")
    val CellGateGone = SceneLoc(CellGate, LocShapeWall, 1, InvisibleWall)
    val CellGateOpenLeaf =
        SceneLoc(CoordGrid(3205, 3472, 2), LocShapeWall, 2, "loc.vmq1_prisondoor_noop")
    val CellGateLeafGone = SceneLoc(CoordGrid(3205, 3472, 2), LocShapeWall, 2, InvisibleWall)
    val CellCutaway =
        listOf(
            SceneLoc(CoordGrid(3207, 3471, 2), LocShapeWall, 0, InvisibleWall),
            SceneLoc(CoordGrid(3207, 3470, 2), 1, 0, InvisibleWall),
            SceneLoc(CoordGrid(3206, 3470, 2), 9, 0, InvisibleWall),
            SceneLoc(CoordGrid(3206, 3469, 2), 1, 0, InvisibleWall),
            SceneLoc(CoordGrid(3205, 3469, 2), 9, 0, InvisibleWall),
            SceneLoc(CoordGrid(3205, 3468, 2), LocShapeWall, 1, CastleWall),
        )

    private const val RecordedRate = 232
    private const val RecordedRate2 = 100
    private const val LocShapeWall = 0
    private const val LocShapeGround = 10
    private const val InvisibleWall = "loc.invisable_nonblocking_wall_noshadow"
    private const val InvisibleDecor = "loc.invisible_typeq"
    private const val CastleWall = "loc.fai_varrock_castle_interior"
}

internal class WorldScenes
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val regionRepo: RegionRepository,
    private val collision: CollisionFlagMap,
    private val music: MusicPlayer,
) : CotsScenes {
    private val cellGateType = checkNotNull(ServerCacheManager.getObject("loc.vmq1_prisondoor"))

    override suspend fun delegation(access: ProtectedAccess) {
        access.ifCloseChat()
        music.unlockAndPlay(access.player, MusicRow.getRow("dbrow.music_children_of_the_sun"))
        val actors = mutableListOf<Npc>()
        val delegates = mutableListOf<Npc>()
        lateinit var knights: List<Npc>
        lateinit var tobynActor: Npc
        lateinit var guard: Npc
        access.lockedScene(
            vantage = CotsPlaces.DelegationVantage,
            faceAt = CotsPlaces.King,
            camera = CotsPlaces.DelegationCamera,
            returnTo = CotsPlaces.DelegationReturn,
            underFade = {
                val delegation = CotsPlaces.DelegationStart[0]
                actors += spawn("npc.vmq1_guard_10_noop", CotsPlaces.Guards[0], delegation)
                actors += spawn("npc.vmq1_guard_7_noop", CotsPlaces.Guards[1], delegation)
                actors +=
                    spawn("npc.vmq1_aeonisig_raispher_cutscene", CotsPlaces.Advisor, delegation)
                actors += spawn("npc.vmq1_king_roald_cutscene", CotsPlaces.King, delegation)
                knights =
                    CotsPlaces.KnightsStart.mapIndexed { index, start ->
                        spawn("npc.vmq1_knight_${index + 1}", start, start.translateX(-1))
                    }
                delegates +=
                    spawn(
                        CotsNpc.ItzlaCutscene,
                        CotsPlaces.DelegationStart[0],
                        CotsPlaces.DelegationStart[0].translateX(-1),
                    )
                delegates +=
                    spawn(
                        "npc.vmq1_servius_cutscene",
                        CotsPlaces.DelegationStart[1],
                        CotsPlaces.DelegationStart[1].translateX(-1),
                    )
                tobynActor = spawn("npc.vmq1_guard_sergeant_cutscene", CotsPlaces.TobynScene)
                guard = spawn("npc.vmq1_bag_guard_vis", CotsPlaces.BagGuardStart)
                actors += knights + delegates + listOf(tobynActor, guard)
            },
            teardown = { actors.forEach(::despawn) },
        ) {
            startDialogue {
                knights.forEachIndexed { i, npc -> npc.walk(CotsPlaces.KnightsMid[i]) }
                delegates.forEachIndexed { i, npc -> npc.walk(CotsPlaces.DelegationStop[i]) }
                val furia =
                    spawn(
                        "npc.vmq1_furia_cutscene",
                        CotsPlaces.DelegationStart[2],
                        CotsPlaces.DelegationStart[2].translateX(-1),
                    )
                val ennius =
                    spawn(
                        "npc.vmq1_ennius_cutscene",
                        CotsPlaces.DelegationStart[3],
                        CotsPlaces.DelegationStart[3].translateX(-1),
                    )
                delegates += furia
                delegates += ennius
                actors += listOf(furia, ennius)
                delay(1)
                furia.walk(CotsPlaces.DelegationStop[2])
                ennius.walk(CotsPlaces.DelegationStop[3])
                delay(13)
                knights.forEachIndexed { i, npc -> npc.walk(CotsPlaces.KnightsStop[i]) }
                delay(2)
                for (npc in delegates + knights) npc.faceSquare(CotsPlaces.King)
                delegationArrives()
                cutTo(CotsPlaces.GuardCamera)
                delay(1)
                guard.walk(CotsPlaces.BagGuardMid)
                delay(5)
                guard.faceSquare(CotsPlaces.TobynScene)
                tobynActor.faceSquare(CotsPlaces.BagGuardMid)
                guardLeaves()
                guard.walk(CotsPlaces.BagGuardStop)
                delay(4)
                val secondGuard = spawn("npc.vmq1_bag_guard_vis", CotsPlaces.SecondGuardStart)
                actors += secondGuard
                cutTo(CotsPlaces.FollowCamera)
                secondGuard.walk(CotsPlaces.SecondGuardMid)
                delay(2)
                secondGuard.walk(CotsPlaces.SecondGuardStop)
                delay(2)
                bagGuardDeparts()
                var waited = 0
                while (secondGuard.coords != CotsPlaces.SecondGuardStop && waited++ < 9) {
                    delay(1)
                }
            }
        }
    }

    override suspend fun eavesdrop(access: ProtectedAccess, onHeard: () -> Unit) {
        access.ifCloseChat()
        music.unlockAndPlay(access.player, MusicRow.getRow("dbrow.music_plots_and_plans"))
        val player = access.player
        access.lockedScene(
            vantage = CotsPlaces.EavesdropStart,
            faceAt = CotsPlaces.EavesdropStart.translateX(1),
            camera = CotsPlaces.EavesdropCamera,
            underFade = {
                player.showSceneLocs(CotsPlaces.HideoutNoOps)
                access.delay(1)
                access.walk(CotsPlaces.EavesdropWindow)
            },
            teardown = {
                player.restoreSceneLocs(
                    CotsPlaces.HideoutNoOps + CotsPlaces.HideoutCutaway,
                    locRepo,
                )
            },
        ) {
            awaitArrival(CotsPlaces.EavesdropWindow)
            startDialogue {
                eavesdropOpening()
                player.showSceneLocs(CotsPlaces.HideoutCutaway)
                access.cutTo(CotsPlaces.BanditsCamera)
                banditsTalk()
                access.cutTo(CotsPlaces.EavesdropCamera)
                eavesdropClosing()
            }
            onHeard()
        }
    }

    override suspend fun toRoof(access: ProtectedAccess) {
        with(access) {
            fadeOverlay(0, 255, 0, 0, SceneFadeDuration)
            delay(1)
            minimapHideMap()
            delay(2)
            telejump(CotsPlaces.RoofArrival)
            faceSquare(CotsPlaces.RoofArrival.translateZ(-1))
            delay(1)
            fadeOverlay(0, 0, 0, 255, SceneFadeDuration)
            minimapReset()
            delay(SceneFadeTicks)
            closeFadeOverlayNow()
        }
    }

    override suspend fun interrogation(
        access: ProtectedAccess,
        onInterrogated: () -> Unit,
    ): Boolean {
        access.ifCloseChat()
        val region = regionRepo.add(CELL_TEMPLATE) ?: return false
        regionRepo.protect(region)

        val scene = SceneRegion(region)
        val player = access.player
        val cast = ArrayList<Npc>(3)
        fun actor(type: String, tile: CoordGrid, faceAt: CoordGrid): Npc =
            spawn(type, scene[tile], scene[faceAt], lifespan = Int.MAX_VALUE).also {
                it.respawns = false
                cast += it
            }

        val steps = CotsPlaces.CellItzlaSteps
        val playerSteps = CotsPlaces.CellPlayerSteps
        lateinit var itzla: Npc
        try {
            music.unlockAndPlay(player, MusicRow.getRow("dbrow.music_the_burning_sun"))
            access.lockedScene(
                vantage = scene[CotsPlaces.CellPlayerStart],
                faceAt = scene[CotsPlaces.CellPlayerStart.translateZ(-4)],
                camera = scene.map(CotsPlaces.CellCamera),
                returnTo = CotsPlaces.RoofArrival,
                underFade = {
                    player.attr[InstanceAttributes.LOGIN_EXIT_COORD] = CotsPlaces.RoofArrival.packed
                    actor("npc.vmq1_guard_sergeant_cutscene", CotsPlaces.CellTobyn, CotsPlaces.CellTobynFacing)
                    itzla = actor(CotsNpc.ItzlaCutscene, steps[0], steps[0].translateZ(-2))
                    actor("npc.vmq1_bandit_4_cutscene", CotsPlaces.RoofCell, CotsPlaces.CellBanditFacing)

                    val gate = scene[CotsPlaces.CellGate]
                    locRepo.findExact(gate, cellGateType)?.let {
                        locRepo.del(it, Int.MAX_VALUE)
                    }
                    changeLoc(scene, CotsPlaces.CellGateClosed)
                    for (wall in CotsPlaces.CellCutaway) changeLoc(scene, wall)
                },
            ) {
                itzla.telejump(collision, scene[steps[1]])
                changeLoc(scene, CotsPlaces.CellGateOpenLeaf)
                changeLoc(scene, CotsPlaces.CellGateGone)
                soundSynth("synth.iron_door_open")
                delay(1)
                walk(scene[playerSteps[0]])
                itzla.telejump(collision, scene[steps[2]])
                delay(1)
                walk(scene[playerSteps[1]])
                itzla.faceSquare(scene[CotsPlaces.CellItzlaFacing])
                delay(1)
                walk(scene[playerSteps[2]])
                delay(1)
                faceSquare(scene[CotsPlaces.RoofCell])
                changeLoc(scene, CotsPlaces.CellGateLeafGone)
                changeLoc(scene, CotsPlaces.CellGateClosed)
                soundSynth("synth.iron_door_close")
                startDialogue {
                    interrogationInCell(wrapUp = { itzla.faceSquare(scene[playerSteps[2]]) })
                }
                // Live advances the stage as the exit fade starts, so an interrupted exit does
                // not make the player sit through the cell again.
                onInterrogated()
            }
        } finally {
            try {
                for (npc in cast) despawn(npc)
            } finally {
                if (!RegionRegistry.inWorkingArea(player.coords)) {
                    player.attr.remove(InstanceAttributes.LOGIN_EXIT_COORD)
                }
                regionRepo.unprotect(region)
            }
        }
        return true
    }

    private fun changeLoc(scene: SceneRegion, loc: SceneLoc) {
        locRepo.add(scene[loc.coords], loc.scene, Int.MAX_VALUE, LocAngle[loc.angle], LocShape[loc.shape])
    }

    private suspend fun ProtectedAccess.awaitArrival(dest: CoordGrid) {
        repeat(ArrivalTicks) {
            if (player.coords == dest) {
                return
            }
            delay(1)
        }
    }

    private fun ProtectedAccess.cutTo(camera: SceneCamera) {
        camMoveToV3(camera.eye, camera.eyeHeight, camera.rate, camera.rate2)
        camLookAtV3(camera.lookAt, camera.lookAtHeight, camera.rate, camera.rate2)
    }

    private fun spawn(
        type: String,
        coords: CoordGrid,
        facing: CoordGrid? = null,
        lifespan: Int = SceneLifespan,
    ): Npc {
        val npc = Npc(type, coords)
        npcRepo.add(npc, lifespan)
        npc.noneMode()
        npc.moveRestrict = MoveRestrict.PassThru
        facing?.let(npc::faceSquare)
        return npc
    }

    private fun despawn(npc: Npc) {
        if (npc.isSlotAssigned) {
            npcRepo.del(npc, Int.MAX_VALUE)
        }
    }

    private companion object {
        const val SceneLifespan = 400
        const val ArrivalTicks = 8

        val CELL_TEMPLATE = RegionTemplate.create {
            for (level in 0..3) {
                for (x in 0..12) {
                    for (z in 0..12) {
                        if (level > 0 && (z == 11 && x >= 6 || z == 10 && x == 12)) continue
                        this[x, z, level] = ZoneKey(394 + x, 428 + z, level)
                    }
                }
            }
        }
    }
}

internal class SceneLoc(
    val coords: CoordGrid,
    val shape: Int,
    val angle: Int,
    val scene: String,
)

internal fun Player.showSceneLocs(locs: Iterable<SceneLoc>) {
    for (loc in locs) locAddChangePrivate(loc.coords, loc.scene, loc.shape, loc.angle)
}

internal fun Player.restoreSceneLocs(locs: Iterable<SceneLoc>, locRepo: LocRepository) {
    for (loc in locs) {
        val layer = LocLayerConstants.of(loc.shape)
        val worldLoc = locRepo.findAll(loc.coords).firstOrNull { it.layer == layer }
        if (worldLoc == null) {
            locDelPrivate(loc.coords, loc.shape, loc.angle)
        } else {
            PrivateLocs.addChange(
                this,
                loc.coords,
                worldLoc.id,
                worldLoc.shape.id,
                worldLoc.angle.id,
            )
        }
    }
}

internal suspend fun Dialogue.delegationArrives() {
    alina(
        happy,
        "There they are: The children of the sun! That's Itzla Arkan, heir to the throne of " +
            "Varlamore! And there's Servius, the Teokan of Ralos!",
    )
    noah(confused, "Teokan? What's a Teokan?")
    alina(neutral, "It means High Priest. He's the religious leader in Varlamore.")
    noah(bored, "Huh...")
}

internal suspend fun Dialogue.guardLeaves() {
    tobyn(quiz, "What are you doing with that bag?")
    bagGuard(worried, "Oh... Er... Just delivering some supplies to the guards at the gates.")
    tobyn(neutral, "Well hurry back. We need everyone at their posts.")
}

internal suspend fun Dialogue.bagGuardDeparts() {
    noah(quiz, "That's an unusually big bag he's carrying.")
    chatPlayer(quiz, "Hmm... Now where might you be going with that...?")
}

internal suspend fun Dialogue.eavesdropOpening() {
    chatPlayer(quiz, "What are you up to in there...?")
}

internal suspend fun Dialogue.banditsTalk() {
    bandit(CotsNpc.RedHood, angry, "You're late.")
    bagGuard(
        angry,
        "I'm here aren't I? If you're not happy, maybe you should have been the one to steal " +
            "the uniforms!",
    )
    bandit(CotsNpc.Woman, verymad, "Enough! We don't have much time. Do you have everything?")
    bagGuard(shifty, "Mostly.")
    bandit(CotsNpc.RedHood, confused, "Mostly?")
    bagGuard(worried, "I grabbed what I could!")
    bandit(
        CotsNpc.Bearded,
        neutral,
        "We're just going to have to make do. The delegation is already in the palace. We " +
            "need to be ready to strike as they leave.",
    )
    bandit(
        CotsNpc.Tanned,
        neutral,
        "Indeed. You all know the target. Get changed quick and be ready to take your " +
            "positions.",
    )
    bagGuard(shifty, "Good luck. You're going to need it.")
    bandit(
        CotsNpc.Bearded,
        laugh,
        "You lot panic too much. It's going to be fine. Now, let's get going.",
    )
}

internal suspend fun Dialogue.eavesdropClosing() {
    chatPlayer(worried, "This doesn't sound good. I'd better let that sergeant know.")
}

internal suspend fun Dialogue.interrogationInCell(wrapUp: () -> Unit = {}) {
    val name = access.player.displayName
    itzla(
        neutral,
        "Nilsal to you, iknami. I hear you managed to get yourself into a spot of bother.",
    )
    bandit(CotsNpc.Bearded, angry, "I'm not telling you anything.")
    itzla(
        happy,
        "Ah, tetamo! Such a shame. No matter though! We'll have you talking in no time.",
    )
    itzla(
        quiz,
        "Now, you'll need to forgive me, but I'm a bit new around here, so your customs are " +
            "not familiar to me. Tell me, iknami, what's the preferred method of interrogation " +
            "in these parts?",
    )
    bandit(CotsNpc.Bearded, confused, "You're asking me how you should interrogate me?")
    itzla(
        happy,
        "Well it just seemed polite to ask. We have all sorts of fun methods back home in " +
            "Varlamore. We could give one or two of them a go if you want?",
    )
    bandit(CotsNpc.Bearded, worried, "If I want?")
    itzla(happy, "Absolutely! Now, what are your thoughts on chicken?")
    bandit(CotsNpc.Bearded, confused, "Chicken?")
    itzla(
        quiz,
        "Oh, $name, do you not have chickens here? Sorry, again, all this is quite new to me.",
    )
    chatPlayer(neutral, "Yes, we have chickens. The farms around here have loads.")
    itzla(
        quiz,
        "Well then, why the confusion? Have you never seen one before? Oh you poor sheltered " +
            "thing. Did your parents never show you the wonders of the countryside?",
    )
    bandit(CotsNpc.Bearded, angry, "I know what a chicken is!")
    itzla(laugh, "Well why didn't you say so?")
    bandit(
        CotsNpc.Bearded,
        verymad,
        "I don't know what game you're playing, but it won't work on me!",
    )
    itzla(
        neutral,
        "No game at all, iknami. The reason I ask is because one of our preferred methods in " +
            "Varlamore involves just a small amount of fire, and you'd never believe it, but " +
            "the smell of human flesh once it gets going...",
    )
    bandit(CotsNpc.Bearded, shocked, "You're going to cook me?")
    itzla(
        laugh,
        "Cook? No, not at all! That would imply I'm going to eat you, and I'm not a " +
            "barbarian! Though, it would be interesting to know if it tastes like chicken as " +
            "well...",
    )
    bandit(CotsNpc.Bearded, worried, "Alright, enough! I'll tell you what you want!")
    itzla(happy, "Kuani!")
    itzla(quiz, "So who are you working for?")
    bandit(
        CotsNpc.Bearded,
        sad,
        "I don't know their name. They just paid us to attack the delegation. They didn't look " +
            "to be from around here. I reckon it was one of your lot!",
    )
    itzla(quiz, "Why did they want you to attack the delegation?")
    bandit(CotsNpc.Bearded, sad, "They didn't say, but that priest... he was the target!")
    itzla(
        confused,
        "So a Varlamorian paid you to assassinate the Teokan? You're not giving me much to go " +
            "on.",
    )
    bandit(CotsNpc.Bearded, worried, "That's all I know!")
    wrapUp()
    itzla(neutral, "Hmm...")
    itzla(neutral, "Well I think we're done here. Come, $name.")
}
