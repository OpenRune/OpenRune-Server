package org.rsmod.content.raids.cox.raid

import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.combat.commons.npc.NpcAttackHook
import org.rsmod.api.combat.weapon.types.AttackTypes
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcAttackValidateResult
import org.rsmod.api.death.PlayerDeathOverrideHook
import org.rsmod.api.mechanics.toxins.Toxin.cureAllToxins
import org.rsmod.api.npc.hit.NpcDamageContributor
import org.rsmod.api.npc.hit.NpcHitpointsFloorHook
import org.rsmod.api.player.death.DEATH_CAUSE_ATTR
import org.rsmod.api.player.disablePrayers
import org.rsmod.api.player.hook.PlayerTeleportValidateHook
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.resetPrayersAndTimersOnDeath
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.statRestoreAll
import org.rsmod.api.player.vars.intVarp
import org.rsmod.content.other.consumables.ConsumableActivityGate
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.Hit
import org.rsmod.game.type.getOrNull

private var Player.specialAttackType by intVarp("varp.sa_attack")
private var Player.trackingDeaths by intVarp("varp.tracking_deaths")

/**
 * Wiki: deaths in the Chambers are safe. The raider loses points, drops any raid-only items where
 * they fell, and gets up at the start of the furthest floor the party has reached.
 */
class CoxDeathOverrideHook @Inject constructor(private val raids: CoxRaids) :
    PlayerDeathOverrideHook {
    override suspend fun ProtectedAccess.override(): Boolean {
        if (raids.inside(player) == null) return false
        player.attr.remove(DEATH_CAUSE_ATTR)
        player.trackingDeaths++
        stopAction()
        combatClearQueue()
        delay(2)
        anim("seq.human_death")
        delay(4)
        combatClearQueue()
        resetAnim()
        val dest = raids.died(player, player.coords)
        player.disablePrayers()
        player.cureAllToxins()
        player.resetPrayersAndTimersOnDeath()
        player.statRestoreAll(CoxRaids.TOTAL_SKILLS)
        player.specialAttackType = 0
        player.skullIcon = null
        player.rebuildAppearance()
        camReset()
        if (dest != null) telejump(dest, TeleportType.Exempt)
        return true
    }
}

class CoxTeleportHook @Inject constructor(private val raids: CoxRaids) :
    PlayerTeleportValidateHook {
    override fun validate(player: Player, type: TeleportType, areaChecker: AreaChecker): String? {
        if (type == TeleportType.Exempt || raids.inside(player) == null) return null
        return "You cannot teleport from the Chambers of Xeric."
    }
}

/** Wiki: points for damage dealt to the raid's monsters. */
class CoxDamageHook @Inject constructor(private val raids: CoxRaids) : NpcDamageContributor {
    override fun onPlayerDamageNpc(npc: Npc, source: Player, damage: Int) {
        if (damage > 0) raids.addCombatPoints(source, npc, damage)
    }
}

/** The raid's own potions (overloads, brews, revitalisations) only work inside. */
class CoxConsumableGate @Inject constructor(private val raids: CoxRaids) : ConsumableActivityGate {
    override fun isInside(player: Player, activity: String): Boolean =
        activity == ACTIVITY && raids.inside(player) != null

    override fun allies(player: Player, activity: String): List<Player> {
        if (activity != ACTIVITY) return emptyList()
        val raid = raids.inside(player) ?: return emptyList()
        return raid.players.filter { it !== player && raids.local(raid, it.coords) != null }
    }

    private companion object {
        const val ACTIVITY = "chambers_of_xeric"
    }
}

/** Hands a raid monster's swing to its room, where the room has an attack of its own for it. */
class CoxAttackHook @Inject constructor(private val raids: CoxRaids) : NpcAttackHook {
    override fun onAttack(npc: Npc, target: Player) {}

    override fun replacesAttack(npc: Npc, target: Player): Boolean =
        raids.roomOfNpc(npc)?.attack(npc, target) ?: false
}

/** Rooms that cut hits, or keep a monster up for a death of their own. */
class CoxHpFloor @Inject constructor(private val raids: CoxRaids) : NpcHitpointsFloorHook {
    override fun floor(npc: Npc, hit: Hit): Int {
        val room = raids.roomOfNpc(npc) ?: return 0
        val source = if (hit.isFromPlayer) hit.resolvePlayerSource(raids.deps.playerList) else null
        return room.hitpointsFloor(npc, hit, source)
    }
}

/** Wiki: some raid monsters fly out of melee reach, halberds aside; the room hears of each attack. */
class CoxAttackValidateHook @Inject constructor(
    private val raids: CoxRaids,
    private val types: AttackTypes,
) : NpcAttackValidateHook {
    override fun validate(player: Player, npc: Npc): NpcAttackValidateResult {
        val room = raids.roomOfNpc(npc) ?: return NpcAttackValidateResult.Pass
        room.attackRefusal(npc)?.let { return NpcAttackValidateResult.Deny(it) }
        val type = types.get(player)
        room.attackRefusal(player, npc, type == null || type.isMelee)?.let {
            return NpcAttackValidateResult.Deny(it)
        }
        if (room.flyingTooHigh(npc)) {
            val halberd = getOrNull(player.righthand)?.isCategoryType("category.halberd") == true
            if ((type == null || type.isMelee) && !halberd) {
                return NpcAttackValidateResult.Deny("The creature is flying too high for you to attack using melee.")
            }
        }
        room.attacking(player, npc)
        return NpcAttackValidateResult.Pass
    }
}
