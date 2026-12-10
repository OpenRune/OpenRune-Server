package org.rsmod.content.bosses.nex

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.game.damage.DamageContributor
import org.rsmod.game.entity.npc.NpcUid

class NexLootSharesTest {
    @Test
    fun `solo player gets the whole lump plus the mvp bonus`() {
        val shares = NexLootShares.shares(mapOf("a" to 3400), listOf("a"))
        val solo = shares.single()
        assertEquals(1.0, solo.share)
        assertTrue(solo.mvp)
        assertEquals(110, solo.splitCount(100))
        assertEquals(1.0, solo.tableChance)
    }

    @Test
    fun `shares count damage by players who left, but only present players are owed`() {
        val damage = mapOf("a" to 600, "b" to 300, "gone" to 100)
        val shares = NexLootShares.shares(damage, listOf("a", "b")).associateBy { it.key }
        assertEquals(setOf("a", "b"), shares.keys)
        assertEquals(0.6, shares.getValue("a").share, 1e-9)
        assertEquals(0.3, shares.getValue("b").share, 1e-9)
        assertTrue(shares.getValue("a").mvp)
        assertEquals(66, shares.getValue("a").splitCount(100))
        assertEquals(30, shares.getValue("b").splitCount(100))
    }

    @Test
    fun `a player who left still counts towards the total from recorded contributions`() {
        val contributors =
            listOf(
                DamageContributor.ByPlayer(uuid = 1L, damage = 900),
                DamageContributor.ByPlayer(uuid = 2L, damage = 100),
                DamageContributor.ByNpc(NpcUid(5), damage = 400),
            )
        val damage = NexLootShares.damageByUuid(contributors)
        val stayed = NexLootShares.shares(damage, listOf(2L)).single()
        assertEquals(2L, stayed.key)
        assertEquals(0.1, stayed.share, 1e-9)
        assertTrue(stayed.mvp)
    }

    @Test
    fun `under one percent of the damage is owed nothing`() {
        val damage = mapOf("a" to 995, "b" to 5)
        val shares = NexLootShares.shares(damage, listOf("a", "b"))
        assertEquals(listOf("a"), shares.map { it.key })
    }

    @Test
    fun `no damage means no loot`() {
        assertTrue(NexLootShares.shares(mapOf("a" to 0), listOf("a")).isEmpty())
    }

    @Test
    fun `small shares round down and drop below one item`() {
        val damage = mapOf("a" to 980, "b" to 20)
        val b = NexLootShares.shares(damage, listOf("a", "b")).single { it.key == "b" }
        assertEquals(0, b.splitCount(10))
        assertEquals(2, b.splitCount(100))
    }
}
