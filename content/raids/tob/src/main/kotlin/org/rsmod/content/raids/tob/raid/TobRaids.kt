package org.rsmod.content.raids.tob.raid

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.IdentityHashMap
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.repeatTick
import org.rsmod.api.config.constants
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSpec
import org.rsmod.api.instances.RegionLocal
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.midiJingle
import org.rsmod.api.player.midiSong
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.baseHitpointsLvl
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.stat.statRestore
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.content.raids.party.RaidParty
import org.rsmod.content.raids.tob.party.TobLobby
import org.rsmod.content.raids.tob.party.TobParties
import org.rsmod.content.raids.tob.party.TobPartySettings
import org.rsmod.content.raids.tob.reward.TobRewards
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.inv.isType
import org.rsmod.map.CoordGrid

private var Player.specEnergy by intVarp("varp.sa_energy")
private var Player.completions by intVarp("varp.total_completed_theatreofblood")

/** Every raid in progress and what they share (tsps `RaidState.TheatreOfBlood.js` `Raid`). */
@Singleton
class TobRaids
@Inject
constructor(
    val deps: BossDeps,
    val objRepo: ObjRepository,
    val manager: InstanceManager,
    private val parties: TobParties,
    private val lobby: TobLobby,
    private val encounters: TobEncounters,
    private val eventBus: EventBus,
    private val rewards: TobRewards,
    private val retrieval: TobRetrieval,
) {
    private val bySession = HashMap<InstanceId, TobRaid>()
    private val byPlayer = IdentityHashMap<Player, TobRaid>()

    fun of(player: Player): TobRaid? = byPlayer[player]?.takeIf { !it.over }

    fun of(npc: Npc): TobRaid? = manager.instanceForNpc(npc)?.let { bySession[it] }

    fun of(party: RaidParty<TobPartySettings>): TobRaid? =
        bySession.values.firstOrNull { it.party === party && !it.over }

    fun completions(player: Player): Int = player.completions

    fun fightOf(npc: Npc): TobFight? = of(npc)?.fight?.takeIf { f -> f.npcs.any { it === npc } }

    /** A real-map Theatre tile in [raid]'s copy (the copy is not rotated). */
    fun resolve(raid: TobRaid, static: CoordGrid): CoordGrid {
        val base = manager.regionOf(raid.session)?.southWest ?: return static
        return CoordGrid(base.x + static.x - BASE_X, base.z + static.z - BASE_Z, static.level)
    }

    /** The real-map tile an instance tile copies. */
    fun toStatic(raid: TobRaid, coords: CoordGrid): CoordGrid {
        val base = manager.regionOf(raid.session)?.southWest ?: return coords
        return CoordGrid(BASE_X + coords.x - base.x, BASE_Z + coords.z - base.z, coords.level)
    }

    /** The leader opens the Theatre: one instance over all of it, the Maiden's room built. */
    fun begin(leader: Player, party: RaidParty<TobPartySettings>): InstanceManager.Result {
        val result = manager.create(leader, KEY, spec(), InstanceAccess.Private, deps.mapClock.cycle)
        if (result !is InstanceManager.Result.Created) return result
        for (applicant in parties.lock(party)) {
            applicant.mes("The party to which you were applying has started its raid.")
            lobby.refreshDetails(applicant)
        }
        val raid = TobRaid(party, result.session, party.settings.mode, party.size)
        bySession[result.session.id] = raid
        buildRoom(raid, TobRoom.Maiden)
        tickLoop(raid)
        return result
    }

    fun buildRoom(raid: TobRaid, room: TobRoom): TobFight {
        raid.fight?.destroy()
        val fight = encounters.create(raid, room, this)
        raid.fight = fight
        fight.build()
        return fight
    }

    /** Into the raid's instance; the leader is already in it from [begin]. */
    fun join(player: Player, raid: TobRaid): String? {
        if (raid.over) return "Your party's raid has ended."
        if (manager.sessionForPlayer(player)?.id == raid.session.id) return null
        val joined = manager.join(player, raid.session, deps.mapClock.cycle, forceAccess = true)
        return (joined as? InstanceManager.Result.Failed)?.reason
    }

    /** Inside the Theatre's doors (tsps `enter`): the fade, then the party's current room. */
    fun entered(player: Player, raid: TobRaid) {
        if (raid.room != TobRoom.Vault) rewards.lose(player)
        raid.add(player)
        byPlayer[player] = raid
        openHud(player, raid)
        player.soundSynth(ENTER_SOUND)
        player.mes("You enter the Theatre of Blood ${raid.mode.tag}...")
        fade(player, 0, "The Theatre awaits...")
        val fight = raid.fight ?: return
        deps.worldQueues.add(ENTER_DELAY) { arrive(player, raid, fight) }
    }

    /** Puts a player at a room's entrance, faded in with its name. */
    fun arrive(player: Player, raid: TobRaid, fight: TobFight) {
        if (raid.over || raid.players.none { it === player } || fight.destroyed) return
        val member = raid.member(player)
        PathingEntityCommon.telejump(player, deps.collision, resolve(raid, fight.room.entrance))
        manager.finalizeEntry(player, raid.session, deps.mapClock.cycle)
        member.room = fight.room
        member.inFight = false
        fade(player, FADE_IN, fight.room.title)
        openHud(player, raid)
        deps.worldQueues.add(1) {
            if (raid.member(player).room == fight.room) player.midiSong(fight.room.music)
        }
        fight.onArrive(player)
    }

    /** A room's passage: on to the next room once this one is won. */
    fun advance(player: Player) {
        val raid = of(player) ?: return
        val fight = raid.fight ?: return
        if (raid.member(player).room != fight.room) {
            follow(player, raid)
            return
        }
        val next = fight.room.next ?: return
        if (!fight.isCompleted) {
            player.mes("You can't proceed until the challenge is complete.")
            return
        }
        val built = buildRoom(raid, next)
        for (other in raid.players) {
            if (other === player) continue
            other.mes(
                "${player.displayName} has advanced to Wave ${built.room.wave}. Join them..."
            )
        }
        follow(player, raid)
    }

    fun follow(player: Player, raid: TobRaid) {
        val fight = raid.fight ?: return
        fadeRed(player, "")
        deps.worldQueues.add(ENTER_DELAY) { arrive(player, raid, fight) }
    }

    private fun tickLoop(raid: TobRaid) {
        if (raid.ticking) return
        raid.ticking = true
        deps.repeatTick(
            ticks = Int.MAX_VALUE,
            onTick = {
                if (raid.over || manager.sessionForId(raid.session.id) == null) {
                    false
                } else {
                    raid.fight?.takeIf { !it.destroyed && (it.isStarted || it.ticksIdle) }?.tick()
                    refreshHealthBars(raid)
                    refreshStatuses(raid)
                    true
                }
            },
            onStop = {
                raid.ticking = false
                if (!raid.over) dispose(raid)
            },
        )
    }

    fun spawnNpc(raid: TobRaid, type: String, tile: CoordGrid): Npc? {
        val npcType = ServerCacheManager.getNpc(type.asRSCM(RSCMType.NPC)) ?: return null
        val npc = Npc(npcType, tile)
        deps.npcRepo.add(npc, Int.MAX_VALUE)
        npc.respawns = false
        npc.ignoreCombatInteractions = true
        manager.attachNpc(raid.session.id, npc)
        return npc
    }

    fun removeNpc(npc: Npc) {
        if (npc.isSlotAssigned) deps.npcRepo.del(npc, Int.MAX_VALUE)
    }

    // ---------------------------------------------------------------- HUD

    fun openHud(player: Player, raid: TobRaid) {
        if (!player.ui.containsOverlay(HUD_INTERFACE)) {
            player.ifOpenOverlay(HUD_INTERFACE, HUD_TARGET, eventBus)
        }
        lobby.markInRaid(player)
        VarPlayerIntMapSetter.set(player, PARTY_SLOT, raid.party.members.indexOfFirst { it === player } + 1)
        val names = List(TobParties.MAX_MEMBERS) { raid.party.members.getOrNull(it)?.displayName.orEmpty() }
        player.runClientScript(HUD_NAMES.asRSCM(RSCMType.CLIENTSCRIPT), *names.toTypedArray())
        raid.member(player).hud.clear()
        refreshStatuses(raid)
        refreshHealthBars(raid)
    }

    fun closeHud(player: Player) {
        VarPlayerIntMapSetter.set(player, BAR_KIND, 0)
        VarPlayerIntMapSetter.set(player, PARTY_SLOT, 0)
        for (slot in SLOT_VARBITS) VarPlayerIntMapSetter.set(player, slot, 0)
        if (player.pendingLogout || player.loggingOut) return
        player.ifCloseOverlay(HUD_INTERFACE, eventBus)
    }

    private fun statusOf(raid: TobRaid, player: Player): Int {
        val member = raid.memberOrNull(player) ?: return STATUS_ELSEWHERE
        if (raid.room == null || member.room != raid.room) return STATUS_ELSEWHERE
        if (member.jailed || player.hitpoints <= 0) return STATUS_DEAD
        val max = player.baseHitpointsLvl.coerceIn(1, MAX_LEVEL)
        val current = player.hitpoints.coerceAtMost(MAX_LEVEL)
        return 1 + Math.round(HEALTH_STEPS * current.toDouble() / max).toInt()
    }

    private fun refreshStatuses(raid: TobRaid) {
        val statuses = List(TobParties.MAX_MEMBERS) { slot ->
            raid.party.members.getOrNull(slot)?.let { statusOf(raid, it) } ?: 0
        }
        for (viewer in raid.players) {
            val hud = raid.member(viewer).hud
            for (slot in statuses.indices) {
                val value = if (raid.party.members.getOrNull(slot) === viewer) 1 else statuses[slot]
                if (hud[slot] == value) continue
                hud[slot] = value
                VarPlayerIntMapSetter.set(viewer, SLOT_VARBITS[slot], value)
            }
        }
    }

    /** As captured, the bar's maximum is always 1000 and its value the boss's health in thousandths. */
    fun refreshHealthBars(raid: TobRaid) {
        val fight = raid.fight
        val bar = if (fight != null && fight.isStarted) fight.healthBar() else null
        val shown =
            if (bar != null && bar.current > 0) {
                val value = Math.round(BAR_SCALE.toDouble() * bar.current / maxOf(1, bar.maximum))
                Triple(bar.kind, maxOf(1, value.toInt()), BAR_SCALE)
            } else {
                Triple(0, 0, 0)
            }
        val key = (shown.first shl 20) or (shown.second shl 10) or (shown.third and 0x3ff)
        for (player in raid.players) {
            val member = raid.member(player)
            val value = if (member.room == fight?.room) key else 0
            if (member.hud[BAR_KEY] == value) continue
            member.hud[BAR_KEY] = value
            VarPlayerIntMapSetter.set(player, BAR_KIND, if (value == 0) 0 else shown.first)
            if (value == 0) continue
            VarPlayerIntMapSetter.set(player, BAR_VALUE, shown.second)
            VarPlayerIntMapSetter.set(player, BAR_MAX, shown.third)
        }
    }

    fun fade(player: Player, transparency: Int, text: String) {
        player.runClientScript(FADE.asRSCM(RSCMType.CLIENTSCRIPT), transparency, 0, text)
    }

    fun fadeRed(player: Player, text: String) {
        player.runClientScript(FADE_RED.asRSCM(RSCMType.CLIENTSCRIPT), text)
    }

    // ---------------------------------------------------------------- rooms won

    /** Everyone restored, the jailed freed, the times reported (captured). */
    fun completed(fight: TobFight) {
        val raid = fight.raid
        val ticks = deps.mapClock.cycle - (fight.startCycle.takeIf { it > 0 } ?: deps.mapClock.cycle)
        raid.totalTicks += ticks
        val duration = "Duration: <col=ff0000>${formatTicks(ticks)}</col>"
        val wave = "Wave '${fight.room.title}' ${raid.mode.tag} complete!<br>$duration"
        val last = fight.room.next == TobRoom.Vault
        val overall = deps.mapClock.cycle - raid.startCycle
        for (player in raid.players.toList()) {
            player.midiJingle(COMPLETE_JINGLE)
            if (last) {
                player.mes(wave)
                player.mes(
                    "Theatre of Blood total completion time: <col=ff0000>${formatTicks(overall)}</col>"
                )
            } else {
                player.mes("$wave Total: <col=ff0000>${formatTicks(raid.totalTicks)}</col>")
            }
            restore(player)
            if (raid.member(player).jailed) release(player, raid, fight)
        }
        if (fight.room.chest != null) {
            grantSupplyPoints(raid, fight.room)
            fight.openSupplyChest()
            for (player in fight.roomPlayers()) {
                player.mes(
                    "The Vampyres are impressed by your prowess. <col=ff0000>Check the chest</col> " +
                        "to see how many points they've granted you."
                )
            }
        }
        if (last) for (player in raid.players) player.completions++
    }

    fun restore(player: Player) {
        player.statRestore("stat.hitpoints")
        player.statRestore("stat.prayer")
        player.specEnergy = constants.sa_max_energy
        player.runEnergy = constants.run_max_energy
        player.mes("You feel refreshed as your health is replenished.")
    }

    /** Each player's points for the chest after [room]; nothing but the onion for dying twice. */
    private fun grantSupplyPoints(raid: TobRaid, room: TobRoom) {
        val rooms = SUPPLY_ROOMS[room] ?: listOf(room)
        for (player in raid.players) {
            val member = raid.member(player)
            member.staminaBought = false
            member.onion = rooms.all { member.stats(it).deaths > 0 }
            if (member.onion) continue
            val band = SUPPLY_BANDS[supplyGrade(raid, player, rooms)]
            member.supplyPoints += deps.random.of(band.first, band.last)
            VarPlayerIntMapSetter.set(player, POINTS, member.supplyPoints)
        }
    }

    /**
     * tsps estimate: the share of the pair of rooms' damage the player dealt against an even split
     * (1.25 or more is the top band, 0.75 or less the bottom), a band lower per death.
     */
    private fun supplyGrade(raid: TobRaid, player: Player, rooms: List<TobRoom>): Int {
        val member = raid.member(player)
        val mine = rooms.sumOf { member.stats(it).damage }
        val all = raid.players.sumOf { other -> rooms.sumOf { raid.member(other).stats(it).damage } }
        val share = if (all <= 0) 1.0 else mine.toDouble() * raid.players.size / all
        val grade =
            when {
                share >= TOP_SHARE -> 2
                share <= BOTTOM_SHARE -> 0
                else -> 1
            }
        val deaths = rooms.sumOf { member.stats(it).deaths }
        return (grade - deaths).coerceAtLeast(0)
    }

    // ---------------------------------------------------------------- barriers

    /** Through a barrier: into the fight (the leader starts it), or back out once it is won. */
    fun enteringSide(player: Player, barrier: CoordGrid, angle: Int): Boolean =
        when (angle and 3) {
            ANGLE_NORTH -> player.coords.z > barrier.z
            ANGLE_EAST -> player.coords.x > barrier.x
            ANGLE_SOUTH -> player.coords.z < barrier.z
            else -> player.coords.x < barrier.x
        }

    fun enterFight(player: Player, fight: TobFight, barrier: CoordGrid, angle: Int) {
        val member = fight.raid.member(player)
        member.stats(fight.room).fought = true
        fight.start()
        member.beforeBarrier = player.coords
        member.inFight = true
        cross(player, barrier, angle)
        refreshHealthBars(fight.raid)
    }

    fun cross(player: Player, barrier: CoordGrid, angle: Int) {
        val at = player.coords
        val across =
            if (angle and 1 == 0) {
                CoordGrid(at.x, barrier.z + if (at.z > barrier.z) -1 else 1, at.level)
            } else {
                CoordGrid(barrier.x + if (at.x > barrier.x) -1 else 1, at.z, at.level)
            }
        player.clearInteraction()
        PathingEntityCommon.telejump(player, deps.collision, across)
    }

    // ---------------------------------------------------------------- deaths

    /**
     * Where a death in the Theatre leaves a player (tsps `onPlayerDied`): mid-fight, the room's
     * jail until the wave is won; anywhere else, back at their room's entrance. A Normal Mode death
     * is unsafe, so it loses whatever an earlier wipe left unclaimed in the retrieval chest.
     */
    fun died(player: Player, deathTile: CoordGrid): CoordGrid? {
        val raid = of(player) ?: return null
        if (!raid.isEntry) TobRetrieval.discard(player)
        val member = raid.member(player)
        val fight = raid.fight
        val room = member.room ?: fight?.room ?: TobRoom.Maiden
        if (fight == null || member.room != fight.room || !fight.isStarted || !member.inFight) {
            return resolve(raid, room.entrance)
        }
        member.deaths++
        member.stats(fight.room).deaths++
        member.deathTile = deathTile
        fight.onMemberDied(player)
        val count = "Death count: <col=ff0000>${member.deaths}</col>."
        player.mes("You have died. $count")
        for (other in raid.players) {
            if (other !== player) other.mes("<col=ff0000>${player.displayName}</col> has died. $count")
        }
        fade(player, FADE_IN, "If your party survives the wave, you will respawn.")
        member.jailed = true
        member.inFight = false
        return resolve(raid, fight.nextJail() ?: fight.room.entrance)
    }

    /** After the move: the jailed stay put, and the wave may now be lost. */
    fun afterDeath(player: Player) {
        val raid = of(player) ?: return
        if (raid.member(player).jailed) player.frozen = true
        checkWipe(raid)
    }

    /** Out of the jail, back where they crossed into the fight (Verzik: where they fell). */
    fun release(player: Player, raid: TobRaid, fight: TobFight) {
        val member = raid.member(player)
        if (!member.jailed) return
        member.jailed = false
        player.frozen = false
        player.clearInteraction()
        val back =
            if (fight.room == TobRoom.Verzik) member.deathTile else member.beforeBarrier
        PathingEntityCommon.telejump(
            player,
            deps.collision,
            back ?: resolve(raid, fight.room.entrance),
        )
    }

    private fun fightMembers(raid: TobRaid): List<Player> {
        val fight = raid.fight ?: return emptyList()
        return raid.players.filter {
            val member = raid.member(it)
            member.jailed || (member.room == fight.room && member.inFight)
        }
    }

    /** The raid fails once every member in the fight is jailed (three ticks on, as tsps). */
    fun checkWipe(raid: TobRaid) {
        if (raid.over || raid.failed) return
        val inFight = fightMembers(raid)
        if (inFight.isEmpty() || inFight.any { !raid.member(it).jailed }) return
        deps.worldQueues.add(WIPE_DELAY) {
            val waiting = fightMembers(raid)
            val wiped = waiting.isNotEmpty() && waiting.all { raid.member(it).jailed }
            if (raid.over || raid.failed || !wiped) return@add
            if (raid.isEntry) retryRoom(raid) else fail(raid)
        }
    }

    /** Wiki: Entry Mode has unlimited attempts; the room starts over with everyone restored. */
    private fun retryRoom(raid: TobRaid) {
        val room = raid.room ?: return
        val rebuilt = buildRoom(raid, room)
        for (player in raid.players) {
            val member = raid.member(player)
            if (member.room != room) continue
            if (member.jailed) {
                member.jailed = false
                player.frozen = false
            }
            restore(player)
            giveRetryBandages(player)
            arrive(player, raid, rebuilt)
            player.mes("You may retry this challenge. Entry Mode has unlimited attempts.")
        }
    }

    /** Wiki: an Entry Mode wipe hands each raider three more bandages, as many as fit. */
    private fun giveRetryBandages(player: Player) {
        val room = minOf(RETRY_BANDAGES, player.inv.count { it == null })
        if (room > 0) player.invAdd(player.inv, BANDAGES, room)
    }

    /** Wiki: a wipe outside Entry Mode costs everyone their unprotected items, kept to reclaim. */
    private fun fail(raid: TobRaid) {
        if (raid.over || raid.failed) return
        raid.failed = true
        for (player in raid.players.toList()) {
            val member = raid.member(player)
            if (!raid.isEntry && member.jailed) retrieval.store(player, member.protectItem)
            leave(player, "Your party has failed.", heal = true)
        }
    }

    // ---------------------------------------------------------------- leaving

    /** Out of the Theatre to Ver Sinhaza: resigning, an escape crystal, a wipe, the end. */
    fun leave(player: Player, text: String, heal: Boolean = false) {
        val raid = of(player) ?: return
        fadeRed(player, text)
        deps.worldQueues.add(ENTER_DELAY) {
            remove(player, raid)
            manager.leave(player, raid.session, deps.mapClock.cycle)
            PathingEntityCommon.telejump(player, deps.collision, TobRoom.OUTSIDE)
            fade(player, FADE_OUT, text)
            if (heal) restore(player)
        }
    }

    /** Takes a player out of the raid and its party (logging out does the same). */
    fun remove(player: Player, raid: TobRaid) {
        val member = raid.memberOrNull(player)
        if (member?.jailed == true) player.frozen = false
        val dawnbringer = player.inv.count(DAWNBRINGER)
        if (dawnbringer > 0) player.invDel(player.inv, DAWNBRINGER, dawnbringer)
        if (player.righthand?.isType(DAWNBRINGER) == true) {
            player.invDel(player.worn, DAWNBRINGER, 1, slot = Wearpos.RightHand.slot)
            player.rebuildAppearance()
        }
        byPlayer.remove(player)
        raid.remove(player)
        closeHud(player)
        parties.leave(player)
        lobby.markNotInParty(player)
        for (other in raid.players) openHud(other, raid)
        if (raid.players.isEmpty()) dispose(raid) else checkWipe(raid)
    }

    fun logout(player: Player) {
        val raid = of(player) ?: return
        val member = raid.member(player)
        if (raid.fight?.isStarted == true && member.inFight && !member.jailed) member.deaths++
        remove(player, raid)
    }

    private fun dispose(raid: TobRaid) {
        if (raid.over) return
        raid.over = true
        raid.fight?.destroy()
        raid.fight = null
        bySession.remove(raid.session.id)
        byPlayer.values.removeIf { it === raid }
        lobby.disband(raid.party)
    }

    private fun spec(): InstanceSpec =
        InstanceSpec(
            fee = 0,
            maxPlayers = TobParties.MAX_MEMBERS,
            reclaimTicks = 0,
            graceTicks = 0,
            destroyWhenEmpty = true,
            area = InstanceArea.template(TEMPLATE, regionLocal(TobRoom.Maiden.entrance), TobRoom.OUTSIDE),
            settingsRowId = 0,
        )

    private fun regionLocal(coord: CoordGrid): RegionLocal =
        RegionLocal(
            level = coord.level,
            regionZoneX = coord.mx,
            regionZoneZ = coord.mz,
            localX = coord.lx,
            localZ = coord.lz,
        )

    companion object {
        const val KEY = "theatre_of_blood"
        const val HUD_INTERFACE = "interface.tob_hud"
        const val HUD_TARGET = "component.toplevel_osrs_stretch:overlay_atmosphere"
        private const val HUD_NAMES = "clientscript.[clientscript,tob_hud_statusnames]"
        private const val FADE = "clientscript.[clientscript,tob_hud_fade]"
        private const val FADE_RED = "clientscript.[clientscript,tob_hud_portal]"
        private const val ENTER_SOUND = "synth.down_stone_stairs"
        private const val COMPLETE_JINGLE = "jingle.tob_boss_killed_jingle"
        private const val DAWNBRINGER = "obj.verzik_special_weapon"
        private const val BANDAGES = "obj.tob_bandages"
        private const val RETRY_BANDAGES = 3

        private const val PARTY_SLOT = "varbit.tob_client_partyslot"
        private const val BAR_KIND = "varbit.tob_client_waveprogress_type"
        private const val BAR_VALUE = "varbit.tob_client_waveprogress_val"
        private const val BAR_MAX = "varbit.tob_client_waveprogress_max"
        private const val POINTS = "varbit.tob_midwaychest_points"
        private const val BASE_X = TobRoom.ZONE_X * 8
        private const val BASE_Z = TobRoom.ZONE_Z * 8
        private val SLOT_VARBITS =
            listOf(
                "varbit.tob_client_p0",
                "varbit.tob_client_p1",
                "varbit.tob_client_p2",
                "varbit.tob_client_p3",
                "varbit.tob_client_p4",
            )

        private const val ENTER_DELAY = 1
        private const val WIPE_DELAY = 3
        private const val FADE_IN = 255
        private const val FADE_OUT = 200
        private const val STATUS_DEAD = 30
        private const val STATUS_ELSEWHERE = 31
        private const val HEALTH_STEPS = 26
        private const val MAX_LEVEL = 99
        private const val BAR_SCALE = 1000
        private const val BAR_KEY = -1
        private const val TOP_SHARE = 1.25
        private const val BOTTOM_SHARE = 0.75
        private const val ANGLE_NORTH = 0
        private const val ANGLE_EAST = 1
        private const val ANGLE_SOUTH = 2

        /** Wiki: a chest's points come from these bands, low to high. */
        private val SUPPLY_BANDS = listOf(6..9, 8..11, 10..13)
        private val SUPPLY_ROOMS =
            mapOf(
                TobRoom.Bloat to listOf(TobRoom.Maiden, TobRoom.Bloat),
                TobRoom.Sotetseg to listOf(TobRoom.Nylocas, TobRoom.Sotetseg),
            )

        private val TEMPLATE by lazy {
            RegionTemplate.createLarge {
                copyAllLevels(TobRoom.ZONE_X, TobRoom.ZONE_Z) {
                    zoneWidth = TobRoom.ZONE_LENGTH
                    zoneLength = TobRoom.ZONE_LENGTH
                }
            }
        }

        fun formatTicks(ticks: Int): String {
            val centis = maxOf(0, ticks * 60)
            val minutes = centis / 6000
            val seconds = (centis / 100) % 60
            val hundredths = centis % 100
            return "$minutes:${seconds.toString().padStart(2, '0')}." +
                hundredths.toString().padStart(2, '0')
        }
    }
}
