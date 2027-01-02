package org.rsmod.content.minigames.mixology

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class DigweedTransactionTest : MixologyTransactionTestBase() {
    private val patch = MixologyHerbPatches.ALL.first()

    private fun unfinished(): InvObj =
        InvObj(checkNotNull(MixologyPotions.unfinishedOfIndex(POTION)), 1)

    private fun finished(modifier: Int): InvObj {
        val base = unfinished()
        val type = checkNotNull(MixologyPotions.rowOfIndex(POTION).unfinished)
        return checkNotNull(MixologyPotions.finishedObj(base, type, modifier))
    }

    private fun digweed() = InvObj(DIGWEED_OBJ, 1)

    private fun Player.digweedCount() = inv.count(DIGWEED_OBJ)

    @Test
    fun `mixing deletes exactly one digweed and improves the potion in its slot`() {
        val player = newPlayer()
        player.inv.set(2, digweed())
        player.inv.set(3, digweed())
        val potion = finished(MixologyPotions.MODIFIER_CONCENTRATED)
        player.inv.set(7, potion)

        val result = player.mixDigweed(digweedSlot = 2, potionSlot = 7)

        assertTrue(result is DigweedMix.Mixed)
        assertEquals(1, player.digweedCount())
        assertNull(player.inv[2])
        assertEquals(digweed(), player.inv[3])
        val improved = checkNotNull(player.inv[7])
        assertEquals(potion.id, improved.id)
        assertTrue(MixologyPotions.hasDigweed(improved))
        assertEquals(MixologyPotions.MODIFIER_CONCENTRATED, MixologyPotions.modifierOf(improved))
        assertEquals(2, player.inv.objs.count { it != null })
    }

    @Test
    fun `an unfinished potion can be improved too`() {
        val player = newPlayer()
        player.inv.set(0, unfinished())
        player.inv.set(1, digweed())

        val result = player.mixDigweed(digweedSlot = 1, potionSlot = 0)

        assertTrue(result is DigweedMix.Mixed)
        assertTrue(MixologyPotions.hasDigweed(player.inv[0]))
        assertEquals(0, player.digweedCount())
    }

    @Test
    fun `a second mix is refused and the digweed is kept`() {
        val player = newPlayer()
        player.inv.set(0, MixologyPotions.withDigweed(finished(1), true))
        player.inv.set(1, digweed())
        val before = player.inv.objs.toList()

        val result = player.mixDigweed(digweedSlot = 1, potionSlot = 0)

        assertEquals(DigweedMix.Already, result)
        assertEquals(before, player.inv.objs.toList())
        assertEquals(1, player.digweedCount())
    }

    @Test
    fun `a digweed that vanished before the mix changes nothing`() {
        val player = newPlayer()
        player.inv.set(0, finished(0))
        player.inv.set(1, digweed())
        player.inv.set(1, null)
        val before = player.inv.objs.toList()

        assertEquals(DigweedMix.Failed, player.mixDigweed(digweedSlot = 1, potionSlot = 0))
        assertEquals(before, player.inv.objs.toList())
    }

    @Test
    fun `collecting a mature herb adds one digweed and clears its state`() {
        val player = newPlayer()
        player.setMixologyVar(patch.readyVarbit, 1)
        player.digweedLife = 20

        assertTrue(player.collectDigweed(patch))

        assertEquals(1, player.digweedCount())
        assertEquals(0, player.mixologyVar(patch.readyVarbit))
        assertEquals(0, player.digweedLife)
    }

    @Test
    fun `collecting with a full inventory changes nothing`() {
        val player = newPlayer()
        player.fillWith("obj.bronze_dagger")
        player.setMixologyVar(patch.readyVarbit, 1)
        player.digweedLife = 20
        val before = player.inv.objs.toList()

        assertFalse(player.collectDigweed(patch))

        assertEquals(before, player.inv.objs.toList())
        assertEquals(1, player.mixologyVar(patch.readyVarbit))
        assertEquals(20, player.digweedLife)
    }

    @Test
    fun `a herb that died between the click and the collect still gives digweed`() {
        val player = newPlayer()
        player.setMixologyVar(patch.readyVarbit, 0)
        player.digweedLife = 0

        assertTrue(player.collectDigweed(patch))

        assertEquals(1, player.digweedCount())
        assertEquals(0, player.mixologyVar(patch.readyVarbit))
    }

    @Test
    fun `a stale collect does not clear another herb's life`() {
        val player = newPlayer()
        val other = MixologyHerbPatches.ALL[1]
        player.setMixologyVar(other.readyVarbit, 1)
        player.digweedLife = 12

        assertTrue(player.collectDigweed(patch))

        assertEquals(1, player.mixologyVar(other.readyVarbit))
        assertEquals(12, player.digweedLife)
    }

    @Test
    fun `holding digweed blocks the spawn`() {
        assertTrue(rules(carries = false))
        assertFalse(rules(carries = true))
    }

    @Test
    fun `a mature herb a pending herb or too few orders block the spawn`() {
        assertFalse(rules(mature = true))
        assertFalse(rules(due = 5))
        assertFalse(rules(orders = 4, threshold = 5))
        assertTrue(rules(orders = 5, threshold = 5))
    }

    private fun rules(
        orders: Int = 6,
        threshold: Int = 5,
        mature: Boolean = false,
        due: Int = 0,
        carries: Boolean = false,
    ) = DigweedRules.canSchedule(orders, threshold, mature, due, carries)

    private companion object {
        const val POTION = 4
    }
}
