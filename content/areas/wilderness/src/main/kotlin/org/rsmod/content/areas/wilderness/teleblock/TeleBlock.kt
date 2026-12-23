package org.rsmod.content.areas.wilderness.teleblock

import org.rsmod.api.player.output.mes
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.game.entity.Player

/** The varbit counts down through the block itself and then through the immunity after it. */
internal const val IMMUNITY_TICKS = 100

private const val FULL_DURATION = 500
private const val WARNING_TICKS = 50
private const val TICKS_PER_MINUTE = 100

internal var Player.teleBlockCycles by intVarBit("varbit.teleblock_cycles")

internal val Player.teleBlockTicks: Int
    get() = maxOf(0, teleBlockCycles - IMMUNITY_TICKS)

internal val Player.isTeleBlocked: Boolean
    get() = teleBlockTicks > 0

/** Blocks the player for five minutes, halved by Protect from Magic, on behalf of [caster]. */
internal fun Player.teleBlock(caster: String) {
    val protected = vars["varbit.prayer_protectfrommagic"] != 0
    val ticks = if (protected) FULL_DURATION / 2 else FULL_DURATION
    teleBlockCycles = ticks + IMMUNITY_TICKS
    softTimer("timer.teleblock", 1)
    mes(
        "<col=c356ef>A Tele Block spell has been cast on you by $caster. " +
            "It will expire in ${teleBlockDuration(ticks)}.</col>"
    )
}

internal fun Player.clearTeleBlock() {
    teleBlockCycles = 0
    clearSoftTimer("timer.teleblock")
}

internal fun Player.tickTeleBlock() {
    teleBlockCycles = maxOf(0, teleBlockCycles - 1)
    if (teleBlockTicks == WARNING_TICKS) {
        mes("<col=c356ef>Your Tele Block will expire in ${teleBlockDuration(WARNING_TICKS)}.")
    }
    if (teleBlockCycles == 0) {
        clearTeleBlock()
    }
}

internal fun teleBlockDuration(ticks: Int): String {
    val minutes = ticks / TICKS_PER_MINUTE
    val seconds = ticks % TICKS_PER_MINUTE * 3 / 5
    val parts =
        listOfNotNull(
            "$minutes ${if (minutes == 1) "minute" else "minutes"}".takeIf { minutes > 0 },
            "$seconds ${if (seconds == 1) "second" else "seconds"}"
                .takeIf { seconds > 0 || minutes == 0 },
        )
    return parts.joinToString()
}
