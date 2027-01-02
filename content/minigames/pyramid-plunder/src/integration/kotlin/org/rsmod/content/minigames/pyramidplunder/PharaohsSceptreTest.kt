package org.rsmod.content.minigames.pyramidplunder

import dev.openrune.ServerCacheManager
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.HeldSubOpEvent
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.interact.HeldOp
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.utils.bits.withBits
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class PharaohsSceptreTest {
    @Test
    fun GameTestState.`every tier of the desert diary raises the capacity`() =
        runSceptreTest { sceptres ->
            val capacities = mutableListOf(sceptres.capacity(player))
            for (tier in DIARY_TIERS) {
                player.withProtectedAccess { vars[tier] = 1 }
                capacities += sceptres.capacity(player)
            }
            assertEquals(listOf(3, 10, 25, 50, 100), capacities)
        }

    @Test
    fun GameTestState.`a recharge takes exactly the artefacts of one material`() =
        runSceptreTest { sceptres ->
            player.inv.set(0, InvObj(SceptreCharges.UNCHARGED))
            player.inv.set(1, InvObj("obj.ntk_seal_gold"))
            player.inv.set(2, InvObj("obj.ntk_scarab_gold"))
            player.inv.set(3, InvObj("obj.cert_ntk_statuette_gold", 10))
            player.inv.set(4, InvObj("obj.ntk_seal_stone"))

            assertEquals(3, sceptres.recharge(player, sceptres.find(player)!!, gold()))

            assertEquals(3, sceptres.charges(player.inv[0]))
            assertNull(player.inv[1])
            assertNull(player.inv[2])
            assertEquals(InvObj("obj.cert_ntk_statuette_gold", 6), player.inv[3])
            assertEquals(InvObj("obj.ntk_seal_stone"), player.inv[4])
        }

    @Test
    fun GameTestState.`too few artefacts are kept`() =
        runSceptreTest { sceptres ->
            player.inv.set(0, InvObj(SceptreCharges.UNCHARGED))
            player.inv.set(1, InvObj("obj.cert_ntk_seal_gold", 5))
            player.inv.set(2, InvObj("obj.cert_ntk_seal_stone", 50))
            val before = player.inv.objs.toList()

            assertNull(sceptres.recharge(player, sceptres.find(player)!!, gold()))

            assertEquals(before, player.inv.objs.toList())
        }

    @Test
    fun GameTestState.`a full sceptre takes no artefacts`() =
        runSceptreTest { sceptres ->
            player.inv.set(0, charged(3))
            player.inv.set(1, InvObj("obj.cert_ntk_seal_gold", 6))
            val before = player.inv.objs.toList()

            assertNull(sceptres.recharge(player, sceptres.find(player)!!, gold()))

            assertEquals(before, player.inv.objs.toList())
        }

    @Test
    fun GameTestState.`a sceptre with room is recharged before a full one`() =
        runSceptreTest { sceptres ->
            player.inv.set(0, charged(3))
            player.worn.set(Wearpos.RightHand.slot, charged(1))
            player.inv.set(1, InvObj("obj.cert_ntk_seal_gold", 6))

            assertEquals(2, sceptres.recharge(player, sceptres.find(player)!!, gold()))

            assertEquals(charged(3), player.worn[Wearpos.RightHand.slot])
            assertNull(player.inv[1])
        }

    @Test
    fun GameTestState.`teleporting uses up a charge and the last one leaves it inert`() =
        runSceptreTest { sceptres ->
            player.inv.set(0, charged(2))

            teleport(JALDRAOCHT)
            assertEquals(CoordGrid(3232, 2897), player.coords)
            assertEquals(charged(1), player.inv[0])
            assertEquals(3, player.vars["varbit.pharaohs_sceptre_last_teleport"])

            teleport(JALEUSTROPHOS)
            assertEquals(CoordGrid(3341, 2827), player.coords)
            assertEquals(SceptreCharges.UNCHARGED, itemName(player.inv[0]!!))
            assertEquals(0, sceptres.charges(player.inv[0]))
        }

    @Test
    fun GameTestState.`jaltevas needs the obelisk`() =
        runSceptreTest {
            player.inv.set(0, charged(2))

            teleport(JALTEVAS)
            assertEquals(START, player.coords)
            assertEquals(charged(2), player.inv[0])

            player.ifClose()
            player.withProtectedAccess { vars["varbit.pharaohs_sceptre_necropolis"] = 1 }
            teleport(JALTEVAS)
            assertEquals(CoordGrid(3313, 2718), player.coords)
            assertEquals(charged(1), player.inv[0])
        }

    private fun GameTestState.runSceptreTest(body: GameTestScope.(SceptreCharges) -> Unit) =
        runInjectedGameTest(Deps::class, null, PharaohsSceptreScript::class) { deps ->
            allocZoneCollision(START)
            player.teleport(START)
            player.clearAllInvs()
            body(deps.sceptres)
        }

    private fun GameTestScope.teleport(destination: Int) {
        val sceptre = player.inv[0]!!
        val type = checkNotNull(ServerCacheManager.getItem(itemName(sceptre)))
        player.withProtectedAccess {
            eventBus.publish(
                this,
                HeldSubOpEvent(0, sceptre, type, player.inv, HeldOp.Op2, destination),
            )
        }
        advance(ticks = 7)
    }

    private fun itemName(obj: InvObj): String =
        checkNotNull(ServerCacheManager.getItem(obj.id)).internalName

    private fun gold(): SceptreOffering = PlunderArtefacts.offerings.first()

    private fun charged(charges: Int): InvObj {
        val bits = checkNotNull(ServerCacheManager.getVarObj("varobj.charges_16383")).bits
        return InvObj(SceptreCharges.CHARGED, 1, 0.withBits(bits, charges))
    }

    class Deps @Inject constructor(val sceptres: SceptreCharges)

    private companion object {
        val START = CoordGrid(0, 50, 50, 0, 0)

        const val JALEUSTROPHOS = 1
        const val JALDRAOCHT = 2
        const val JALTEVAS = 3

        val DIARY_TIERS =
            listOf(
                "varbit.desert_diary_easy_complete",
                "varbit.desert_diary_medium_complete",
                "varbit.desert_diary_hard_complete",
                "varbit.desert_diary_elite_complete",
            )
    }
}
