package org.rsmod.content.minigames.mixology

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.entity.Player
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class VesselTransactionTest : MixologyTransactionTestBase() {
    private val mox = MixologyPastes.MOX
    private val aga = MixologyPastes.AGA
    private val lye = MixologyPastes.LYE

    private fun Player.fillAalVessel() {
        pullLever(aga.letter)
        pullLever(lye.letter)
        pullLever(aga.letter)
    }

    private fun Player.stock(moxAmount: Int, agaAmount: Int, lyeAmount: Int) {
        setMixologyVar(mox.availableVarbit, moxAmount)
        setMixologyVar(aga.availableVarbit, agaAmount)
        setMixologyVar(lye.availableVarbit, lyeAmount)
    }

    private fun Player.stockLevels(): List<Int> = MixologyPastes.ALL.map { mixologyVar(it.availableVarbit) }

    private fun aalName(): String = checkNotNull(MixologyPotions.unfinishedOfIndex(AAL)).internalName

    private fun Player.snapshot(): List<Any?> =
        listOf(inv.objs.toList(), stockLevels(), mixerSlots(), vesselReady)

    @Test
    fun `three pulls resolve the letter multiset to the potion index`() {
        val player = newPlayer()
        player.fillAalVessel()
        assertEquals(listOf(aga.letter, lye.letter, aga.letter), player.mixerSlots())
        assertEquals(AAL, player.vesselReady)
    }

    @Test
    fun `a fourth pull pushes the oldest out and re-resolves the potion`() {
        val player = newPlayer()
        player.fillAalVessel()
        player.pullLever(mox.letter)
        assertEquals(listOf(mox.letter, aga.letter, lye.letter), player.mixerSlots())
        assertEquals(MixologyPotions.rates().first { it.mox == 1 && it.aga == 1 && it.lye == 1 }.index, player.vesselReady)
    }

    @Test
    fun `fewer than three pulls leave the vessel empty`() {
        val player = newPlayer()
        player.pullLever(aga.letter)
        player.pullLever(lye.letter)
        assertEquals(0, player.vesselReady)
        assertEquals(VesselResult.Empty, player.takeFromVessel())
    }

    @Test
    fun `taking spends exactly the paste for the letters and a repeat click gives nothing`() {
        val player = newPlayer()
        player.stock(0, 25, 15)
        player.fillAalVessel()
        val first = player.takeFromVessel()
        assertTrue(first is VesselResult.Taken)
        assertEquals(1, player.inv.count(aalName()))
        assertEquals(listOf(0, 5, 5), player.stockLevels())
        assertEquals(listOf(0, 0, 0), player.mixerSlots())
        val before = player.snapshot()
        assertEquals(VesselResult.Empty, player.takeFromVessel())
        assertEquals(before, player.snapshot())
        assertEquals(1, player.inv.count(aalName()))
    }

    @Test
    fun `exact paste is enough and leaves the hopper empty`() {
        val player = newPlayer()
        player.stock(0, 20, 10)
        player.fillAalVessel()
        assertTrue(player.takeFromVessel() is VesselResult.Taken)
        assertEquals(listOf(0, 0, 0), player.stockLevels())
    }

    @Test
    fun `a full inventory refuses the take and changes nothing`() {
        val player = newPlayer()
        player.stock(0, 20, 10)
        player.fillAalVessel()
        player.fillWith("obj.bronze_dagger")
        val before = player.snapshot()
        repeat(2) {
            assertEquals(VesselResult.NoSpace, player.takeFromVessel())
            assertEquals(before, player.snapshot())
        }
        player.inv.set(0, null)
        assertTrue(player.takeFromVessel() is VesselResult.Taken)
        assertEquals(1, player.inv.count(aalName()))
        assertEquals(27, player.inv.count("obj.bronze_dagger"))
    }

    @Test
    fun `short paste reports each shortfall and changes nothing`() {
        val player = newPlayer()
        player.stock(0, 12, 4)
        player.fillAalVessel()
        val before = player.snapshot()
        assertEquals(VesselResult.Missing(listOf(0, 8, 6)), player.takeFromVessel())
        assertEquals(before, player.snapshot())
    }

    @Test
    fun `too low a level refuses the take and a boost allows it`() {
        val required = MixologyPotions.levelOf(checkNotNull(MixologyPotions.unfinishedOfIndex(AAL)))
        val player = newPlayer(herblore = required - 1)
        player.stock(0, 20, 10)
        player.fillAalVessel()
        val before = player.snapshot()
        assertEquals(VesselResult.LevelTooLow(required), player.takeFromVessel())
        assertEquals(before, player.snapshot())
        player.statMap.setCurrentLevel("stat.herblore", required.toByte())
        assertTrue(player.takeFromVessel() is VesselResult.Taken)
    }

    @Test
    fun `a stale vessel varbit with empty slots cannot mint a potion`() {
        val player = newPlayer()
        player.stock(0, 20, 10)
        player.vesselReady = AAL
        repeat(2) {
            assertEquals(VesselResult.Empty, player.takeFromVessel())
            assertEquals(0, player.inv.count(aalName()))
            assertEquals(listOf(0, 20, 10), player.stockLevels())
        }
    }

    private companion object {
        const val AAL = 6
    }
}
