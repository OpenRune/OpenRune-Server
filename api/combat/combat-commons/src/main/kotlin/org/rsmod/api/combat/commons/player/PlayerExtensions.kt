package org.rsmod.api.combat.commons.player

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.util.Wearpos
import kotlin.math.min
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.isAliveInWorld
import org.rsmod.api.player.hit.modifier.PlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.lefthand
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.vars.boolVarp
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.game.type.getOrNull

private val ProtectedAccess.autoRetaliateDisabled by boolVarp("varp.option_nodef")

public fun Player.queueCombatRetaliate(source: Npc, delay: Int = 1) {
    if (!source.isAliveInWorld()) {
        return
    }
    strongQueue("queue.com_retaliate_npc", delay, source.uid)
}

public fun ProtectedAccess.combatRetaliate(uid: NpcUid, flinchDelay: Int) {
    if (autoRetaliateDisabled || isBusy2) {
        return
    }
    val source = findUid(uid) ?: return

    if (actionDelay < mapClock) {
        actionDelay = mapClock + flinchDelay
    }

    opNpc2(source)
}

public fun Player.queueCombatRetaliate(source: Player, delay: Int = 1) {
    strongQueue("queue.com_retaliate_player", delay, source.uid)
}

public fun ProtectedAccess.combatRetaliate(uid: PlayerUid, flinchDelay: Int) {
    preventLogout("You can't log out until 10 seconds after the end of combat.", 16)
    if (autoRetaliateDisabled || isBusy2) {
        return
    }
    val source = findUid(uid) ?: return

    if (actionDelay < mapClock) {
        actionDelay = mapClock + flinchDelay
    }

    opPlayer2(source)
}

public fun Player.finishNpcHit(
    source: Npc,
    delay: Int,
    type: HitType,
    damage: Int,
    modifier: PlayerHitModifier,
    penetration: Int = 0,
    defendAnimDelay: Int? = 0,
): Hit {
    queueCombatRetaliate(source)
    val hit = queueHit(source, delay, type, damage, modifier, penetration = penetration)
    defendAnimDelay?.let(::combatPlayDefendAnim)
    return hit
}

public fun Player.combatPlayDefendAnim(clientDelay: Int = 0) {
    val righthandType = getOrNull(righthand)
    val lefthandType = getOrNull(lefthand)
    val defendAnim = resolveDefendAnim(righthandType, lefthandType)
    anim(defendAnim, delay = clientDelay)
}

private fun resolveDefendAnim(righthand: ItemServerType?, lefthand: ItemServerType?): String {
    val lefthandAnim = lefthand?.paramOrNull(params.defend_anim)
    if (lefthandAnim != null && !lefthandAnim.isType("seq.human_unarmedblock")) {
        return RSCM.getReverseMapping(RSCMType.SEQ, lefthandAnim.id)
    }
    if (lefthand != null && lefthand.usesShieldDefence()) {
        return "seq.human_shield_defence"
    }
    val righthandAnim = righthand?.paramOrNull(params.defend_anim)
    if (righthandAnim != null) {
        return RSCM.getReverseMapping(RSCMType.SEQ, righthandAnim.id)
    }
    return "seq.human_unarmedblock"
}

private fun ItemServerType.usesShieldDefence(): Boolean {
    if (wearpos1 != Wearpos.LeftHand.slot) {
        return false
    }
    val defendAnim = paramOrNull(params.defend_anim) ?: return true
    return defendAnim.isType("seq.human_unarmedblock")
}

public fun Player.combatPlayDefendSpot(ammo: ItemServerType?, clientDelay: Int) {
    val type = ammo ?: return
    if (!type.isCategoryType("category.javelin")) {
        return
    }
    spotanim("spotanim.ballista_special", delay = clientDelay, height = 146)
}

public fun Player.resolveCombatXpMultiplier(): Double = min(1.125, 1 + (0.025 * (combatLevel / 20)))
