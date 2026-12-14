package org.rsmod.content.minigames.tempoross.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.player.output.clearMapFlag
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.stat.strengthLvl
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal data class ShantayGateCrossing(
    val edge: CoordGrid,
    val dest: CoordGrid,
    val enteringDesert: Boolean,
)

private data class PendingShantayCrossing(
    val gate: CoordGrid,
    val width: Int,
    val length: Int,
)

private val PENDING_SHANTAY_CROSSING = AttributeKey<PendingShantayCrossing>(temp = true)

private const val WARNING_BIT_START = 28
private const val WARNING_MASK = 0x7
private const val WARNING_COUNT_MAX = 6
private const val WARNING_OFF = 7
private const val WARNING_SHIFTED_MASK = WARNING_MASK shl WARNING_BIT_START
private const val DESERT_ROBES_TASK_BIT = 4

private fun warningVarp() = checkNotNull(ServerCacheManager.getVarp(1045))

private fun desertEliteDiaryVarbit() =
    checkNotNull(
        ServerCacheManager.getVarbit("varbit.desert_diary_elite_complete".asRSCM(RSCMType.VARBIT)),
    )

private fun desertAchievementDiaryVarp() =
    checkNotNull(
        ServerCacheManager.getVarp("varp.desert_achievement_diary".asRSCM(RSCMType.VARP)),
    )

private fun Player.hasDesertEliteDiary(): Boolean =
    vars[desertEliteDiaryVarbit()] == 1

internal fun markDesertRobesTask(current: Int): Int =
    current or (1 shl DESERT_ROBES_TASK_BIT)

private fun Player.markDesertRobesTask() {
    val varp = desertAchievementDiaryVarp()
    val marked = markDesertRobesTask(vars[varp])
    if (marked != vars[varp]) {
        VarPlayerIntMapSetter.set(this, varp, marked)
    }
}

private fun Player.wearingDesertRobes(): Boolean =
    worn.count("obj.desert_shirt") > 0 &&
        worn.count("obj.desert_robe") > 0 &&
        worn.count("obj.desert_boots") > 0

private fun Player.shantayWarningCount(): Int =
    (vars[warningVarp()] ushr WARNING_BIT_START) and WARNING_MASK

private fun Player.setShantayWarningCount(count: Int) {
    val varp = warningVarp()
    val packed = packShantayWarning(vars[varp], count)
    VarPlayerIntMapSetter.set(this, varp, packed)
}

internal fun packShantayWarning(current: Int, count: Int): Int =
    (current and WARNING_SHIFTED_MASK.inv()) or
        (count.coerceIn(0, WARNING_MASK) shl WARNING_BIT_START)

internal fun nextShantayWarningState(current: Int): Int? =
    when {
        current >= WARNING_OFF -> WARNING_COUNT_MAX
        current >= WARNING_COUNT_MAX -> WARNING_OFF
        else -> null
    }

internal fun shantayGateCrossing(
    player: CoordGrid,
    gate: CoordGrid,
    width: Int,
    length: Int,
): ShantayGateCrossing {
    val x0 = gate.x
    val z0 = gate.z
    val x1 = x0 + width - 1
    val z1 = z0 + length - 1
    val longX = width >= length
    val enteringDesert = if (longX) player.z <= z1 else player.x <= x1
    return if (longX) {
        val x = gateLane(player.x, x0, x1)
        if (enteringDesert) {
            ShantayGateCrossing(CoordGrid(x, z1, gate.level), CoordGrid(x, z1 + 1, gate.level), true)
        } else {
            ShantayGateCrossing(CoordGrid(x, z0, gate.level), CoordGrid(x, z0 - 1, gate.level), false)
        }
    } else {
        val z = gateLane(player.z, z0, z1)
        if (enteringDesert) {
            ShantayGateCrossing(CoordGrid(x1, z, gate.level), CoordGrid(x1 + 1, z, gate.level), true)
        } else {
            ShantayGateCrossing(CoordGrid(x0, z, gate.level), CoordGrid(x0 - 1, z, gate.level), false)
        }
    }
}

private fun gateLane(playerCoord: Int, min: Int, max: Int): Int =
    if (playerCoord in min + 1..max - 1) playerCoord else (min + max) / 2

class TemporossRuinsInteractions
@Inject
constructor(
    private val locRepo: LocRepository,
    private val objRepo: ObjRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(TemporossConstants.SHANTAY_GATE) { passGate(it.loc) }
        onOpLoc2(TemporossConstants.SHANTAY_GATE) { lookAtPass() }
        onIfModalButton(WARNING_PROCEED) { proceedGate() }
        onIfModalButton(WARNING_STAY_OUT) { cancelGate() }
        onIfModalButton(WARNING_TOGGLE) { disableWarning() }
        onIfModalButton(DOOMSAYER_SHANTAY_TOGGLE) { toggleShantayWarning() }
        onIfClose(DESERT_WARNING) { player.attr.remove(PENDING_SHANTAY_CROSSING) }
        onOpLoc1(TemporossConstants.MINING_STONE_PICK) { takePickaxe(it.loc) }
    }

    private suspend fun ProtectedAccess.passGate(gate: BoundLocInfo) {
        val width = gate.adjustedWidth
        val length = gate.adjustedLength
        val crossing = shantayGateCrossing(player.coords, gate.coords, width, length)
        if (!crossing.enteringDesert) {
            crossGate(crossing)
            return
        }
        if (player.inv.count(TemporossConstants.SHANTAY_PASS) < 1 && !player.hasDesertEliteDiary()) {
            mes(NO_PASS_MESSAGE)
            return
        }
        if (player.shantayWarningCount() >= WARNING_OFF) {
            crossGate(crossing)
            return
        }
        player.abortRoute()
        player.clearMapFlag()
        player.attr[PENDING_SHANTAY_CROSSING] =
            PendingShantayCrossing(gate.coords, width, length)
        showDesertWarning()
    }

    private fun ProtectedAccess.showDesertWarning() {
        val count = (player.shantayWarningCount() + 1).coerceAtMost(WARNING_COUNT_MAX)
        player.setShantayWarningCount(count)
        ifOpenMainModal(DESERT_WARNING)
        ifSetHide(WARNING_LAYER, hide = count < WARNING_COUNT_MAX)
    }

    private suspend fun ProtectedAccess.crossGate(crossing: ShantayGateCrossing) {
        if (crossing.enteringDesert && !player.hasDesertEliteDiary()) {
            if (invDel(player.inv, TemporossConstants.SHANTAY_PASS, 1).failure) {
                mes(NO_PASS_MESSAGE)
                return
            }
            mes(PASS_TAKEN_MESSAGE)
        }
        if (crossing.enteringDesert && player.wearingDesertRobes()) {
            player.markDesertRobesTask()
        }
        val route =
            if (player.coords == crossing.edge) {
                listOf(crossing.dest)
            } else {
                listOf(crossing.edge, crossing.dest)
            }
        forcedWalk(route, crossTiles = 2)
    }

    private suspend fun ProtectedAccess.proceedGate() {
        val pending = player.attr[PENDING_SHANTAY_CROSSING] ?: return
        player.attr.remove(PENDING_SHANTAY_CROSSING)
        ifClose()
        if (!nearGate(player.coords, pending)) return
        val crossing =
            shantayGateCrossing(player.coords, pending.gate, pending.width, pending.length)
        if (!crossing.enteringDesert) return
        crossGate(crossing)
    }

    private fun ProtectedAccess.cancelGate() {
        ifClose()
        player.attr.remove(PENDING_SHANTAY_CROSSING)
    }

    private fun ProtectedAccess.disableWarning() {
        player.setShantayWarningCount(WARNING_OFF)
        mes(WARNING_DISABLED_MESSAGE)
    }

    private fun ProtectedAccess.toggleShantayWarning() {
        val next = nextShantayWarningState(player.shantayWarningCount())
        if (next == null) {
            mes(WARNING_LOCKED_MESSAGE)
            return
        }
        player.setShantayWarningCount(next)
        mes(if (next >= WARNING_OFF) WARNING_DISABLED_MESSAGE else WARNING_ENABLED_MESSAGE)
    }

    private fun nearGate(coords: CoordGrid, pending: PendingShantayCrossing): Boolean =
        coords.level == pending.gate.level &&
            coords.x in pending.gate.x - 2..pending.gate.x + pending.width + 1 &&
            coords.z in pending.gate.z - 2..pending.gate.z + pending.length + 1

    private suspend fun ProtectedAccess.lookAtPass() {
        mesbox(LOOK_AT_INTRO)
        mesbox(POSTER)
        mesbox(LOOK_AT_END)
    }

    private suspend fun ProtectedAccess.takePickaxe(rock: BoundLocInfo) {
        arriveDelay()
        if (player.strengthLvl < PICKAXE_STRENGTH) {
            mes("You need a Strength level of $PICKAXE_STRENGTH to pull the pick from the rock.")
            return
        }
        if (player.inv.isFull()) {
            mes("You don't have enough inventory space.")
            return
        }
        locRepo.change(rock, TemporossConstants.MINING_STONE, PICKAXE_RESPAWN_TICKS)
        invAddOrDrop(objRepo, TemporossConstants.BRONZE_PICKAXE)
        soundSynth("synth.remove_axe")
        objbox(TemporossConstants.BRONZE_PICKAXE, 400, "You take a bronze pickaxe from the rock.")
    }

    private companion object {
        private const val PICKAXE_STRENGTH = 5
        private const val PICKAXE_RESPAWN_TICKS = 50

        private const val DESERT_WARNING = "interface.cws_warning_10"
        private const val WARNING_LAYER = "component.cws_warning_10:cws_warning_layer"
        private const val WARNING_PROCEED = "component.cws_warning_10:warn1"
        private const val WARNING_STAY_OUT = "component.cws_warning_10:warn2"
        private const val WARNING_TOGGLE = "component.cws_warning_10:cws_toggle_button"
        private const val DOOMSAYER_SHANTAY_TOGGLE =
            "component.cws_doomsayer:shantay_pass_38207543"

        private const val NO_PASS_MESSAGE =
            "You need a Shantay pass to get through this gate. I'll sell you one for a very " +
                "reasonable price."
        private const val PASS_TAKEN_MESSAGE =
            "The guard takes your Shantay Pass as you go through the gate."
        private const val WARNING_DISABLED_MESSAGE =
            "You have toggled this warning screen off. You will not see this warning screen " +
                "unless you speak to the Doomsayer in Lumbridge to turn it on again."
        private const val WARNING_ENABLED_MESSAGE =
            "You have toggled this warning screen on. You will now see this warning screen again."
        private const val WARNING_LOCKED_MESSAGE =
            "You cannot toggle this warning screen on or off. You need to go to the area it is " +
                "linked to enough times to have the option to do so."
        private const val LOOK_AT_INTRO =
            "You look at the huge dilapidated gate.<br>Near the gate is a large billboard " +
                "poster, it reads:"
        private const val POSTER =
            "<col=800000>The Desert is a VERY Dangerous place. Do not enter if you are" +
                "<br><col=800000>afraid of dying. Beware of high temperatures, sand storms, " +
                "robbers,<br><col=800000>and slavers. No responsibility is taken by Shantay if " +
                "anything bad<br><col=800000>should happen to you in any circumstances whatsoever."
        private const val LOOK_AT_END =
            "Despite this warning lots of people seem to pass through the gate."
    }
}
