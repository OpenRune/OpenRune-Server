package org.rsmod.content.bosses.corp

import dev.openrune.types.NpcServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid

class CorpMechanicsTest {
    @Test
    fun `empty room heal escalates by ten each interval`() {
        assertEquals(75, CorpRoomController.emptyHeal(1))
        assertEquals(85, CorpRoomController.emptyHeal(2))
        assertEquals(95, CorpRoomController.emptyHeal(3))
        assertEquals(75 + 10 * 20, CorpRoomController.emptyHeal(21))
    }

    @Test
    fun `crowded heal starts at eight players and scales per player`() {
        assertEquals(0, CorpRoomController.crowdedHeal(1))
        assertEquals(0, CorpRoomController.crowdedHeal(7))
        assertEquals(40, CorpRoomController.crowdedHeal(8))
        assertEquals(50, CorpRoomController.crowdedHeal(10))
    }

    @Test
    fun `stomp only covers the boss footprint`() {
        val boss = CoordGrid(2994, 4255, 2)
        assertTrue(CorpRoomController.underBoss(boss, 5, CoordGrid(2994, 4255, 2)))
        assertTrue(CorpRoomController.underBoss(boss, 5, CoordGrid(2996, 4257, 2)))
        assertTrue(CorpRoomController.underBoss(boss, 5, CoordGrid(2998, 4259, 2)))
        assertFalse(CorpRoomController.underBoss(boss, 5, CoordGrid(2993, 4257, 2)))
        assertFalse(CorpRoomController.underBoss(boss, 5, CoordGrid(2999, 4257, 2)))
        assertFalse(CorpRoomController.underBoss(boss, 5, CoordGrid(2996, 4254, 2)))
        assertFalse(CorpRoomController.underBoss(boss, 5, CoordGrid(2996, 4260, 2)))
        assertFalse(CorpRoomController.underBoss(boss, 5, CoordGrid(2996, 4257, 1)))
    }

    @Test
    fun `public and ironman copies resolve from the spawn tile`() {
        assertEquals(CorpRoom.PUBLIC, CorpRoom.forSpawn(CoordGrid(2993, 4254, 2)))
        assertEquals(CorpRoom.IRONMAN, CorpRoom.forSpawn(CoordGrid(2993, 4382, 2)))
    }

    @Test
    fun `room bounds separate the lobby from the boss room`() {
        val lobby = CoordGrid(2969, 4254, 2)
        val room = CoordGrid(2974, 4257, 2)
        assertTrue(CorpRoom.PUBLIC.contains(lobby))
        assertFalse(CorpRoom.PUBLIC.inBossRoom(lobby))
        assertTrue(CorpRoom.PUBLIC.inBossRoom(room))
        assertFalse(CorpRoom.PUBLIC.contains(CoordGrid(2974, 4257, 0)))
        assertTrue(CorpRoom.IRONMAN.inBossRoom(CoordGrid(2974, 4385, 2)))
    }

    @Test
    fun `one player's fight keeps kill credit`() {
        val credit = CorpFightCredit()
        credit.damage(1L)
        credit.attacked(1L)
        credit.damage(1L)
        assertFalse(credit.interfered)
        assertEquals(1L, credit.starter)
    }

    @Test
    fun `another player's damage invalidates kill credit`() {
        val credit = CorpFightCredit()
        credit.damage(1L)
        credit.damage(2L)
        assertTrue(credit.interfered)
    }

    @Test
    fun `the beast attacking another player invalidates kill credit`() {
        val credit = CorpFightCredit()
        credit.damage(1L)
        credit.attacked(2L)
        assertTrue(credit.interfered)
    }

    @Test
    fun `the beast attacking the starter does not invalidate kill credit`() {
        val credit = CorpFightCredit()
        credit.attacked(7L)
        credit.damage(7L)
        assertFalse(credit.interfered)
    }

    @Test
    fun `reset clears the starter and interference`() {
        val credit = CorpFightCredit()
        credit.damage(1L)
        credit.damage(2L)
        credit.reset()
        assertNull(credit.starter)
        assertFalse(credit.interfered)
    }

    @Test
    fun `ironman instance creation is always private`() {
        assertEquals(
            InstanceAccess.Private,
            CorpInstanceAccess.creationAccess(true, InstanceAccess.Friends),
        )
        assertEquals(
            InstanceAccess.Private,
            CorpInstanceAccess.creationAccess(true, InstanceAccess.Code("ABCD")),
        )
        assertEquals(
            InstanceAccess.Friends,
            CorpInstanceAccess.creationAccess(false, InstanceAccess.Friends),
        )
    }

    @Test
    fun `ironman owners cannot share an existing instance`() {
        assertEquals(
            InstanceAccess.Private,
            CorpInstanceAccess.enforcedAccess(true, InstanceAccess.Friends),
        )
        assertEquals(
            InstanceAccess.Private,
            CorpInstanceAccess.enforcedAccess(true, InstanceAccess.Code("ABCD")),
        )
        assertEquals(
            InstanceAccess.Code("ABCD"),
            CorpInstanceAccess.enforcedAccess(false, InstanceAccess.Code("ABCD")),
        )
    }

    @Test
    fun `instance counts as ironman owned after owner changes gamemode`() {
        assertTrue(CorpInstanceAccess.isIronmanOwned(recorded = true, onlineOwnerIronman = false))
        assertTrue(CorpInstanceAccess.isIronmanOwned(recorded = false, onlineOwnerIronman = true))
        assertTrue(CorpInstanceAccess.isIronmanOwned(recorded = null, onlineOwnerIronman = true))
        assertFalse(CorpInstanceAccess.isIronmanOwned(recorded = false, onlineOwnerIronman = false))
        assertFalse(CorpInstanceAccess.isIronmanOwned(recorded = null, onlineOwnerIronman = null))
    }

    @Test
    fun `ironman cannot join another player's instance`() {
        assertEquals(
            CorpInstanceAccess.IRONMAN_JOIN_REFUSED,
            CorpInstanceAccess.joinRefusal(
                isOwner = false,
                playerIronman = true,
                ownerIronman = false,
            ),
        )
        assertEquals(
            CorpInstanceAccess.IRONMAN_JOIN_REFUSED,
            CorpInstanceAccess.joinRefusal(
                isOwner = false,
                playerIronman = true,
                ownerIronman = true,
            ),
        )
        assertNull(
            CorpInstanceAccess.joinRefusal(
                isOwner = true,
                playerIronman = true,
                ownerIronman = true,
            )
        )
    }

    @Test
    fun `normal player cannot join ironman owned instance`() {
        assertEquals(
            CorpInstanceAccess.IRONMAN_OWNED_REFUSED,
            CorpInstanceAccess.joinRefusal(
                isOwner = false,
                playerIronman = false,
                ownerIronman = true,
            ),
        )
        assertNull(
            CorpInstanceAccess.joinRefusal(
                isOwner = false,
                playerIronman = false,
                ownerIronman = false,
            )
        )
    }

    @Test
    fun `returning to default mode restores hunt range so corp can re-aggro`() {
        val type =
            NpcServerType(
                id = 319,
                name = "Corporeal Beast",
                size = 5,
                huntMode = 8,
                huntRange = 20,
            )
        val npc = Npc(type, CoordGrid(2993, 4254, 2))
        npc.setHunt(0)
        assertEquals(0, npc.huntRange)
        npc.defaultMode()
        assertEquals(20, npc.huntRange)
        assertEquals(8, npc.huntMode)
        npc.setHunt(0)
        npc.resetMode()
        assertEquals(20, npc.huntRange)
        assertEquals(8, npc.huntMode)
    }
}
