package org.rsmod.content.quest.area.corsaircove

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MesAnimType
import dev.openrune.types.aconverted.interf.IfSubType
import org.rsmod.api.instances.InstanceAttributes
import org.rsmod.api.player.cinematic.SceneRegion
import org.rsmod.api.player.cinematic.SceneSnapRate
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.midiJingle
import org.rsmod.api.player.midiSong
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

internal class CorsairCurseCutscene(
    private val regionRepo: RegionRepository,
    private val npcRepo: NpcRepository,
    private val collision: CollisionFlagMap,
    private val worldRepo: WorldRepository,
    private val music: MusicPlayer,
) {

    private val sceneRegions = HashMap<Long, Region>()

    private val alignment = TextAlignment()

    private fun discardLeakedRegion(player: Player) {
        val region = player.uuid?.let(sceneRegions::remove) ?: return
        if (regionRepo.isValid(region)) {
            regionRepo.unprotect(region)
        }
    }

    fun ScriptContext.register() {
        onAiTimer(CorsairCurseRefs.CookFishing) { npc.anim(LobsterAnim) }

        onPlayerSoftTimer(LobsterTimer) { player.anim(LobsterAnim) }

        onPlayerLogin { discardLeakedRegion(player) }

        cookDiggingType

        checkNotNull(
            ServerCacheManager.getInterface(SpyglassInterface.asRSCM(RSCMType.INTERFACE))
        ) {
            "Missing interface type: $SpyglassInterface"
        }
    }

    private val cookDiggingType by lazy { npcType(CorsairCurseRefs.CookDigging) }

    private fun npcType(type: String) =
        checkNotNull(ServerCacheManager.getNpc(type.asRSCM(RSCMType.NPC))) {
            "Missing npc type: $type"
        }

    private fun mesanim(name: String): MesAnimType =
        checkNotNull(ServerCacheManager.getMesAnim("mesanim.$name".asRSCM(RSCMType.MESANIM)))

    private val laugh by lazy { mesanim("laugh") }
    private val happy by lazy { mesanim("happy") }
    private val sad by lazy { mesanim("sad") }
    private val neutral by lazy { mesanim("neutral") }
    private val quiz by lazy { mesanim("quiz") }
    private val confused by lazy { mesanim("confused") }
    private val shocked by lazy { mesanim("shocked") }
    private val shifty by lazy { mesanim("shifty") }
    private val worried by lazy { mesanim("worried") }
    private val angry by lazy { mesanim("angry") }
    private val bored by lazy { mesanim("bored") }
    private val chant by lazy { mesanim("chant") }

    suspend fun rimmingtonFlyby(access: ProtectedAccess) {
        val copy = Copy(access, template = null, local = false, returnTo = access.player.coords)
        try {
            with(access) {
                fadeOverlay(FadeOutQuick)
                delay(1)
            }
            copy.openState(RimmingtonFlyby.Vantage, RimmingtonFlyby.FaceAt)

            with(access) {
                delay(1)
                applyFrame(copy, RimmingtonFlyby.Opening)
                delay(1)
                moveCamera(copy, RimmingtonFlyby.Dolly.eye, 800, rate = 6, rate2 = 0)
                lookCamera(
                    copy,
                    RimmingtonFlyby.Dolly.lookAt,
                    100,
                    rate = 6,
                    rate2 = 0,
                )
                fadeOverlay(FadeIn)
                delay(9)
                lookCamera(
                    copy,
                    RimmingtonFlyby.Pan.lookAt,
                    RimmingtonFlyby.Pan.lookAtHeight,
                    rate = 1,
                    rate2 = 0,
                )
                delay(9)
            }
            copy.exit(
                FadeOutQuick,
                teleportDelay = 1,
                restoreDelay = 1,
                deferMinimapSync = true,
            )
        } finally {
            copy.release()
        }
    }

    suspend fun colinFlashback(access: ProtectedAccess) {
        val returnTo = access.player.coords
        val copy = Copy(access, CorsairCurseRegions.CoveHut, local = false, returnTo)
        try {
            with(access) {
                music.stopForCutscene(player, CutsceneMusicFade)
                fadeOverlay(FadeOut)
                delay(2)
            }
            copy.openState(ColinScene.Vantage)
            val colin = copy.spawn(CorsairCurseRefs.CabinBoy, ColinScene.Anchor)
            colin.faceSquare(copy.map(CoordGrid(2531, 2836, 1)))
            var colinType = CorsairCurseRefs.CabinBoy

            with(access) {
                delay(2)
                applyFrame(copy, ColinScene.Opening)
                delay(1)

                fadeOverlay(NightIn)
                moveCamera(
                    copy,
                    ColinScene.OpeningDolly.eye,
                    ColinScene.OpeningDolly.eyeHeight,
                    rate = 1,
                    rate2 = 1,
                )
                faceSquare(copy.map(ColinScene.Anchor))
                playCorsairJingle(SceneOpenJingle)
                npcLine("Cabin Boy Colin", colinType, laugh, "Such a beautiful night!")

                emptyBox()
                colin.walk(copy.map(CoordGrid(2528, 2836, 1)))
                delay(2)
                faceSquare(copy.map(CoordGrid(2528, 2836, 1)))
                colin.faceSquare(copy.map(CoordGrid(2528, 2824, 1)))
                npcLine(
                    "Cabin Boy Colin",
                    colinType,
                    happy,
                    "What lands lie beyond the dim horizon, I wonder...",
                )

                emptyBox()
                colin.anim(ThinkTelescopeAnim)
                delay(3)
                applyFrame(copy, ColinScene.Startled)
                npcLine("Cabin Boy Colin", colinType, confused, "Eh?")

                emptyBox()
                delay(1)
                colin.anim(ThinkAnim)
                npcLine(
                    "Cabin Boy Colin",
                    colinType,
                    confused,
                    "What was that?<br>I'd better have another look.",
                )

                emptyBox()
                moveCamera(
                    copy,
                    ColinScene.StartledDolly.eye,
                    ColinScene.StartledDolly.eyeHeight,
                    rate = 1,
                    rate2 = 1,
                )
                delay(1)
                colin.anim(TelescopeStartAnim)
                colinType = CorsairCurseRefs.CabinBoyTelescope
                copy.transform(colin, colinType)
                delay(2)
                npcLine(
                    "Cabin Boy Colin",
                    colinType,
                    shocked,
                    "Is that what I think it is?",
                )

                emptyBox()
                delay(1)
                npcLine(
                    "Cabin Boy Colin",
                    colinType,
                    shocked,
                    "It's so dark out there, but I think...<br>... yes, I'm quite sure...",
                )

                emptyBox()
                delay(2)
                colin.anim(TelescopeEndAnim)
                colinType = CorsairCurseRefs.CabinBoy
                copy.transform(colin, colinType)
                moveCamera(
                    copy,
                    ColinScene.StartledReturn.eye,
                    ColinScene.StartledReturn.eyeHeight,
                    rate = 1,
                    rate2 = 1,
                )
                playCorsairJingle(ColinMermaidJingle)
                npcLine(
                    "Cabin Boy Colin",
                    colinType,
                    happy,
                    "... yes, it's a mermaid! She's beautiful!",
                )

                emptyBox()
                delay(1)
                applyFrame(copy, ColinScene.CloseUp)
                delay(1)
                colin.anim(WaveAnim)
                npcLine("Cabin Boy Colin", colinType, quiz, "Hello?")

                emptyBox()
                delay(2)
                colin.anim(BeckonAnim)
                npcLine("Cabin Boy Colin", colinType, quiz, "Can you hear me?")

                emptyBox()
                delay(2)
                colin.anim(CheerAnim)
                playCorsairJingle(ColinCheerJingle)
                npcLine(
                    "Cabin Boy Colin",
                    colinType,
                    happy,
                    "You're the most lovely person I've ever seen!",
                )

                emptyBox()
                delay(2)
                colin.anim(ThinkTelescopeAnim)
                applyFrame(copy, ColinScene.Startled)
                delay(3)
                npcLine(
                    "Cabin Boy Colin",
                    colinType,
                    happy,
                    "I can see you moving your arms, but it's very dark. Are you waving to me?",
                )

                emptyBox()
                delay(2)
                colin.anim(WaveAnim)
                applyFrame(copy, ColinScene.CloseUp)
                delay(4)
                colin.anim(BlowKissAnim)
                soundSynth(KissSound, delay = KissSoundDelay)
                npcLine("Cabin Boy Colin", colinType, happy, "<col=0000ff>*kiss*</col>")

                emptyBox()
                delay(4)
                npcLine("Cabin Boy Colin", colinType, quiz, "Hello?")

                emptyBox()
                delay(3)
                colin.anim(TelescopeStartAnim)
                colinType = CorsairCurseRefs.CabinBoyTelescope
                copy.transform(colin, colinType)
                applyFrame(copy, ColinScene.Startled)
                delay(3)
                npcLine(
                    "Cabin Boy Colin",
                    colinType,
                    sad,
                    "Oh, no, I think she's gone away.<br>Did I put her off?",
                )

                npcLine(
                    "Cabin Boy Colin",
                    colinType,
                    confused,
                    "Maybe she doesn't like strangers shouting about her appearance and blowing " +
                        "kisses at her. That might have been rude of me.",
                )

                moveCamera(
                    copy,
                    ColinScene.Closing.eye,
                    ColinScene.Closing.eyeHeight,
                    rate = 2,
                    rate2 = 2,
                )
                fadeOverlay(NightOut)
                playCorsairJingle(SceneCloseJingle)
                npcLine(
                    "Cabin Boy Colin",
                    colinType,
                    sad,
                    "I hope she's not angry.<br>Ithoi says mermaids can be dangerous.",
                )
            }

            val finalLine =
                "Perhaps you can find the mermaid and tell her I'm very sorry I was rude to " +
                    "her. Then maybe she'll lift the curse."
            with(access) {
                fadeOverlay(FadeClear)
                emptyBox()
            }
            copy.exit(
                exitFade = null,
                teleportDelay = 1,
                restoreDelay = 1,
                fadeIn = FadeIn,
            )
            with(access) {
                delay(1)
                corscursCabinBoy = CorsairCurseCounts.ColinInterviewed
                npcLine("Cabin Boy Colin", CorsairCurseRefs.CabinBoy, sad, finalLine)
                closeFadeOverlayNow()
            }
        } finally {
            copy.release()
        }
    }

    suspend fun gnocciFlashback(access: ProtectedAccess) {
        val returnTo = access.player.coords
        val copy = Copy(access, CorsairCurseRegions.CoveShore, local = false, returnTo)
        try {
            with(access) {
                music.stopForCutscene(player, CutsceneMusicFade)
                fadeOverlay(FadeOut)
                delay(2)
            }
            copy.openState(GnocciScene.Vantage)
            val gnocci = copy.spawn(CorsairCurseRefs.CookFishing, GnocciScene.Anchor)
            gnocci.faceSquare(copy.map(CoordGrid(2505, 2832, 0)))
            gnocci.aiTimer(LobsterLoopTicks)
            var gnocciType = CorsairCurseRefs.CookFishing

            with(access) {
                player.softTimer(LobsterTimer, LobsterLoopTicks)
                delay(2)
                applyFrame(copy, GnocciScene.Opening)
                delay(1)

                fadeOverlay(FadeIn)
                moveCamera(
                    copy,
                    GnocciScene.OpeningDolly.eye,
                    GnocciScene.OpeningDolly.eyeHeight,
                    rate = 3,
                    rate2 = 3,
                )
                playCorsairJingle(SceneOpenJingle)
                faceSquare(copy.map(GnocciScene.Anchor))
                npcLine(
                    "Gnocci the Cook",
                    gnocciType,
                    happy,
                    "Let's see what I can find for the boys tonight.",
                )

                emptyBox()
                delay(5)
                npcLine(
                    "Gnocci the Cook",
                    gnocciType,
                    happy,
                    "C'mon little lobsters, come to Gnocci!",
                )

                npcLine(
                    "Gnocci the Cook",
                    gnocciType,
                    chant,
                    "Obby-lobby obby-lobby oi oi oi!",
                )

                emptyBox()
                delay(1)
                fadeOverlay(FadeOutQuick)
                delay(1)
                chatPlayer(shifty, "'obby-lobby' - what?")

                npcLine(
                    "Gnocci the Cook",
                    gnocciType,
                    angry,
                    "It's a traditional lobster-fishing chant handed down by my ancestors. " +
                        "Don't interrupt.",
                )

                emptyBox()
                playCorsairJingle(SceneOpenJingle)
                fadeOverlay(FadeIn)
                delay(1)
                npcLine(
                    "Gnocci the Cook",
                    gnocciType,
                    sad,
                    "C'mon little lobsters.<br>We don't want to keep the Captain waiting!<br>He'll " +
                        "get angry with me again.",
                )

                emptyBox()
                delay(1)
                applyFrame(copy, GnocciScene.Reveal)
                delay(1)
                player.clearSoftTimer(LobsterTimer)
                gnocci.aiTimer(0)
                gnocci.resetAnim()
                gnocciType = CorsairCurseRefs.Cook
                copy.transform(gnocci, gnocciType)
                anim(DustHandsAnim)
                npcLine(
                    "Gnocci the Cook",
                    gnocciType,
                    quiz,
                    "Ooh, what's this?<br>This isn't a lobster.",
                )

                emptyBox()
                moveCamera(
                    copy,
                    GnocciScene.RevealDolly.eye,
                    GnocciScene.RevealDolly.eyeHeight,
                    rate = 1,
                    rate2 = 1,
                )
                delay(2)
                anim(DustHandsAnim, delay = 30)
                npcLine(
                    "Gnocci the Cook",
                    gnocciType,
                    confused,
                    "Looks more like a child's toy.<br>But - no, it can't be...",
                )

                npcLine("Gnocci the Cook", gnocciType, shocked, "Is it moving?")

                gnocci.faceSquare(copy.map(GnocciScene.PanicFacing))
                chatNpcSpecificHeld(
                    "Gnocci the Cook",
                    gnocciType,
                    worried,
                    "She's moving!<br>SHE'S POSSESSED!<br>HELP!",
                )
                delay(1)
                gnocci.anim(PanicAnim)
                playCorsairJingle(GnocciPanicJingle)
                soundSynth(ClockworkSound, loops = ClockworkLoops, delay = ClockworkDelay)
                delay(1)
                runClientScript(DollJumpscareScript.asRSCM(RSCMType.CLIENTSCRIPT))
                delay(6)

                emptyBox()
                gnocci.teleport(collision, copy.map(GnocciScene.BurialMark))
                copy.transform(gnocci, CorsairCurseRefs.CookDigging)
                gnocci.faceSquare(copy.map(CoordGrid(2504, 2839, 0)))
                applyFrame(copy, GnocciScene.Burial)
                delay(2)
                gnocci.anim(DigAnim)
                soundSynth(CorsairCurseRefs.DigSound)
                delay(2)
                gnocci.teleport(collision, copy.map(CoordGrid(2507, 2839, 0)))
                delay(1)
                gnocci.teleport(collision, copy.map(CoordGrid(2509, 2839, 0)))
                chatNpcSpecificHeld("Gnocci the Cook", CorsairCurseRefs.Cook, sad, GnocciBuriedIt)
                delay(1)
                gnocci.teleport(collision, copy.map(CoordGrid(2511, 2839, 0)))
                delay(1)
                gnocci.teleport(collision, copy.map(CoordGrid(2513, 2839, 0)))
                playCorsairJingle(SceneCloseJingle)
            }
            copy.exit(FadeOut, teleportDelay = 2, restoreDelay = 1)
        } finally {
            with(access) { clearSoftTimer(LobsterTimer) }
            copy.release()
        }
    }

    suspend fun telescopeView(access: ProtectedAccess, revealLine: String) {
        val returnTo = access.player.coords
        val copy = Copy(
            access,
            CorsairCurseRegions.CoveSea,
            local = true,
            returnTo = returnTo,
        )
        try {
            with(access) {
                emptyBox()
                fadeOverlay(FadeOut)
                delay(2)
            }
            copy.openState(TelescopeScene.Vantage)
            with(access) {
                delay(1)
                playCorsairJingle(SceneOpenJingle)
                delay(1)
                val bugs = copy.spawn(CorsairCurseRefs.Ogre, TelescopeScene.Ogre)
                applyFrame(copy, TelescopeScene.Opening)
                delay(1)
                ifOpenSub(SpyglassInterface, FadeOverlaySlot, IfSubType.Overlay)
                moveCamera(
                    copy,
                    TelescopeScene.PushIn.eye,
                    TelescopeScene.PushIn.eyeHeight,
                    rate = 1,
                    rate2 = 1,
                )
                delay(6)
                playCorsairJingle(TelescopeRevealJingle)
                delay(2)
                chatPlayerHeld(revealLine, laugh)
                delay(7)
                fadeOverlay(FadeClear)
            }
            copy.exit(
                exitFade = null,
                teleportDelay = 1,
                restoreDelay = 1,
                fadeIn = FadeIn,
                onRestored = { faceSquare(CoordGrid(2528, 2831, 1)) },
            )
            with(access) {
                delay(1)
            }
        } finally {
            copy.release()
        }
    }

    suspend fun driftwoodScene(access: ProtectedAccess, onDouse: () -> Unit) {
        val returnTo = DriftwoodScene.BeachVantage
        val copy = Copy(access, CorsairCurseRegions.CoveFire, local = false, returnTo)
        try {
            with(access) {
                fadeOverlay(FadeOutQuick)
                delay(1)
            }
            copy.openState(DriftwoodScene.Vantage)
            val sick = copy.spawn(CorsairCurseRefs.NavigatorSick, DriftwoodScene.BedMark)

            with(access) {
                delay(1)
                emptyBox()
                delay(1)
                applyFrame(copy, DriftwoodScene.Opening)
                soundSynth(CorsairCurseRefs.FireCracklingSound)
                delay(1)
                fadeOverlay(FadeIn)
                moveCamera(
                    copy,
                    DriftwoodScene.OpeningDolly.eye,
                    DriftwoodScene.OpeningDolly.eyeHeight,
                    rate = 1,
                    rate2 = 1,
                )
                delay(2)
                sick.say(IthoiNoticeLine)
                delay(2)
                fadeOverlay(FadeOutQuick)
                delay(1)
                copy.despawn(sick)
                telejump(copy.map(DriftwoodScene.BeachVantage))
                faceSquare(copy.map(DriftwoodScene.ProjectileEnd))
                delay(1)
                applyFrame(copy, DriftwoodScene.Reverse)
                delay(1)
            }

            val runner = copy.spawn(CorsairCurseRefs.NavigatorRunning, CoordGrid(2529, 2833, 0))

            with(access) {
                fadeOverlay(FadeIn)
                for (leg in DriftwoodScene.RunRoute) {
                    delay(1)
                    runner.teleport(collision, copy.map(leg))
                }
                delay(3)
                runner.say(IthoiArrivalLine)
                delay(1)

                runner.faceSquare(copy.map(DriftwoodScene.ProjectileEnd))
                runner.anim(CastAnim)
                runner.spotanim(WaterBoltSpotanim, height = CastSpotanimHeight)
                soundSynth(CorsairCurseRefs.WaterBoltCastSound)
                worldRepo.projAnim(
                    waterBolt(from = runner.coords, to = copy.map(DriftwoodScene.ProjectileEnd))
                )
                delay(2)

                onDouse()
                spotanimMap(
                    worldRepo,
                    DouseSpotanim,
                    copy.map(DriftwoodScene.DouseCoords),
                    height = DouseSpotanimHeight,
                )
                soundSynth(CorsairCurseRefs.WaterBoltHitSound)
                soundSynth(CorsairCurseRefs.SteamSound, delay = SteamSoundDelay)
                chatPlayerHeld(FireResultLine, shocked)
                delay(1)
                runner.teleport(collision, copy.map(CoordGrid(2532, 2835, 0)))
                moveCamera(
                    copy,
                    DriftwoodScene.ReverseDolly.eye,
                    DriftwoodScene.ReverseDolly.eyeHeight,
                    rate = 1,
                    rate2 = 1,
                )
                delay(1)
                runner.teleport(collision, copy.map(CoordGrid(2532, 2833, 0)))
                delay(1)
                runner.teleport(collision, copy.map(CoordGrid(2529, 2833, 0)))
            }
            copy.exit(
                FadeOutQuick,
                teleportDelay = 1,
                restoreDelay = 1,
                deferMinimapSync = true,
            ) {
                faceSquare(CoordGrid(2530, 2837, 0))
            }
        } finally {
            copy.release()
        }
    }

    private fun waterBolt(from: CoordGrid, to: CoordGrid): ProjAnim =
        ProjAnim(
            spotanim = WaterBoltTravelSpotanim.asRSCM(RSCMType.SPOTANIM),
            startHeight = WaterBoltStartHeight,
            endHeight = WaterBoltEndHeight,
            startTime = WaterBoltStartTime,
            endTime = WaterBoltEndTime,
            angle = WaterBoltAngle,
            progress = WaterBoltProgress,
            sourceIndex = 0,
            targetIndex = 0,
            startCoord = from,
            endCoord = to,
        )

    private inner class Copy(
        val access: ProtectedAccess,
        template: RegionTemplate?,
        val local: Boolean,
        val returnTo: CoordGrid,
    ) {
        val region: Region? = template?.let { regionRepo.add(it) }
        val scene = SceneRegion(region)
        val actors = mutableListOf<Npc>()
        private val previousNpcViewDistance = access.player.npcViewDistance
        private var restored = false

        init {
            region?.let(regionRepo::protect)
            access.player.attr[InstanceAttributes.LOGIN_EXIT_COORD] = returnTo.packed
            access.player.uuid?.let { uuid -> region?.let { sceneRegions[uuid] = it } }
        }

        fun map(coords: CoordGrid): CoordGrid {
            if (local) {
                val base = region?.southWest ?: TelescopeScene.FallbackBase
                return base.translate(coords.x, coords.z, coords.level)
            }
            return scene[coords]
        }

        fun spawn(type: String, coords: CoordGrid): Npc {
            val npc = Npc(type, map(coords))
            npcRepo.add(npc, SceneLifespanTicks)
            npc.noneMode()
            actors += npc
            return npc
        }

        fun transform(npc: Npc, type: String) {
            npc.transmog(npcType(type), Int.MAX_VALUE)
        }

        fun despawn(npc: Npc) {
            if (npc.isSlotAssigned) {
                npcRepo.del(npc, Int.MAX_VALUE)
            }
            actors.remove(npc)
        }

        fun despawnAll() {
            actors.toList().forEach(::despawn)
        }

        fun openState(vantage: CoordGrid, faceAt: CoordGrid? = null) {
            with(access) {
                camModeClose()
                hideTopLevel()
                hideEntityOps()
                minimapHideMap(sync = false)
                hideHealthHud()
                setAreaSounds(enabled = true)
                maxDrawDistance(enabled = true)
                player.npcViewDistance = SceneNpcViewDistance
                telejump(map(vantage))
                rebuildAppearance()
                if (faceAt != null) {
                    faceSquare(map(faceAt))
                } else {
                    resetFacing()
                }
                camShakeResetAll()
                closeTopLevelTabsLenient(syncDrawDistance = true)
                syncMinimapState()
            }
        }

        suspend fun exit(
            exitFade: Fade?,
            teleportDelay: Int,
            restoreDelay: Int,
            fadeIn: Fade = FadeIn,
            deferMinimapSync: Boolean = false,
            onTeleported: ProtectedAccess.() -> Unit = {},
            onRestored: ProtectedAccess.() -> Unit = {},
        ) {
            with(access) {
                exitFade?.let { fadeOverlay(it) }
                delay(teleportDelay)
                despawnAll()
                telejump(returnTo)
                player.npcViewDistance = previousNpcViewDistance
                onTeleported()
                delay(restoreDelay)
                rebuildAppearance()
                restoreSceneState()
                onRestored()
                fadeOverlay(fadeIn)
                if (!deferMinimapSync) {
                    syncMinimapState()
                }
            }
            restored = true
        }

        fun emergencyRestore() {
            with(access) {
                despawnAll()
                telejump(returnTo)
                player.npcViewDistance = previousNpcViewDistance
                rebuildAppearance()
                restoreSceneState()
                closeFadeOverlayNow()
                syncMinimapState()
                player.delay = player.processedMapClock
            }
        }

        fun release() {
            if (!restored) {
                try {
                    emergencyRestore()
                } catch (_: Throwable) {
                }
            }
            despawnAll()
            access.player.attr.remove(InstanceAttributes.LOGIN_EXIT_COORD)
            val uuid = access.player.uuid
            if (uuid != null && region != null && sceneRegions[uuid] === region) {
                sceneRegions.remove(uuid)
            }
            region?.let(regionRepo::unprotect)
        }
    }

    private fun ProtectedAccess.fadeOverlay(fade: Fade) {
        fadeOverlay(
            startColour = fade.startColour,
            startTransparency = fade.startTransparency,
            endColour = fade.endColour,
            endTransparency = fade.endTransparency,
            clientDuration = fade.duration,
        )
        clearHealthHud()
    }

    private fun ProtectedAccess.applyFrame(copy: Copy, frame: SceneFrame) {
        camMoveToV3(
            copy.map(frame.eye),
            height = frame.eyeHeight,
            rate = SceneSnapRate,
            rate2 = SnapRate2,
        )
        camLookAtV3(
            copy.map(frame.lookAt),
            height = frame.lookAtHeight,
            rate = SceneSnapRate,
            rate2 = SnapRate2,
        )
    }

    private fun ProtectedAccess.moveCamera(
        copy: Copy,
        eye: CoordGrid,
        height: Int,
        rate: Int,
        rate2: Int,
    ) {
        camMoveToV3(copy.map(eye), height = height, rate = rate, rate2 = rate2)
    }

    private fun ProtectedAccess.lookCamera(
        copy: Copy,
        lookAt: CoordGrid,
        height: Int,
        rate: Int,
        rate2: Int,
    ) {
        camLookAtV3(copy.map(lookAt), height = height, rate = rate, rate2 = rate2)
    }

    private fun ProtectedAccess.restoreSceneState() {
        showEntityOps()
        minimapReset(sync = false)
        camModeReset()
        showTopLevel()
        setAreaSounds(enabled = false)
        showHealthHud()
        maxDrawDistance(enabled = false)
        sanity = SanityFull
        openTopLevelTabs(syncDrawDistance = true, resetCamera = true)
    }

    private fun ProtectedAccess.setAreaSounds(enabled: Boolean) {
        if (enabled) {
            areaSoundsOverride = areaSoundsOption
            areaSoundsActive = 1
        } else {
            areaSoundsOverride = 0
            areaSoundsActive = 0
        }
    }

    private fun ProtectedAccess.emptyBox() {
        ifOpenSub(MessageBoxInterface, ChatModalSlot, IfSubType.Modal)
        ifSetText(MessageBoxText, "")
        ClientScripts.ifSetTextAlign(player, MessageBoxText, alignH = 1, alignV = 1, 0)
        ifSetEvents(MessageBoxContinue, -1..-1)
        ifSetText(MessageBoxContinue, "")
        runClientScript(ChatboxBackgroundScript, "")
    }

    private suspend fun ProtectedAccess.npcLine(
        title: String,
        type: String,
        mesanim: MesAnimType,
        text: String,
        held: Boolean = false,
    ) {
        if (held) {
            chatNpcSpecificHeld(title, type, mesanim, text)
        } else {
            chatNpcSpecific(title, type, mesanim, text)
        }
    }

    private fun ProtectedAccess.chatNpcSpecificHeld(
        title: String,
        type: String,
        mesanim: MesAnimType,
        text: String,
    ) {
        chatNpcSpecificNp(title, type, mesanim, text)
    }

    private fun ProtectedAccess.chatPlayerHeld(text: String, mesanim: MesAnimType) {
        val title = player.displayName
        mes("$title|${text.replace("<br>", " ")}", ChatType.Dialogue)
        ClientScripts.topLevelChatboxResetBackground(player)
        runClientScript(ChatboxBackgroundScript, "0")
        ifOpenSub(ChatRightInterface, ChatModalSlot, IfSubType.Modal)
        ifSetPlayerHead(ChatRightHead)
        val (pgText, lineCount) = alignment.generateChatPageList(text).first()
        val animId =
            when (lineCount) {
                1 -> mesanim.len1
                2 -> mesanim.len2
                3 -> mesanim.len3
                else -> mesanim.len4
            }
        ifSetAnim(ChatRightHead, ServerCacheManager.getAnim(animId))
        ifSetText(ChatRightName, title)
        ifSetText(ChatRightText, pgText)
        ClientScripts.ifSetTextAlign(
            player,
            ChatRightText,
            alignH = 1,
            alignV = 1,
            alignment.chatLineHeight(lineCount),
        )
        ifSetEvents(ChatRightContinue, -1..-1)
        ifSetText(ChatRightContinue, "")
    }

    private data class Fade(
        val startColour: Int,
        val startTransparency: Int,
        val endColour: Int,
        val endTransparency: Int,
        val duration: Int,
    )

    private companion object {
        private const val SnapRate2 = 100
        private const val CutsceneMusicFade = 50
        private const val SanityFull = 100

        private const val SceneOpenJingle = "jingle.brain_op_jingle"
        private const val SceneCloseJingle = "jingle.grim_wrong_answer"
        private const val ColinMermaidJingle = "jingle.first_sunshine"
        private const val ColinCheerJingle = "jingle.refrain_start"
        private const val GnocciPanicJingle = "jingle.brain_fainting_jingle"
        private const val TelescopeRevealJingle = "jingle.ogre_boat_journey"

        private const val DollJumpscareScript = "clientscript.[clientscript,script2085]"

        private const val KissSound = "synth.kiss"
        private const val KissSoundDelay = 5

        private const val ThinkAnim = "seq.emote_think"
        private const val ThinkTelescopeAnim = "seq.human_use_wom_telecope"

        private const val TelescopeStartAnim = "seq.human_use_wom_telecope_start"
        private const val TelescopeEndAnim = "seq.human_use_wom_telecope_end"

        private const val WaveAnim = "seq.emote_wave"
        private const val BeckonAnim = "seq.emote_beckon"
        private const val CheerAnim = "seq.emote_cheer"
        private const val BlowKissAnim = "seq.emote_blow_kiss"

        private const val LobsterAnim = "seq.human_lobster"
        private const val LobsterLoopTicks = 4
        private const val LobsterTimer = "timer.corscurs_lobster"

        private const val PanicAnim = "seq.emote_panic_flap"
        private const val DigAnim = "seq.human_dig"
        private const val DustHandsAnim = "seq.dust_hands_play"

        private const val CastAnim = "seq.human_caststrike"
        private const val WaterBoltSpotanim = "spotanim.waterbolt_casting"
        private const val CastSpotanimHeight = 92

        private const val IthoiArrivalLine = "Arrr!"
        private const val IthoiNoticeLine = "Arrr... uh-oh!"
        private const val FireResultLine =
            "Well, I guess that proves he's well enough to get up! And apparently he knows " +
                "some magic too."

        private const val WaterBoltTravelSpotanim = "spotanim.waterbolt_travel"
        private const val WaterBoltStartHeight = 172
        private const val WaterBoltEndHeight = 10
        private const val WaterBoltStartTime = 51
        private const val WaterBoltEndTime = 56
        private const val WaterBoltAngle = 8
        private const val WaterBoltProgress = 64

        private const val DouseSpotanim = "spotanim.waterbolt_impact"
        private const val DouseSpotanimHeight = 10

        private const val ClockworkLoops = 7
        private const val ClockworkDelay = 15

        private const val SteamSoundDelay = 10

        private const val SpyglassInterface = "interface.wom_telescope"
        private const val FadeOverlaySlot =
            "component.toplevel_osrs_stretch:overlay_atmosphere"

        private const val MessageBoxInterface = "interface.messagebox"
        private const val MessageBoxText = "component.messagebox:text"
        private const val MessageBoxContinue = "component.messagebox:continue"

        private const val ChatboxBackgroundScript = 1508

        private const val ChatRightInterface = "interface.chat_right"
        private const val ChatModalSlot = "component.chatbox:chatmodal"
        private const val ChatRightHead = "component.chat_right:head"
        private const val ChatRightName = "component.chat_right:name"
        private const val ChatRightText = "component.chat_right:text"
        private const val ChatRightContinue = "component.chat_right:continue"

        private const val GnocciBuriedIt =
            "I buried Her in the sand, by that tree, to the west.<br>But I still feel Her eyes " +
                "staring into my soul.<br>Please find Her, and kill the demon inside!"

        private const val SceneLifespanTicks = 500
        private const val SceneNpcViewDistance = 48

        private const val ClockworkSound = "synth.poh_clockwork"

        private val FadeOut = Fade(0, 255, 0, 0, 50)
        private val FadeOutQuick = Fade(0, 255, 0, 0, 15)
        private val FadeIn = Fade(0, 0, 0, 255, 50)
        private val FadeClear = Fade(0, 0, 0, 0, 0)
        private val NightIn = Fade(0, 0, 54, 150, 60)
        private val NightOut = Fade(54, 150, 0, 0, 60)
    }
}

private var ProtectedAccess.areaSoundsOption by intVarp("varp.option_areasounds")
private var ProtectedAccess.areaSoundsOverride by intVarp("varp.option_areasounds_override")
private var ProtectedAccess.areaSoundsActive by intVarp("varp.areasounds_override")
private var ProtectedAccess.sanity by intVarBit("varbit.sanity")

internal fun ProtectedAccess.playCorsairJingle(jingle: String) {
    player.midiSong(CorsairCurseRefs.StopMusic)
    player.midiJingle(jingle)
}

internal const val OgreRevealLine =
    "That doesn't look anything like a mermaid.<br>That's an ogre!"
