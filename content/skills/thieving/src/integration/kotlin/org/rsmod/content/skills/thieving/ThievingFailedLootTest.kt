package org.rsmod.content.skills.thieving

import com.google.inject.AbstractModule
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.game.seq.EntitySeq
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class ThievingFailedLootTest {
    @Test
    fun GameTestState.`a stall theft that finds no room gives nothing, no xp and no restock`() =
        runThievingTest {
            val stall = placeMapLoc(TARGET, "loc.rag_market_stall")
            fillAllButOneSlot()
            val xp = player.statMap.getFineXP(THIEVING)

            player.opLoc2(stall)
            advanceUntil({ player.isAccessProtected })
            player.inv.set(SLOT_COUNT - 1, InvObj(BONES, 1))
            advanceUntil({ !player.isAccessProtected })

            assertMessageSent(NO_SPACE)
            assertAllBones()
            assertEquals(xp, player.statMap.getFineXP(THIEVING))
            assertExists(stall)
        }

    @Test
    fun GameTestState.`two thieves on one stall only pay whoever empties it`() =
        runThievingTest {
            val stall = placeMapLoc(TARGET, "loc.rag_market_stall")
            val rival = registerPlayer(coords = RIVAL)
            rival.clearAllInvs()
            rival.setBaseLevel(THIEVING, 99)
            rival.setCurrentLevel(THIEVING, 99)

            player.opLoc2(stall)
            rival.opLoc2(stall)
            advance(ticks = 8)

            val thieves = listOf(player, rival)
            assertEquals(1, thieves.count { it.statMap.getFineXP(THIEVING) > 0 })
            assertEquals(1, thieves.count { thief -> thief.inv.objs.any { it != null } })
        }

    @Test
    fun GameTestState.`a pickpocket pouch that finds no room is not granted and gives no xp`() =
        runThievingTest {
            val man = spawnTarget("npc.man")
            fillAllButOneSlot()
            val xp = player.statMap.getFineXP(THIEVING)
            random.next = 0

            player.opNpc3(man)
            advanceUntil({ player.isAccessProtected })
            player.inv.set(SLOT_COUNT - 1, InvObj(BONES, 1))
            advanceUntil({ !player.isAccessProtected })

            assertMessageSent(NO_SPACE)
            assertAllBones()
            assertEquals(0, player.inv.count(CITIZEN_POUCH))
            assertEquals(xp, player.statMap.getFineXP(THIEVING))
        }

    @Test
    fun GameTestState.`opening one pouch of a stack with no room for coins changes nothing`() =
        runThievingTest {
            player.inv.set(0, InvObj(CITIZEN_POUCH, 2))
            for (slot in 1 until SLOT_COUNT) {
                player.inv.set(slot, InvObj(BONES, 1))
            }

            openPouch(slot = 0, all = false)

            assertMessageSent(NO_SPACE)
            assertEquals(InvObj(CITIZEN_POUCH, 2), player.inv[0])
            assertEquals(0, player.inv.count(COINS))
        }

    @Test
    fun GameTestState.`opening a pouch whose coins overflow the stack changes nothing`() =
        runThievingTest {
            player.inv.set(0, InvObj(CITIZEN_POUCH, 1))
            player.inv.set(1, InvObj(COINS, Int.MAX_VALUE))

            openPouch(slot = 0, all = true)

            assertMessageSent(NO_SPACE)
            assertEquals(InvObj(CITIZEN_POUCH, 1), player.inv[0])
            assertEquals(InvObj(COINS, Int.MAX_VALUE), player.inv[1])
        }

    @Test
    fun GameTestState.`opening the last pouch turns it into coins in its own slot`() =
        runThievingTest {
            player.inv.set(0, InvObj(CITIZEN_POUCH, 1))
            for (slot in 1 until SLOT_COUNT) {
                player.inv.set(slot, InvObj(BONES, 1))
            }

            openPouch(slot = 0, all = true)

            assertEquals(InvObj(COINS, 3), player.inv[0])
        }

    @Test
    fun GameTestState.`opening all of a pouch stack pays every pouch onto the coin stack`() =
        runThievingTest {
            player.inv.set(0, InvObj(CITIZEN_POUCH, 5))
            player.inv.set(1, InvObj(COINS, 100))

            openPouch(slot = 0, all = true)

            assertEquals(0, player.inv.count(CITIZEN_POUCH))
            assertEquals(115, player.inv.count(COINS))
            assertMessageSent("You open all of the pouches and receive a total of 15 coins.")
        }

    @Test
    fun GameTestState.`a caught guard swings with the stun and turns back a tick after it`() =
        runThievingTest {
            val guard = spawnTarget("npc.fai_varrock_guard_captain02")
            val seq = catchPickpocket(guard)

            assertEquals("seq.human_sword_stab".asRSCM(RSCMType.SEQ), seq())
            assertMessageNotSent(STUNNED)
            advance()
            assertMessageSent(STUNNED)
            assertEquals(player.slotId, guard.faceEntity.playerSlot)
            advance()
            assertNotEquals(player.slotId, guard.faceEntity.playerSlot)
        }

    @Test
    fun GameTestState.`a caught man swings back`() = runThievingTest {
        val man = spawnTarget("npc.man3")
        val seq = catchPickpocket(man)

        assertEquals("seq.human_unarmedpunch".asRSCM(RSCMType.SEQ), seq())
    }

    @Test
    fun GameTestState.`a caught citizen outside the swing categories does not animate`() =
        runThievingTest {
            val citizen = spawnTarget("npc.ardougnian_male1")
            val seq = catchPickpocket(citizen)

            assertEquals(EntitySeq.NULL.id, seq())
        }

    @Test
    fun GameTestState.`a caught wealthy citizen swings back`() = runThievingTest {
        val citizen = spawnTarget("npc.varlamore_wealthy_citizen_a")
        val seq = catchPickpocket(citizen) { player.opNpc1(citizen) }

        assertEquals("seq.human_unarmedpunch".asRSCM(RSCMType.SEQ), seq())
    }

    @Test
    fun GameTestState.`a caught Master Farmer turns without swinging`() = runThievingTest {
        val farmer = spawnTarget("npc.master_farmer_1")
        val seq = catchPickpocket(farmer)

        assertEquals(EntitySeq.ZERO.id, seq())
    }

    @Test
    fun GameTestState.`an interrupted catch does not leave the target facing the player`() =
        runThievingTest {
            val guard = spawnTarget("npc.fai_varrock_guard_captain02")
            catchPickpocket(guard)

            player.cancelActiveCoroutine()
            advance(ticks = 2)

            assertMessageNotSent(STUNNED)
            assertNotEquals(player.slotId, guard.faceEntity.playerSlot)
        }

    /** Fails a pickpocket and stops on the stun tick; returns the npc's last played sequence. */
    private fun GameTestScope.catchPickpocket(
        npc: Npc,
        pickpocket: () -> Unit = { player.opNpc3(npc) },
    ): () -> Int {
        var seq = 0
        eventBus.subscribeUnbound(GameLifecycle.LateCycle::class.java) {
            seq = npc.pendingSequence.id
        }
        // Declines the rogue double, then loses every later roll.
        repeat(4) { random.next = 99 }
        pickpocket()
        advanceUntil({ npc.faceEntity.playerSlot == player.slotId }, timeoutTicks = 10)
        return { seq }
    }

    private fun GameTestState.runThievingTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(DropTableRegistry::class, DropTableModule, ThievingScript::class) {
            player.clearAllInvs()
            player.setBaseLevel(THIEVING, 99)
            player.setCurrentLevel(THIEVING, 99)
            body()
        }

    private fun GameTestScope.spawnTarget(npc: String) =
        spawnNpc(TARGET, ServerCacheManager.getNpc(npc)!!).also {
            allocZoneCollision(TARGET)
        }

    private fun GameTestScope.fillAllButOneSlot() {
        for (slot in 0 until SLOT_COUNT - 1) {
            player.inv.set(slot, InvObj(BONES, 1))
        }
    }

    private fun GameTestScope.assertAllBones() {
        for (slot in 0 until SLOT_COUNT) {
            assertEquals(InvObj(BONES, 1), player.inv[slot])
        }
    }

    private fun GameTestScope.openPouch(slot: Int, all: Boolean) {
        player.withProtectedAccess { if (all) opHeld1(slot) else opHeld2(slot) }
    }

    private object DropTableModule : AbstractModule() {
        override fun configure() {
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
        }
    }

    private companion object {
        val TARGET = CoordGrid(0, 50, 50, 0, 1)
        val RIVAL = CoordGrid(0, 50, 50, 1, 1)
        const val THIEVING = "stat.thieving"
        const val BONES = "obj.bones"
        const val COINS = "obj.coins"
        const val CITIZEN_POUCH = "obj.pickpocket_coin_pouch_citizen"
        const val NO_SPACE = "You don't have enough inventory space."
        const val SLOT_COUNT = 28
        const val STUNNED = "You've been stunned!"
    }
}
