package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.chatMesColorTag
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spotanimMapPrivate
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal sealed interface StationInsert {
    data object Occupied : StationInsert

    data object NotCarrying : StationInsert

    data class Inserted(val potion: ItemServerType) : StationInsert
}

internal sealed interface StationFinish {
    data object NothingStored : StationFinish

    data object Blocked : StationFinish

    data class NoSpace(val finishedName: String) : StationFinish

    data class Finished(val potion: ItemServerType) : StationFinish
}

internal data class StoredPotion(val slot: Int, val obj: InvObj, val type: ItemServerType)

internal val StationSpec.activeId: Int
    get() = kind.ordinal + 1

internal fun Player.storedPotion(spec: StationSpec): StoredPotion? {
    val station = invMap[spec.inv] ?: return null
    val slot = station.objs.indexOfFirst { it != null }
    if (slot < 0) {
        return null
    }
    val obj = station[slot] ?: return null
    val type = ServerCacheManager.getItem(obj.id) ?: return null
    return StoredPotion(slot, obj, type)
}

internal fun Player.insertStationPotion(spec: StationSpec, slot: Int? = null): StationInsert {
    val station = invMap.getOrPut(spec.inv)
    if (station.objs.any { it != null }) {
        return StationInsert.Occupied
    }
    val from = slot ?: inv.objs.indexOfFirst { it != null && isUnfinishedPotion(it.id) }
    val obj = inv[from] ?: return StationInsert.NotCarrying
    val type = ServerCacheManager.getItem(obj.id) ?: return StationInsert.NotCarrying
    val index = MixologyPotions.indexOfUnfinished(type) ?: return StationInsert.NotCarrying
    val result =
        invTransaction(inv, station) {
            val source = select(inv)
            val target = select(station)
            delete(source, obj.id, 1, slot = from)
            add(target, obj.id, 1, vars = obj.vars)
        }
    if (!result.success) {
        return StationInsert.NotCarrying
    }
    setMixologyVar(spec.potionVarbit, index)
    setMixologyVar(spec.progressVarbit, 0)
    spec.hitVarbit?.let { setMixologyVar(it, 0) }
    return StationInsert.Inserted(type)
}

internal fun Player.finishStationPotion(spec: StationSpec): StationFinish {
    val stored = storedPotion(spec)
    if (stored == null) {
        clearStationVars(spec)
        return StationFinish.NothingStored
    }
    val finished =
        MixologyPotions.finishedObj(stored.obj, stored.type, spec.modifier)
            ?: return StationFinish.NothingStored
    if (!inv.hasFreeSpace()) {
        val name = ServerCacheManager.getItem(finished.id)?.name ?: stored.type.name
        return StationFinish.NoSpace(name)
    }
    val station = invMap.getOrPut(spec.inv)
    val result =
        invTransaction(inv, station) {
            val source = select(station)
            val target = select(inv)
            delete(source, stored.obj.id, 1, slot = stored.slot)
            add(target, finished.id, 1, vars = finished.vars)
        }
    if (!result.success) {
        return StationFinish.Blocked
    }
    clearStationVars(spec)
    return StationFinish.Finished(stored.type)
}

private fun Player.clearStationVars(spec: StationSpec) {
    setMixologyVar(spec.potionVarbit, 0)
    setMixologyVar(spec.progressVarbit, 0)
    spec.hitVarbit?.let { setMixologyVar(it, 0) }
}

private fun isUnfinishedPotion(id: Int): Boolean = MixologyPotions.rows().any {
    it.unfinished.id == id
}

private fun Player.stationState(spec: StationSpec): StationState =
    StationState(
        progress = mixologyVar(spec.progressVarbit),
        hits = stationHits,
        cueProgress = stationCueProgress,
        window = stationWindow,
        retryIn = stationRetryIn,
        retried = stationRetried,
    )

private fun Player.writeStationState(spec: StationSpec, state: StationState) {
    setMixologyVar(spec.progressVarbit, state.progress)
    stationHits = state.hits
    stationCueProgress = state.cueProgress
    stationWindow = state.window
    stationRetryIn = state.retryIn
    stationRetried = state.retried
    if (state.hits > 0) {
        spec.hitVarbit?.let { setMixologyVar(it, 1) }
    }
}

internal fun stationOfActive(active: Int): StationSpec? =
    MixologyStations.ALL.firstOrNull { it.activeId == active }

@Singleton
class StationBars
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val npcList: NpcList,
    private val mapClock: MapClock,
) {
    private val headbar = HEADBAR.asRSCM(RSCMType.HEADBAR)
    private val barType = BAR_NPC.asRSCM(RSCMType.NPC)

    fun spawn(player: Player, coords: CoordGrid, startFill: Int, endFill: Int, endTime: Int) {
        remove(player)
        val npc = Npc(BAR_NPC, coords)
        npc.respawns = false
        npcRepo.add(npc, LIFETIME_TICKS)
        npc.spawnOwner = player.uid
        npc.spawnOwnerLastNearCycle = mapClock.cycle
        show(npc, player, startFill, endFill, endTime)
    }

    fun update(player: Player, startFill: Int, endFill: Int, endTime: Int) {
        val npc = find(player) ?: return
        show(npc, player, startFill, endFill, endTime)
    }

    fun remove(player: Player) {
        val npc = find(player) ?: return
        npc.spawnOwner = PlayerUid.NULL
        npcRepo.del(npc, Int.MAX_VALUE)
    }

    private fun show(npc: Npc, player: Player, startFill: Int, endFill: Int, endTime: Int) {
        val time = endTime.coerceIn(0, MAX_BAR_TIME)
        npc.showHeadbar(
            Headbar.fromPlayerSource(headbar, null, startFill, endFill, 0, time, player.slotId)
        )
    }

    private fun find(player: Player): Npc? =
        npcList.firstOrNull { it.isSlotAssigned && it.spawnOwner == player.uid && it.id == barType }

    private companion object {
        const val BAR_NPC = "npc.mm_lab_table_bar"
        const val HEADBAR = "headbar.charge_50"
        const val LIFETIME_TICKS = 120
        const val MAX_BAR_TIME = 1275
    }
}

class StationScript
@Inject
constructor(
    private val locs: LabLocs,
    private val bars: StationBars,
    private val random: GameRandom,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (spec in MixologyStations.ALL) {
            onOpLoc1(spec.loc) { operate(spec, null) }
            onOpLoc3(spec.loc) { inspect(spec) }
            for (row in MixologyPotions.rows()) {
                onOpLocU(spec.loc, row.unfinished) { operate(spec, it.invSlot) }
            }
        }
        onPlayerSoftTimer(MixologyTimers.STATION) { tick(player) }
        onPlayerLogout { stopStationWork(player, bars) }
    }

    private suspend fun ProtectedAccess.operate(spec: StationSpec, slot: Int?) {
        if (!requireMachineAccess()) {
            return
        }
        if (player.stationActive == spec.activeId) {
            player.stationClicked = true
            locs.animate(player, spec.locCoords, spec.locSeq)
            return
        }
        arriveDelay()
        stopStationWork(player, bars)
        if (player.storedPotion(spec) != null) {
            resume(spec)
            return
        }
        when (val result = player.insertStationPotion(spec, slot)) {
            StationInsert.NotCarrying ->
                mes("You're not carrying anything that can be ${spec.participle}.")
            StationInsert.Occupied -> resume(spec)
            is StationInsert.Inserted -> {
                mes("You start ${spec.gerund} the ${potionName(player, result.potion)}...", ChatType.Spam)
                begin(spec, fresh = true)
            }
        }
    }

    private fun ProtectedAccess.resume(spec: StationSpec) {
        if (player.mixologyVar(spec.progressVarbit) >= total(player)) {
            collect(player, spec)
            return
        }
        begin(spec, fresh = false)
    }

    private fun ProtectedAccess.begin(spec: StationSpec, fresh: Boolean) {
        val kind = spec.kind
        val cueRoll =
            if (kind == StationKind.Agitator) {
                StationFormulas.AGITATOR_CUE_MIN +
                    random.of(
                        StationFormulas.agitatorCueMax(total(player)) -
                            StationFormulas.AGITATOR_CUE_MIN + 1
                    )
            } else {
                0
            }
        val started = StationFormulas.start(kind, cueRoll)
        val state =
            if (fresh) {
                started.state
            } else {
                val spent = spec.hitVarbit?.let { player.mixologyVar(it) } == 1
                started.state.copy(
                    progress = player.mixologyVar(spec.progressVarbit),
                    hits = if (spent) kind.maxHits else 0,
                    cueProgress = if (spent) 0 else started.state.cueProgress,
                    retried = spent,
                )
            }
        player.writeStationState(spec, state)
        if (fresh && started.xp > 0) {
            TrainingXpSource.note(player, "herblore:mixology")
            player.statAdvance("stat.herblore", started.xp.toDouble())
        }
        player.stationActive = spec.activeId
        player.stationClicked = false
        player.refineOrigin = player.coords
        softTimer(MixologyTimers.STATION, 1, afterInteractions = true)
        anim(spec.playerSeq)
        locs.animate(player, spec.locCoords, spec.locSeq)
        sendBar(player, spec, state.progress, total(player), respawn = true)
    }

    private fun sendBar(
        player: Player,
        spec: StationSpec,
        progress: Int,
        total: Int,
        respawn: Boolean,
    ) {
        val fill = StationFormulas.fill(progress, total)
        val time = StationFormulas.barTime(progress, total)
        val retort = spec.kind == StationKind.Retort
        val endFill = if (retort) fill else StationFormulas.BAR_SPAN
        if (respawn) {
            bars.spawn(player, spec.barCoords, fill, endFill, time)
        } else {
            bars.update(player, fill, endFill, time)
        }
    }

    private fun tick(player: Player) {
        val spec = stationOfActive(player.stationActive)
        if (spec == null) {
            stopStationWork(player, bars)
            return
        }
        if (player.coords != player.refineOrigin || player.isBusy2) {
            stopStationWork(player, bars)
            return
        }
        val total = total(player)
        val progress = player.mixologyVar(spec.progressVarbit)
        if (progress >= total) {
            collect(player, spec)
            return
        }
        val clicked = player.stationClicked
        player.stationClicked = false
        val step = StationFormulas.tick(spec.kind, player.stationState(spec), total, clicked)
        player.writeStationState(spec, step.state)
        if (step.xp > 0) {
            TrainingXpSource.note(player, "herblore:mixology")
            player.statAdvance("stat.herblore", step.xp.toDouble())
        }
        if (step.cue) {
            cue(player, spec)
        }
        if (step.finished) {
            collect(player, spec)
            return
        }
        val jumped = step.outcome == StationOutcome.Hit || step.outcome == StationOutcome.Miss
        if (spec.kind == StationKind.Retort) {
            sendBar(player, spec, step.state.progress, total, respawn = false)
        } else if (jumped) {
            sendBar(player, spec, step.state.progress, total, respawn = true)
        }
        if (step.outcome != StationOutcome.Plain) {
            locs.animate(player, spec.locCoords, spec.workingSeq)
        }
        player.anim(spec.playerSeq)
    }

    private fun cue(player: Player, spec: StationSpec) {
        val delay = if (spec.kind == StationKind.Alembic) ALEMBIC_CUE_DELAY else 0
        player.soundSynth(CUE_SYNTH, delay = delay)
        val vfx = spec.vfx ?: return
        player.spotanimMapPrivate(vfx.asRSCM(RSCMType.SPOTANIM), spec.barCoords, 0, delay)
    }

    private fun collect(player: Player, spec: StationSpec) {
        when (val result = player.finishStationPotion(spec)) {
            StationFinish.Blocked -> return
            StationFinish.NothingStored -> stopStationWork(player, bars)
            is StationFinish.NoSpace -> {
                stopStationWork(player, bars)
                player.mes(
                    "You don't have enough inventory space to collect the finished " +
                        "${result.finishedName}."
                )
            }
            is StationFinish.Finished -> {
                stopStationWork(player, bars)
                player.mes("You finish ${spec.gerund} the ${potionName(player, result.potion)}.")
                player.soundSynth(FINISH_SYNTH)
                locs.animate(player, spec.locCoords, spec.workingSeq)
                player.resetAnim()
            }
        }
    }

    private fun ProtectedAccess.inspect(spec: StationSpec) {
        val noun = spec.kind.name.lowercase()
        val stored = player.storedPotion(spec)
        if (stored == null) {
            mes("The $noun is empty.")
        } else {
            mes("The $noun contains ${potionName(player, stored.type)}.")
        }
    }

    private fun potionName(player: Player, type: ItemServerType): String {
        val colour =
            player.chatMesColorTag(
                MixologyPastes.POTION_COLOUR_OPAQUE,
                MixologyPastes.POTION_COLOUR_TRANSPARENT,
            )
        return "$colour${type.name}</col>"
    }

    private fun total(player: Player): Int = StationFormulas.total(player.stat("stat.herblore"))

    private companion object {
        const val CUE_SYNTH = "synth.found_gem"
        const val FINISH_SYNTH = "synth.pick2"
        const val ALEMBIC_CUE_DELAY = 30
    }
}
