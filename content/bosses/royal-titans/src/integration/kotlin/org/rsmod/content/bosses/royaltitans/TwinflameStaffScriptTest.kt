package org.rsmod.content.bosses.royaltitans

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class TwinflameStaffScriptTest {
    @Test
    fun GameTestState.`combining battlestaff and crowns creates the staff`() {
        for ((first, second) in PAIRS) {
            runGameTest(TwinflameStaffScript::class) {
                player.clearInv()
                player.inv[0] = InvObj(BATTLESTAFF)
                player.inv[1] = InvObj(FIRE_CROWN)
                player.inv[2] = InvObj(ICE_CROWN)
                useOn(first, second)
                val staffId = itemType(STAFF).id
                advanceUntil({ player.inv[0]?.id == staffId })
                assertEquals(InvObj(STAFF), player.inv[0])
                assertNull(player.inv[1])
                assertNull(player.inv[2])
                assertMessageSent(CREATED_MESSAGE)
            }
        }
    }

    @Test
    fun GameTestState.`a missing crown does nothing`() {
        runGameTest(TwinflameStaffScript::class) {
            player.clearInv()
            player.inv[0] = InvObj(BATTLESTAFF)
            player.inv[1] = InvObj(FIRE_CROWN)
            useOn(BATTLESTAFF, FIRE_CROWN)
            assertEquals(InvObj(BATTLESTAFF), player.inv[0])
            assertEquals(InvObj(FIRE_CROWN), player.inv[1])
            assertMessageSent("Nothing interesting happens.")
        }
    }

    @Test
    fun GameTestState.`inspecting the staff opens the description box`() {
        runGameTest(TwinflameStaffScript::class) {
            player.clearInv()
            val staff = InvObj(STAFF)
            player.inv[0] = staff
            val type = itemType(STAFF)
            player.withProtectedAccess {
                check(eventBus.publish(this, HeldObjEvents.Op3(0, staff, type, player.inv)))
            }
            assertTrue(player.ui.containsModal("interface.objectbox"))
            checkNotNull(player.activeCoroutine)
                .resumeWith(ResumePauseButtonInput("component.objectbox:universe", -1))
            advance()
            assertEquals(staff, player.inv[0])
        }
    }

    private fun GameTestScope.useOn(first: String, second: String) {
        val firstType = itemType(first)
        val secondType = itemType(second)
        player.withProtectedAccess {
            check(
                eventBus.publish(
                    this,
                    HeldUEvents.Type(firstType, slotOf(first), secondType, slotOf(second)),
                )
            )
        }
    }

    private fun slotOf(name: String): Int =
        when (name) {
            BATTLESTAFF -> 0
            FIRE_CROWN -> 1
            ICE_CROWN -> 2
            else -> error("Unknown item: $name")
        }

    private fun itemType(name: String) =
        checkNotNull(ServerCacheManager.getItem(name.asRSCM(RSCMType.OBJ)))

    private companion object {
        const val STAFF = "obj.twinflame_staff"
        const val BATTLESTAFF = "obj.battlestaff"
        const val FIRE_CROWN = "obj.twinflame_piece_2"
        const val ICE_CROWN = "obj.twinflame_piece_1"
        const val CREATED_MESSAGE =
            "You combine the battlestaff and the elemental crowns to create a twinflame staff."
        val PAIRS =
            listOf(
                BATTLESTAFF to FIRE_CROWN,
                BATTLESTAFF to ICE_CROWN,
                FIRE_CROWN to ICE_CROWN,
            )
    }
}
