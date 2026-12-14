package org.rsmod.content.minigames.mixology

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.output.locAnimSpecific
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onArea
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal object MixologyTimers {
    const val LAB = "timer.mm_lab"
    const val STATION = "timer.mm_station"
    const val REFINER = "timer.mm_refiner"
    const val DIGWEED = "timer.mm_digweed"
}

internal fun isMachineAllowed(player: Player): Boolean = player.metSupervisor

internal suspend fun ProtectedAccess.requireMachineAccess(): Boolean {
    if (isMachineAllowed(player)) {
        return true
    }
    startDialogue {
        chatNpcSpecific("Supervisor Lalo", LALO_CHAT_NPC, angry, NO_PERMISSION)
    }
    return false
}

internal fun stopStationWork(player: Player, bars: StationBars) {
    bars.remove(player)
    player.clearSoftTimer(MixologyTimers.STATION)
    player.stationActive = 0
    player.stationClicked = false
    player.stationHits = 0
    player.stationCueProgress = 0
    player.stationWindow = 0
    player.stationRetryIn = 0
    player.stationRetried = false
}

internal object DigweedThreshold {
    private const val LOW_LEVEL = 72
    private const val HIGH_LEVEL = 100
    private const val LOW_MIN = 9
    private const val LOW_MAX = 12
    private const val HIGH_MIN = 4
    private const val HIGH_MAX = 9

    fun bounds(level: Int): IntRange {
        val span = HIGH_LEVEL - LOW_LEVEL
        val progress = (level - LOW_LEVEL).coerceIn(0, span)
        val min = LOW_MIN + (HIGH_MIN - LOW_MIN) * progress / span
        val max = LOW_MAX + (HIGH_MAX - LOW_MAX) * progress / span
        return min..max
    }

    fun roll(level: Int, random: (bound: Int) -> Int): Int {
        val bounds = bounds(level)
        return bounds.first + random(bounds.last - bounds.first + 1)
    }
}

@Singleton
class LabLocs @Inject constructor(private val locRepo: LocRepository) {
    private val resolved = HashMap<CoordGrid, BoundLocInfo>()

    fun centrepiece(coords: CoordGrid): BoundLocInfo? {
        resolved[coords]?.let {
            return it
        }
        val info = locRepo.findExact(coords, LocShape.CentrepieceStraight) ?: return null
        val type = ServerCacheManager.getObject(info.id) ?: return null
        return BoundLocInfo(info, type).also { resolved[coords] = it }
    }

    fun animate(player: Player, coords: CoordGrid, seq: String) {
        animate(player, coords, seq.asRSCM(RSCMType.SEQ))
    }

    fun animate(player: Player, coords: CoordGrid, seq: Int) {
        val loc = centrepiece(coords) ?: return
        player.locAnimSpecific(loc, seq)
    }
}

class MixologyLab
@Inject
constructor(
    private val eventBus: EventBus,
    private val random: GameRandom,
    private val locs: LabLocs,
    private val bars: StationBars,
) : PluginScript() {
    private lateinit var idleAnims: List<Pair<CoordGrid, Int>>

    override fun ScriptContext.startup() {
        idleAnims =
            MixologyStations.ALL.map { it.locCoords to it.idleSeq.asRSCM(RSCMType.SEQ) }

        onPlayerLogin { resetOnLogin(player) }
        onArea(AREA) { enterLab(player) }
        onAreaExit(AREA) { leaveLab(player) }
        onPlayerSoftTimer(MixologyTimers.LAB) { idleTick(player) }
    }

    private fun resetOnLogin(player: Player) {
        for (patch in MixologyHerbPatches.ALL) {
            player.setMixologyVar(patch.readyVarbit, 0)
        }
        for (slot in MixologyPotions.MIXER_SLOT_VARBITS) {
            player.setMixologyVar(slot, 0)
        }
        player.vesselReady = 0
        for (station in MixologyStations.ALL) {
            station.hitVarbit?.let { player.setMixologyVar(it, 0) }
            player.setMixologyVar(station.potionVarbit, storedPotionIndex(player, station))
        }
    }

    private fun storedPotionIndex(player: Player, station: StationSpec): Int {
        val stored = player.invMap[station.inv]?.objs?.firstNotNullOfOrNull { it } ?: return 0
        val type = ServerCacheManager.getItem(stored.id) ?: return 0
        return MixologyPotions.indexOfUnfinished(type) ?: 0
    }

    private fun enterLab(player: Player) {
        player.ifOpenOverlay("interface.mm_overlay", HUD_TARGET, eventBus)
        val level = player.stat("stat.herblore")
        if (MixologyPotions.ORDER_TYPE_VARBITS.all { player.mixologyVar(it) == 0 }) {
            drawOrders(player, level)
        }
        if (player.digweedThreshold == 0) {
            player.digweedThreshold = DigweedThreshold.roll(level, random::of)
        }
        for ((slot, varbit) in MixologyPotions.MIXER_SLOT_VARBITS.withIndex()) {
            if (player.mixologyVar(varbit) == 0) {
                locs.animate(player, MixologyPotions.MIXER_COORDS[slot], MIXER_CLEAR_IDLE)
            }
        }
        player.softTimer(MixologyTimers.LAB, 1)
    }

    private fun drawOrders(player: Player, level: Int) {
        val orders = OrderFormulas.drawAll(MixologyPotions.candidates(), level, random::of)
        for ((slot, order) in orders.withIndex()) {
            player.setMixologyVar(MixologyPotions.ORDER_TYPE_VARBITS[slot], order.type)
            player.setMixologyVar(MixologyPotions.ORDER_MODIFIER_VARBITS[slot], order.modifier)
        }
    }

    private fun leaveLab(player: Player) {
        player.ifCloseOverlay("interface.mm_overlay", eventBus)
        player.clearSoftTimer(MixologyTimers.LAB)
        stopStationWork(player, bars)
        player.clearDigweedState()
        val digweed = player.inv.count(DIGWEED_OBJ)
        if (digweed > 0) {
            player.invDel(player.inv, DIGWEED_OBJ, digweed)
            player.mes(DIGWEED_WITHERS)
        }
    }

    private fun idleTick(player: Player) {
        if (player.stationActive != 0) {
            return
        }
        for ((coords, seq) in idleAnims) {
            val loc = locs.centrepiece(coords) ?: continue
            player.locAnimSpecific(loc, seq)
        }
    }

    private companion object {
        const val AREA = "area.mm_lab"
        const val HUD_TARGET = "component.toplevel_osrs_stretch:overlay_hud"
        const val MIXER_CLEAR_IDLE = "seq.machinery_alchemy01_mixer_clear_idle01"
        const val DIGWEED_WITHERS = "Your digweed withers away as you leave the lab."
    }
}

private const val LALO_CHAT_NPC = "npc.mm_lab_supervisor_1op"
private const val NO_PERMISSION = "Hey! I haven't given you permission to do that!"
