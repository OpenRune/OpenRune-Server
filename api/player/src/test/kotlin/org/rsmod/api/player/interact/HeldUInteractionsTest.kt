package org.rsmod.api.player.interact

import dev.openrune.types.ItemServerType
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.api.player.events.interact.HeldUContentEvents
import org.rsmod.api.player.events.interact.HeldUDefaultEvents
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.events.EventBus
import org.rsmod.events.SuspendEvent

class HeldUInteractionsTest {
    private val events = EventBus()
    private val interactions = HeldUInteractions(events)
    private val ash = item(id = 100, content = 1000)
    private val bucket = item(id = 200, content = 2000)

    @Test
    fun `pair registered the other way round beats a default on the selected item`() {
        handle(HeldUDefaultEvents.Type::class.java, ash.id.toLong())
        handle(HeldUEvents.Type::class.java, EventBus.composeLongKey(bucket.id, ash.id))

        val trigger = resolve(selected = ash, selectedSlot = 3, target = bucket, targetSlot = 7)

        assertTrue(trigger.reversed)
        val event = assertInstanceOf(HeldUEvents.Type::class.java, trigger.event)
        assertSame(bucket, event.first)
        assertEquals(7, event.firstSlot)
        assertSame(ash, event.second)
        assertEquals(3, event.secondSlot)
    }

    @Test
    fun `reversed content pair beats a default on the selected item`() {
        handle(HeldUDefaultEvents.Type::class.java, ash.id.toLong())
        handle(
            HeldUContentEvents.Type::class.java,
            EventBus.composeLongKey(bucket.contentGroup, ash.id),
        )

        val trigger = resolve(selected = ash, selectedSlot = 3, target = bucket, targetSlot = 7)

        assertTrue(trigger.reversed)
        assertInstanceOf(HeldUContentEvents.Type::class.java, trigger.event)
    }

    @Test
    fun `pair in click order beats the same pair registered the other way round`() {
        handle(HeldUEvents.Type::class.java, EventBus.composeLongKey(ash.id, bucket.id))
        handle(HeldUEvents.Type::class.java, EventBus.composeLongKey(bucket.id, ash.id))

        val trigger = resolve(selected = ash, selectedSlot = 3, target = bucket, targetSlot = 7)

        assertFalse(trigger.reversed)
        val event = assertInstanceOf(HeldUEvents.Type::class.java, trigger.event)
        assertSame(ash, event.first)
        assertEquals(3, event.firstSlot)
    }

    @Test
    fun `without a pair the selected item's default wins and the target's is the fallback`() {
        handle(HeldUDefaultEvents.Type::class.java, ash.id.toLong())
        handle(HeldUDefaultEvents.Type::class.java, bucket.id.toLong())

        val selectedFirst = resolve(selected = ash, selectedSlot = 3, target = bucket, targetSlot = 7)
        assertFalse(selectedFirst.reversed)
        assertSame(ash, assertInstanceOf(HeldUDefaultEvents.Type::class.java, selectedFirst.event).first)

        val targetOnly = HeldUInteractions(EventBus().apply {
            subscribeSuspend(HeldUDefaultEvents.Type::class.java, bucket.id.toLong()) {}
        })
        val fallback = checkNotNull(targetOnly.resolve(ash, 3, bucket, 7))
        assertTrue(fallback.reversed)
        val event = assertInstanceOf(HeldUDefaultEvents.Type::class.java, fallback.event)
        assertSame(bucket, event.first)
        assertEquals(7, event.firstSlot)
    }

    @Test
    fun `no handler resolves to nothing`() {
        assertNull(interactions.resolve(ash, 3, bucket, 7))
    }

    private fun resolve(
        selected: ItemServerType,
        selectedSlot: Int,
        target: ItemServerType,
        targetSlot: Int,
    ): HeldUTrigger = checkNotNull(interactions.resolve(selected, selectedSlot, target, targetSlot))

    private fun <T : SuspendEvent<ProtectedAccess>> handle(type: Class<T>, id: Long) {
        events.subscribeSuspend(type, id) {}
    }

    private fun item(id: Int, content: Int): ItemServerType =
        mockk(relaxed = true) {
            every { this@mockk.id } returns id
            every { contentGroup } returns content
        }
}
