package org.rsmod.api.analytics

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CycleActivityTest {
    @Test
    fun `combat xp prefers the last noted npc`() {
        val activity = CycleActivity()
        activity.npc(10, "npc.goblin")
        assertEquals("npc:npc.goblin", activity.xpSource(10, "stat.attack"))
        assertEquals(CycleActivity.UNKNOWN, activity.xpSource(10, "stat.firemaking"))
    }

    @Test
    fun `skill xp prefers the completed action source`() {
        val activity = CycleActivity()
        activity.skill(10, "campfire:obj.logs")
        assertEquals("campfire:obj.logs", activity.xpSource(10, "stat.firemaking"))
    }

    @Test
    fun `combat xp keeps the npc faced when the xp was gained`() {
        val activity = CycleActivity()
        activity.npc(10, "npc.goblin")
        activity.xp(10, "stat.attack", 3000)
        activity.npc(10, "npc.cow")
        activity.xp(10, "stat.hitpoints", 997)
        val resolved = activity.drainXp()
        assertEquals("npc:npc.goblin", resolved[0].source)
        assertEquals("npc:npc.cow", resolved[1].source)
    }

    @Test
    fun `combat xp without a target falls back to unknown`() {
        val activity = CycleActivity()
        activity.xp(10, "stat.attack", 3000)
        assertEquals(CycleActivity.UNKNOWN, activity.drainXp().single().source)
    }

    @Test
    fun `pending xp keeps the action source noted before the gain`() {
        val activity = CycleActivity()
        activity.skill(10, "firemaking:obj.logs")
        activity.xp(10, "stat.firemaking", 40)
        activity.skill(10, "cooking:obj.shrimp")
        activity.xp(10, "stat.cooking", 30)
        val resolved = activity.drainXp()
        assertEquals("firemaking:obj.logs", resolved[0].source)
        assertEquals("cooking:obj.shrimp", resolved[1].source)
        assertEquals(40, resolved[0].amount)
    }

    @Test
    fun `skill xp falls back to unknown`() {
        val activity = CycleActivity()
        assertEquals(CycleActivity.UNKNOWN, activity.xpSource(10, "stat.crafting"))
    }
}
