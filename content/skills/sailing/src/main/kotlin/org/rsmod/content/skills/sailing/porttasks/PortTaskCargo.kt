@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing.porttasks

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.BasType
import dev.openrune.types.util.UncheckedType
import org.rsmod.api.player.lefthand
import org.rsmod.api.player.righthand
import org.rsmod.content.skills.sailing.CargoHold
import org.rsmod.content.skills.sailing.PlayerBoats
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

/**
 * A courier crate in the player's hands: it sits in the weapon slot (crates are two-handed), the
 * player walks with the cache's crate-carrying set, and `sailing_carrying_cargo` switches the
 * ledger tables and cargo holds to their deposit ops. `port_task_last_cargo_taken` is the slot
 */
public object PortTaskCargo {
    /** The only human crate-carrying set in the cache (`dttd_carrying_crate_*`). */
    private val CARRYING: BasType by lazy {
        val ready = "seq.dttd_carrying_crate_ready".asRSCM(RSCMType.SEQ)
        val walk = "seq.dttd_carrying_crate_walk".asRSCM(RSCMType.SEQ)
        val run = "seq.dttd_carrying_crate_walk_fast".asRSCM(RSCMType.SEQ)
        BasType(
            id = -1,
            readyAnim = ready,
            turnOnSpot = walk,
            walkForward = walk,
            walkBack = walk,
            walkLeft = walk,
            walkRight = walk,
            running = run,
        )
    }

    /** Both hands must be free to carry a crate (Wiki). */
    public fun handsFree(player: Player): Boolean = player.righthand == null && player.lefthand == null

    /** The slot (0-4) whose crate is in the player's hands, or -1. */
    public fun carriedSlot(player: Player): Int = player.vars["varbit.port_task_last_cargo_taken"] - 1

    /** Puts [crate] in the player's hands, for task slot [slot]. */
    public fun carry(player: Player, crate: Int, slot: Int) {
        player.righthand = InvObj(crate, 1)
        player.bas = CARRYING
        player.rebuildAppearance()
        player.setVarbit("varbit.port_task_last_cargo_taken", slot + 1)
        player.setVarbit("varbit.sailing_carrying_cargo", 1)
    }

    /** The crate in the player's hands is delivered, so it's no slot's; it leaves them a tick later. */
    public fun clearSlot(player: Player) {
        player.setVarbit("varbit.port_task_last_cargo_taken", 0)
    }

    /** Takes the crate out of the player's hands. */
    public fun putDown(player: Player) {
        if (player.righthand?.id?.let(PortTasks::isCrate) == true) {
            player.righthand = null
        }
        released(player)
    }

    /** The crate already left the hands (into a hold): clears what carrying it set. */
    public fun released(player: Player) {
        if (player.bas === CARRYING) {
            player.bas = null
        }
        player.rebuildAppearance()
        clearSlot(player)
        player.setVarbit("varbit.sailing_carrying_cargo", 0)
    }

    /** After login: the crate still in the player's hands walks with the carrying set again. */
    public fun restore(player: Player) {
        val held = PortTasks.heldCrate(player)
        if (held != null && delivered(player, held)) {
            putDown(player)
            return
        }
        if (held == null) {
            if (player.vars["varbit.sailing_carrying_cargo"] != 0) {
                released(player)
            }
            return
        }
        player.bas = CARRYING
        player.rebuildAppearance()
        player.setVarbit("varbit.sailing_carrying_cargo", 1)
    }

    /** [crate] was a task's last delivery, cut short before it left the hands: no task still wants it. */
    private fun delivered(player: Player, crate: Int): Boolean {
        val slots = PortTasks.slots(player).filterNotNull().filter { it.task?.crate == crate }
        return slots.any { it.unpaid } && slots.none { it.taken > it.delivered }
    }

    /**
     * The crate in the player's hands goes back to its task: its slot takes it back (`taken`
     * drops, never below `delivered`), so the cargo port's ledger hands out another.
     */
    public fun writeOff(player: Player, crate: Int, count: Int = 1, preferCarried: Boolean = true) {
        val slots = PortTasks.slots(player)
        val carried = if (preferCarried) carriedSlot(player) else -1
        val index =
            carried.takeIf { it in slots.indices && slots[it]?.task?.crate == crate && slots[it]!!.taken > slots[it]!!.delivered }
                ?: slots.indexOfFirst { it?.task?.crate == crate && it.taken > it.delivered }
        if (index < 0) {
            return
        }
        val slot = slots[index] ?: return
        PortTasks.setSlot(player, index, slot.copy(taken = maxOf(slot.delivered, slot.taken - count)))
    }

    /**
     * Drops held task [index] (when it still holds [taskId]) and the crates it had out: the one in
     * the player's hands and as many as are left in their boats' cargo holds. The cancelled task,
     * or null. A delivered task is kept until it is paid.
     */
    public fun cancel(player: Player, index: Int, taskId: Int): PortTask? {
        val slot = PortTasks.slot(player, index)?.takeIf { it.taskId == taskId && !it.unpaid } ?: return null
        val task = slot.task ?: return null
        PortTasks.setSlot(player, index, null)
        if (task.crate <= 0) {
            return task
        }
        var out = slot.taken - slot.delivered
        if (PortTasks.heldCrate(player) == task.crate && carriedSlot(player) in setOf(index, -1)) {
            putDown(player)
            out--
        }
        for (boat in 1..PlayerBoats.MAX_BOATS) {
            val hold = CargoHold.inventory(player, boat)
            for (i in hold.indices) {
                val obj = hold[i] ?: continue
                if (out <= 0) {
                    return task
                }
                if (obj.id != task.crate) {
                    continue
                }
                val removed = minOf(out, obj.count)
                hold[i] = if (obj.count > removed) InvObj(obj.id, obj.count - removed) else null
                out -= removed
            }
        }
        return task
    }
}
