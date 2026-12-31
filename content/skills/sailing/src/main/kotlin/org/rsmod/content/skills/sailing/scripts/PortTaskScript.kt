package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfSubType
import dtx.core.ArgMap
import jakarta.inject.Inject
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.random.Random
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.input.ResumePCountDialogInput
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpWorn1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.skills.sailing.BoatFacilities
import org.rsmod.content.skills.sailing.BoatLeft
import org.rsmod.content.skills.sailing.BoatLeftReason
import org.rsmod.content.skills.sailing.BoatType
import org.rsmod.content.skills.sailing.CargoHold
import org.rsmod.content.skills.sailing.KegBonuses
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.SailingPort
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.porttasks.PortTask
import org.rsmod.content.skills.sailing.porttasks.PortTaskBounties
import org.rsmod.content.skills.sailing.porttasks.PortTaskCargo
import org.rsmod.content.skills.sailing.porttasks.PortTaskData
import org.rsmod.content.skills.sailing.porttasks.PortTaskRewards
import org.rsmod.content.skills.sailing.porttasks.PortTaskSlot
import org.rsmod.content.skills.sailing.porttasks.PortTaskType
import org.rsmod.content.skills.sailing.porttasks.PortTasks
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Port tasks' courier work (OSRS Wiki, Courier tasks; live captures). A port's notice board offers
 * the player eight of its tasks; one accepted fills a task slot. The cargo port's ledger table
 * puts a task's crate in the player's hands, a boat's cargo hold can keep crates, and the
 * destination's ledger table takes them in, the last one finishing the task for Sailing XP and a
 * port coin or reward bag. A port master hands over rewards a full inventory kept back and
 *
 * A crate in the hands can't be put away anywhere but a hold or a ledger table; outside a port
 * it is confiscated after 22 ticks, and at once on a teleport (Wiki).
 */
class PortTaskScript
@Inject
constructor(
    private val boats: SailingBoats,
    private val npcRepo: NpcRepository,
    private val players: PlayerList,
    private val dropRegistry: DropTableRegistry,
) : PluginScript() {
    /** The board each player last opened, by its port key. */
    private val openBoards = HashMap<Player, String>()

    /** Crate carriers: ticks spent outside a port (-1 inside) and where they stood last tick. */
    private val carriers = HashMap<Player, Carrier>()

    private var spawnedMasters = false

    override fun ScriptContext.startup() {
        // Reads their cache data now, so that missing data stops the boot.
        listOf(PortTaskBounties, PortTaskCargo, PortTasks)

        for (board in PortTaskData.boards.keys) {
            val loc = boardLoc(board) ?: continue
            onOpLoc1(loc) {
                with(Charting) { chartUsedAt(PORT_SARIM_BOARD, it.loc.coords) }
                openBoard(board)
            }
        }
        onIfModalButton("component.port_task_board:container") { clickBoard(it) }

        onOpLoc1(LEDGER_WITHDRAW) { takeCargo(it.loc.coords, TakeMode.Choose) }
        onOpLoc2(LEDGER_WITHDRAW) { takeCargo(it.loc.coords, TakeMode.Last) }
        onOpLoc3(LEDGER_WITHDRAW) { takeCargo(it.loc.coords, TakeMode.Any) }
        onOpLoc1(LEDGER_DEPOSIT) { depositCargo(it.loc.coords) }

        for (hold in holdCargoVariants()) {
            onOpLoc1(hold) { depositHeld() }
        }

        for (crate in PortTasks.crates) {
            val name = RSCM.getReverseMapping(RSCMType.OBJ, crate)
            onOpWorn1(name) { mes(CANNOT_REMOVE) }
        }

        for (master in MASTERS) {
            onOpNpc3(master.npc) { claimRewards(it.npc) }
            onOpNpc4(master.npc) { cancelTask(it.npc) }
        }

        for ((size, bag) in PortTaskData.coinBags.withIndex()) {
            onOpHeld1(bag) { openCoinBag(it.slot, bag, size) }
        }
        for (bags in PortTaskData.rewardBags.values) {
            for (bag in bags) {
                onOpHeld1(bag) { openRewardBag(it.slot, bag) }
            }
        }

        onPlayerLogin {
            PortTasks.sendSlotsUnlocked(player)
            PortTasks.sendCounters(player)
            PortTaskCargo.restore(player)
            if (PortTasks.heldCrate(player) != null) {
                carriers[player] = Carrier(player.coords)
            }
        }
        onPlayerLogout {
            openBoards.remove(player)
            carriers.remove(player)
            lastTaken.remove(player.userId)
        }
        onEvent<GameLifecycle.StartCycle> { cycle() }
        onEvent<BoatLeft> {
            if (reason == BoatLeftReason.Disembarked) {
                carriers[player]?.last = player.coords
            }
        }
    }

    /* The notice board */

    private fun boardLoc(board: String): String? =
        listOf(board, board.removePrefix("the_"))
            .mapNotNull { LOC_PORT_TASK_BOARD[it] }
            .firstOrNull { runCatching { it.asRSCM(RSCMType.LOC) }.isSuccess }

    private fun ProtectedAccess.openBoard(board: String) {
        val tasks = PortTasks.board(player, board)
        openBoards[player] = board
        PortTasks.sendSlotsUnlocked(player)
        runClientScript(SCRIPT_MAINMODAL_OPEN, -1, -3)
        ifOpenMainModal(BOARD)
        runClientScript(SCRIPT_BOARD_INIT, *tasks.map { it.row }.toTypedArray())
        ifSetEvents("component.port_task_board:container", 0 until PortTasks.BOARD_SIZE * CHILDREN_PER_TASK, IfEvent.Op1)
    }

    /** A click on a task opens its details; their Accept answers the count dialog with 1. */
    private suspend fun ProtectedAccess.clickBoard(event: IfModalButton) {
        val board = openBoards[player] ?: return
        val task = PortTasks.board(player, board).getOrNull(event.comsub / CHILDREN_PER_TASK) ?: return
        ifOpenSub(TASK_INFO, "component.port_task_board:popup", IfSubType.Overlay)
        runClientScript(SCRIPT_TASK_INFO, "component.port_task_board:popup".asRSCM(RSCMType.COMPONENT), task.row, 0, 0)
        val answer = coroutine.pause(ResumePCountDialogInput::class).count
        ifCloseSub(TASK_INFO)
        if (answer != 1 || !player.ui.containsModal(BOARD)) {
            return
        }
        val refused = refusal(task)
        if (refused != null) {
            mes(refused)
            return
        }
        val free = (0 until PortTasks.slotLimit(player)).first { PortTasks.slot(player, it) == null }
        PortTasks.setSlot(player, free, PortTaskSlot(task.id, 0, 0))
        PortTaskBounties.accepted(player, free)
        mes("You have accepted the ${blue(task.name)} port task.")
        openBoard(board)
    }

    private fun ProtectedAccess.refusal(task: PortTask): String? {
        if (player.statBase(SAILING) < task.level) {
            return "You need a Sailing level of ${task.level} to take on this task."
        }
        val held = PortTasks.slots(player)
        if (held.any { it?.taskId == task.id }) {
            return "You have already accepted this task."
        }
        if ((0 until PortTasks.slotLimit(player)).none { held[it] == null }) {
            return "You can't take on any more port tasks right now."
        }
        return null
    }

    /* The ledger table */

    private enum class TakeMode {
        Choose,
        Last,
        Any,
    }

    /** The held courier tasks with a crate still to collect at [port], as slot index to slot. */
    private fun collectable(player: Player, port: SailingPort): List<Pair<Int, PortTaskSlot>> =
        PortTasks.slots(player).withIndex().mapNotNull { (index, slot) ->
            val task = slot?.task ?: return@mapNotNull null
            if (task.type != PortTaskType.Courier || task.cargoPort != port || slot.taken >= task.amount) {
                return@mapNotNull null
            }
            index to slot
        }

    /**
     * Take-cargo asks which when crates of more than one held task are here; Take-any-cargo takes
     * one of them at random; Take-last-cargo takes the last-taken task's crate, or acts as
     * Take-cargo.
     */
    private suspend fun ProtectedAccess.takeCargo(at: CoordGrid, mode: TakeMode) {
        if (PortTasks.heldCrate(player) != null || !PortTaskCargo.handsFree(player)) {
            mesbox(HANDS_FULL)
            return
        }
        val port = PortTasks.portNear(at)
        val options = port?.let { collectable(player, it) }.orEmpty()
        if (port == null || options.isEmpty()) {
            mesbox(NO_CARGO)
            return
        }
        val chosen =
            when (mode) {
                TakeMode.Last -> options.firstOrNull { it.first == lastTaken[player.userId] }
                TakeMode.Any -> options.random()
                TakeMode.Choose -> null
            }
        if (chosen != null || options.size == 1) {
            take(chosen ?: options[0])
            return
        }
        val pick = choose(WHICH_CARGO, options.map { (_, slot) -> cargoOption(slot.task!!) }) ?: return
        val (index, slot) = options[pick]
        // Hands and slots may have changed while the menu was open.
        if (PortTasks.heldCrate(player) != null || !PortTaskCargo.handsFree(player)) {
            return
        }
        if (PortTasks.slot(player, index) != slot) {
            return
        }
        take(index to slot)
    }

    /** The slot of the task each online player last took a crate for, by user id. */
    private val lastTaken = HashMap<Long, Int>()

    /** Each payment's own loot tracker event. */
    private var lootKey = 1

    private suspend fun ProtectedAccess.take(pick: Pair<Int, PortTaskSlot>) {
        val (index, slot) = pick
        val task = slot.task ?: return
        val taken = slot.copy(taken = slot.taken + 1)
        PortTasks.setSlot(player, index, taken)
        lastTaken[player.userId] = index
        pickupFeedback()
        carry(task.crate, index)
        val name = PortTasks.crateName(task.crate)
        objbox(RSCM.getReverseMapping(RSCMType.OBJ, task.crate), "You pick up a $name.${moreToGo(task.amount - taken.taken, "collect")}")
    }

    private fun ProtectedAccess.pickupFeedback() {
        anim(SEQ_PICKUP)
        soundSynth(SOUND_PUT_DOWN)
    }

    private fun ProtectedAccess.carry(crate: Int, index: Int) {
        PortTaskCargo.carry(player, crate, index)
        carriers[player] = Carrier(player.coords)
    }

    private fun putDown(player: Player) {
        PortTaskCargo.putDown(player)
        carriers.remove(player)
    }

    /** "Crate of bananas (The Pandemonium).": a crate and where it goes. */
    private fun cargoOption(task: PortTask): String {
        val name = PortTasks.crateName(task.crate).replaceFirstChar { it.uppercase() }
        return "$name (${task.destination?.name ?: "?"})."
    }

    private suspend fun ProtectedAccess.depositCargo(at: CoordGrid) {
        val crate = PortTasks.heldCrate(player) ?: return
        val port = PortTasks.portNear(at)
        val slots = PortTasks.slots(player)
        val index =
            slots.indices.firstOrNull { i ->
                val slot = slots[i] ?: return@firstOrNull false
                val task = slot.task ?: return@firstOrNull false
                task.crate == crate && task.destination == port && slot.delivered < slot.taken
            }
        if (index == null) {
            if (returnable(crate, port) < 0) {
                mes(NOT_HERE)
                return
            }
            if (player.vars[DEPOSIT_WARNING_DISMISSED] != 0) {
                returnToSource(crate, port)
                return
            }
            mesbox(depositWarning(crate))
            val choice =
                choose(DEPOSIT_TITLE, listOf("Yes.", "Yes, and don't ask again.", "No.")) ?: return
            if (choice == 1) {
                player.setVarbit(DEPOSIT_WARNING_DISMISSED, 1)
            }
            if (choice <= 1) {
                returnToSource(crate, port)
            }
            return
        }
        val slot = slots[index]!!
        val task = slot.task!!
        val delivered = slot.copy(delivered = slot.delivered + 1)
        PortTasks.setSlot(player, index, delivered)
        if (delivered.unpaid) {
            PortTaskCargo.clearSlot(player)
            anim(SEQ_PICKUP)
            soundSynth(SOUND_PUT_DOWN, delay = LAST_CRATE_SOUND_DELAY)
            delay(1)
            complete(index, task)
            return
        }
        pickupFeedback()
        putDown(player)
        val name = PortTasks.crateName(crate)
        val obj = RSCM.getReverseMapping(RSCMType.OBJ, crate)
        objbox(obj, "You deliver the $name.${moreToGo(task.amount - delivered.delivered, "deliver")}")
    }

    /** The carried crate's slot when [port] is where it was picked up and it is still owed, or -1. */
    private fun ProtectedAccess.returnable(crate: Int, port: SailingPort?): Int {
        val index = PortTaskCargo.carriedSlot(player)
        val slot = PortTasks.slot(player, index.coerceAtLeast(0))?.takeIf { index >= 0 } ?: return -1
        val task = slot.task ?: return -1
        val owed = task.crate == crate && task.cargoPort == port && slot.taken > slot.delivered
        return if (task.type == PortTaskType.Courier && owed) index else -1
    }

    private suspend fun ProtectedAccess.returnToSource(crate: Int, port: SailingPort?) {
        if (PortTasks.heldCrate(player) != crate) {
            return
        }
        val index = returnable(crate, port)
        if (index < 0) {
            return
        }
        val slot = PortTasks.slot(player, index) ?: return
        PortTasks.setSlot(player, index, slot.copy(taken = slot.taken - 1))
        putDown(player)
        pickupFeedback()
        objbox(RSCM.getReverseMapping(RSCMType.OBJ, crate), "You deposit the ${PortTasks.crateName(crate)}.")
    }

    private fun depositWarning(crate: Int): String =
        "Are you sure you wish to deposit the ${PortTasks.crateName(crate)} here? If you obtained this cargo " +
            "from a different port, you will have to return to that port to re-acquire it."

    /** The tick after the last crate it leaves the hands, and the task is paid. */
    private suspend fun ProtectedAccess.complete(index: Int, task: PortTask) {
        putDown(player)
        settle(index, task)
        player.afterInventoryUpdates { soundSynth(SOUND_COMPLETE) }
        val obj = RSCM.getReverseMapping(RSCMType.OBJ, task.crate)
        val name = PortTasks.crateName(task.crate)
        val done = if (task.questDelivery) "." else " and complete your courier task!"
        objboxAfterInventory(obj, "You deliver the $name$done")
    }

    /**
     * Pays for a delivered task: Sailing XP, a coin or reward bag (or kept for a port master when
     * the inventory is full), sometimes shark paint, the completion counts and a new task on the
     * board in its place.
     */
    private fun ProtectedAccess.settle(index: Int, task: PortTask) {
        PortTasks.setSlot(player, index, null)
        statAdvance(SAILING, KegBonuses.sailingXp(player, task.xp.toDouble()))
        var bag: String? = null
        var bagInPack = false
        if (!task.noReward) {
            bag = PortTaskRewards.bagFor(task, Random) { dropRegistry.forObj(it) != null }
            bagInPack = give(bag)
            if (Random.nextInt(SHARK_PAINT_CHANCE) == 0) {
                give(SHARK_PAINT)
            }
        }
        countCompletion()
        PortTasks.replaceOnBoard(player, task)
        if (task.questDelivery) {
            return
        }
        mes(paymentMessage(task, bag, bagInPack))
        if (bag != null && bagInPack) {
            val key = lootKey++
            val loot = bag.asRSCM(RSCMType.OBJ)
            player.afterInventoryUpdates {
                ClientScripts.lootTrackerAddCustomSource(player, LOOT_SOURCE_PORT_TASKS, key, LOOT_SOURCE_TYPE)
                ClientScripts.lootTrackerAddCustomLoot(player, LOOT_SOURCE_PORT_TASKS, key, loot, 1)
            }
        }
    }

    private fun paymentMessage(task: PortTask, bag: String?, inPack: Boolean): String {
        val finished = "You have finished the $SAIL_TXT${task.name}</col> port task"
        if (bag == null) return "$finished."
        val name = ServerCacheManager.getItem(bag.asRSCM(RSCMType.OBJ))?.name ?: return "$finished."
        if (!inPack) return "$finished. Your $name is waiting for you with the port master."
        return "$finished and been given ${SAIL_TXT}1 x $name</col> as payment."
    }

    /**
     * Gives a reward, or keeps it for the port master's Claim-rewards when there's no room. True
     * when it went into the pack.
     */
    private fun ProtectedAccess.give(obj: String): Boolean {
        if (invAdd(inv, obj, 1).success) {
            return true
        }
        val unclaimed = PortTasks.unclaimed(player)
        unclaimed += obj.asRSCM(RSCMType.OBJ)
        player.attr[PortTasks.UNCLAIMED_ATTR] = unclaimed
        return false
    }

    /** Tasks completed in all and today (the day's count restarts at midnight UTC). */
    private fun ProtectedAccess.countCompletion() {
        val today = LocalDate.now(ZoneOffset.UTC).toEpochDay().toInt()
        val sameDay = (player.attr[PortTasks.COMPLETED_DAY_ATTR] as Number?)?.toInt() == today
        player.attr[PortTasks.COMPLETED_DAY_ATTR] = today
        player.portTasksCompleted += 1
        player.setVarbit(COMPLETED_TODAY, if (sameDay) player.vars[COMPLETED_TODAY] + 1 else 1)
    }

    /* The cargo hold */

    private fun holdCargoVariants(): Set<String> =
        BoatType.entries
            .flatMap { type -> BoatFacilities.hotspots(type).flatMap { it.allowed } }
            .filter { it.isCargoHold }
            .mapNotNull { ServerCacheManager.getObject(it.loc) }
            .flatMap { it.multiLoc.toList() }
            .filter { it > 0 }
            .mapNotNull { ServerCacheManager.getObject(it) }
            .filter { it.actions.getOpOrNull(0) == "Deposit-held" }
            .map { it.internalName }
            .toSet()

    /** Deposit-held: the crate in the player's hands goes into the hold, and the line a tick later. */
    private suspend fun ProtectedAccess.depositHeld() {
        val boat = boats.boatAboard(player) ?: return
        val crate = PortTasks.heldCrate(player) ?: return
        val hold = CargoHold.inventory(boat.owner, boat.slot)
        val capacity = BoatFacilities.cargoCapacity(boat.owner, boat.slot, boat.type)
        if (CargoHold.store(hold, capacity, player.worn, crate, 1) != 1) {
            mes(HOLD_FULL)
            return
        }
        anim(SEQ_PICKUP)
        PortTaskCargo.released(player)
        carriers.remove(player)
        delay(1)
        soundSynth(SOUND_DEPOSIT)
        mes("You deposit some cargo into the cargo hold.")
    }

    /* Port masters */

    private suspend fun ProtectedAccess.claimRewards(npc: Npc) {
        val settled = settleDelivered()
        val handedIn = handInBounties() || settled
        val unclaimed = PortTasks.unclaimed(player)
        if (unclaimed.isEmpty() && handedIn) {
            startDialogue(npc) { chatNpc(neutral, "Thanks, sailor. Here's your payment.") }
            return
        }
        if (unclaimed.isEmpty()) {
            startDialogue(npc) {
                chatNpc(neutral, "According to my records, you don't have any port task rewards to claim.")
            }
            return
        }
        val kept = ArrayList<Int>()
        for (obj in unclaimed) {
            if (!invAdd(inv, RSCM.getReverseMapping(RSCMType.OBJ, obj), 1).success) {
                kept += obj
            }
        }
        player.attr[PortTasks.UNCLAIMED_ATTR] = kept
        startDialogue(npc) { chatNpc(neutral, "Thanks, sailor. Here's your payment.") }
    }

    /** Pays for delivered courier tasks whose settling was cut short, by a logout for one. */
    private fun ProtectedAccess.settleDelivered(): Boolean {
        var any = false
        for ((index, slot) in PortTasks.slots(player).withIndex()) {
            val task = slot?.task ?: continue
            if (task.type != PortTaskType.Courier || !task.real || slot.delivered < task.amount) continue
            settle(index, task)
            any = true
        }
        return any
    }

    /**
     * Finished bounties handed in: the parts from the pack, then
     * the holds; the creature's bounty XP and as many coins, rarely shark paint.
     */
    private fun ProtectedAccess.handInBounties(): Boolean {
        var any = false
        for ((index, slot) in PortTasks.slots(player).withIndex()) {
            val task = slot?.task ?: continue
            if (task.type != PortTaskType.Bounty || PortTaskBounties.remaining(slot) > 0) continue
            if (PortTaskBounties.carried(player, task.bountyPart) < task.bountyAmount) continue
            val xp = PortTaskBounties.xp(task)
            val paid = PortTaskBounties.claim(player, task.bountyPart, task.bountyAmount) { xp <= 0 || payCoins(xp) }
            if (!paid) {
                mes("You need room in your inventory or bank for the ${blue(task.name)} payment.")
                continue
            }
            PortTasks.setSlot(player, index, null)
            statAdvance(SAILING, KegBonuses.sailingXp(player, xp.toDouble()))
            if (Random.nextInt(SHARK_PAINT_CHANCE) == 0) {
                give(SHARK_PAINT)
            }
            countCompletion()
            PortTasks.replaceOnBoard(player, task)
            mes("You have finished the ${blue(task.name)} port task.")
            any = true
        }
        if (any) soundSynth(SOUND_COMPLETE)
        return any
    }

    /** Coins into the pack, or the bank when the pack has no room for them; false if neither can. */
    private fun ProtectedAccess.payCoins(amount: Int): Boolean {
        if (invAdd(inv, COINS, amount).success) return true
        if (invAdd(bank, COINS, amount).success) {
            mes("The coins have been sent to your bank.")
            return true
        }
        return false
    }

    private suspend fun ProtectedAccess.cancelTask(npc: Npc) {
        val held =
            PortTasks.slots(player).withIndex().mapNotNull { (index, slot) ->
                val task = slot?.task ?: return@mapNotNull null
                if (!task.cancellable || slot.unpaid) null else index to task
            }
        if (held.isEmpty()) {
            startDialogue(npc) {
                chatNpc(neutral, "I'm afraid you don't have any assigned tasks for me to cancel.")
            }
            return
        }
        val pick = choose("Cancel which task?", held.map { it.second.name } + "Never mind") ?: return
        val (index, task) = held.getOrNull(pick) ?: return
        cancel(index, task)
    }

    /** Drops a held task and its crates: in the player's hands and in their boats' holds. */
    private fun ProtectedAccess.cancel(index: Int, task: PortTask) {
        val cancelled = PortTaskCargo.cancel(player, index, task.id) ?: return
        mes("You have cancelled the ${blue(cancelled.name)} port task.")
    }

    /** Port masters stand where the recordings show them; the map data has only some. */
    private fun spawnMasters() {
        for (master in MASTERS) {
            val type = runCatching { master.npc.asRSCM(RSCMType.NPC) }.getOrNull() ?: continue
            val nearby =
                (-1..1).flatMap { dx ->
                    (-1..1).flatMap { dz ->
                        npcRepo.findAll(ZoneKey.from(master.coords.translate(dx * 8, dz * 8))).toList()
                    }
                }
            if (nearby.any { it.type.id == type }) {
                continue
            }
            // A zone the map never loaded (a test world) has nowhere to put one.
            runCatching { npcRepo.add(Npc(master.npc, master.coords), Int.MAX_VALUE) }
        }
    }

    /* Bags */

    private fun ProtectedAccess.openCoinBag(slot: Int, bag: String, size: Int) {
        if (inv[slot]?.id != bag.asRSCM(RSCMType.OBJ)) {
            return
        }
        val (min, max) = PortTaskRewards.COINS[size]
        val coins = Random.nextInt(min, max + 1)
        inv[slot] = inv[slot]!!.let { if (it.count > 1) it.copy(count = it.count - 1) else null }
        if (!invAdd(inv, "obj.coins", coins).success) {
            invAdd(inv, bag, 1, slot = slot)
            mes("You don't have enough inventory space.")
            return
        }
        mes("You open the bag and find ${"%,d".format(coins)} coins.")
    }

    private fun ProtectedAccess.openRewardBag(slot: Int, bag: String) {
        if (inv[slot]?.id != bag.asRSCM(RSCMType.OBJ)) {
            return
        }
        val drop = dropRegistry.forObj(bag)?.roll(player, ArgMap())?.toDropList()?.firstOrNull()
        if (drop == null) {
            // The cache has size and port pairs no task awards.
            mes("This reward bag has no supported loot table.")
            return
        }
        val obj = drop.obj
        val count = drop.count.random()
        inv[slot] = inv[slot]!!.let { if (it.count > 1) it.copy(count = it.count - 1) else null }
        if (!invAdd(inv, obj, count).success) {
            invAdd(inv, bag, 1, slot = slot)
            mes("You don't have enough inventory space.")
            return
        }
        val name = ServerCacheManager.getItem(obj.asRSCM(RSCMType.OBJ))?.name ?: obj
        mes("You open the bag and find ${"%,d".format(count)} x $name.")
    }

    /* Carrying a crate outside a port */

    private class Carrier(var last: CoordGrid, var outside: Int = -1)

    private fun cycle() {
        if (!spawnedMasters) {
            spawnedMasters = true
            spawnMasters()
        }
        // A crate can reach the hands from a ledger table or a cargo hold; watch whoever holds one.
        for (player in players) {
            if (player !in carriers && PortTasks.heldCrate(player) != null) {
                carriers[player] = Carrier(player.coords)
            }
        }
        val iterator = carriers.entries.iterator()
        while (iterator.hasNext()) {
            val (player, carrier) = iterator.next()
            if (PortTasks.heldCrate(player) == null) {
                iterator.remove()
                continue
            }
            val aboard = boats.boatAboard(player) != null
            val moved = player.coords
            // A jump no step, stair or ladder makes is a teleport: the crate is confiscated on landing.
            if (!aboard && carrier.last.chebyshevDistance(moved) > TELEPORT_JUMP) {
                confiscate(player)
                iterator.remove()
                continue
            }
            carrier.last = moved
            val inPort = aboard || (moved.level == 0 && PortTasks.portNear(moved) != null)
            when {
                inPort -> carrier.outside = -1
                carrier.outside < 0 -> {
                    carrier.outside = 0
                    player.mes(LEAVING)
                }
                ++carrier.outside >= GRACE_TICKS -> {
                    confiscate(player)
                    iterator.remove()
                }
            }
        }
    }

    /** The crate goes back to its task, so the cargo port hands out another. */
    private fun confiscate(player: Player) {
        val crate = PortTasks.heldCrate(player) ?: return
        PortTaskCargo.writeOff(player, crate)
        PortTaskCargo.putDown(player)
        player.mes(CONFISCATED)
    }

    /* Helpers */

    /** A menu of two to five choices (the last page's); the picked index, or null. */
    private suspend fun ProtectedAccess.choose(title: String, options: List<String>): Int? {
        var picked: Int? = null
        startDialogue {
            picked =
                when (options.size) {
                    1 -> 0
                    2 -> choice2(options[0], 0, options[1], 1, title = title)
                    3 -> choice3(options[0], 0, options[1], 1, options[2], 2, title = title)
                    4 -> choice4(options[0], 0, options[1], 1, options[2], 2, options[3], 3, title = title)
                    else -> choice5(options[0], 0, options[1], 1, options[2], 2, options[3], 3, options[4], 4, title = title)
                }
        }
        return picked
    }

    private fun blue(text: String): String = "<col=0090bc>$text</col>"

    private fun moreToGo(left: Int, verb: String): String =
        when {
            left <= 0 -> ""
            left == 1 -> " There is one more crate of this type to $verb."
            else -> " There are ${NUMBER_WORDS.getOrElse(left) { left.toString() }} more crates of this type to $verb."
        }

    private data class Master(val npc: String, val coords: CoordGrid)

    private companion object {
        const val PORT_SARIM_BOARD = "generic_board_port_sarim"

        const val SAILING = "stat.sailing"
        const val BOARD = "interface.port_task_board"
        const val TASK_INFO = "interface.port_task_info"
        const val SCRIPT_MAINMODAL_OPEN = 2524
        const val SCRIPT_BOARD_INIT = 8912
        const val SCRIPT_TASK_INFO = 8900

        /** The board's children are six a task. */
        const val CHILDREN_PER_TASK = 6

        const val LEDGER_WITHDRAW = "loc.dock_loading_bay_ledger_table_withdraw"
        const val LEDGER_DEPOSIT = "loc.dock_loading_bay_ledger_table_deposit"

        const val SEQ_PICKUP = "seq.human_pickuptable"
        const val SOUND_PUT_DOWN = "synth.put_down"
        const val SOUND_COMPLETE = "synth.sailing_coins_02"
        const val LAST_CRATE_SOUND_DELAY = 15
        const val SAIL_TXT = "@sail_txt@"
        const val SOUND_DEPOSIT = "synth.sailing_deposit_cargo_ui"

        /** "Port Tasks" in the loot tracker's list of sources (enum 4976). */
        const val LOOT_SOURCE_PORT_TASKS = 134

        /** The type a courier task's payment is registered with in live captures (rev 242). */
        const val LOOT_SOURCE_TYPE = 15

        const val SHARK_PAINT = "obj.sailing_paint_shark"
        const val SHARK_PAINT_CHANCE = 36
        const val COINS = "obj.coins"

        const val DEPOSIT_WARNING_DISMISSED = "varbit.port_task_loading_bay_warning_dismissed"
        const val COMPLETED_TODAY = "varbit.port_tasks_completed_today"

        const val GRACE_TICKS = 22
        const val TELEPORT_JUMP = 16

        const val HANDS_FULL = "You cannot pick up any cargo as your hands are full."
        const val NO_CARGO = "There is no cargo available for you to collect here."
        const val WHICH_CARGO = "Which cargo would you like to take?"
        const val NOT_HERE = "This cargo isn't for delivery here."
        const val DEPOSIT_TITLE = "Deposit the cargo?"
        const val HOLD_FULL = "Your cargo hold is too full to hold any more cargo."
        const val CANNOT_REMOVE = "You can't remove the cargo. You'll need to find a safe place to put it down first."
        const val LEAVING =
            "You're leaving port with some cargo. If you do not return it, it will be confiscated by the " +
                "shipwright wizard's autonomous tracking unit."
        const val CONFISCATED = "Your cargo has been confiscated by the S.W.A.T. team."

        val NUMBER_WORDS = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten")

        /** Where the port masters stand. */
        val MASTERS =
            listOf(
                Master("npc.port_task_master_port_sarim", CoordGrid(3029, 3195, 0)),
                Master("npc.port_task_master_musa_point", CoordGrid(2954, 3149, 0)),
                Master("npc.port_task_master_pandemonium", CoordGrid(3060, 2985, 0)),
                Master("npc.port_task_master_catherby", CoordGrid(2799, 3415, 0)),
                Master("npc.port_task_master_entrana", CoordGrid(2875, 3338, 0)),
                Master("npc.port_task_master_ardougne", CoordGrid(2672, 3270, 0)),
                Master("npc.port_task_master_brimhaven", CoordGrid(2771, 3225, 0)),
                Master("npc.port_task_master_port_khazard", CoordGrid(2683, 3162, 0)),
                Master("npc.port_task_master_corsair_cove", CoordGrid(2579, 2849, 0)),
                Master("npc.port_task_master_ruins_of_unkah", CoordGrid(3148, 2827, 0)),
                Master("npc.port_task_master_port_piscarillius", CoordGrid(1837, 3689, 0)),
                Master("npc.port_task_master_civitas_illa_fortis", CoordGrid(1779, 3145, 0)),
                Master("npc.port_task_master_rellekka", CoordGrid(2630, 3698, 0)),
                Master("npc.port_task_master_lands_end", CoordGrid(1504, 3408, 0)),
                Master("npc.port_task_master_hosidius", CoordGrid(1724, 3463, 0)),
                Master("npc.port_task_master_cairn_isle", CoordGrid(2757, 2950, 0)),
                Master("npc.port_task_master_sunset_coast", CoordGrid(1513, 2977, 0)),
                Master("npc.port_task_master_the_summer_shore", CoordGrid(3172, 2369, 0)),
                Master("npc.port_task_master_aldarin", CoordGrid(1448, 2968, 0)),
                Master("npc.port_task_master_void_knights_outpost", CoordGrid(2653, 2674, 0)),
                Master("npc.port_task_master_port_roberts", CoordGrid(1866, 3307, 0)),
                Master("npc.port_task_master_red_rock", CoordGrid(2803, 2511, 0)),
                Master("npc.port_task_master_etceteria", CoordGrid(2614, 3845, 0)),
                Master("npc.port_task_master_port_tyras", CoordGrid(2152, 3122, 0)),
                Master("npc.port_task_master_deepfin_point", CoordGrid(1927, 2760, 0)),
                Master("npc.port_task_master_jatizso", CoordGrid(2404, 3788, 0)),
                Master("npc.port_task_master_neitiznot", CoordGrid(2309, 3772, 0)),
                Master("npc.port_task_master_prifddinas", CoordGrid(2171, 3329, 0)),
                Master("npc.port_task_master_piscatoris", CoordGrid(2313, 3692, 0)),
                Master("npc.port_task_master_lunar_isle", CoordGrid(2147, 3879, 0)),
            )
    }
}

private var Player.portTasksCompleted by intVarp("varp.port_tasks_completed")

private val LOC_PORT_TASK_BOARD: Map<String, String> =
    mapOf(
        "aldarin" to "loc.port_task_board_aldarin",
        "ardougne" to "loc.port_task_board_ardougne",
        "catherby" to "loc.port_task_board_catherby",
        "red_rock" to "loc.port_task_board_red_rock",
        "rellekka" to "loc.port_task_board_rellekka",
        "brimhaven" to "loc.port_task_board_brimhaven",
        "etceteria" to "loc.port_task_board_etceteria",
        "lands_end" to "loc.port_task_board_lands_end",
        "lunar_isle" to "loc.port_task_board_lunar_isle",
        "musa_point" to "loc.port_task_board_musa_point",
        "port_sarim" to "loc.port_task_board_port_sarim",
        "port_tyras" to "loc.port_task_board_port_tyras",
        "prifddinas" to "loc.port_task_board_prifddinas",
        "pandemonium" to "loc.port_task_board_pandemonium",
        "corsair_cove" to "loc.port_task_board_corsair_cove",
        "port_khazard" to "loc.port_task_board_port_khazard",
        "port_roberts" to "loc.port_task_board_port_roberts",
        "deepfin_point" to "loc.port_task_board_deepfin_point",
        "ruins_of_unkah" to "loc.port_task_board_ruins_of_unkah",
        "port_piscarilius" to "loc.port_task_board_port_piscarilius",
        "the_summer_shore" to "loc.port_task_board_the_summer_shore",
        "civitas_illa_fortis" to "loc.port_task_board_civitas_illa_fortis",
        "void_knights_outpost" to "loc.port_task_board_void_knights_outpost",
    )
