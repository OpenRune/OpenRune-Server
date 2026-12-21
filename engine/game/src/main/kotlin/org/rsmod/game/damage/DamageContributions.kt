package org.rsmod.game.damage

import kotlin.math.min
import org.rsmod.annotations.InternalApi
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.npc.NpcUid

@OptIn(InternalApi::class)
public fun Player.canReceivePvpLoot(): Boolean = canProcess && !pendingLogout && !isPendingLogout()

public class DamageContributions {
    private val entries: LinkedHashMap<DamageContributorKey, DamageContributor> = linkedMapOf()

    public val isEmpty: Boolean
        get() = entries.isEmpty()

    public val size: Int
        get() = entries.size

    public fun clear() {
        entries.clear()
    }

    public fun record(source: Player, damage: Int) {
        record(source, damage, pvpTick = -1)
    }

    internal fun record(source: Player, damage: Int, pvpTick: Int) {
        if (damage <= 0) {
            return
        }
        val uuid = source.uuid ?: error("Unexpected null uuid for player: $source")
        val contributor = recordPlayer(uuid, damage)
        if (pvpTick >= 0) {
            val previous = if (contributor.activeAt(pvpTick)) contributor.pvpDamage else 0
            contributor.pvpDamage = min(Int.MAX_VALUE.toLong(), previous + damage.toLong()).toInt()
            contributor.lastPvpHit = pvpTick
        }
    }

    public fun record(source: Npc, damage: Int) {
        if (damage <= 0) {
            return
        }
        recordNpc(source.uid, damage)
    }

    public fun damageBy(source: Player): Int {
        val uuid = source.uuid ?: return 0
        return (entries[DamageContributorKey.Player(uuid)] as? DamageContributor.ByPlayer)?.damage ?: 0
    }

    public fun damageBy(source: Npc): Int =
        (entries[DamageContributorKey.Npc(source.uid)] as? DamageContributor.ByNpc)?.damage ?: 0

    public fun entries(): List<DamageContributor> = entries.values.toList()

    public fun sortedByDamageDescending(): List<DamageContributor> =
        entries.values.sortedByDescending { it.damage }

    public fun sortedByDamageAscending(): List<DamageContributor> =
        entries.values.sortedBy { it.damage }

    public fun mostDamage(): DamageContributor? = entries.values.maxByOrNull { it.damage }

    public fun leastDamage(): DamageContributor? = entries.values.minByOrNull { it.damage }

    public fun totalDamage(): Int = entries.values.sumOf { it.damage }

    public fun absorbFrom(other: DamageContributions) {
        for (contributor in other.entries().filterIsInstance<DamageContributor.ByPlayer>()) {
            recordPlayer(contributor.uuid, contributor.damage)
        }
    }

    public fun topPlayer(): DamageContributor.ByPlayer? = mostDamage() as? DamageContributor.ByPlayer

    public fun leastPlayer(): DamageContributor.ByPlayer? {
        val players = entries.values.filterIsInstance<DamageContributor.ByPlayer>()
        return players.minByOrNull { it.damage }
    }

    public fun topNpc(): DamageContributor.ByNpc? = mostDamage() as? DamageContributor.ByNpc

    public fun leastNpc(): DamageContributor.ByNpc? {
        val npcs = entries.values.filterIsInstance<DamageContributor.ByNpc>()
        return npcs.minByOrNull { it.damage }
    }

    public fun topPlayer(playerList: PlayerList): Player? = topPlayer()?.resolve(playerList)

    /** Compare impacts, not the later tick when the death animation finishes and loot drops. */
    public fun pvpLootRecipient(finisher: Player, players: PlayerList): Player? {
        val uuid = finisher.uuid ?: return null
        var recipient = finisher.takeIf { players[it.slotId] === it && it.canReceivePvpLoot() }
        val last = entries[DamageContributorKey.Player(uuid)] as? DamageContributor.ByPlayer
            ?: return recipient
        if (last.lastPvpHit < 0) return recipient
        var bestDamage = if (recipient != null) last.pvpDamage else 0
        for (entry in entries.values) {
            if (entry !is DamageContributor.ByPlayer || entry === last) continue
            if (entry.pvpDamage <= bestDamage || !entry.activeAt(last.lastPvpHit)) continue
            recipient = entry.resolve(players)?.takeIf { it.canReceivePvpLoot() } ?: continue
            bestDamage = entry.pvpDamage
        }
        return recipient
    }

    // UNVERIFIED: disengagement is measured from the last damaging hit, not a zero-damage attack.
    private fun DamageContributor.ByPlayer.activeAt(tick: Int): Boolean =
        lastPvpHit >= 0 && tick - lastPvpHit in 0..PVP_CREDIT_TICKS

    public fun leastPlayer(playerList: PlayerList): Player? = leastPlayer()?.resolve(playerList)

    public fun topNpc(npcList: NpcList): Npc? = topNpc()?.resolve(npcList)

    public fun leastNpc(npcList: NpcList): Npc? = leastNpc()?.resolve(npcList)

    private fun recordPlayer(uuid: Long, damage: Int): DamageContributor.ByPlayer {
        val key = DamageContributorKey.Player(uuid)
        val existing = entries[key] as? DamageContributor.ByPlayer
        if (existing != null) {
            existing.damage = min(Int.MAX_VALUE.toLong(), existing.damage + damage.toLong()).toInt()
            return existing
        }
        return DamageContributor.ByPlayer(uuid, damage).also { entries[key] = it }
    }

    private fun recordNpc(uid: NpcUid, damage: Int) {
        val key = DamageContributorKey.Npc(uid)
        val existing = entries[key] as? DamageContributor.ByNpc
        if (existing != null) {
            existing.damage = min(Int.MAX_VALUE.toLong(), existing.damage + damage.toLong()).toInt()
            return
        }
        entries[key] = DamageContributor.ByNpc(uid, damage)
    }

    private companion object {
        const val PVP_CREDIT_TICKS = 30
    }
}
