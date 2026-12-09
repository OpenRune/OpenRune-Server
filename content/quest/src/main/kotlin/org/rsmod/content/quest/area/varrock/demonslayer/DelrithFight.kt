package org.rsmod.content.quest.area.varrock.demonslayer

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import org.rsmod.annotations.InternalApi
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.npc.hit.NpcHitpointsFloorHook
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.cinematic.MinimapState
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.api.player.output.ClientScripts.highlightingOff
import org.rsmod.api.player.output.ClientScripts.highlightingOn
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.righthand
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onModifyNpcHit
import org.rsmod.api.script.onNpcHit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerCoordsChanged
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.quest.area.misthalin.SceneRegion
import org.rsmod.content.quest.area.varrock.demonslayer.DemonSlayerQuest.Companion.SILVERLIGHT
import org.rsmod.content.quest.area.varrock.demonslayer.DemonSlayerQuest.Companion.WORDS
import org.rsmod.content.quest.manager.menu
import org.rsmod.content.quest.manager.questScrollClosesFade
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.inv.isType
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private const val DELRITH = "npc.delrith"

/** Delrith's summoning at the stone circle, the fight and the banishing incantation. */
class DelrithFight
@Inject
constructor(
    private val quest: DemonSlayerQuest,
    private val scenes: DemonSlayerScenes,
    private val regionRepo: RegionRepository,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val launcher: ProtectedAccessLauncher,
    private val aiPlayerInteractions: AiPlayerInteractions,
    private val playerList: PlayerList,
    private val worldQueues: WorldQueueList,
) : PluginScript() {

    private class Session(val player: Player, val region: Region) {
        val scene = SceneRegion(region)
        val npcs = mutableListOf<Npc>()
        var delrith: Npc? = null
        var banishing = false
        var arrived = false
    }

    private val sessions = HashMap<Long, Session>()

    override fun ScriptContext.startup() {
        onPlayerCoordsChanged { onMoved(player, lastKnownCoords) }
        onEvent<SessionStateEvent.PrepareLogin> { restoreLogin(player) }
        onPlayerLogin { scenes.releaseLeakedRegion(player) }
        onPlayerLogout {
            val uuid = player.uuid
            if (uuid != null) {
                if (sessions[uuid]?.banishing == true) player.cancelActiveCoroutine()
                sessions.remove(uuid)?.let(::dispose)
            }
        }

        val delrith = npcType(DELRITH)
        val weakened = npcType(WEAKENED)
        onModifyNpcHit(delrith) {
            if (hit.attacker()?.righthand.isType(SILVERLIGHT) == true) {
                hit.damage *= 2
            }
        }
        onNpcHit(delrith) { if (npc.hitpoints == 0) queueWeakening(npc, weakened) }
        onOpNpc1(WEAKENED) { banish(it.npc) }
    }

    private fun restoreLogin(player: Player) {
        player.uuid?.let(sessions::remove)?.let(::dispose)
        val tile = player.demonSlayerReturnTile
        if (tile != 0) {
            player.coords = CoordGrid(tile)
            player.demonSlayerReturnTile = 0
            VarPlayerIntMapSetter.set(player, SEEN_SUMMONING, 0)
            restorePresentation(player)
        }
        if (inTriggerRing(player.coords)) player.lastKnownNormalCoord = player.coords
    }

    private fun onMoved(player: Player, lastKnownCoords: CoordGrid) {
        val uuid = player.uuid ?: return
        val session = sessions[uuid]
        if (session != null) {
            if (session.arrived && !session.banishing) leaveIfOutside(player, session)
            return
        }
        if (!player.canProcess || player.coords == lastKnownCoords) return
        if (!quest.isReadyForDelrith(player) || !inTriggerRing(player.coords)) {
            return
        }
        if (player.inv.count(SILVERLIGHT) == 0 && !player.righthand.isType(SILVERLIGHT)) {
            return
        }
        launcher.launch(player) { summon() }
    }

    private fun inTriggerRing(coords: CoordGrid): Boolean =
        coords.level == 0 &&
            coords.x in StoneCircle.Table.x - TRIGGER_RADIUS..StoneCircle.Table.x + TRIGGER_RADIUS &&
            coords.z in StoneCircle.Table.z - TRIGGER_RADIUS..StoneCircle.Table.z + TRIGGER_RADIUS

    private fun leaveIfOutside(player: Player, session: Session) {
        val coords = player.coords
        val region = session.region
        val inside =
            coords.x in region.southWest.x..region.northEast.x &&
                coords.z in region.southWest.z..region.northEast.z
        if (!inside) {
            end(player)
            return
        }
        val static = StoneCircle.toStatic(region, coords)
        if (static.chebyshev(StoneCircle.Table) <= EXIT_RADIUS) {
            return
        }
        end(player)
        launcher.launch(player) { telejump(static) }
    }

    private fun CoordGrid.chebyshev(other: CoordGrid): Int =
        maxOf(kotlin.math.abs(x - other.x), kotlin.math.abs(z - other.z))

    private suspend fun ProtectedAccess.summon() {
        val uuid = player.uuid ?: return
        if (sessions.containsKey(uuid)) return
        val region = regionRepo.add(StoneCircle.Template) ?: return
        regionRepo.protect(region)
        val session = Session(player, region)
        sessions[uuid] = session
        val r = session.scene
        val start = player.coords
        player.demonSlayerReturnTile = start.packed
        var finished = false
        try {
            camModeClose()
            hideTopLevel()
            hideEntityOps()
            vars["varbit.minimap_state"] = MinimapState.MinimapHidden.varValue
            hideHealthHud()
            vars["varp.option_areasounds_override"] = 25
            vars["varp.areasounds_override"] = 1
            maxDrawDistance(enabled = true)
            telejump(r[start])
            session.arrived = true

            val wizards = WIZARDS.map { (type, tile) -> spawn(session, type, r[tile]) }
            val denath = spawn(session, DENATH, r[DENATH_TILE])
            for (npc in wizards + denath) {
                npc.faceSquare(r[StoneCircle.Table], 2, 2)
                npc.anim("seq.qip_ds_dark_wizard_chanting")
            }
            camShakeResetAll()
            closeSummoningTabs()
            highlightingOff(player)
            midiSong("midi.delrith_summoning")
            minimapHideMap()
            delay(2)
            faceSquare(r[StoneCircle.Table])
            camMoveTo(r[CoordGrid(3224, 3376)], 475, 232, 232)
            camLookAt(r[StoneCircle.Table], 300, 232, 232)
            camMoveTo(r[CoordGrid(3231, 3376)], 475, 1, 1)
            startDialogue {
                chatNpcSpecific(DENATH_TITLE, DENATH, happy, "Arise, O mighty Delrith! Bring " +
                    "destruction to this soft, weak city!")
                for (npc in wizards + denath) npc.say("Arise, Delrith!")
                chatNpcSpecific("Dark wizards", "npc.qip_ds_young_dark_wizard2", happy, "Arise, Delrith!")
            }
            mesboxNp("The wizards cast an evil spell...")
            val table = r[StoneCircle.Table]
            locRepo.add(table, "loc.qip_ds_stone_table_explosion", SCENE_TICKS, LocAngle.West,
                LocShape.CentrepieceStraight)
            soundSynth("synth.summon_npc")
            soundSynth("synth.ds_table_explosion")
            camLookAt(table, 100, 232, 232)
            camMoveTo(r[CoordGrid(3227, 3365)], 500, 232, 232)
            delay(1)
            locRepo.findAll(table).firstOrNull()?.let {
                worldRepo.locAnim(it, "seq.qip_ds_table_explosion")
            }
            delay(1)
            for (x in 0..1) for (z in 0..1) {
                worldRepo.projAnim(ProjAnim(
                    spotanim = "spotanim.qip_ds_rock_flying_spotanim".asRSCM(RSCMType.SPOTANIM),
                    startHeight = 0, endHeight = 0, startTime = 0, endTime = 30,
                    angle = 0, progress = 0, sourceIndex = 0, targetIndex = 0,
                    startCoord = table.translate(x, z),
                    endCoord = table.translate(if (x == 0) -3 else 4, if (z == 0) -3 else 4),
                ))
            }
            camShake(CamShakeAxis.LEFT_RIGHT, 15, 0, 0)
            delay(1)
            camShakeReset(CamShakeAxis.LEFT_RIGHT)
            for (x in 0..1) for (z in 0..1) {
                spotanimMap(worldRepo, "spotanim.qip_ds_rock_blast_spotanim",
                    table.translate(if (x == 0) -3 else 4, if (z == 0) -3 else 4))
            }
            delay(3)
            val delrith = spawn(session, DELRITH, table)
            session.delrith = delrith
            delrith.anim("seq.qip_ds_delrith_summoned")
            locRepo.add(table, "loc.qip_ds_stone_table_summoning", SCENE_TICKS, LocAngle.West,
                LocShape.CentrepieceStraight)
            soundSynth("synth.ds_break_table", delay = 10)
            soundSynth("synth.ds_delrith_appear")
            camLookAt(table, 400, 1, 1)
            delay(5)
            locRepo.add(table, "loc.qip_ds_stone_table_destroyed", SCENE_TICKS, LocAngle.West,
                LocShape.CentrepieceStraight)
            delrith.walk(r[DELRITH_STAND])
            delay(2)
            camMoveTo(r[CoordGrid(3226, 3375)], 500, 232, 232)
            camLookAt(r[DELRITH_STAND], 300, 232, 232)
            delay(1)
            for (npc in wizards + denath) {
                npc.resetAnim()
                npc.faceSquare(delrith.coords, 2, 2)
            }
            delrith.faceSquare(denath.coords)
            faceSquare(denath.coords)
            startDialogue {
                chatNpcSpecific(DENATH_TITLE, DENATH, laugh, "Ha ha ha! At last you are free, my " +
                    "demonic brother! Rest now, and then have your revenge on this pitiful city!")
                for (npc in wizards) npc.facePlayer(player)
                delrith.facePlayer(player)
                faceSquare(wizards.first().coords)
                chatNpcSpecific("Dark wizard", WIZARDS.first().first, shocked, "Who's that?")
                faceSquare(denath.coords)
                chatNpcSpecific(DENATH_TITLE, DENATH, worried, "Noo! Not Silverlight! Delrith is " +
                    "not ready yet!")
                denath.walk(r[DENATH_ESCAPE])
                camMoveTo(r[CoordGrid(3226, 3383)], 1000, 1, 1)
                chatNpcSpecific(DENATH_TITLE, DENATH, shifty, "I've got to get out of here...")
            }
            VarPlayerIntMapSetter.set(player, SEEN_SUMMONING, 1)
            restoreSummoning()
            // TODO(content): [verify:in_game] Resolve Denath's escape destination and removal.
            npcRepo.del(denath, DENATH_ESCAPE_TICKS)
            session.npcs.remove(denath)
            for (npc in wizards + delrith) {
                npc.defaultMode()
                npc.opPlayer2(player, aiPlayerInteractions)
            }
            finished = true
        } finally {
            if (!finished) {
                restoreSummoning()
                camShakeResetAll()
                player.delay = player.processedMapClock
                if (sessions[uuid] === session) {
                    telejump(start, TeleportType.Exempt)
                    end(player)
                }
            }
        }
    }

    private fun restorePresentation(player: Player) {
        VarPlayerIntMapSetter.set(player, "varbit.minimap_state", MinimapState.Normal.varValue)
        VarPlayerIntMapSetter.set(player, "varbit.fov_clamp", 0)
        Cinematic.setHideToplevel(player, hide = false)
        VarPlayerIntMapSetter.set(player, "varp.option_areasounds_override", 0)
        VarPlayerIntMapSetter.set(player, "varp.areasounds_override", 0)
        Cinematic.setHideHealthHud(player, hide = false)
        Cinematic.setMaxDrawDistance(player, enabled = false)
    }

    private fun ProtectedAccess.closeSummoningTabs() {
        ifOpenOverlay("interface.orbs", "component.toplevel_osrs_stretch:orbs")
        ifCloseSub("interface.xp_drops")
        syncDrawDistance()
        ifCloseSub("interface.combat_interface")
        ifCloseSub("interface.stats")
        ifCloseSub("interface.side_journal")
        ifCloseSub("interface.inventory")
        ifCloseSub("interface.wornitems")
        ifCloseSub("interface.prayerbook")
        ifCloseSub("interface.magic_spellbook")
        ifOpenOverlay("interface.friends", "component.toplevel_osrs_stretch:side9")
        ifOpenOverlay("interface.account", "component.toplevel_osrs_stretch:side8")
        ifCloseSub("interface.settings_side")
        ifCloseSub("interface.emote")
        ifOpenOverlay("interface.music", "component.toplevel_osrs_stretch:side13")
    }

    private fun ProtectedAccess.restoreSummoning() {
        showEntityOps()
        restorePresentation(player)
        ifOpenOverlay("interface.orbs", "component.toplevel_osrs_stretch:orbs")
        ifOpenOverlay("interface.xp_drops", "component.toplevel_osrs_stretch:xp_drops")
        syncDrawDistance()
        camUnlock(false)
        camReset()
        ifOpenOverlay("interface.combat_interface", "component.toplevel_osrs_stretch:side0")
        ifOpenOverlay("interface.stats", "component.toplevel_osrs_stretch:side1")
        ifOpenOverlay("interface.side_journal", "component.toplevel_osrs_stretch:side2")
        ifOpenOverlay("interface.inventory", "component.toplevel_osrs_stretch:side3")
        ifOpenOverlay("interface.wornitems", "component.toplevel_osrs_stretch:side4")
        ifOpenOverlay("interface.prayerbook", "component.toplevel_osrs_stretch:side5")
        ifOpenOverlay("interface.magic_spellbook", "component.toplevel_osrs_stretch:side6")
        ifOpenOverlay("interface.friends", "component.toplevel_osrs_stretch:side9")
        ifOpenOverlay("interface.account", "component.toplevel_osrs_stretch:side8")
        ifOpenOverlay("interface.logout", "component.toplevel_osrs_stretch:side10")
        ifOpenOverlay("interface.settings_side", "component.toplevel_osrs_stretch:side11")
        ifOpenOverlay("interface.emote", "component.toplevel_osrs_stretch:side12")
        ifOpenOverlay("interface.music", "component.toplevel_osrs_stretch:side13")
        highlightingOn(player)
        ifCloseChat()
        minimapReset()
    }

    private fun spawn(session: Session, type: String, coords: CoordGrid): Npc {
        val npc = Npc(type, coords)
        npcRepo.add(npc, SCENE_TICKS)
        npc.noneMode()
        session.npcs += npc
        return npc
    }

    private fun queueWeakening(delrith: Npc, weakened: NpcServerType) {
        val session = sessions.values.firstOrNull { it.delrith === delrith } ?: return
        delrith.clearQueue(DEATH_QUEUE)
        delrith.killingHit = null
        if (delrith.ignoreCombatInteractions) return
        delrith.ignoreCombatInteractions = true
        delrith.resetMovement()
        delrith.lifecycleDelCycle = delrith.currentMapClock + SCENE_TICKS
        // Keep the lethal hitsplat on the combat form until the following tick.
        worldQueues.add(1) { weaken(session, delrith, weakened) }
    }

    @OptIn(InternalApi::class)
    private fun weaken(session: Session, delrith: Npc, weakened: NpcServerType) {
        if (!delrith.isSlotAssigned) return
        delrith.queueList.clear()
        delrith.clearTimer("timer.npc_poison")
        delrith.clearTimer("timer.npc_venom")
        delrith.noneMode()
        delrith.showAllOps()
        delrith.transmog(weakened, Int.MAX_VALUE)
        delrith.assignUid()
        delrith.copyStats(weakened)
        for (wizard in session.wizards()) wizard.resetMode()
        if (!session.player.isValidTarget()) return
        launcher.launch(session.player) {
            stopAction()
            combatClearQueue()
            soundSynth("synth.ds_portal_open")
            banish(delrith)
        }
    }

    private suspend fun ProtectedAccess.banish(weakened: Npc) {
        val session = player.uuid?.let(sessions::get) ?: return
        if (session.delrith !== weakened || session.banishing) return
        session.banishing = true
        try {
            faceSquare(weakened.coords)
            startDialogue { chatPlayer(angry, "Now what was that incantation again?") }
            val expected = DemonSlayerQuest.INCANTATION_VARBITS.map { player.vars[it] }
            val chosen = mutableListOf<Int>()
            for (slot in expected.indices) {
                var word = -1
                startDialogue { word = menu(WORDS.mapIndexed { i, w -> w to i }, title = WORD_TITLE) }
                chosen += word
                say(WORDS.getOrElse(word) { "" } + if (slot == expected.lastIndex) "!" else "...")
                delay(1)
            }
            if (chosen != expected) {
                mesbox("The vortex collapses. That was the wrong incantation.")
                reviveDelrith(session, weakened)
                return
            }
            mesboxNp("Delrith is sucked into the vortex...")
            weakened.anim("seq.qip_ds_delrith_banished")
            soundSynth("synth.ds_delrith_banished", delay = 10)
            delay(BANISH_TICKS)
            VarPlayerIntMapSetter.set(player, SEEN_SUMMONING, 0)
            if (weakened.isSlotAssigned) npcRepo.del(weakened, Int.MAX_VALUE)
            val table = session.scene[StoneCircle.Table]
            locRepo.add(table, "loc.qip_ds_stone_table", SCENE_TICKS, LocAngle.West,
                LocShape.CentrepieceStraight)
            soundSynth("synth.ds_replace_table")
            finishBanishment()
        } finally {
            session.banishing = false
        }
    }

    private suspend fun ProtectedAccess.finishBanishment() {
        var continued = false
        val completed: Boolean
        try {
            mesbox("...back into the dark dimension from which he came.")
            continued = true
        } finally {
            end(player)
            // Keep the stage and rewards together across autosave, logout and cancellation.
            completed = quest.commitBanishing(this)
            telejump(BANISHMENT_EXIT, TeleportType.Exempt)
            if (completed && !continued) quest.presentBanishing(this)
        }
        if (!completed) return

        var scrollOwnsFade = false
        fadeOverlay(0, FADE_CLEAR, 0, FADE_BLACK, EXIT_FADE_CYCLES)
        try {
            delay(EXIT_FADE_TICKS)
            mes("You scurry away from the enraged dark wizards having defeated the demon.")
            fadeOverlay(0, FADE_BLACK, 0, FADE_CLEAR, EXIT_FADE_CYCLES)
            delay(1)
            anim("seq.qip_ds_recieving_silverlight")
            spotanim("spotanim.qip_ds_sword_glint_spotanim")
            soundSynth("synth.equip_silverlight")
            quest.presentBanishing(this)
            player.questScrollClosesFade = true
            scrollOwnsFade = true
        } finally {
            if (!scrollOwnsFade) closeFadeOverlayNow()
        }
    }

    private fun ProtectedAccess.reviveDelrith(session: Session, weakened: Npc) {
        weakened.anim("seq.qip_ds_delrith_portal_failed")
        soundSynth("synth.ds_portal_close")
        val delrith = Npc(DELRITH, weakened.coords)
        if (weakened.isSlotAssigned) npcRepo.del(weakened, Int.MAX_VALUE)
        session.npcs.remove(weakened)
        npcRepo.add(delrith, SCENE_TICKS)
        session.npcs += delrith
        session.delrith = delrith
        delrith.opPlayer2(player, aiPlayerInteractions)
        for (wizard in session.wizards()) {
            wizard.defaultMode()
            wizard.opPlayer2(player, aiPlayerInteractions)
        }
    }

    private fun Session.wizards(): List<Npc> =
        npcs.filter { npc -> npc.isSlotAssigned && WIZARDS.any { npc.isType(it.first) } }

    private fun end(player: Player) {
        val session = player.uuid?.let(sessions::remove) ?: return
        player.demonSlayerReturnTile = 0
        VarPlayerIntMapSetter.set(player, SEEN_SUMMONING, 0)
        dispose(session)
    }

    private fun dispose(session: Session) {
        for (npc in session.npcs) {
            if (npc.isSlotAssigned) npcRepo.del(npc, Int.MAX_VALUE)
        }
        session.npcs.clear()
        regionRepo.unprotect(session.region)
    }

    private fun HitBuilder.attacker(): Player? =
        if (isFromPlayer) sourceUid?.let { PlayerUid(it).resolve(playerList) } else null

    private companion object {
        const val WEAKENED = "npc.delrith_weakened"
        const val DENATH = "npc.qip_ds_dark_wizard_denath_sneaky"
        const val DENATH_TITLE = "Denath"
        const val WORD_TITLE = "Select a word"
        const val SEEN_SUMMONING = "varbit.delrith_seen_summoning_cutscene"
        const val DEATH_QUEUE = "queue.death"

        const val TRIGGER_RADIUS = 6
        const val EXIT_RADIUS = 14
        const val SCENE_TICKS = 3000
        const val BANISH_TICKS = 16
        const val DENATH_ESCAPE_TICKS = 6
        const val FADE_BLACK = 0
        const val FADE_CLEAR = 255
        const val EXIT_FADE_CYCLES = 15
        const val EXIT_FADE_TICKS = 2

        val BANISHMENT_EXIT = CoordGrid(3212, 3373, 0)

        val WIZARDS =
            listOf(
                "npc.qip_ds_young_dark_wizard1" to CoordGrid(3226, 3371, 0),
                "npc.qip_ds_young_dark_wizard2" to CoordGrid(3229, 3371, 0),
                "npc.qip_ds_young_dark_wizard3" to CoordGrid(3226, 3368, 0),
            )
        val DENATH_TILE = CoordGrid(3229, 3368, 0)
        val DENATH_ESCAPE = CoordGrid(3236, 3368, 0)
        val DELRITH_STAND = CoordGrid(3227, 3367, 0)

        fun npcType(name: String) = checkNotNull(ServerCacheManager.getNpc(name))
    }
}

internal class DelrithHitpointsFloor @Inject constructor(private val players: PlayerList) :
    NpcHitpointsFloorHook {
    override fun floor(npc: Npc, hit: Hit): Int {
        if (!npc.isType(DELRITH)) return 0
        val wieldsSilverlight =
            hit.isFromPlayer && hit.resolvePlayerSource(players)?.righthand.isType(SILVERLIGHT)
        return if (wieldsSilverlight) 0 else 1
    }
}

/** Delrith can only be fought with Silverlight wielded. */
class DelrithAttackHook : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult {
        if (!npc.isType(DELRITH) || player.righthand.isType(SILVERLIGHT)) {
            return NpcAttackValidateResult.Pass
        }
        return NpcAttackValidateResult.Deny("I'd better wield Silverlight first.")
    }

    override val stopsApproach: Boolean
        get() = true
}
