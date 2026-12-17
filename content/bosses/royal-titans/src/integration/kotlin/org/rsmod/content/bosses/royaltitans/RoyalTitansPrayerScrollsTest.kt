package org.rsmod.content.bosses.royaltitans

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class RoyalTitansPrayerScrollsTest {
    @Test
    fun GameTestState.`reading a scroll consumes one, unlocks the prayer, and activates the upgrade`() {
        for (scroll in SCROLLS) {
            runGameTest(RoyalTitansPrayerScrolls::class) {
                player.clearInv()
                player.setBaseLevel("stat.prayer", 99)
                player.setCurrentLevel("stat.prayer", 99)
                player.setVarBit(scroll.unlocked, 0)
                player.setVarBit(scroll.baseActive, 1)
                player.inv[0] = InvObj(scroll.obj)
                player.inv[1] = InvObj(scroll.obj)
                read(0, scroll)
                assertTrue(player.ui.containsModal("interface.objectbox"))
                resume("component.objectbox:universe")
                assertTrue(player.ui.containsModal("interface.chatmenu"))
                resume("component.chatmenu:options", 1)
                assertNotNull(player.inv[0])
                advance(8)
                assertNull(player.inv[0])
                assertEquals(InvObj(scroll.obj), player.inv[1])
                assertEquals(1, player.vars[scroll.unlocked])
                assertEquals(1, player.vars[scroll.baseActive])
                assertEquals(1, player.vars[scroll.upgradedActive])
                assertTrue(player.ui.containsModal("interface.objectbox"))
                resume("component.objectbox:universe")
                advance()
                assertTrue(player.activeCoroutine?.isIdle ?: true)
            }
        }
    }

    @Test
    fun GameTestState.`cancelling the consume prompt keeps the scroll locked`() {
        for (scroll in SCROLLS) {
            runGameTest(RoyalTitansPrayerScrolls::class) {
                player.clearInv()
                player.setBaseLevel("stat.prayer", 99)
                player.setCurrentLevel("stat.prayer", 99)
                player.setVarBit(scroll.unlocked, 0)
                player.inv[0] = InvObj(scroll.obj)
                read(0, scroll)
                resume("component.objectbox:universe")
                resume("component.chatmenu:options", 2)
                advance()
                assertEquals(InvObj(scroll.obj), player.inv[0])
                assertEquals(0, player.vars[scroll.unlocked])
                assertEquals(0, player.vars[scroll.upgradedActive])
            }
        }
    }

    @Test
    fun GameTestState.`low prayer level cannot read a scroll`() {
        for (scroll in SCROLLS) {
            runGameTest(RoyalTitansPrayerScrolls::class) {
                player.clearInv()
                player.setBaseLevel("stat.prayer", scroll.level - 1)
                player.setCurrentLevel("stat.prayer", scroll.level - 1)
                player.setVarBit(scroll.unlocked, 0)
                player.inv[0] = InvObj(scroll.obj)
                read(0, scroll)
                assertEquals(InvObj(scroll.obj), player.inv[0])
                assertEquals(0, player.vars[scroll.unlocked])
                assertMessageSent(
                    "You need a <col=000080>Prayer</col> level of ${scroll.level} to read this scroll."
                )
            }
        }
    }

    @Test
    fun GameTestState.`already unlocked scroll shows the nothing more to learn message and is kept`() {
        for (scroll in SCROLLS) {
            runGameTest(RoyalTitansPrayerScrolls::class) {
                player.clearInv()
                player.setVarBit(scroll.unlocked, 1)
                player.inv[0] = InvObj(scroll.obj)
                read(0, scroll)
                assertTrue(player.ui.containsModal("interface.objectbox"))
                resume("component.objectbox:universe")
                advance()
                assertEquals(InvObj(scroll.obj), player.inv[0])
                assertEquals(1, player.vars[scroll.unlocked])
            }
        }
    }

    @Test
    fun GameTestState.`unlocking a prayer without the base active does not activate the upgrade`() {
        for (scroll in SCROLLS) {
            runGameTest(RoyalTitansPrayerScrolls::class) {
                player.clearInv()
                player.setBaseLevel("stat.prayer", 99)
                player.setCurrentLevel("stat.prayer", 99)
                player.setVarBit(scroll.unlocked, 0)
                player.setVarBit(scroll.baseActive, 0)
                player.setVarBit(scroll.upgradedActive, 0)
                player.inv[0] = InvObj(scroll.obj)
                read(0, scroll)
                resume("component.objectbox:universe")
                resume("component.chatmenu:options", 1)
                advance(8)
                assertNull(player.inv[0])
                assertEquals(1, player.vars[scroll.unlocked])
                assertEquals(0, player.vars[scroll.upgradedActive])
                resume("component.objectbox:universe")
                advance()
            }
        }
    }

    @Test
    fun GameTestState.`scroll read requirement checks base level not boosted level`() {
        for (scroll in SCROLLS) {
            runGameTest(RoyalTitansPrayerScrolls::class) {
                player.clearInv()
                player.setBaseLevel("stat.prayer", scroll.level - 1)
                player.setCurrentLevel("stat.prayer", 99)
                player.setVarBit(scroll.unlocked, 0)
                player.inv[0] = InvObj(scroll.obj)
                read(0, scroll)
                advance()
                assertEquals(InvObj(scroll.obj), player.inv[0])
                assertFalse(player.vars[scroll.unlocked] == 1)
            }
        }
    }

    private fun GameTestScope.read(slot: Int, scroll: Scroll) {
        val type = itemType(scroll.obj)
        val obj = checkNotNull(player.inv[slot])
        player.withProtectedAccess {
            check(eventBus.publish(this, HeldObjEvents.Op1(slot, obj, type, player.inv)))
        }
    }

    private fun GameTestScope.resume(component: String, sub: Int = -1) {
        checkNotNull(player.activeCoroutine).resumeWith(ResumePauseButtonInput(component, sub))
    }

    private fun itemType(name: String) =
        checkNotNull(ServerCacheManager.getItem(name.asRSCM(RSCMType.OBJ)))

    private data class Scroll(
        val obj: String,
        val level: Int,
        val unlocked: String,
        val baseActive: String,
        val upgradedActive: String,
    )

    private companion object {
        val SCROLLS =
            listOf(
                Scroll(
                    obj = "obj.deadeye_prayer_scroll",
                    level = 62,
                    unlocked = "varbit.prayer_deadeye_unlocked",
                    baseActive = "varbit.prayer_eagleeye",
                    upgradedActive = "varbit.prayer_deadeye",
                ),
                Scroll(
                    obj = "obj.mystic_vigour_prayer_scroll",
                    level = 63,
                    unlocked = "varbit.prayer_mystic_vigour_unlocked",
                    baseActive = "varbit.prayer_mysticmight",
                    upgradedActive = "varbit.prayer_mysticvigour",
                ),
            )
    }
}
