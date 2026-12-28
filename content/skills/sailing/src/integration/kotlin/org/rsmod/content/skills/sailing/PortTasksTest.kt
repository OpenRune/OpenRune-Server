@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import com.google.inject.AbstractModule
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.util.UncheckedType
import dtx.core.ArgMap
import dtx.rs.RSDropTable
import dtx.rs.objs
import io.mockk.every
import io.mockk.mockk
import net.rsprot.protocol.game.outgoing.interfaces.IfOpenSub
import net.rsprot.protocol.game.outgoing.inv.UpdateInvFull
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import net.rsprot.protocol.game.outgoing.sound.SynthSound
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.righthand
import org.rsmod.api.player.startInvTransmit
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.porttasks.PortTask
import org.rsmod.content.skills.sailing.porttasks.PortTaskCargo
import org.rsmod.content.skills.sailing.porttasks.PortTaskData
import org.rsmod.content.skills.sailing.porttasks.PortTaskSlot
import org.rsmod.content.skills.sailing.porttasks.PortTaskType
import org.rsmod.content.skills.sailing.porttasks.PortTasks
import org.rsmod.content.skills.sailing.scripts.CargoHoldScript
import org.rsmod.content.skills.sailing.scripts.PortTaskScript
import org.rsmod.content.skills.sailing.scripts.SailingLogScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class PortTasksTest {
    @Test
    fun GameTestState.`the cache's port tasks and their rewards resolve`() =
        runInjectedGameTest(DropTableRegistry::class, LootDependencies()) { drops ->
            val courier = PortTasks.all.filter { it.type == PortTaskType.Courier && it.real }
            assertTrue(courier.size > 50)
            for (task in courier) {
                assertTrue(task.crate > 0) { "${task.name} has no crate" }
                assertTrue(task.amount > 0) { "${task.name} has no amount" }
                assertNotNull(task.cargoPort)
                assertNotNull(task.destination)
                assertTrue(task.xp > 0) { "${task.name} has no XP" }
            }
            for (board in PortTaskData.boards.keys) {
                assertTrue(PortTasks.pool(board).size >= PortTasks.BOARD_SIZE) { "$board's pool is short" }
            }
            for (bag in PortTaskData.coinBags) {
                assertNotNull(ServerCacheManager.getItem(bag.asRSCM(RSCMType.OBJ)))
            }
            // The other size and port pairs have no loot on the Wiki.
            val awarded = PortTaskData.rewardBags.values.flatten().mapNotNull(drops::forObj)
            assertEquals(95, awarded.size)
            for (table in awarded) {
                repeat(100) {
                    val drop = table.roll(player, ArgMap()).toDropList().single()
                    assertNotNull(ServerCacheManager.getItem(drop.obj.asRSCM(RSCMType.OBJ)))
                    assertTrue(drop.count.first > 0)
                }
            }
        }

    @Test
    fun GameTestState.`a notice board's task is accepted into a free slot`() =
        runPortTest {
            val board = placeMapLoc(port.landing.translate(-1, 1), "loc.port_task_board_port_sarim")
            player.opLoc1(board)
            advanceUntil({ player.ui.containsModal("interface.port_task_board") }, timeoutTicks = 10)
            val offered = PortTasks.board(player, "port_sarim")
            assertEquals(PortTasks.BOARD_SIZE, offered.size)
            player.setBaseLevel("stat.sailing", 99)
            val index = 0

            val container = ServerCacheManager.fromComponent("component.port_task_board:container")
            player.ifButton(container, comsub = index * 6, op = IfButtonOp.Op1)
            advance(1)
            player.resumeCountDialog(1)
            advance(1)
            assertEquals(offered[index].id, PortTasks.slot(player, 0)?.taskId)
            assertMessageSent("You have accepted the <col=0090bc>${offered[index].name}</col> port task.")
        }

    @Test
    fun GameTestState.`the cargo port's ledger puts a task's crate in the player's hands`() =
        runPortTest {
            val task = sarimCourier()
            PortTasks.setSlot(player, 0, PortTaskSlot(task.id, 0, 0))
            player.opLoc1(ledger(port))
            advanceUntil({ PortTasks.heldCrate(player) != null }, timeoutTicks = 10)
            assertEquals(task.crate, player.righthand?.id)
            assertEquals(1, player.vars["varbit.sailing_carrying_cargo"])
            assertEquals(1, player.vars["varbit.port_task_last_cargo_taken"])
            assertEquals(PortTaskSlot(task.id, 1, 0), PortTasks.slot(player, 0))
        }

    @Test
    fun GameTestState.`the destination's ledger takes crates and the last one finishes the task`() =
        runPortTest {
            val task = PortTasks.all.first { it.type == PortTaskType.Courier && it.real && !it.noReward && it.amount > 1 }
            val destination = checkNotNull(task.destination)
            player.placeAt(destination.landing)
            PortTasks.setSlot(player, 0, PortTaskSlot(task.id, 2, 0))
            PortTaskCargo.carry(player, task.crate, 0)
            player.opLoc1(ledger(destination))
            advanceUntil({ PortTasks.heldCrate(player) == null }, timeoutTicks = 10)
            assertEquals(PortTaskSlot(task.id, 2, 1), PortTasks.slot(player, 0))
            assertEquals(0, player.vars["varbit.sailing_carrying_cargo"])
            advance(2)

            val xp = player.statMap.getFineXP("stat.sailing")
            PortTasks.setSlot(player, 0, PortTaskSlot(task.id, task.amount, task.amount - 1))
            PortTaskCargo.carry(player, task.crate, 0)
            assertEquals(1, player.vars["varbit.port_task_last_cargo_taken"])
            player.opLoc1(ledger(destination))
            advanceUntil({ PortTasks.slot(player, 0)?.delivered == task.amount }, timeoutTicks = 10)
            // The last crate counts on its own tick, no slot's any more but still in hand.
            assertEquals(task.crate, PortTasks.heldCrate(player))
            assertEquals(0, player.vars["varbit.port_task_last_cargo_taken"])
            assertEquals(1, player.vars["varbit.sailing_carrying_cargo"])
            assertEquals(listOf(LAST_CRATE_SOUND_DELAY), soundDelays("synth.put_down"))
            assertTrue(soundDelays("synth.sailing_coins_02").isEmpty())
            assertTrue(client.filterIsInstance<RunClientScript>().none { it.id == SCRIPT_ADD_CUSTOM_LOOT })

            // The next tick takes it, clears the task and pays.
            player.startInvTransmit(player.inv)
            player.startInvTransmit(player.worn)
            advance(1)
            assertNull(PortTasks.heldCrate(player))
            assertEquals(0, player.vars["varbit.port_task_last_cargo_taken"])
            assertEquals(0, player.vars["varbit.sailing_carrying_cargo"])
            assertEquals(1, soundDelays("synth.sailing_coins_02").size)
            assertTrue(soundDelays("synth.put_down").isEmpty())
            val bags = (PortTaskData.coinBags + PortTaskData.rewardBags.values.flatten()).map { it.asRSCM(RSCMType.OBJ) }
            val bag = player.inv.indices.mapNotNull { slot -> player.inv[slot]?.id?.takeIf { it in bags } }.single()
            val bagName = ServerCacheManager.getItem(bag)!!.name
            assertMessageSent(
                "You have finished the @sail_txt@${task.name}</col> port task and been given @sail_txt@1 x $bagName</col> as payment."
            )
            val (source, loot) =
                client.filterIsInstance<RunClientScript>().filter { it.id in LOOT_SCRIPTS }.also { scripts ->
                    assertEquals(LOOT_SCRIPTS, scripts.map { it.id })
                }.map { it.values }
            assertEquals(listOf(LOOT_SOURCE_PORT_TASKS, source[1], LOOT_SOURCE_TYPE, -1), source)
            assertEquals(listOf(LOOT_SOURCE_PORT_TASKS, source[1], bag, 1), loot)
            // As live: the box's text, the backpack and equipment, the loot tracker, the coins, then the box.
            val sent = client.outgoingMessages
            val firstScript = sent.indexOfFirst { it is RunClientScript && it.id in LOOT_SCRIPTS }
            val lastScript = sent.indexOfLast { it is RunClientScript && it.id in LOOT_SCRIPTS }
            for (inv in listOf(player.inv, player.worn)) {
                assertTrue(sent.indexOfLast { it is UpdateInvFull && it.inventoryId == inv.type.id } in 0 until firstScript)
            }
            val coins = sent.indexOfFirst { it is SynthSound && it.id == "synth.sailing_coins_02".asRSCM(RSCMType.SYNTH) }
            assertTrue(coins > lastScript)
            val logged = sent.indexOfFirst { it is MessageGame && "complete your courier task!" in it.message }
            assertTrue(logged in 0 until sent.indexOfFirst { it is UpdateInvFull })
            val box = sent.indexOfFirst { it is IfOpenSub && it.interfaceId == "interface.objectbox".asRSCM(RSCMType.INTERFACE) }
            assertTrue(box > coins)
            assertTrue(player.ui.containsModal("interface.objectbox"))
            assertNull(PortTasks.slot(player, 0))
            assertEquals(xp + task.xp * 10, player.statMap.getFineXP("stat.sailing"))
            assertEquals(1, player.vars["varp.port_tasks_completed"])
            assertEquals(1, player.vars["varbit.port_tasks_completed_today"])
        }

    @Test
    fun GameTestState.`a delivery cut short before its payment can't be cancelled and is paid once`() =
        runPortTest {
            val task = sarimCourier()
            PortTasks.setSlot(player, 0, PortTaskSlot(task.id, task.amount, task.amount))
            PortTaskCargo.carry(player, task.crate, 0)
            // Back online: the delivered crate is gone from the hands, and the task still owed.
            PortTaskCargo.restore(player)
            assertNull(PortTasks.heldCrate(player))
            assertEquals(0, player.vars["varbit.sailing_carrying_cargo"])
            assertNull(PortTaskCargo.cancel(player, 0, task.id))
            assertNotNull(PortTasks.slot(player, 0))
            val xp = player.statMap.getFineXP("stat.sailing")
            val master = spawnNpc(port.landing.translate(1, 0), ServerCacheManager.getNpc("npc.port_task_master_port_sarim".asRSCM(RSCMType.NPC))!!)
            player.opNpc3(master)
            advanceUntil({ PortTasks.slot(player, 0) == null }, timeoutTicks = 10)
            assertEquals(xp + task.xp * 10, player.statMap.getFineXP("stat.sailing"))
            advance(2)
            player.opNpc3(master)
            advance(3)
            assertEquals(1, player.vars["varp.port_tasks_completed"])
            assertEquals(xp + task.xp * 10, player.statMap.getFineXP("stat.sailing"))
        }

    @Test
    fun GameTestState.`every board always offers its guaranteed bounty`() = runGameTest {
        for (board in PortTasks.boardKeys) {
            val always = checkNotNull(PortTasks.guaranteed(board)) { "$board has no guaranteed bounty" }
            assertEquals(PortTaskType.Bounty, always.type)
            assertTrue(always in PortTasks.board(player, board)) { "$board's first board leaves out ${always.name}" }

            PortTasks.replaceOnBoard(player, always)
            val after = PortTasks.board(player, board)
            assertTrue(always in after) { "$board loses ${always.name} once it's done" }
            assertEquals(PortTasks.BOARD_SIZE, after.toSet().size)
        }
    }

    @Test
    fun GameTestState.`a board saved without its guaranteed bounty gets it`() = runGameTest {
        val board = PortTasks.boardKeys.first()
        val always = checkNotNull(PortTasks.guaranteed(board))
        val others = PortTasks.pool(board).filter { it != always }.take(PortTasks.BOARD_SIZE)
        player.attr[PortTasks.BOARDS_ATTR] = others.map { it.row }.toMutableList()
        val offered = PortTasks.board(player, board)
        assertTrue(always in offered)
        assertEquals(PortTasks.BOARD_SIZE, offered.toSet().size)
    }

    @Test
    fun GameTestState.`a crate isn't taken at a port it isn't for`() =
        runPortTest {
            val task = sarimCourier()
            PortTasks.setSlot(player, 0, PortTaskSlot(task.id, 1, 0))
            val elsewhere = SailingPorts.all.first { it != port && it != task.destination && it.id == "catherby" }
            player.placeAt(elsewhere.landing)
            PortTaskCargo.carry(player, task.crate, 0)
            player.opLoc1(ledger(elsewhere))
            advanceUntil({ "This cargo isn't for delivery here." in client.mapOf(MessageGame::message) }, timeoutTicks = 10)
            assertEquals(task.crate, PortTasks.heldCrate(player))
        }

    @Test
    fun GameTestState.`a ledger with nothing for the player says so`() =
        runPortTest {
            player.opLoc1(ledger(port))
            advanceUntil({ player.ui.containsModal("interface.messagebox") || player.activeCoroutine != null }, timeoutTicks = 10)
            assertNull(PortTasks.heldCrate(player))
            assertEquals(0, player.vars["varbit.sailing_carrying_cargo"])
        }

    @Test
    fun GameTestState.`a crate can't be taken off and is confiscated on a teleport`() =
        runPortTest {
            val task = sarimCourier()
            PortTasks.setSlot(player, 0, PortTaskSlot(task.id, 1, 0))
            PortTaskCargo.carry(player, task.crate, 0)
            advance(2)
            player.telejump(CoordGrid(3222, 3218, 0))
            advanceUntil({ PortTasks.heldCrate(player) == null }, timeoutTicks = 5)
            assertMessageSent("Your cargo has been confiscated by the S.W.A.T. team.")
            assertEquals(0, PortTasks.slot(player, 0)?.taken)
        }

    @Test
    fun GameTestState.`a port master cancels a task and hands over kept rewards`() =
        runPortTest {
            val task = sarimCourier()
            PortTasks.setSlot(player, 0, PortTaskSlot(task.id, 1, 0))
            PortTaskCargo.carry(player, task.crate, 0)
            val master = spawnNpc(port.landing.translate(1, 0), ServerCacheManager.getNpc("npc.port_task_master_port_sarim".asRSCM(RSCMType.NPC))!!)

            player.opNpc4(master)
            advanceUntil({ player.activeCoroutine != null }, timeoutTicks = 10)
            player.activeCoroutine?.resumeWith(ResumePauseButtonInput("component.chatmenu:options", 1))
            assertMessageSent("You have cancelled the <col=0090bc>${task.name}</col> port task.")
            assertNull(PortTasks.slot(player, 0))
            assertNull(PortTasks.heldCrate(player))
            advance(1)

            player.attr[PortTasks.UNCLAIMED_ATTR] = mutableListOf(PortTaskData.coinBags[0].asRSCM(RSCMType.OBJ))
            player.opNpc3(master)
            advanceUntil({ player.inv[0] != null }, timeoutTicks = 10)
            assertEquals(PortTaskData.coinBags[0].asRSCM(RSCMType.OBJ), player.inv[0]?.id)
            assertTrue(PortTasks.unclaimed(player).isEmpty())
        }

    @Test
    fun GameTestState.`a port coin bag opens into coins`() =
        runPortTest {
            player.inv[0] = InvObj(PortTaskData.coinBags[2].asRSCM(RSCMType.OBJ), 1)
            player.withProtectedAccess { opHeld1(0) }
            advance(1)
            val coins = player.inv.indices.sumOf { slot -> player.inv[slot]?.takeIf { it.id == COINS }?.count ?: 0 }
            assertTrue(coins in 2400..3600)
            assertTrue(player.inv.indices.none { player.inv[it]?.id == PortTaskData.coinBags[2].asRSCM(RSCMType.OBJ) })
        }

    @Test
    fun GameTestState.`a port reward bag opens into its table's loot`() =
        runPortTest(TenSapphiresBag()) {
            player.inv[0] = InvObj(REWARD_BAG.asRSCM(RSCMType.OBJ), 1)
            player.withProtectedAccess { opHeld1(0) }
            advance(1)
            val loot = player.inv.indices.mapNotNull { player.inv[it] }.single()
            assertEquals("obj.cert_uncut_sapphire".asRSCM(RSCMType.OBJ), loot.id)
            assertEquals(10, loot.count)
        }

    @Test
    fun GameTestState.`a port reward bag stays shut without room for its loot`() =
        runPortTest(TenSapphiresBag()) {
            // Opening one of two bags frees no slot.
            player.inv[0] = InvObj(REWARD_BAG.asRSCM(RSCMType.OBJ), 2)
            for (slot in 1 until player.inv.size) {
                player.inv[slot] = InvObj("obj.bones".asRSCM(RSCMType.OBJ), 1)
            }
            val before = player.inv.indices.map { player.inv[it] }
            player.withProtectedAccess { opHeld1(0) }
            val sent = client.mapOf(MessageGame::message).toMutableList()
            advance(1)
            sent += client.mapOf(MessageGame::message)
            assertTrue("You don't have enough inventory space." in sent) { sent.toString() }
            assertEquals(before, player.inv.indices.map { player.inv[it] })
        }

    @Test
    fun GameTestState.`a crate taken from the hold stays in the hands down the gangplank`() =
        runInjectedGameTest(SailingBoats::class, LootDependencies(), SailingScript::class, CargoHoldScript::class, PortTaskScript::class) {
            boats ->
            boats.sailable = SailableCheck { _, _, level -> level == 0 }
            preparePort()
            PlayerBoats.add(player, 1, BoatType.Raft, port)
            val gangplank = placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim")
            player.opLoc1(gangplank)
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            checkNotNull(boats.boatOf(player))

            val task = sarimCourier()
            PortTasks.setSlot(player, 0, PortTaskSlot(task.id, 1, 0))
            PortTaskCargo.carry(player, task.crate, 0)
            advance(3)

            player.opLoc1(gangplank)
            advanceUntil({ player.worldEntity == null }, timeoutTicks = 10)
            advance(3)

            assertEquals(task.crate, PortTasks.heldCrate(player))
            assertMessageNotSent("Your cargo has been confiscated by the S.W.A.T. team.")
        }

    @Test
    fun GameTestState.`a crate goes into a boat's cargo hold and back into the hands`() =
        runInjectedGameTest(SailingBoats::class, LootDependencies(), SailingScript::class, CargoHoldScript::class, PortTaskScript::class) {
            boats ->
            boats.sailable = SailableCheck { _, _, level -> level == 0 }
            preparePort()
            PlayerBoats.add(player, 1, BoatType.Raft, port)
            CargoHold.inventory(player, 1).let { hold -> hold.indices.forEach { hold[it] = null } }
            player.opLoc1(placeMapLoc(port.gangplank, "loc.sailing_gangplank_port_sarim"))
            advanceUntil({ player.worldEntity != null }, timeoutTicks = 10)
            val boat = checkNotNull(boats.boatOf(player))

            val task = sarimCourier()
            PortTasks.setSlot(player, 0, PortTaskSlot(task.id, 1, 0))
            PortTaskCargo.carry(player, task.crate, 0)

            val (hotspot, facility) = BoatFacilities.built(player, 1, boat.type).entries.first { it.value.isCargoHold }
            val type = checkNotNull(ServerCacheManager.getObject(facility.loc))
            val loc = checkNotNull(findLoc(boat.deck(hotspot.tile), type))
            player.opLoc1(BoundLocInfo(loc, type))
            advanceUntil({ PortTasks.heldCrate(player) == null }, timeoutTicks = 10)
            val hold = CargoHold.inventory(player, 1)
            assertEquals(task.crate, hold[0]?.id)
            advance(2)

            player.opLoc1(BoundLocInfo(loc, type))
            advanceUntil({ player.ui.containsModal("interface.sailing_boat_cargohold") }, timeoutTicks = 10)
            val items = ServerCacheManager.fromComponent("component.sailing_boat_cargohold:items")
            player.ifButton(items, comsub = 0, op = IfButtonOp.Op1)
            advance(1)
            assertEquals(task.crate, PortTasks.heldCrate(player))
            assertNull(hold[0])
        }

    @Test
    fun GameTestState.`the captain's log shows held tasks and cancels one`() =
        runInjectedGameTest(DropTableRegistry::class, LootDependencies(), PortTaskScript::class, SailingLogScript::class) {
            preparePort()
            val task = sarimCourier()
            PortTasks.setSlot(player, 0, PortTaskSlot(task.id, 0, 0))
            player.inv[0] = InvObj("obj.sailing_log".asRSCM(RSCMType.OBJ), 1)
            player.withProtectedAccess { opHeld4(0) }
            advance(1)
            assertTrue(player.ui.containsOverlay("interface.sailing_log"))
            assertEquals(1, player.vars["varbit.sailing_log_tab_opened"])

            val log = "interface.sailing_log".asRSCM(RSCMType.INTERFACE) shl 16
            player.ifButton(ServerCacheManager.fromComponent(log or 16), comsub = 0, op = IfButtonOp.Op1)
            advance(1)
            assertEquals(1, player.vars["varbit.sailing_port_task_opened_slot"])

            player.setVarBit("varbit.sailing_port_task_cancel_warning_disabled", 1)
            player.ifButton(ServerCacheManager.fromComponent(log or 25), comsub = -1, op = IfButtonOp.Op1)
            advance(1)
            assertMessageSent("You have cancelled the <col=0090bc>${task.name}</col> port task.")
            assertNull(PortTasks.slot(player, 0))
        }

    private fun GameTestScope.soundDelays(synth: String): List<Int> =
        client.filterIsInstance<SynthSound>().filter { it.id == synth.asRSCM(RSCMType.SYNTH) }.map { it.delay }

    private fun sarimCourier(): PortTask =
        PortTasks.all.first {
            it.type == PortTaskType.Courier && it.cargoPort == port && it.level <= 1 && !it.noReward && it.destination != port
        }

    private fun GameTestScope.ledger(at: SailingPort): BoundLocInfo {
        val name = at.id.removePrefix("the_").let { if (at.id == "the_summer_shore") at.id else it }
        return placeMapLoc(at.landing.translate(0, 1), LOC_DOCK_LOADING_BAY_LEDGER_TABLE.getValue("$name"))
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))

    private fun GameTestScope.preparePort() {
        val ports = SailingPorts.all.filter { PortTasks.all.any { task -> task.cargoPort == it || task.destination == it } }
        for (each in ports + port) {
            for (tile in listOf(each.landing, each.gangplank, each.landing.translate(-1, 1), each.landing.translate(1, 1))) {
                allocZoneCollision(tile)
            }
        }
        val mooring = port.mooring(BoatType.Raft)
        for (dx in -32..32 step 8) {
            for (dz in -32..32 step 8) {
                allocZoneCollision(CoordGrid((mooring.fineX shr 7) + dx, (mooring.fineZ shr 7) + dz, 0))
            }
        }
        allocZoneCollision(CoordGrid(3222, 3218, 0))
        player.placeAt(port.landing)
        player.setBaseLevel("stat.sailing", 1)
        player.clearInv()
    }

    private fun GameTestState.runPortTest(
        loot: AbstractModule = LootDependencies(),
        body: GameTestScope.() -> Unit,
    ) =
        runInjectedGameTest(DropTableRegistry::class, loot, PortTaskScript::class) {
            preparePort()
            body()
        }

    /** The drop tables, with nothing but ten noted sapphires in [REWARD_BAG]. */
    private class TenSapphiresBag : AbstractModule() {
        override fun configure() {
            val table =
                RSDropTable(
                    tableIdentifier = "Ten sapphires",
                    objs = objs(REWARD_BAG),
                    mainTable = rsPlayerWeightedTable { 1 weight "obj.cert_uncut_sapphire" count 10 },
                )
            val drops =
                mockk<DropTableRegistry> {
                    every { forObj(any()) } returns null
                    every { forObj(REWARD_BAG) } returns table
                }
            bind(DropTableRegistry::class.java).toInstance(drops)
        }
    }

    private companion object {
        const val REWARD_BAG = "obj.port_task_lootsack_t0_cairn_isle"
        const val COINS = 995
        const val SCRIPT_ADD_CUSTOM_LOOT = 7198
        val LOOT_SCRIPTS = listOf(7197, SCRIPT_ADD_CUSTOM_LOOT)
        const val LAST_CRATE_SOUND_DELAY = 15
        const val LOOT_SOURCE_PORT_TASKS = 134
        const val LOOT_SOURCE_TYPE = 15
    }
}

private val LOC_DOCK_LOADING_BAY_LEDGER_TABLE: Map<String, String> =
    mapOf(
        "aldarin" to "loc.dock_loading_bay_ledger_table_aldarin",
        "deposit" to "loc.dock_loading_bay_ledger_table_deposit",
        "entrana" to "loc.dock_loading_bay_ledger_table_entrana",
        "jatizso" to "loc.dock_loading_bay_ledger_table_jatizso",
        "ardougne" to "loc.dock_loading_bay_ledger_table_ardougne",
        "catherby" to "loc.dock_loading_bay_ledger_table_catherby",
        "hosidius" to "loc.dock_loading_bay_ledger_table_hosidius",
        "red_rock" to "loc.dock_loading_bay_ledger_table_red_rock",
        "rellekka" to "loc.dock_loading_bay_ledger_table_rellekka",
        "withdraw" to "loc.dock_loading_bay_ledger_table_withdraw",
        "brimhaven" to "loc.dock_loading_bay_ledger_table_brimhaven",
        "etceteria" to "loc.dock_loading_bay_ledger_table_etceteria",
        "lands_end" to "loc.dock_loading_bay_ledger_table_lands_end",
        "neitiznot" to "loc.dock_loading_bay_ledger_table_neitiznot",
        "cairn_isle" to "loc.dock_loading_bay_ledger_table_cairn_isle",
        "lunar_isle" to "loc.dock_loading_bay_ledger_table_lunar_isle",
        "musa_point" to "loc.dock_loading_bay_ledger_table_musa_point",
        "piscatoris" to "loc.dock_loading_bay_ledger_table_piscatoris",
        "port_sarim" to "loc.dock_loading_bay_ledger_table_port_sarim",
        "port_tyras" to "loc.dock_loading_bay_ledger_table_port_tyras",
        "prifddinas" to "loc.dock_loading_bay_ledger_table_prifddinas",
        "pandemonium" to "loc.dock_loading_bay_ledger_table_pandemonium",
        "corsair_cove" to "loc.dock_loading_bay_ledger_table_corsair_cove",
        "port_khazard" to "loc.dock_loading_bay_ledger_table_port_khazard",
        "port_roberts" to "loc.dock_loading_bay_ledger_table_port_roberts",
        "sunset_coast" to "loc.dock_loading_bay_ledger_table_sunset_coast",
        "deepfin_point" to "loc.dock_loading_bay_ledger_table_deepfin_point",
        "ruins_of_unkah" to "loc.dock_loading_bay_ledger_table_ruins_of_unkah",
        "port_piscarilius" to "loc.dock_loading_bay_ledger_table_port_piscarilius",
        "the_summer_shore" to "loc.dock_loading_bay_ledger_table_the_summer_shore",
        "civitas_illa_fortis" to "loc.dock_loading_bay_ledger_table_civitas_illa_fortis",
        "void_knights_outpost" to "loc.dock_loading_bay_ledger_table_void_knights_outpost",
    )
