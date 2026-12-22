package org.rsmod.content.skills.thieving

import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import org.rsmod.api.config.constants
import org.rsmod.api.npc.isInCombat
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.queue.WorldQueueList

private const val KNOCK_OUT_OP = 5
private const val KNOCKED_OUT_VARN = "varn.blackjack_knocked_out_until"
private const val PROVOKED_VARN = "varn.blackjack_provoked_until"
private const val LAST_COMBAT_VARN = "varn.lastcombat"
private const val LAST_ATTACK_VARN = "varn.lastattack"

private const val UNCONSCIOUS_TICKS = 4
private const val WAKE_TICKS = UNCONSCIOUS_TICKS + 1

/** One attack cycle: a provoked target can be calmed until just before its second hit. */
private const val PROVOKED_TICKS = 4

internal val NpcServerType.canBeKnockedOut: Boolean
    get() = actions.getOpOrNull(KNOCK_OUT_OP - 1) == "Knock-Out"

internal val Npc.isUnconscious: Boolean
    get() = vars[KNOCKED_OUT_VARN] >= currentMapClock && ignoreCombatInteractions

internal fun Npc.knockOut(worldQueues: WorldQueueList) {
    calmDown()
    noneMode()
    ignoreCombatInteractions = true
    vars[KNOCKED_OUT_VARN] = currentMapClock + UNCONSCIOUS_TICKS
    setIdleAnim("seq.human_unconscious")
    say("Zzzzzz")
    worldQueues.add(WAKE_TICKS) { wakeUp() }
}

private fun Npc.wakeUp() {
    ignoreCombatInteractions = false
    clearIdleAnim()
    if (!isSlotAssigned || hitpoints <= 0) return
    say("Arghh my head.")
    defaultMode()
}

internal fun Npc.provokeAfterFailedKnockout() {
    vars[PROVOKED_VARN] = currentMapClock + PROVOKED_TICKS
}

internal val Npc.isFightingBack: Boolean
    get() {
        if (vars[PROVOKED_VARN] >= currentMapClock) return false
        val recentlyHit =
            vars[LAST_COMBAT_VARN] + constants.combat_activecombat_delay >= currentMapClock
        return recentlyHit || isInCombat()
    }

internal fun Npc.calmDown() {
    if (vars[PROVOKED_VARN] < currentMapClock) return
    vars[PROVOKED_VARN] = 0
    vars[LAST_COMBAT_VARN] = 0
    vars[LAST_ATTACK_VARN] = 0
    if (mode == NpcMode.OpPlayer2) defaultMode()
}

internal fun Npc.startFollowing(player: Player) {
    resetMovement()
    mode = NpcMode.PlayerFollow
    facePlayer(player)
}
