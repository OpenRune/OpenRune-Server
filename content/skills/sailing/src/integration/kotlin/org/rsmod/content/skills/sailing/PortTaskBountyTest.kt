@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.random.FixedRandom
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.porttasks.PortTask
import org.rsmod.content.skills.sailing.porttasks.PortTaskBounties
import org.rsmod.content.skills.sailing.porttasks.PortTaskSlot
import org.rsmod.content.skills.sailing.porttasks.PortTaskType
import org.rsmod.content.skills.sailing.porttasks.PortTasks
import org.rsmod.content.skills.sailing.scripts.PortTaskScript
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class PortTaskBountyTest {
    @Test
    fun GameTestState.`every bounty names a sea creature, its part, how many and how rare`() = runGameTest {
        val bounties = PortTasks.all.filter { it.type == PortTaskType.Bounty && it.real && it.bountyCreature > 0 }
        assertTrue(bounties.size > 20) { "${bounties.size} bounties" }
        for (task in bounties) {
            val creature = checkNotNull(PortTaskBounties.creatureOf(task)) { "${task.name}: npc ${task.bountyCreature}" }
            checkNotNull(ServerCacheManager.getItem(task.bountyPart)) { "${task.name}: part ${task.bountyPart}" }
            assertTrue(task.bountyAmount in 1..100) { "${task.name}: ${task.bountyAmount}" }
            assertTrue(task.bountyRarity >= 1) { task.name }
            assertTrue(PortTaskBounties.xp(task) > 0) { task.name }
            assertTrue(task.bountyPart in PortTaskBounties.parts(creature)) { task.name }
        }
        // The slot's varbits hold the most parts any bounty asks for.
        val most = bounties.maxBy { it.bountyAmount }
        PortTasks.setSlot(player, 0, PortTaskSlot(most.id, 0, most.bountyAmount))
        assertEquals(most.bountyAmount, PortTasks.slot(player, 0)?.delivered)
        PortTasks.setSlot(player, 0, PortTaskSlot(most.id, 0, 0))
        assertEquals(most.bountyAmount, player.vars["varbit.bounty_task_item_counter_1"])
        PortTasks.setSlot(player, 0, null)
        assertTrue("synth.sotn_muspah_unique_loot_02".asRSCM(RSCMType.SYNTH) == 6765)
    }

    @Test
    fun GameTestState.`a bounty counts its parts down, and a port master pays for them`() =
        runInjectedGameTest(DropTableRegistry::class, LootDependencies(), PortTaskScript::class) {
            preparePort()
            val task = tern()
            val part = task.bountyPart
            // A slot holds every part a bounty asks for, and the counter shows what's left.
            PortTasks.setSlot(player, 0, PortTaskSlot(task.id, 0, task.bountyAmount))
            assertEquals(task.bountyAmount, PortTasks.slot(player, 0)?.delivered)
            PortTasks.setSlot(player, 0, PortTaskSlot(task.id, 0, 0))
            assertEquals(task.bountyAmount, player.vars["varbit.bounty_task_item_counter_1"])

            // Parts already carried count when it's taken.
            player.clearInv()
            player.inv[0] = InvObj(part, 1)
            PortTaskBounties.accepted(player, 0)
            assertEquals(task.bountyAmount - 1, player.vars["varbit.bounty_task_item_counter_1"])

            // Each part harvested counts down, with its message.
            val creature = checkNotNull(PortTaskBounties.creatureOf(task))
            assertEquals(0, PortTaskBounties.unfinished(player, creature))
            repeat(task.bountyAmount - 1) {
                val line = PortTaskBounties.collect(player, 0, player.displayName)
                assertTrue(line!!.endsWith("has harvested 1x ${PortTaskBounties.itemName(part)}."))
            }
            assertEquals(0, player.vars["varbit.bounty_task_item_counter_1"])
            assertNull(PortTaskBounties.unfinished(player, creature))

            // Short of parts, the port master has nothing; with them, the XP and as many coins.
            val master =
                spawnNpc(port.landing.translate(1, 0), ServerCacheManager.getNpc("npc.port_task_master_port_sarim".asRSCM(RSCMType.NPC))!!)
            player.opNpc3(master)
            advance(3)
            assertNotNull(PortTasks.slot(player, 0))

            player.inv[0] = InvObj(part, task.bountyAmount)
            val xp = player.statMap.getXP("stat.sailing")
            player.opNpc3(master)
            advanceUntil({ PortTasks.slot(player, 0) == null }, timeoutTicks = 10)
            assertNull(player.inv[0]?.takeIf { it.id == part })
            assertEquals(xp + PortTaskBounties.xp(task), player.statMap.getXP("stat.sailing"))
            assertEquals(PortTaskBounties.xp(task), player.inv.indices.sumOf { i -> player.inv[i]?.takeIf { it.id == COINS }?.count ?: 0 })
            assertMessageSent("You have finished the <col=0090bc>${task.name}</col> port task.")
        }

    @Test
    fun GameTestState.`a harvest rolls the part only for a bounty that wants one`() = runGameTest {
        val task = tern()
        val creature = checkNotNull(PortTaskBounties.creatureOf(task))
        player.clearInv()
        assertNull(PortTaskBounties.roll(player, creature, FixedRandom(0)))
        PortTasks.setSlot(player, 0, PortTaskSlot(task.id, 0, 0))
        assertEquals(0 to task.bountyPart, PortTaskBounties.roll(player, creature, FixedRandom(0)))
        if (task.bountyRarity > 1) assertNull(PortTaskBounties.roll(player, creature, FixedRandom(1)))
        // Someone else's share of the damage takes the same share of the chance.
        assertNull(PortTaskBounties.roll(player, creature, FixedRandom(0), damageShare = 0.0))
    }

    @Test
    fun GameTestState.`a port master keeps the bounty and its parts when the coins fit nowhere`() =
        runInjectedGameTest(DropTableRegistry::class, LootDependencies(), PortTaskScript::class) {
            preparePort()
            val task = tern()
            PortTasks.setSlot(player, 0, PortTaskSlot(task.id, 0, 0))
            repeat(task.bountyAmount) { PortTaskBounties.collect(player, 0, player.displayName) }

            // The parts sit in the cargo hold; a full pack and a full bank both hold coins near the cap.
            val hold = CargoHold.inventory(player, 1)
            hold[0] = InvObj(task.bountyPart, task.bountyAmount)
            val nearlyCapped = InvObj(COINS, Int.MAX_VALUE - 1)
            player.fillInv()
            player.inv[0] = nearlyCapped
            val bank = player.invMap.getOrPut("inv.bank")
            player.fillInv(inv = bank)
            bank[0] = nearlyCapped

            val master =
                spawnNpc(port.landing.translate(1, 0), ServerCacheManager.getNpc("npc.port_task_master_port_sarim".asRSCM(RSCMType.NPC))!!)
            player.opNpc3(master)
            advance(5)
            assertNotNull(PortTasks.slot(player, 0))
            assertEquals(InvObj(task.bountyPart, task.bountyAmount), hold[0])
            assertEquals(nearlyCapped, player.inv[0])
            assertEquals(nearlyCapped, bank[0])

            // With room in the pack, the same claim takes the parts and pays.
            player.inv[0] = null
            player.opNpc3(master)
            advanceUntil({ PortTasks.slot(player, 0) == null }, timeoutTicks = 10)
            assertNull(hold[0])
            assertEquals(PortTaskBounties.xp(task), player.inv.indices.sumOf { i -> player.inv[i]?.takeIf { it.id == COINS }?.count ?: 0 })
        }

    /** The Pandemonium tern bounty (rsprox: 5 tern beaks), or the first bounty with a part. */
    private fun tern(): PortTask =
        PortTasks.all
            .filter { it.type == PortTaskType.Bounty && it.bountyCreature > 0 && it.bountyAmount > 1 }
            .let { all -> all.firstOrNull { PortTaskBounties.itemName(it.bountyPart).contains("beak", true) } ?: all.first() }

    private fun GameTestScope.preparePort() {
        for (tile in listOf(port.landing, port.gangplank, port.landing.translate(1, 0), port.landing.translate(1, 1))) {
            allocZoneCollision(tile)
        }
        player.placeAt(port.landing)
        player.setBaseLevel("stat.sailing", 99)
        player.setCurrentLevel("stat.sailing", 99)
    }

    private val port: SailingPort
        get() = checkNotNull(SailingPorts.byShipwright("npc.sailing_shipwright_port_sarim"))

    private companion object {
        const val COINS = 995
    }
}
