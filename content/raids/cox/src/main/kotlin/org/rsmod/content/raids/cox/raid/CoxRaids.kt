package org.rsmod.content.raids.cox.raid

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.interf.IfSubType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.IdentityHashMap
import kotlin.random.Random
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.repeatTick
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSpec
import org.rsmod.api.instances.RegionLocal
import org.rsmod.api.invtx.invDel
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.stat.statRestoreAll
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.ui.ifOpenSub
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.content.raids.cox.layout.CoxLayouts
import org.rsmod.content.raids.cox.layout.CoxMap
import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.layout.CoxRoomType
import org.rsmod.content.raids.cox.party.CoxParties
import org.rsmod.content.raids.cox.party.CoxPartySettings
import org.rsmod.content.raids.cox.raid.CoxStorage.coxPrivateStore
import org.rsmod.content.raids.party.RaidParty
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.map.CoordGrid

/** Every raid in progress (tsps `RaidState.ChambersOfXeric.js` and `Raid.ChambersOfXeric.js`). */
@Singleton
class CoxRaids
@Inject
constructor(
    val deps: BossDeps,
    val objRepo: ObjRepository,
    val manager: InstanceManager,
    private val parties: CoxParties,
    private val eventBus: EventBus,
    private val aiPlayerInteractions: AiPlayerInteractions,
) {
    private val raids = mutableListOf<CoxRaid>()
    private val byPlayer = IdentityHashMap<Player, CoxRaid>()

    /** Raiders who logged out mid-raid, by username, to put back in at login. */
    private val rejoining = HashMap<String, CoxRaid>()
    private val roomFactories = HashMap<CoxRoomType, (CoxRaid, CoxMapRoom, CoxRaids) -> CoxRoom>()
    private var olmFactory: ((CoxRaid, CoxRaids) -> CoxRoom)? = null
    private val completeHooks = mutableListOf<(CoxRaid) -> Unit>()
    private val leaveHooks = mutableListOf<(CoxRaid, Player, Boolean) -> Unit>()
    val raidItemIds: Set<Int> by lazy {
        CoxRaidItems.ALL.mapNotNull { runCatching { it.asRSCM(RSCMType.OBJ) }.getOrNull() }.toSet()
    }

    fun registerRoom(type: CoxRoomType, factory: (CoxRaid, CoxMapRoom, CoxRaids) -> CoxRoom) {
        roomFactories[type] = factory
    }

    fun registerOlm(factory: (CoxRaid, CoxRaids) -> CoxRoom) {
        olmFactory = factory
    }

    fun onComplete(hook: (CoxRaid) -> Unit) {
        completeHooks += hook
    }

    /** Runs as a raider leaves, logs out or is put out, before their raid state is cleared. */
    fun onLeave(hook: (raid: CoxRaid, player: Player, logout: Boolean) -> Unit) {
        leaveHooks += hook
    }

    fun of(player: Player): CoxRaid? = byPlayer[player]?.takeIf { !it.destroyed }

    fun of(npc: Npc): CoxRaid? {
        val id = manager.instanceForNpc(npc) ?: return null
        return raids.firstOrNull { it.session.id == id && !it.destroyed }
    }

    fun of(party: RaidParty<CoxPartySettings>): CoxRaid? =
        raids.firstOrNull { it.party === party && !it.destroyed }

    fun roomOfNpc(npc: Npc): CoxRoom? {
        val raid = of(npc) ?: return null
        return raid.rooms.firstOrNull { room -> room.npcs.any { it === npc } }
            ?: raid.olmRoom?.takeIf { room -> room.npcs.any { it === npc } }
    }

    fun world(raid: CoxRaid, local: CoordGrid): CoordGrid {
        val base = manager.regionOf(raid.session)?.southWest ?: return local
        return CoordGrid(base.x + local.x, base.z + local.z, local.level)
    }

    fun local(raid: CoxRaid, world: CoordGrid): CoordGrid? {
        val base = manager.regionOf(raid.session)?.southWest ?: return null
        val x = world.x - base.x
        val z = world.z - base.z
        if (x !in 0 until CoxMap.INSTANCE_TILES || z !in 0 until CoxMap.INSTANCE_TILES) return null
        return CoordGrid(x, z, world.level)
    }

    fun inside(player: Player): CoxRaid? {
        val raid = of(player) ?: return null
        return raid.takeIf { local(it, player.coords) != null }
    }

    fun roomAt(raid: CoxRaid, world: CoordGrid): CoxRoom? {
        val local = local(raid, world) ?: return null
        if (raid.map.inOlmChamber(local)) return raid.olmRoom
        val record = raid.map.roomAt(local) ?: return null
        return raid.rooms.getOrNull(record.index)
    }

    fun roomOf(raid: CoxRaid, player: Player): CoxRoom? = roomAt(raid, player.coords)

    // ---------------------------------------------------------------- building and entering

    /**
     * A raider at the entrance: the first in builds the party's raid (it takes a moment); the rest
     * join it until the leader begins.
     */
    fun enter(player: Player, party: RaidParty<CoxPartySettings>): String? {
        val store = player.coxPrivateStore
        CoxStorage.clearRaidItems(store, raidItemIds)
        if (store.occupiedSpace() > 0) {
            return "You must retrieve all your items from the private storage before you can " +
                "re-enter the Chambers of Xeric."
        }
        val existing = of(party)
        if (existing != null) {
            if (existing.stage != CoxStage.Waiting) return "The raid has already been started."
            if (existing.players.size >= CoxParties.MAX_RAIDERS) return "The raid is full!"
            invite(party, player)
            admit(player, existing)
            return null
        }
        val raid = build(player, party) ?: return "No instance space available, try again shortly."
        player.mes("Please wait a few moments as your raid is being constructed...")
        invite(party, player)
        deps.worldQueues.add(BUILD_DELAY) { admit(player, raid) }
        return null
    }

    private fun invite(party: RaidParty<CoxPartySettings>, inviter: Player) {
        for (member in party.members) {
            if (of(member) != null) continue
            val text =
                if (member === inviter) "Inviting party..."
                else "${inviter.displayName} has invited you to their raid party..."
            member.mes(text, ChatType.FriendsChatNotification)
        }
    }

    private fun build(owner: Player, party: RaidParty<CoxPartySettings>): CoxRaid? {
        val settings = party.settings
        val random = Random(deps.random.of(0, Int.MAX_VALUE - 1))
        val layout = CoxLayouts.forPool(settings.pool, settings.challenge, random)
        val map = CoxMap(layout, random)
        val result =
            manager.create(owner, KEY, spec(map), InstanceAccess.Private, deps.mapClock.cycle)
        val session = (result as? InstanceManager.Result.Created)?.session ?: return null
        val raid = CoxRaid(party, session, map, settings.pool, settings.challenge)
        raid.rooms =
            map.rooms.map { record ->
                val factory = roomFactories[record.type]
                when {
                    factory != null -> factory(raid, record, this)
                    record.type == CoxRoomType.RaidStart -> CoxEntranceRoom(raid, record, this)
                    else -> CoxRoom(raid, record, this)
                }
            }
        raid.olmRoom = olmFactory?.invoke(raid, this)
        raids += raid
        tickLoop(raid)
        return raid
    }

    fun admit(player: Player, raid: CoxRaid) {
        if (raid.destroyed || !player.isSlotAssigned || raid.has(player)) return
        if (manager.sessionForPlayer(player)?.id != raid.session.id) {
            val joined =
                manager.join(player, raid.session, deps.mapClock.cycle, forceAccess = true)
            if (joined is InstanceManager.Result.Failed) {
                player.mes(joined.reason)
                return
            }
        }
        raid.players += player
        byPlayer[player] = raid
        player.soundSynth(ENTER_SOUND)
        VarPlayerIntMapSetter.set(player, REWARD_LIGHT, 0)
        fadeMove(player) {
            PathingEntityCommon.telejump(player, deps.collision, world(raid, raid.respawn))
            manager.finalizeEntry(player, raid.session, deps.mapClock.cycle)
            showHud(player, raid)
        }
        refreshTabs(raid)
    }

    // ---------------------------------------------------------------- starting and progress

    fun start(raid: CoxRaid) {
        if (raid.stage != CoxStage.Waiting || raid.destroyed) return
        raid.stage = CoxStage.Started
        raid.startCycle = deps.mapClock.cycle
        for (player in raid.players) raid.original += player.username
        raid.scaling = scalingInputs(raid)
        for (room in raid.rooms + listOfNotNull(raid.olmRoom)) {
            room.load()
            room.pointsCap = room.combatPoints()
        }
        parties.lock(raid.party)
        raid.party.settings.advertised = false
        val layout =
            if (raid.challenge) "Challenge Mode (Full)" else LAYOUT_NAMES[raid.pool.ordinal]
        for (player in raid.players) {
            player.mes("The raid has begun!", ChatType.FriendsChatNotification)
            player.mes("Map Layout: $layout.")
        }
        refreshTabs(raid)
    }

    /** Wiki: the monsters scale to the party's highest combat and hitpoints levels. */
    private fun scalingInputs(raid: CoxRaid): CoxScalingInputs {
        val raiders = raid.players
        val mining = raiders.sumOf { it.statBase(MINING) }
        return CoxScalingInputs(
            size = raid.scale,
            maxCombat = raiders.maxOfOrNull { it.combatLevel } ?: 3,
            maxHitpoints = raiders.maxOfOrNull { it.statBase(HITPOINTS) } ?: 10,
            averageMining = if (raiders.isEmpty()) 1 else mining / raiders.size,
            challenge = raid.challenge,
        )
    }

    fun scale(
        raid: CoxRaid,
        npc: Npc,
        kind: CoxMonsterKind,
        magicDefensive: Boolean,
        form: String? = null,
        keepHitpoints: Boolean = false,
    ) {
        val inputs = raid.scaling ?: scalingInputs(raid)
        val type = form?.let { ServerCacheManager.getNpc(it.asRSCM(RSCMType.NPC)) } ?: npc.type
        val base =
            CoxBaseLevels(type.hitpoints, type.attack, type.strength, type.defence, type.ranged, type.magic)
        val scaled = CoxScaling.scale(base, kind, magicDefensive, inputs)
        if (!keepHitpoints) {
            npc.baseHitpointsLvl = scaled.hitpoints
            npc.hitpoints = scaled.hitpoints
        }
        npc.baseAttackLvl = scaled.attack
        npc.attackLvl = scaled.attack
        npc.baseStrengthLvl = scaled.strength
        npc.strengthLvl = scaled.strength
        npc.baseDefenceLvl = scaled.defence
        npc.defenceLvl = scaled.defence
        npc.baseRangedLvl = scaled.ranged
        npc.rangedLvl = scaled.ranged
        npc.baseMagicLvl = scaled.magic
        npc.magicLvl = scaled.magic
    }

    /** The hitpoints a monster of [type] would have in [raid], for points before it is spawned. */
    fun scaledHitpoints(raid: CoxRaid, type: String, kind: CoxMonsterKind): Int {
        val inputs = raid.scaling ?: scalingInputs(raid)
        val npc = ServerCacheManager.getNpc(type.asRSCM(RSCMType.NPC)) ?: return 0
        val base = CoxBaseLevels(npc.hitpoints, npc.attack, npc.strength, npc.defence, npc.ranged, npc.magic)
        return CoxScaling.scale(base, kind, false, inputs).hitpoints
    }

    fun complete(raid: CoxRaid) {
        if (raid.completed || raid.destroyed) return
        raid.duration = raid.ticksSinceStart(deps.mapClock.cycle)
        raid.completed = true
        for (player in raid.players) {
            VarPlayerIntMapSetter.set(player, TIMER, raid.duration)
            VarPlayerIntMapSetter.set(player, STAGE, STAGE_COMPLETE)
        }
        for (hook in completeHooks) hook(raid)
    }

    private fun tickLoop(raid: CoxRaid) {
        if (raid.ticking) return
        raid.ticking = true
        deps.repeatTick(
            ticks = Int.MAX_VALUE,
            onTick = {
                if (raid.destroyed || manager.sessionForId(raid.session.id) == null) {
                    false
                } else {
                    tick(raid)
                    true
                }
            },
            onStop = {
                raid.ticking = false
                if (!raid.destroyed) destroy(raid, null)
            },
        )
    }

    private fun tick(raid: CoxRaid) {
        raid.ticks++
        for (player in raid.players.toList()) trackRoom(raid, player)
        if (raid.stage != CoxStage.Waiting) {
            for (room in raid.rooms + listOfNotNull(raid.olmRoom)) {
                room.checkDeaths()
                room.tick()
            }
        }
        if (raid.ticks % TIMER_REFRESH == 0) {
            val ticks = raid.ticksSinceStart(deps.mapClock.cycle)
            for (player in raid.players) VarPlayerIntMapSetter.set(player, TIMER, ticks)
        }
    }

    private fun trackRoom(raid: CoxRaid, player: Player) {
        val local = local(raid, player.coords) ?: return
        val room = roomAt(raid, player.coords)
        val previous = raid.roomOf[player]
        if (room === previous && raid.roomOf.containsKey(player)) return
        raid.roomOf[player] = room
        room?.enter(player)
        if (raid.stage == CoxStage.Waiting) return
        when {
            raid.map.inOlmChamber(local) -> reachStage(raid, CoxStage.Olm, raid.map.olmEntrance)
            local.level == UPPER_LEVEL_DONE -> reachStage(raid, CoxStage.UpperDone, floorStart(raid, 2))
            local.level == MIDDLE_LEVEL_DONE -> reachStage(raid, CoxStage.MiddleDone, floorStart(raid, 1))
        }
    }

    private fun floorStart(raid: CoxRaid, level: Int): CoordGrid? {
        val start =
            raid.map.rooms.firstOrNull { it.level == level && it.type == CoxRoomType.FloorStartUpstairs }
                ?: return null
        return raid.map.rooms.getOrNull(start.index - 1)?.bound
    }

    /** rsprox captures: "Upper level complete! Duration: m:ss"; the respawn moves on. */
    private fun reachStage(raid: CoxRaid, stage: CoxStage, respawn: CoordGrid?) {
        if (raid.stage.ordinal >= stage.ordinal) return
        raid.stage = stage
        if (respawn != null) raid.respawn = respawn
        val prefix =
            when (stage) {
                CoxStage.UpperDone -> "Upper"
                CoxStage.Olm -> "Lower"
                else -> "Middle"
            }
        val ticks = raid.ticksSinceStart(deps.mapClock.cycle)
        for (player in raid.players) {
            player.mes(
                "<col=ff289d>$prefix level complete! Duration: </col><col=ff0000>${formatTicks(ticks)}</col>",
                ChatType.FriendsChatNotification,
            )
        }
        refreshTabs(raid)
    }

    // ---------------------------------------------------------------- points

    /** Wiki: 5 points per hitpoint of damage, within what the room still has to give. */
    fun addCombatPoints(player: Player, npc: Npc, damage: Int) {
        roomOfNpc(npc)?.hitBy(npc, player)
        val raid = of(player) ?: return
        val room = raid.rooms.firstOrNull { r -> r.npcs.any { it === npc } }
            ?: raid.olmRoom?.takeIf { r -> r.npcs.any { it === npc } }
            ?: return
        if (!room.givesPoints(npc)) return
        val given = minOf(damage * POINTS_PER_DAMAGE, room.pointsCap)
        if (given <= 0) return
        room.pointsCap -= given
        addPoints(raid, player, given)
    }

    fun addPoints(raid: CoxRaid, player: Player, amount: Int) {
        if (!raid.addPoints(player, amount)) return
        for (raider in raid.players) refreshPoints(raid, raider)
    }

    fun refreshPoints(raid: CoxRaid, player: Player) {
        VarPlayerIntMapSetter.set(player, TOTAL_POINTS, minOf(raid.totalPoints, MAX_POINTS))
        VarPlayerIntMapSetter.set(player, PERSONAL_POINTS, raid.pointsOf(player))
    }

    // ---------------------------------------------------------------- the party tab and overlay

    fun showHud(player: Player, raid: CoxRaid) {
        if (!player.ui.containsOverlay(OVERLAY)) player.ifOpenOverlay(OVERLAY, OVERLAY_TARGET, eventBus)
        VarPlayerIntMapSetter.set(player, SIDE_TAB_SELECTED, 0)
        player.ifOpenSub(SIDEPANEL, SIDE_CONTENTS, IfSubType.Overlay, eventBus)
        player.ifSetEvents(SIDEPANEL_START, 0..0, IfEvent.Op1)
        VarPlayerIntMapSetter.set(player, IN_DUNGEON, 1)
        refreshPoints(raid, player)
        refreshTab(raid, player)
    }

    fun hideHud(player: Player) {
        VarPlayerIntMapSetter.set(player, IN_DUNGEON, 0)
        VarPlayerIntMapSetter.set(player, STAGE, 0)
        VarPlayerIntMapSetter.set(player, RAID_STATE, 0)
        if (player.pendingLogout || player.loggingOut) return
        player.ifCloseOverlay(OVERLAY, eventBus)
        player.ifOpenSub(CHAT_CHANNEL_PANEL, SIDE_CONTENTS, IfSubType.Overlay, eventBus)
    }

    fun refreshTabs(raid: CoxRaid) {
        for (player in raid.players) refreshTab(raid, player)
    }

    fun refreshTab(raid: CoxRaid, player: Player) {
        val started = raid.stage != CoxStage.Waiting
        val listed = if (started) raid.players.toList() else raid.party.members.filter { of(it) === raid }
        VarPlayerIntMapSetter.set(player, TAB_LEADER, if (raid.party.isLeader(player)) 1 else 0)
        VarPlayerIntMapSetter.set(player, TAB_PLAYERS, raid.players.size)
        VarPlayerIntMapSetter.set(player, SCALED_SIZE, raid.scale)
        VarPlayerIntMapSetter.set(player, HIGHEST_COMBAT, raid.players.maxOfOrNull { it.combatLevel } ?: 1)
        VarPlayerIntMapSetter.set(player, LAYOUT_POOL, raid.pool.ordinal)
        VarPlayerIntMapSetter.set(player, STAGE, if (raid.completed) STAGE_COMPLETE else raid.stage.value)
        VarPlayerIntMapSetter.set(player, TIMER, raid.ticksSinceStart(deps.mapClock.cycle))
        player.runClientScript(TAB_SIZE.asRSCM(RSCMType.CLIENTSCRIPT), listed.size)
        val addLine = TAB_MEMBER.asRSCM(RSCMType.CLIENTSCRIPT)
        for ((index, member) in listed.withIndex()) {
            val colour = if (!started || raid.has(member)) "ffffff" else "969696"
            val total = TOTAL_SKILLS.sumOf { member.statBase(it) }
            player.runClientScript(
                addLine,
                index,
                "<col=$colour>${member.displayName}</col>|${member.combatLevel}|$total",
            )
        }
        player.runClientScript(TAB_KICKABLE.asRSCM(RSCMType.CLIENTSCRIPT), 0)
    }

    /** rsprox captures (tsps): the raid's fade, and the move made under it a tick later. */
    /**
     * rsprox captures (tsps): a raid portal opens its overlay, moves the raider two ticks later as
     * it closes, and the points overlay comes back a tick after.
     */
    fun portalTravel(player: Player, raid: CoxRaid, tile: CoordGrid) {
        player.ifOpenOverlay(PORTAL_OVERLAY, OVERLAY_TARGET, eventBus)
        player.runClientScript(
            PORTAL_OPEN.asRSCM(RSCMType.CLIENTSCRIPT),
            PORTAL_BACKGROUND.asRSCM(RSCMType.COMPONENT),
            PORTAL_FOREGROUND.asRSCM(RSCMType.COMPONENT),
            PORTAL_MODEL,
            PORTAL_COLOUR,
            -1,
            -1,
        )
        player.soundSynth(PORTAL_SOUND)
        deps.worldQueues.add(PORTAL_MOVE_AFTER) {
            if (!player.isSlotAssigned) return@add
            player.runClientScript(
                PORTAL_CLOSE.asRSCM(RSCMType.CLIENTSCRIPT),
                PORTAL_BACKGROUND.asRSCM(RSCMType.COMPONENT),
                PORTAL_FOREGROUND.asRSCM(RSCMType.COMPONENT),
                -1,
                -1,
            )
            if (of(player) !== raid || player.hitpoints <= 0) return@add
            PathingEntityCommon.telejump(player, deps.collision, tile)
            deps.worldQueues.add(1) {
                if (!player.isSlotAssigned || of(player) !== raid) return@add
                player.ifOpenOverlay(OVERLAY, OVERLAY_TARGET, eventBus)
                refreshPoints(raid, player)
            }
        }
    }

    fun fadeMove(player: Player, action: () -> Unit) {
        if (!player.ui.containsOverlay(OVERLAY)) player.ifOpenOverlay(OVERLAY, OVERLAY_TARGET, eventBus)
        player.runClientScript(FADE_OUT.asRSCM(RSCMType.CLIENTSCRIPT))
        deps.worldQueues.add(1) {
            if (!player.isSlotAssigned) return@add
            action()
            player.runClientScript(FADE.asRSCM(RSCMType.CLIENTSCRIPT), 0, 255, 0, 0, 15)
            player.runClientScript(FADE_IN.asRSCM(RSCMType.CLIENTSCRIPT))
        }
    }

    // ---------------------------------------------------------------- deaths

    /** Wiki: a safe death; points are lost and raid-only items drop where the raider fell. */
    fun died(player: Player, deathTile: CoordGrid): CoordGrid? {
        val raid = of(player) ?: return null
        raid.deathPenalty(player)
        dropRaidItems(player, deathTile)
        for (raider in raid.players) refreshPoints(raid, raider)
        return world(raid, raid.respawn)
    }

    fun dropRaidItems(player: Player, at: CoordGrid) {
        for (slot in player.inv.indices) {
            val obj = player.inv[slot] ?: continue
            if (obj.id !in raidItemIds) continue
            val count = obj.count
            val symbol = RSCM.getReverseMapping(RSCMType.OBJ, obj.id)
            if (player.invDel(player.inv, obj.id, count, slot = slot).failure) continue
            objRepo.add(symbol, at, DROP_DURATION, receiver = player, count = count)
        }
    }

    fun removeRaidItems(player: Player): Boolean {
        var removed = false
        for (inv in listOf(player.inv, player.worn)) {
            for (slot in inv.indices) {
                val obj = inv[slot] ?: continue
                if (obj.id !in raidItemIds) continue
                player.invDel(inv, obj.id, obj.count, slot = slot)
                removed = true
            }
        }
        return removed
    }

    // ---------------------------------------------------------------- leaving

    /** Out through the steps (or the raid ended): back to Mount Quidamortem. */
    fun leave(player: Player) {
        val raid = of(player) ?: return
        removePlayer(raid, player, logout = false)
        fadeMove(player) {
            manager.leave(player, raid.session, deps.mapClock.cycle)
            PathingEntityCommon.telejump(player, deps.collision, OUTSIDE)
            player.soundSynth(LEAVE_SOUND)
        }
        afterSomeoneLeft(raid, player)
    }

    fun logout(player: Player) {
        val raid = of(player) ?: return
        if (raid.stage != CoxStage.Waiting && player.username in raid.original) {
            rejoining[player.username] = raid
        }
        removePlayer(raid, player, logout = true)
        afterSomeoneLeft(raid, player)
    }

    /** At login: back into a raid still going, else out with the raid's items taken. */
    fun login(player: Player) {
        val raid = rejoining.remove(player.username)?.takeIf { !it.destroyed }
        if (raid != null) {
            admit(player, raid)
            return
        }
        if (!removeRaidItems(player)) return
        player.statRestoreAll(ALL_STATS)
        PathingEntityCommon.telejump(player, deps.collision, OUTSIDE)
        player.mes("Your party could not be re-found.", ChatType.FriendsChatNotification)
    }

    private fun removePlayer(raid: CoxRaid, player: Player, logout: Boolean) {
        for (hook in leaveHooks) hook(raid, player, logout)
        raid.players.removeAll { it === player }
        raid.roomOf.remove(player)
        byPlayer.remove(player)
        dropRaidItems(player, player.coords)
        if (!logout) {
            player.statRestoreAll(ALL_STATS)
        }
        hideHud(player)
    }

    /** tsps: the raid ends once no one who could lead it is left inside. */
    private fun afterSomeoneLeft(raid: CoxRaid, player: Player) {
        refreshTabs(raid)
        if (raid.players.isEmpty()) destroy(raid, null)
        else if (raid.players.none { raid.party.isMember(it) }) destroy(raid, null)
        if (raid.party.isMember(player) && raid.stage == CoxStage.Waiting) return
    }

    fun destroy(raid: CoxRaid, message: String?) {
        if (raid.destroyed) return
        raid.destroyed = true
        rejoining.values.removeAll { it === raid }
        for (room in raid.rooms + listOfNotNull(raid.olmRoom)) room.cleanup()
        for (player in raid.players.toList()) {
            if (message != null) player.mes(message)
            removePlayer(raid, player, logout = false)
            fadeMove(player) {
                manager.leave(player, raid.session, deps.mapClock.cycle)
                PathingEntityCommon.telejump(player, deps.collision, OUTSIDE)
            }
        }
        raids.remove(raid)
        deps.worldQueues.add(BUILD_DELAY) {
            if (manager.sessionForId(raid.session.id) != null) manager.end(raid.session)
        }
    }

    // ---------------------------------------------------------------- npcs

    fun fighting(npc: Npc): Boolean = npc.mode == NpcMode.OpPlayer2 || npc.mode == NpcMode.ApPlayer2

    fun engage(npc: Npc, target: Player) {
        npc.opPlayer2(target, aiPlayerInteractions)
    }

    fun spawnNpc(raid: CoxRaid, type: String, tile: CoordGrid): Npc? {
        val npcType = ServerCacheManager.getNpc(type.asRSCM(RSCMType.NPC)) ?: return null
        val npc = Npc(npcType, tile)
        deps.npcRepo.add(npc, Int.MAX_VALUE)
        npc.respawns = false
        manager.attachNpc(raid.session.id, npc)
        return npc
    }

    fun removeNpc(npc: Npc) {
        if (npc.isSlotAssigned) deps.npcRepo.del(npc, Int.MAX_VALUE)
    }

    private fun spec(map: CoxMap): InstanceSpec {
        val start = map.staticTile(map.rooms.first(), map.startTile())
        return InstanceSpec(
            fee = 0,
            maxPlayers = CoxParties.MAX_RAIDERS,
            reclaimTicks = 0,
            graceTicks = 0,
            destroyWhenEmpty = false,
            area =
                InstanceArea.template(
                    map.template,
                    RegionLocal(start.level, start.mx, start.mz, start.lx, start.lz),
                    OUTSIDE,
                ),
            settingsRowId = 0,
        )
    }

    companion object {
        const val KEY = "chambers_of_xeric"
        const val POINTS_PER_DAMAGE = 5
        const val MAX_POINTS = 131071
        val OUTSIDE = CoordGrid(1246, 3558, 0)
        val LAYOUT_NAMES = listOf("Small", "Large", "Full")

        private const val BUILD_DELAY = 3
        private const val TIMER_REFRESH = 7
        private const val STAGE_COMPLETE = 5
        private const val UPPER_LEVEL_DONE = 2
        private const val MIDDLE_LEVEL_DONE = 1
        private const val DROP_DURATION = 200

        const val OVERLAY = "interface.raids_overlay"
        const val OVERLAY_TARGET = "component.toplevel_osrs_stretch:overlay_atmosphere"
        const val SIDEPANEL = "interface.raids_sidepanel"
        const val SIDEPANEL_START = "component.raids_sidepanel:start"
        const val SIDEPANEL_REFRESH = "component.raids_sidepanel:refresh"
        private const val SIDE_CONTENTS = "component.side_channels:contents"
        private const val CHAT_CHANNEL_PANEL = "interface.chatchannel_current"
        private const val SIDE_TAB_SELECTED = "varbit.side_channels_tab_selected"

        private const val ENTER_SOUND = "synth.down_stone_stairs"
        private const val LEAVE_SOUND = "synth.up_stone_stairs"
        private const val FADE_OUT = "clientscript.[clientscript,raids_fadeout]"
        private const val FADE_IN = "clientscript.[clientscript,raids_fadein]"
        private const val FADE = "clientscript.[clientscript,fade_overlay]"
        private const val TAB_SIZE = "clientscript.[clientscript,raids_sidepanel_initlines]"
        private const val TAB_MEMBER = "clientscript.[clientscript,raids_sidepanel_addline]"
        private const val TAB_KICKABLE = "clientscript.[clientscript,script1553]"

        private const val RAID_STATE = "varp.raids_temp_transmit2"
        private const val PERSONAL_POINTS = "varp.raids_playerscore"
        private const val TOTAL_POINTS = "varbit.raids_client_partyscore"
        private const val TAB_LEADER = "varbit.raids_client_isleader"
        private const val TAB_PLAYERS = "varbit.raids_client_partysize"
        private const val SCALED_SIZE = "varbit.raids_client_partysize_scaled"
        private const val HIGHEST_COMBAT = "varbit.raids_client_highestcombat"
        private const val LAYOUT_POOL = "varbit.raids_map_pool_selected"
        private const val STAGE = "varbit.raids_client_progress"
        private const val TIMER = "varbit.raids_timer"
        private const val IN_DUNGEON = "varbit.raids_client_indungeon"
        private const val REWARD_LIGHT = "varbit.raids_client_rewardindicator"

        private const val MINING = "stat.mining"
        private const val HITPOINTS = "stat.hitpoints"
        val TOTAL_SKILLS =
            listOf(
                "stat.attack",
                "stat.strength",
                "stat.ranged",
                "stat.magic",
                "stat.defence",
                "stat.hitpoints",
                "stat.prayer",
                "stat.agility",
                "stat.herblore",
                "stat.thieving",
                "stat.crafting",
                "stat.runecrafting",
                "stat.mining",
                "stat.smithing",
                "stat.fishing",
                "stat.cooking",
                "stat.firemaking",
                "stat.woodcutting",
                "stat.fletching",
                "stat.slayer",
                "stat.farming",
                "stat.construction",
                "stat.hunter",
            )
        private val ALL_STATS = TOTAL_SKILLS
        const val PORTAL_OVERLAY = "interface.overlay_portal"
        const val PORTAL_BACKGROUND = "component.overlay_portal:background"
        const val PORTAL_FOREGROUND = "component.overlay_portal:foreground"
        const val PORTAL_OPEN = "clientscript.[clientscript,overlay_portal]"
        const val PORTAL_CLOSE = "clientscript.[clientscript,overlay_portal_remove]"
        const val PORTAL_MODEL = 39504
        const val PORTAL_COLOUR = 4128927
        const val PORTAL_SOUND = "synth.tob_transition_card"
        const val PORTAL_MOVE_AFTER = 2

        fun formatTicks(ticks: Int): String {
            val seconds = ticks * 6 / 10
            return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
        }
    }
}
