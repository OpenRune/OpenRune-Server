package org.rsmod.content.skills.construction

import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.rsmod.annotations.InternalApi
import org.rsmod.game.entity.Player
import org.rsmod.game.region.Region

class HouseSessionsTest {
    private val released = mutableListOf<Region>()
    private val sessions = HouseSessions(released::add)

    @Test
    fun `whoever gets the slot of a host who logged out does not get the house`() {
        val host = player(slot = 1, account = 10)
        val guest = player(slot = 2, account = 20)
        val house = sessions.open(host, mockk())
        sessions.join(house, guest)

        assertSame(house, sessions.endHosting(host))

        val next = player(slot = 1, account = 30)
        assertNull(sessions.hostedBy(next))
        assertNull(sessions.of(next))
        assertEquals(setOf(guest.uid), house.occupants)
    }

    @Test
    fun `a house without a host is released when its last guest leaves, and only that one`() {
        val host = player(slot = 1, account = 10)
        val guest = player(slot = 2, account = 20)
        val old = sessions.open(host, mockk())
        sessions.join(old, guest)
        sessions.endHosting(host)
        val current = sessions.open(host, mockk())

        sessions.leave(guest)

        assertEquals(listOf(old.region), released)
        assertSame(current, sessions.hostedBy(host))
    }

    @Test
    fun `entering another house leaves the first one`() {
        val host = player(slot = 1, account = 10)
        val other = player(slot = 2, account = 20)
        val house = sessions.open(host, mockk())
        val otherHouse = sessions.open(other, mockk())

        sessions.join(house, other)

        assertEquals(listOf(otherHouse.region), released)
        assertSame(house, sessions.of(other))
        assertNull(sessions.hostedBy(other))
    }

    @OptIn(InternalApi::class)
    private fun player(slot: Int, account: Long): Player =
        Player().apply {
            slotId = slot
            uuid = account
            assignUid()
        }
}
