package org.rsmod.api.player.vars

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.VarBitType
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.varp.VarpServerType
import dev.openrune.types.varp.baseVar
import net.rsprot.protocol.game.outgoing.varp.VarpReset
import org.rsmod.api.enums.NamedEnums.login_clientcode_varp_defaults
import org.rsmod.api.player.output.VarpSync
import org.rsmod.game.entity.Player
import org.rsmod.game.movement.MoveSpeed

internal var Player.enabledPrayers by intVarBit("varbit.prayer_allactive")
internal var Player.usingQuickPrayers by boolVarBit("varbit.quickprayer_active")
internal var Player.prayerDrainCounter by intVarBit("varbit.prayer_drain_counter")

private var Player.varSpeed: MoveSpeed by typeIntVarp("varp.option_run", ::getSpeed, ::getSpeedId)

public var Player.walkOnly: Boolean by boolVarBit("varbit.walk_only")

/** While set, the run buttons leave run as it is. */
public var Player.runLocked: Boolean by boolVarBit("varbit.run_locked")

public var Player.varMoveSpeed: MoveSpeed
    get() = varSpeed
    set(value) {
        varSpeed = value
        // Assign as `varSpeed` as it may not have
        // changed due to protected access.
        cachedMoveSpeed = varSpeed
    }

public fun Player.resyncVar(internal: String) {
    val prefix = internal.substringBefore('.')
    if (prefix == "varbit") {
        val varBitId = internal.asRSCM(RSCMType.VARBIT)
        val varBit = ServerCacheManager.getVarbit(varBitId) ?: error("VarBit '$internal' (id=$varBitId) not found")
        resyncVar(varBit)
    } else {
        val varp = ServerCacheManager.getVarp(internal) ?: error("Varp '$internal' not found")
        resyncVar(varp)
    }
}

public fun Player.resyncVar(varp: VarpServerType) {
    if (varp.transmit.never) {
        return
    }
    VarpSync.writeVarp(this, varp, vars[varp])
}

public fun Player.resyncVar(varBit: VarBitType): Unit = resyncVar(varBit.baseVar)

public fun Player.showVarBit(internal: String, value: Int) {
    val varBit = ServerCacheManager.getVarbit(internal) ?: error("VarBit '$internal' not found")
    shownVarBits[varBit] = value
    resyncVar(varBit)
}

/**
 * Resets the client's varps and sends stored transmitted vars and unset login defaults in ascending
 * id order. This covers writes queued before the first processed tick, so they are dropped. Writes
 * made after this sync still go out on that tick.
 */
public fun Player.resyncAllVars() {
    // UNVERIFIED: Zero for unset quest points, run, private chat and attacks (server defaults).
    val defaults = login_clientcode_varp_defaults
    // UNVERIFIED: VarpReset does not apply clientcode fields (fork observation).
    client.write(VarpReset)
    for (varp in ServerCacheManager.getTransmitVarps()) {
        val value =
            if (varp in vars || varp.id in shownVarBits) {
                vars[varp]
            } else {
                defaults[varp.id] ?: continue
            }
        VarpSync.writeVarp(this, varp, value)
    }
    varpsSetBeforeFirstTick.clear()
}

public fun Player.flushVarpsSetBeforeFirstTick() {
    if (varpsSetBeforeFirstTick.isEmpty()) return
    for (id in varpsSetBeforeFirstTick) {
        val varp = ServerCacheManager.getVarp(id) ?: continue
        resyncVar(varp)
    }
    varpsSetBeforeFirstTick.clear()
}

public fun Player.setActiveMoveSpeed(speed: MoveSpeed) {
    varMoveSpeed = speed
    moveSpeed = varMoveSpeed
    tempMoveSpeed = varMoveSpeed
}

private fun getSpeed(id: Int): MoveSpeed =
    when (id) {
        2 -> MoveSpeed.Crawl
        1 -> MoveSpeed.Run
        else -> MoveSpeed.Walk
    }

private fun getSpeedId(speed: MoveSpeed): Int =
    when (speed) {
        MoveSpeed.Crawl -> 2
        MoveSpeed.Run -> 1
        else -> 0
    }

// TODO: invert run mode setting to disable this
public fun Player.ctrlMoveSpeed(): MoveSpeed =
    if (varMoveSpeed == MoveSpeed.Run || runEnergy < 100) {
        MoveSpeed.Walk
    } else {
        MoveSpeed.Run
    }
