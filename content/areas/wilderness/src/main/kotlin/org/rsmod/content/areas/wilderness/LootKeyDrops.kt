package org.rsmod.content.areas.wilderness

import jakarta.inject.Inject
import jakarta.inject.Singleton
import java.util.WeakHashMap
import org.rsmod.api.death.PlayerDeathLootHook
import org.rsmod.api.death.stackDeathLoot
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.SupplyItems
import org.rsmod.api.player.canReceivePvpLoot
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.obj.Obj
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid

private var Player.lastLootDeath by intVarp("varp.wildy_last_death")
internal var Player.hasWildernessKill by boolVarBit("varbit.wildy_has_player_kill")
    private set

@Singleton
class LootKeyDrops @Inject internal constructor(
    private val keys: LootKeys,
    private val objs: ObjRepository,
) : PlayerDeathLootHook {
    private data class GroundKey(val owner: Long, val contents: List<InvObj>)

    // The map repository owns the exact Obj until pickup or despawn, not a reusable key id.
    private val groundKeys = WeakHashMap<Obj, GroundKey>()

    override fun distribute(
        victim: Player,
        receiver: Player?,
        coords: CoordGrid,
        items: List<InvObj>,
    ): List<InvObj> {
        victim.lastLootDeath = victim.currentMapClock
        val attacker = receiver?.takeIf { it !== victim && it.canReceivePvpLoot() }
        if (attacker != null && victim.vars["varbit.inside_wilderness"] != 0) {
            attacker.hasWildernessKill = true
        }
        val killer = attacker?.takeIf { it.canReceiveKeys() }
        val free = if (killer == null) emptyList() else LOOT_TABS.filterNot { it.heldBy(killer) }
        var next = 0
        var dropped = items
        if (killer != null && killer.keysUnlocked && killer.keysEnabled && items.isNotEmpty()) {
            if (free.isEmpty()) {
                killer.mes(KEY_LIMIT)
            } else {
                val (eligible, excluded) = items.partition { killer.includeInKey(it) }
                val (stacks, overflow) =
                    stackDeathLoot(eligible, TAB_SIZE, stackStatefulItems = false, value = keys::value)
                if (stacks.isNotEmpty() && give(killer, coords, free.first(), stacks)) {
                    next++
                    dropped = excluded + overflow
                }
            }
        }

        // The victim's own drops have priority over inherited keys, even on a five-key kill.
        for (tab in LOOT_TABS) {
            if (!tab.heldBy(victim)) continue
            val contents = victim.invMap[tab.inventory] ?: continue
            if (killer != null && next < free.size && contents.isNotEmpty()) {
                val inherited = contents.filterNotNull { true }
                if (give(killer, coords, free[next], inherited)) next++ else dropped += inherited
            }
            contents.fillNulls()
        }
        return dropped
    }

    private fun Player.canReceiveKeys(): Boolean =
        hitpoints > 0 && (lastLootDeath == 0 || currentMapClock - lastLootDeath > DEATH_TICKS)

    private fun Player.includeInKey(item: InvObj): Boolean {
        if (dropSupplies && SupplyItems.isFoodOrPotion(getInvObj(item))) return false
        return !dropValuables || keys.value(item) < valuableThreshold
    }

    private fun give(player: Player, coords: CoordGrid, tab: LootTab, items: List<InvObj>): Boolean {
        val trading = player.ui.containsModal("interface.trademain") ||
            player.ui.containsModal("interface.tradeconfirm")
        if (!trading && player.inv.hasFreeSpace()) {
            if (player.invAdd(player.inv, tab.key.id, 1).failure) return false
            store(player, tab, items)
            player.mes("You receive a loot key.")
            return true
        }
        val key = Obj.fromOwner(player, coords, InvObj(tab.key, 1))
        if (!objs.add(key, GROUND_KEY_TICKS, Int.MAX_VALUE)) return false
        groundKeys[key] = GroundKey(checkNotNull(player.uuid), items)
        player.mes("Your loot key is on the ground where your opponent died.")
        return true
    }

    fun take(player: Player, obj: Obj) {
        if (!player.canReceivePvpLoot()) return
        val key = groundKeys[obj]
        if (key == null || key.owner != player.uuid) {
            player.mes("That loot key isn't yours.")
            return
        }
        val tab = LOOT_TABS.firstOrNull { !it.heldBy(player) }
        if (tab == null) {
            player.mes(KEY_LIMIT)
            return
        }
        val add = player.invAdd(player.inv, tab.key.id, 1, autoCommit = false)
        if (add.failure) {
            player.mes("You need a free inventory slot to take the loot key.")
            return
        }
        if (!objs.del(obj)) {
            player.mes("That loot key is no longer there.")
            return
        }
        groundKeys.remove(obj)
        add.commitAll()
        store(player, tab, key.contents)
    }

    private fun store(player: Player, tab: LootTab, items: List<InvObj>) {
        val contents = player.invMap.getOrPut(tab.inventory)
        contents.fillNulls()
        for ((slot, item) in items.withIndex()) contents[slot] = item
        keys.transmitLootTab(player, tab)
    }

    private companion object {
        const val KEY_LIMIT = "You have reached the limit of 5 loot keys."
        const val GROUND_KEY_TICKS = 200
        const val DEATH_TICKS = 6
    }
}
