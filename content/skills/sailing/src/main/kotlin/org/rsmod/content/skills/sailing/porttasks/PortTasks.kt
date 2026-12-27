@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing.porttasks

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.dbcol.DbColumnCodec
import dev.openrune.types.dbcol.DbHelper
import dev.openrune.types.dbcol.booleanOptional
import dev.openrune.types.dbcol.columnOptional
import dev.openrune.types.dbcol.dbRow
import dev.openrune.types.dbcol.int
import dev.openrune.types.dbcol.string
import dev.openrune.types.enums.EnumTypeMap
import dev.openrune.types.util.UncheckedType
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.table.sailing.SailingDockRow
import org.rsmod.content.skills.sailing.SailingPort
import org.rsmod.content.skills.sailing.SailingPorts
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.content.skills.sailing.varbit
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

public enum class PortTaskType {
    Courier,
    Bounty,
}

/**
 * A port task from the cache's `port_task` table. A courier task carries [amount] crates of
 * [crate] from [cargoPort] to [destination]; its XP is the OSRS Wiki's (the cache's XP column is
 * server side). A bounty task collects [bountyAmount] of [bountyPart] from [bountyCreature]
 * (see [PortTaskBounties]).
 */
public class PortTask(
    public val id: Int,
    public val row: Int,
    public val name: String,
    public val type: PortTaskType,
    public val level: Int,
    public val cargoPort: SailingPort?,
    public val destination: SailingPort?,
    /** The crate's obj id, or -1. */
    public val crate: Int,
    public val amount: Int,
    public val xp: Int,
    public val cancellable: Boolean,
    /** A bounty's creature (npc id), its part (obj id), how many and at 1 in how many; else -1/0. */
    public val bountyCreature: Int = -1,
    public val bountyPart: Int = -1,
    public val bountyAmount: Int = 0,
    public val bountyRarity: Int = 1,
) {
    public val noReward: Boolean
        get() = id in PortTaskData.noReward

    public val questDelivery: Boolean
        get() = id in PortTaskData.questDelivery

    /** The table's placeholder rows ("No Task", "Locked task slot") carry nothing. */
    public val real: Boolean
        get() = type == PortTaskType.Bounty || (crate > 0 && amount > 0 && destination != null)
}

/** A held task slot: the task, and how many of its crates were taken and delivered. */
public data class PortTaskSlot(val taskId: Int, val taken: Int, val delivered: Int) {
    val task: PortTask?
        get() = PortTasks.byId(taskId)

    /** A courier task with every crate delivered whose payment, a tick later, is still to come. */
    val unpaid: Boolean
        get() = task?.let { it.type == PortTaskType.Courier && it.real && delivered >= it.amount } ?: false
}

/**
 * Port tasks' data and a player's held tasks. The slots live in the cache's own varbits
 * (`port_task_slot_n_id`, `_cargo_taken`, `_cargo_delivered`), so they persist and the captain's
 *.
 */
public object PortTasks {
    public const val MAX_SLOTS: Int = 5
    public const val BOARD_SIZE: Int = 8

    /** One task, and one more at Sailing 7, 28, 56 and 84 (Wiki; not boostable). */
    private val SLOT_LEVELS = intArrayOf(1, 7, 28, 56, 84)

    /** Each notice board's eight tasks for the player, flattened by board (persisted). */
    public val BOARDS_ATTR: AttributeKey<MutableList<Int>> = AttributeKey("sailing_port_task_boards")

    /** Rewards a full inventory kept back, for a port master's Claim-rewards (persisted). */
    public val UNCLAIMED_ATTR: AttributeKey<MutableList<Int>> = AttributeKey("sailing_port_task_unclaimed")

    /** The day `port_tasks_completed_today` counts (days since the epoch, UTC; persisted). */
    public val COMPLETED_DAY_ATTR: AttributeKey<Int> = AttributeKey("sailing_port_task_completed_day")

    public val all: List<PortTask> by lazy { DbHelper.table("dbtable.port_task").map(::load) }

    private val courierXp: EnumTypeMap<Int, Int> by lazy { intEnum("enum.sailing_port_task_courier_xp") }

    /** The rows of the bounties that never leave their board. */
    private val guaranteedRows: Set<Int> by lazy {
        intEnum("enum.sailing_port_task_guaranteed_bounties").values.filterNotNull().map { it and 0xFFFF }.toSet()
    }

    private val byId: Map<Int, PortTask> by lazy { all.associateBy { it.id } }

    private val byRow: Map<Int, PortTask> by lazy { all.associateBy { it.row } }

    public val crates: Set<Int> by lazy { all.mapNotNull { it.crate.takeIf { c -> c > 0 } }.toSet() }

    private val portsByDock: Map<Int, SailingPort> by lazy { SailingPorts.all.associateBy { it.portId } }

    /** The boards, in a fixed order, for [BOARDS_ATTR]. */
    public val boardKeys: List<String> = PortTaskData.boards.keys.toList()

    public fun byId(id: Int): PortTask? = byId[id]

    public fun byRow(row: Int): PortTask? = byRow[row]

    public fun isCrate(objId: Int): Boolean = objId in crates

    /** A board's pool of tasks. */
    public fun pool(board: String): List<PortTask> =
        PortTaskData.boards[board].orEmpty().mapNotNull { byRow(it.asRSCM(RSCMType.DBROW) and 0xFFFF) }.filter { it.real }

    /** The bounty [board] always offers. */
    public fun guaranteed(board: String): PortTask? = pool(board).firstOrNull { it.row in guaranteedRows }

    private fun intEnum(name: String): EnumTypeMap<Int, Int> =
        EnumTypeMap(checkNotNull(ServerCacheManager.getEnum(name)) { "No $name" })

    private fun load(row: DbHelper): PortTask {
        val id = row.int("dbcol.port_task:task_id")
        val courier = row.int("dbcol.port_task:task_type") == 0
        // The cargo column's declared types don't decode for every row, so read its raw pairs
        // (obj, count); a bounty task's names creatures, and only couriers carry crates.
        val cargo: List<Int> =
            if (!courier) {
                emptyList()
            } else {
                runCatching { row.getColumn("dbcol.port_task:cargo").column.values.orEmpty().map { (it as Number).toInt() } }
                    .getOrDefault(emptyList())
            }
        val cargoPort =
            row.columnOptional("dbcol.port_task:cargo_port", DbColumnCodec.DbRowTypeCodec)?.let {
                portsByDock[SailingDockRow.getRow(it.id).dockId]
            }
        val destination = portsByDock[SailingDockRow.getRow(row.dbRow("dbcol.port_task:ending_port").id).dockId]
        return PortTask(
            id = id,
            row = row.id,
            name = row.string("dbcol.port_task:name"),
            type = if (courier) PortTaskType.Courier else PortTaskType.Bounty,
            level = row.int("dbcol.port_task:level_required"),
            cargoPort = cargoPort,
            destination = destination,
            crate = cargo.getOrNull(0) ?: -1,
            amount = cargo.getOrNull(1) ?: 0,
            xp = courierXp[id] ?: 0,
            cancellable = row.booleanOptional("dbcol.port_task:cancellable") ?: true,
            bountyCreature = if (courier) -1 else raw(row, "bounty_target_alive") ?: -1,
            bountyPart = if (courier) -1 else raw(row, "bounty_object") ?: -1,
            bountyAmount = if (courier) 0 else (raw(row, "bounty_object_amount") ?: 1).coerceAtLeast(1),
            bountyRarity = if (courier) 1 else (raw(row, "bounty_object_rarity") ?: 1).coerceAtLeast(1),
        )
    }

    /** A column's first raw value (the bounty columns' declared types aren't decoded here). */
    private fun raw(row: DbHelper, column: String): Int? =
        runCatching { (row.getColumn(PORT_TASK_DBCOLS.getValue("port_task:$column")).column.values?.firstOrNull() as Number?)?.toInt() }
            .getOrNull()

    /* A player's slots */

    public fun slotLimit(player: Player): Int = SLOT_LEVELS.count { player.statBase("stat.sailing") >= it }

    public fun slot(player: Player, index: Int): PortTaskSlot? {
        val id = player.varbit(VARBIT_PORT_TASK_SLOT_ID.getValue("$index"))
        if (id == 0) {
            return null
        }
        return PortTaskSlot(
            id,
            player.varbit(VARBIT_PORT_TASK_SLOT_CARGO_TAKEN.getValue("$index")),
            player.varbit(VARBIT_PORT_TASK_SLOT_CARGO_DELIVERED.getValue("$index")),
        )
    }

    public fun slots(player: Player): List<PortTaskSlot?> = (0 until MAX_SLOTS).map { slot(player, it) }

    public fun setSlot(player: Player, index: Int, slot: PortTaskSlot?) {
        player.setVarbit(VARBIT_PORT_TASK_SLOT_ID.getValue("$index"), slot?.taskId ?: 0)
        player.setVarbit(VARBIT_PORT_TASK_SLOT_CARGO_TAKEN.getValue("$index"), slot?.taken ?: 0)
        player.setVarbit(VARBIT_PORT_TASK_SLOT_CARGO_DELIVERED.getValue("$index"), slot?.delivered ?: 0)
        player.setVarbit(counter(index), slot?.let(PortTaskBounties::remaining) ?: 0)
    }

    /** `bounty_task_item_counter_n`: a bounty slot's parts still to collect. */
    private fun counter(index: Int): String = VARBIT_BOUNTY_TASK_ITEM_COUNTER.getValue("${index + 1}")

    /** Sends each slot's bounty counter (at login). */
    public fun sendCounters(player: Player) {
        for ((index, slot) in slots(player).withIndex()) {
            player.setVarbit(counter(index), slot?.let(PortTaskBounties::remaining) ?: 0)
        }
    }

    /** Sends how many slots beyond the first the player's level unlocks. */
    public fun sendSlotsUnlocked(player: Player) {
        player.setVarbit("varbit.port_task_extra_slots_unlocked", (slotLimit(player) - 1).coerceAtLeast(0))
    }

    /** The port whose gangplank or landing is nearest [coords], within [range] tiles. */
    public fun portNear(coords: CoordGrid, range: Int = 48): SailingPort? =
        SailingPorts.all
            .filter { it.gangplank.level == coords.level }
            .map { port -> port to minOf(chebyshev(port.gangplank, coords), chebyshev(port.landing, coords)) }
            .filter { it.second <= range }
            .minByOrNull { it.second }
            ?.first

    private fun chebyshev(a: CoordGrid, b: CoordGrid): Int = maxOf(kotlin.math.abs(a.x - b.x), kotlin.math.abs(a.z - b.z))

    /* Crates in the player's hands */

    /** The crate in the player's hands, or null. */
    public fun heldCrate(player: Player): Int? = player.righthand?.id?.takeIf(::isCrate)

    /** "crate of jewellery", from the crate's name. */
    public fun crateName(objId: Int): String = (ServerCacheManager.getItem(objId)?.name ?: "crate").lowercase()

    /** A board's guaranteed bounty and seven tasks drawn from its pool the first time and kept. */
    public fun board(player: Player, board: String): List<PortTask> {
        val index = boardKeys.indexOf(board)
        if (index < 0) {
            return emptyList()
        }
        val pool = pool(board)
        val saved = boards(player)
        val start = index * BOARD_SIZE
        val rows = (0 until BOARD_SIZE).map { saved[start + it] }.filter { row -> pool.any { it.row == row } }.toMutableList()
        val always = guaranteed(board)?.row
        if (always != null && always !in rows) {
            if (rows.size == BOARD_SIZE) {
                rows.removeAt(rows.lastIndex)
            }
            rows.add(0, always)
        }
        val left = pool.filter { it.row !in rows }.shuffled().map { it.row }.toMutableList()
        while (rows.size < BOARD_SIZE && left.isNotEmpty()) {
            rows += left.removeAt(0)
        }
        for (i in 0 until BOARD_SIZE) {
            saved[start + i] = rows.getOrElse(i) { 0 }
        }
        player.attr[BOARDS_ATTR] = saved
        return rows.mapNotNull { byRow(it) }
    }

    /** A finished task's entry on its board is drawn again, unless it is the board's guaranteed bounty. */
    public fun replaceOnBoard(player: Player, task: PortTask) {
        if (task.row in guaranteedRows) {
            return
        }
        val saved = boards(player)
        for ((index, board) in boardKeys.withIndex()) {
            val start = index * BOARD_SIZE
            val at = (0 until BOARD_SIZE).firstOrNull { saved[start + it] == task.row } ?: continue
            val shown = (0 until BOARD_SIZE).map { saved[start + it] }.toSet()
            val next = pool(board).filter { it.row !in shown }.randomOrNull() ?: continue
            saved[start + at] = next.row
        }
        player.attr[BOARDS_ATTR] = saved
    }

    private fun boards(player: Player): MutableList<Int> {
        val saved = player.attr[BOARDS_ATTR]?.map { (it as Number).toInt() }.orEmpty()
        return MutableList(boardKeys.size * BOARD_SIZE) { saved.getOrElse(it) { 0 } }
    }

    public fun unclaimed(player: Player): MutableList<Int> =
        player.attr[UNCLAIMED_ATTR]?.map { (it as Number).toInt() }.orEmpty().toMutableList()
}

private val VARBIT_PORT_TASK_SLOT_ID: Map<String, String> =
    mapOf(
        "0" to "varbit.port_task_slot_0_id",
        "1" to "varbit.port_task_slot_1_id",
        "2" to "varbit.port_task_slot_2_id",
        "3" to "varbit.port_task_slot_3_id",
        "4" to "varbit.port_task_slot_4_id",
    )

private val VARBIT_PORT_TASK_SLOT_CARGO_TAKEN: Map<String, String> =
    mapOf(
        "0" to "varbit.port_task_slot_0_cargo_taken",
        "1" to "varbit.port_task_slot_1_cargo_taken",
        "2" to "varbit.port_task_slot_2_cargo_taken",
        "3" to "varbit.port_task_slot_3_cargo_taken",
        "4" to "varbit.port_task_slot_4_cargo_taken",
    )

private val VARBIT_PORT_TASK_SLOT_CARGO_DELIVERED: Map<String, String> =
    mapOf(
        "0" to "varbit.port_task_slot_0_cargo_delivered",
        "1" to "varbit.port_task_slot_1_cargo_delivered",
        "2" to "varbit.port_task_slot_2_cargo_delivered",
        "3" to "varbit.port_task_slot_3_cargo_delivered",
        "4" to "varbit.port_task_slot_4_cargo_delivered",
    )

private val VARBIT_BOUNTY_TASK_ITEM_COUNTER: Map<String, String> =
    mapOf(
        "1" to "varbit.bounty_task_item_counter_1",
        "2" to "varbit.bounty_task_item_counter_2",
        "3" to "varbit.bounty_task_item_counter_3",
        "4" to "varbit.bounty_task_item_counter_4",
        "5" to "varbit.bounty_task_item_counter_5",
    )

private val PORT_TASK_DBCOLS: Map<String, String> =
    mapOf(
        "port_task:task_id" to "dbcol.port_task:task_id",
        "port_task:name" to "dbcol.port_task:name",
        "port_task:task_type" to "dbcol.port_task:task_type",
        "port_task:level_required" to "dbcol.port_task:level_required",
        "port_task:starting_port" to "dbcol.port_task:starting_port",
        "port_task:cargo_port" to "dbcol.port_task:cargo_port",
        "port_task:ending_port" to "dbcol.port_task:ending_port",
        "port_task:cancellable" to "dbcol.port_task:cancellable",
        "port_task:facilities_required" to "dbcol.port_task:facilities_required",
        "port_task:facilitites_recommended" to "dbcol.port_task:facilitites_recommended",
        "port_task:boat_combat_required" to "dbcol.port_task:boat_combat_required",
        "port_task:regular_combat_required" to "dbcol.port_task:regular_combat_required",
        "port_task:combat_recommended" to "dbcol.port_task:combat_recommended",
        "port_task:delivery_object" to "dbcol.port_task:delivery_object",
        "port_task:cargo" to "dbcol.port_task:cargo",
        "port_task:port_checkpoint" to "dbcol.port_task:port_checkpoint",
        "port_task:bounty_target_alive" to "dbcol.port_task:bounty_target_alive",
        "port_task:bounty_target_dead" to "dbcol.port_task:bounty_target_dead",
        "port_task:bounty_object" to "dbcol.port_task:bounty_object",
        "port_task:bounty_object_amount" to "dbcol.port_task:bounty_object_amount",
        "port_task:bounty_object_rarity" to "dbcol.port_task:bounty_object_rarity",
        "port_task:task_board_graphic" to "dbcol.port_task:task_board_graphic",
        "port_task:flavour_text" to "dbcol.port_task:flavour_text",
    )
