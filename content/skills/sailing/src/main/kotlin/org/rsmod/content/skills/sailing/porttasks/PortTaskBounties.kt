@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing.porttasks

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import org.rsmod.api.random.GameRandom
import org.rsmod.content.skills.sailing.CargoHold
import org.rsmod.content.skills.sailing.PlayerBoats
import org.rsmod.content.skills.sailing.seacombat.SeaCreature
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

/**
 * holds the parts collected, and `bounty_task_item_counter_n` shows how many are still to go.
 * Harvesting the task's creature rolls its part at 1 in the task's rarity while parts are still
 * needed; a second bounty on the same creature waits for the first. With all the parts, a port
 * master's Claim-rewards hands them in (from the pack, then the boats' holds) for the creature's
 * bounty XP and as many coins. Cancelling keeps the parts, and they count towards a new bounty.
 */
public object PortTaskBounties {
    /** Wiki: armoured and vampyre krakens' tentacles come before their ink sacs. */
    private val TENTACLE_FIRST = setOf(SeaCreature.ArmouredKraken, SeaCreature.VampyreKraken)

    private val creatureById: Map<Int, SeaCreature> by lazy {
        SeaCreature.entries.associateBy { it.npcName.asRSCM(RSCMType.NPC) }
    }

    /** Each creature's bounty parts, from every bounty task. */
    private val partsByCreature: Map<Int, Set<Int>> by lazy {
        PortTasks.all
            .filter { it.type == PortTaskType.Bounty && it.bountyPart > 0 }
            .groupBy({ it.bountyCreature }, { it.bountyPart })
            .mapValues { it.value.toSet() }
    }

    public fun creatureOf(task: PortTask): SeaCreature? = creatureById[task.bountyCreature]

    /** The creature's bounty XP (Wiki), paid again as coins. */
    public fun xp(task: PortTask): Int = creatureOf(task)?.bountyXp ?: 0

    public fun parts(creature: SeaCreature): Set<Int> =
        partsByCreature[creature.npcName.asRSCM(RSCMType.NPC)].orEmpty()

    public fun remaining(slot: PortTaskSlot): Int {
        val task = slot.task ?: return 0
        if (task.type != PortTaskType.Bounty) return 0
        return (task.bountyAmount - slot.delivered).coerceAtLeast(0)
    }

    /** The pack's and every boat hold's count of [obj]. */
    public fun carried(player: Player, obj: Int): Int {
        var count = countIn(player.inv, obj)
        for (boat in 1..PlayerBoats.MAX_BOATS) {
            count += countIn(CargoHold.inventory(player, boat), obj)
        }
        return count
    }

    private fun countIn(inv: Inventory, obj: Int): Int = inv.indices.sumOf { i -> inv[i]?.takeIf { it.id == obj }?.count ?: 0 }

    /** The slot whose bounty on [creature] still wants parts (tentacles first where they come first). */
    public fun unfinished(player: Player, creature: SeaCreature): Int? {
        val creatureId = creature.npcName.asRSCM(RSCMType.NPC)
        var first: Int? = null
        for ((index, slot) in PortTasks.slots(player).withIndex()) {
            val task = slot?.task ?: continue
            if (task.type != PortTaskType.Bounty || task.bountyCreature != creatureId || remaining(slot) <= 0) continue
            if (first == null) first = index
            if (creature in TENTACLE_FIRST && itemName(task.bountyPart).endsWith(" tentacle", ignoreCase = true)) {
                return index
            }
        }
        return first
    }

    /** A finished bounty whose parts went missing can collect them again. */
    private fun replacement(player: Player, creature: SeaCreature): Int? {
        val creatureId = creature.npcName.asRSCM(RSCMType.NPC)
        val allocated = HashMap<Int, Int>()
        for ((index, slot) in PortTasks.slots(player).withIndex()) {
            val task = slot?.task ?: continue
            if (task.type != PortTaskType.Bounty || task.bountyCreature != creatureId) continue
            val earlier = allocated[task.bountyPart] ?: 0
            allocated[task.bountyPart] = earlier + task.bountyAmount
            if (carried(player, task.bountyPart) - earlier < task.bountyAmount) return index
        }
        return null
    }

    /**
     * A harvest of [creature]: the drop table's own rolls of bounty parts go (they come only from
     * here), and the slot to roll a part for, with the part, or null. The chance scales with the
     * player's [damageShare] (Wiki).
     */
    public fun roll(
        player: Player,
        creature: SeaCreature,
        random: GameRandom,
        damageShare: Double = 1.0,
    ): Pair<Int, Int>? {
        val index = unfinished(player, creature) ?: replacement(player, creature) ?: return null
        val task = PortTasks.slot(player, index)?.task ?: return null
        if (random.of(task.bountyRarity.coerceAtLeast(1)) != 0) return null
        if (damageShare < 1.0 && random.randomDouble() >= damageShare) return null
        return index to task.bountyPart
    }

    /** A part collected for the bounty in slot [index]: the counter and the messages (rsprox). */
    public fun collect(player: Player, index: Int, name: String): String? {
        val slot = PortTasks.slot(player, index) ?: return null
        val task = slot.task ?: return null
        val collected = (slot.delivered + 1).coerceAtMost(task.bountyAmount)
        PortTasks.setSlot(player, index, slot.copy(delivered = collected))
        return "$name has harvested 1x ${itemName(task.bountyPart)}."
    }

    /** A bounty just accepted counts the parts already carried that no other bounty counts. */
    public fun accepted(player: Player, index: Int) {
        val slot = PortTasks.slot(player, index) ?: return
        val task = slot.task?.takeIf { it.type == PortTaskType.Bounty } ?: return
        val counted =
            PortTasks.slots(player).withIndex().sumOf { (other, held) ->
                val otherTask = held?.task
                if (other != index && otherTask?.type == PortTaskType.Bounty && otherTask.bountyPart == task.bountyPart) {
                    held.delivered
                } else {
                    0
                }
            }
        val kept = (carried(player, task.bountyPart) - counted).coerceIn(0, task.bountyAmount)
        PortTasks.setSlot(player, index, slot.copy(delivered = kept))
    }

    /** Takes [amount] of [obj] from the pack, then the boats' holds; false (taking none) when short. */
    public fun handIn(player: Player, obj: Int, amount: Int): Boolean {
        if (carried(player, obj) < amount) return false
        var left = amount
        val invs = listOf(player.inv) + (1..PlayerBoats.MAX_BOATS).map { CargoHold.inventory(player, it) }
        for (inv in invs) {
            for (i in inv.indices) {
                if (left <= 0) return true
                val held = inv[i] ?: continue
                if (held.id != obj) continue
                val taken = minOf(left, held.count)
                inv[i] = if (held.count > taken) InvObj(held.id, held.count - taken) else null
                left -= taken
            }
        }
        return left <= 0
    }

    /**
     * Takes the parts, then runs [pay] with the room they freed. If [pay] fails the parts go back
     * where they were, so a claim either does both or neither.
     */
    public fun claim(player: Player, obj: Int, amount: Int, pay: () -> Boolean): Boolean {
        val invs = listOf(player.inv) + (1..PlayerBoats.MAX_BOATS).map { CargoHold.inventory(player, it) }
        val saved = invs.map { it.objs.copyOf() }
        if (handIn(player, obj, amount) && pay()) {
            return true
        }
        for ((inv, objs) in invs.zip(saved)) {
            for (i in objs.indices) {
                if (inv[i] != objs[i]) inv[i] = objs[i]
            }
        }
        return false
    }

    public fun itemName(obj: Int): String = ServerCacheManager.getItem(obj)?.name ?: "item"
}
