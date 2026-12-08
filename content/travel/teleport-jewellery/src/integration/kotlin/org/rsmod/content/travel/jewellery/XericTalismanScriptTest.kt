package org.rsmod.content.travel.jewellery

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.HeldSubOpEvent
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.events.interact.WornObjEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.interact.HeldOp
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.utils.bits.withBits

@Execution(ExecutionMode.SAME_THREAD)
class XericTalismanScriptTest {
    @Test
    fun GameTestState.`locked held and worn Honour preserve position and charges`() {
        for (worn in listOf(false, true)) runGameTest(XericTalismanScript::class) {
            allocZoneCollision(START)
            player.teleport(START)
            player.clearAllInvs()
            player.withProtectedAccess { vars[UNLOCK] = 0 }
            val container = if (worn) player.worn else player.inv
            val slot = if (worn) Wearpos.Front.slot else 3
            val obj = charged(4)
            container[slot] = obj
            player.withProtectedAccess {
                if (worn) {
                    eventBus.publish(this, WornObjEvents.Op6(slot, obj))
                } else {
                    eventBus.publish(this, HeldSubOpEvent(slot, obj, item(CHARGED), container, HeldOp.Op3, 4))
                }
            }
            advance(ticks = 5)
            assertEquals(START, player.coords)
            assertEquals(obj, container[slot])
        }
    }

    @Test
    fun GameTestState.`tablet unlock consumes only the selected tablet even in a full inventory`() {
        for (talisman in listOf(CHARGED, INERT)) runGameTest(XericTalismanScript::class) {
            allocZoneCollision(START)
            player.teleport(START)
            player.clearInv()
            player.withProtectedAccess { vars[UNLOCK] = 0 }
            for (slot in 0 until player.inv.size) player.inv[slot] = InvObj("obj.coins", Int.MAX_VALUE)
            val target = if (talisman == CHARGED) charged(4) else InvObj(INERT)
            player.inv[3] = target
            player.inv[7] = InvObj(TABLET)
            player.inv[9] = InvObj(TABLET)
            val use = HeldUEvents.Type(item(talisman), 3, item(TABLET), 7)
            player.withProtectedAccess { eventBus.publish(this, use) }
            assertEquals(1, player.vars[UNLOCK])
            assertEquals(null, player.inv[7])
            assertEquals(InvObj(TABLET), player.inv[9])
            assertEquals(target, player.inv[3])
            player.clearPendingAction()
            player.inv[7] = InvObj(TABLET)
            player.withProtectedAccess { eventBus.publish(this, use) }
            assertEquals(2, player.inv.count(TABLET))
            assertEquals(1, player.vars[UNLOCK])
            assertEquals(target, player.inv[3])
        }
    }

    @Test
    fun GameTestState.`stale tablet or talisman cannot consume another tablet or unlock Honour`() {
        for (missingSlot in listOf(3, 7)) runGameTest(XericTalismanScript::class) {
            allocZoneCollision(START)
            player.teleport(START)
            player.clearInv()
            player.withProtectedAccess { vars[UNLOCK] = 0 }
            player.inv[3] = charged(4)
            player.inv[7] = InvObj(TABLET)
            player.inv[9] = InvObj(TABLET)
            val use = HeldUEvents.Type(item(CHARGED), 3, item(TABLET), 7)
            player.inv[missingSlot] = InvObj("obj.coins", 1)
            val before = player.inv.count(TABLET)
            player.withProtectedAccess { eventBus.publish(this, use) }
            assertEquals(0, player.vars[UNLOCK])
            assertEquals(before, player.inv.count(TABLET))
            assertEquals(InvObj(TABLET), player.inv[9])
        }
    }

    @Test
    fun GameTestState.`unlocked held and worn Honour spend the last charge at Mount Quidamortem`() {
        for (worn in listOf(false, true)) runGameTest(XericTalismanScript::class) {
            allocZoneCollision(START)
            allocZoneCollision(HONOUR)
            player.teleport(START)
            player.clearAllInvs()
            player.withProtectedAccess { vars[UNLOCK] = 1 }
            val container = if (worn) player.worn else player.inv
            val slot = if (worn) Wearpos.Front.slot else 3
            val obj = charged(1)
            container[slot] = obj
            player.withProtectedAccess {
                if (worn) {
                    eventBus.publish(this, WornObjEvents.Op6(slot, obj))
                } else {
                    eventBus.publish(this, HeldSubOpEvent(slot, obj, item(CHARGED), container, HeldOp.Op3, 4))
                }
            }
            advance(ticks = 3)
            assertEquals(HONOUR, player.coords)
            assertEquals(InvObj(INERT), container[slot])
            assertEquals(1, player.vars[UNLOCK])
        }
    }

    @Test
    fun GameTestState.`all original destinations remain available without Honour unlock`() {
        for ((index, destination) in listOf(
            CoordGrid(1579, 3530, 0),
            CoordGrid(1752, 3566, 0),
            CoordGrid(1504, 3815, 0),
            CoordGrid(1644, 3673, 0),
        ).withIndex()) runGameTest(XericTalismanScript::class) {
            allocZoneCollision(START)
            allocZoneCollision(destination)
            player.teleport(START)
            player.clearInv()
            player.withProtectedAccess { vars[UNLOCK] = 0 }
            val obj = charged(2)
            player.inv[3] = obj
            player.withProtectedAccess {
                eventBus.publish(this, HeldSubOpEvent(3, obj, item(CHARGED), inv, HeldOp.Op3, index))
            }
            advance(ticks = 3)
            assertEquals(destination, player.coords)
            assertEquals(charged(1), player.inv[3])
        }
    }

    private fun item(name: String) = checkNotNull(ServerCacheManager.getItem(name.asRSCM(RSCMType.OBJ)))

    private fun charged(count: Int): InvObj {
        val bits = checkNotNull(ServerCacheManager.getVarObj("varobj.charges_16383".asRSCM(RSCMType.VAROBJ))).bits
        return InvObj(CHARGED, 1, 0.withBits(bits, count))
    }

    private companion object {
        const val CHARGED = "obj.xeric_talisman"
        const val INERT = "obj.xeric_talisman_empty"
        const val TABLET = "obj.raids_spellunlock_tablet"
        const val UNLOCK = "varbit.xeric_honour_unlocked"
        val START = CoordGrid(3200, 3200, 0)
        val HONOUR = CoordGrid(1254, 3559, 0)
    }
}
