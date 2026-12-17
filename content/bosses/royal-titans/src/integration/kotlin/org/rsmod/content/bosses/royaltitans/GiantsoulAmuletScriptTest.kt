package org.rsmod.content.bosses.royaltitans

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.events.interact.WornObjEvents
import org.rsmod.api.player.input.ResumePCountDialogInput
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.utils.bits.withBits

@Execution(ExecutionMode.SAME_THREAD)
class GiantsoulAmuletScriptTest {
    @Test
    fun GameTestState.`one bone and law rune charge an uncharged amulet without a prompt`() {
        runGameTest(GiantsoulAmuletScript::class) {
            player.clearInv()
            player.inv[0] = InvObj(UNCHARGED)
            player.inv[1] = InvObj(BIG_BONES)
            player.inv[2] = InvObj(LAW_RUNE)
            useOn(UNCHARGED, 0, BIG_BONES, 1)
            assertEquals(charged(1), player.inv[0])
            assertNull(player.inv[1])
            assertNull(player.inv[2])
            assertMessageSent(
                "You add 1 charge to your Giantsoul amulet, giving it a total of 1 charge."
            )
        }
    }

    @Test
    fun GameTestState.`multiple bones open the charge prompt and consume the selected amount`() {
        runGameTest(GiantsoulAmuletScript::class) {
            player.clearInv()
            player.inv[0] = InvObj(UNCHARGED)
            player.inv[1] = InvObj(BIG_BONES, 3)
            player.inv[2] = InvObj(LAW_RUNE, 3)
            useOn(UNCHARGED, 0, BIG_BONES, 1)
            checkNotNull(player.activeCoroutine).resumeWith(ResumePCountDialogInput(2))
            assertEquals(charged(2), player.inv[0])
            assertEquals(1, player.inv[1]?.count)
            assertEquals(1, player.inv[2]?.count)
            assertMessageSent(
                "You add 2 charges to your Giantsoul amulet, giving it a total of 2 charges."
            )
        }
    }

    @Test
    fun GameTestState.`noted bones charge up to the cap and leave excess materials`() {
        runGameTest(GiantsoulAmuletScript::class) {
            player.clearInv()
            player.inv[0] = charged(15_999)
            player.inv[1] = InvObj(NOTED_BIG_BONES, 5)
            player.inv[2] = InvObj(LAW_RUNE, 5)
            useOn(CHARGED, 0, NOTED_BIG_BONES, 1)
            assertEquals(charged(16_000), player.inv[0])
            assertEquals(4, player.inv[1]?.count)
            assertEquals(4, player.inv[2]?.count)
        }
    }

    @Test
    fun GameTestState.`charge op without materials opens the amulet message box`() {
        runGameTest(GiantsoulAmuletScript::class) {
            player.clearInv()
            player.inv[0] = InvObj(UNCHARGED)
            val type = itemType(UNCHARGED)
            val obj = checkNotNull(player.inv[0])
            player.withProtectedAccess {
                check(eventBus.publish(this, HeldObjEvents.Op3(0, obj, type, player.inv)))
            }
            assertTrue(player.ui.containsModal("interface.objectbox"))
            resume("component.objectbox:universe")
            advance()
            assertEquals(InvObj(UNCHARGED), player.inv[0])
            assertMessageNotSent(NEED_MATERIALS_MESSAGE)
        }
    }

    @Test
    fun GameTestState.`rub menu teleports to Bryophyta and spends one charge`() {
        runGameTest(GiantsoulAmuletScript::class) {
            player.clearInv()
            player.placeAt(START)
            allocZoneCollision(BRYOPHYTA)
            player.inv[0] = charged(2)
            val type = itemType(CHARGED)
            val obj = checkNotNull(player.inv[0])
            player.withProtectedAccess {
                check(eventBus.publish(this, HeldObjEvents.Op4(0, obj, type, player.inv)))
            }
            assertTrue(player.ui.containsModal("interface.chatmenu"))
            resume("component.chatmenu:options", 1)
            advance(5)
            assertEquals(BRYOPHYTA, player.coords)
            assertEquals(charged(1), player.inv[0])
        }
    }

    @Test
    fun GameTestState.`worn teleports reach all three lairs and preserve remaining charges`() {
        for ((index, destination) in DESTINATIONS.withIndex()) {
            runGameTest(GiantsoulAmuletScript::class) {
                player.clearInv()
                player.placeAt(START)
                allocZoneCollision(destination)
                val slot = Wearpos.Front.slot
                val obj = charged(2)
                player.worn[slot] = obj
                val event =
                    when (index) {
                        0 -> WornObjEvents.Op2(slot, obj)
                        1 -> WornObjEvents.Op3(slot, obj)
                        else -> WornObjEvents.Op4(slot, obj)
                    }
                player.withProtectedAccess { check(eventBus.publish(this, event)) }
                advance(5)
                assertEquals(destination, player.coords)
                assertEquals(charged(1), player.worn[slot])
            }
        }
    }

    @Test
    fun GameTestState.`using the last worn charge turns the amulet uncharged`() {
        runGameTest(GiantsoulAmuletScript::class) {
            player.clearInv()
            player.placeAt(START)
            allocZoneCollision(OBOR)
            val slot = Wearpos.Front.slot
            val obj = charged(1)
            player.worn[slot] = obj
            player.withProtectedAccess {
                check(eventBus.publish(this, WornObjEvents.Op3(slot, obj)))
            }
            repeat(10) {
                if (player.coords != OBOR) {
                    advance()
                }
            }
            assertEquals(OBOR, player.coords)
            assertEquals(InvObj(UNCHARGED), player.worn[slot])
            assertMessageSent("You have no remaining charges in your Giantsoul amulet.")
        }
    }

    @Test
    fun GameTestState.`worn check reports the remaining charges`() {
        runGameTest(GiantsoulAmuletScript::class) {
            player.clearInv()
            val slot = Wearpos.Front.slot
            val obj = charged(1_234)
            player.worn[slot] = obj
            player.withProtectedAccess {
                check(eventBus.publish(this, WornObjEvents.Op5(slot, obj)))
            }
            assertMessageSent("Your Giantsoul amulet has 1,234 charges left powering it.")
        }
    }

    private fun GameTestScope.useOn(
        first: String,
        firstSlot: Int,
        second: String,
        secondSlot: Int,
    ) {
        val firstType = itemType(first)
        val secondType = itemType(second)
        player.withProtectedAccess {
            check(eventBus.publish(this, HeldUEvents.Type(firstType, firstSlot, secondType, secondSlot)))
        }
    }

    private fun GameTestScope.resume(component: String, sub: Int = -1) {
        checkNotNull(player.activeCoroutine).resumeWith(ResumePauseButtonInput(component, sub))
    }

    private fun itemType(name: String) =
        checkNotNull(ServerCacheManager.getItem(name.asRSCM(RSCMType.OBJ)))

    private fun charged(count: Int): InvObj {
        val bits =
            checkNotNull(ServerCacheManager.getVarObj(CHARGE_VAROBJ.asRSCM(RSCMType.VAROBJ)))
                .bits
        return InvObj(CHARGED, 1, 0.withBits(bits, count))
    }

    private companion object {
        const val CHARGED = "obj.giantsoul_amulet_charged"
        const val UNCHARGED = "obj.giantsoul_amulet_uncharged"
        const val BIG_BONES = "obj.big_bones"
        const val NOTED_BIG_BONES = "obj.cert_big_bones"
        const val LAW_RUNE = "obj.lawrune"
        const val CHARGE_VAROBJ = "varobj.charges_16383"
        const val NEED_MATERIALS_MESSAGE =
            "You need 1 law rune and 1 big bone to charge the Giantsoul amulet."
        val START = CoordGrid(3200, 3200, 0)
        val BRYOPHYTA = CoordGrid(3174, 9898, 0)
        val OBOR = CoordGrid(3096, 9833, 0)
        val TITANS = CoordGrid(2952, 9574, 0)
        val DESTINATIONS = listOf(BRYOPHYTA, OBOR, TITANS)
    }
}
