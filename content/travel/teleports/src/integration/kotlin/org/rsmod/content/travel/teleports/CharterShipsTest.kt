package org.rsmod.content.travel.teleports

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.table.CharteringDestinationsRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.manager.QuestRequirementMode
import org.rsmod.content.quest.manager.QuestRequirementPolicy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class CharterShipsTest {
    @Test
    fun GameTestState.`exact fare sails and one coin short stays without payment`() {
        val oldPolicy = QuestRequirements.activePolicy()
        try {
            QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.RespectProgress))
            for (coins in listOf(1599, 1600, Int.MAX_VALUE)) runGameTest(CharterShipScript::class) {
                prepare(coins)
                selectDestination("Brimhaven")
                confirm()
                confirm()
                advance(ticks = 7)
                val canPay = coins >= 1600
                assertEquals(if (canPay) coins - 1600 else coins, player.inv.count("obj.coins"))
                assertEquals(if (canPay) BRIMHAVEN else PORT_SARIM, player.coords)
                assertEquals(27, player.inv.count("obj.kebab"))
                assertEquals(if (canPay) 1600 else 0, player.vars["varp.tracking_coins_lost"])
            }
        } finally {
            QuestRequirements.install(oldPolicy)
        }
    }

    @Test
    fun GameTestState.`coins lost during confirmation cannot buy a voyage`() {
        val oldPolicy = QuestRequirements.activePolicy()
        try {
            QuestRequirements.install(QuestRequirementPolicy(QuestRequirementMode.RespectProgress))
            runGameTest(CharterShipScript::class) {
                prepare(1600)
                selectDestination("Brimhaven")
                player.inv.set(0, InvObj("obj.coins", 1599))
                confirm()
                advance(ticks = 7)
                assertEquals(1599, player.inv.count("obj.coins"))
                assertEquals(PORT_SARIM, player.coords)
                assertEquals(0, player.vars["varbit.chartering_previous_destination"])
            }
        } finally {
            QuestRequirements.install(oldPolicy)
        }
    }

    @Test
    fun GameTestState.`quest and activated ring discounts stack but ordinary ring does not`() {
        val oldPolicy = QuestRequirements.activePolicy()
        try {
            for ((mode, ring, fare) in listOf(
                Triple(QuestRequirementMode.AssumeCompleted, null, 800),
                Triple(QuestRequirementMode.RespectProgress, "obj.ring_of_charos_unlocked", 800),
                Triple(QuestRequirementMode.AssumeCompleted, "obj.ring_of_charos_unlocked", 400),
                Triple(QuestRequirementMode.RespectProgress, "obj.ring_of_charos", 1600),
            )) {
                QuestRequirements.install(QuestRequirementPolicy(mode))
                runGameTest(CharterShipScript::class) {
                    prepare(fare)
                    if (ring != null) player.worn.set(Wearpos.Ring.slot, InvObj(ring))
                    selectDestination("Brimhaven")
                    confirm()
                    advance(ticks = 7)
                    assertEquals(0, player.inv.count("obj.coins"))
                    assertEquals(fare, player.vars["varp.tracking_coins_lost"])
                    assertEquals(BRIMHAVEN, player.coords)
                    if (ring != null) assertEquals(InvObj(ring), player.worn[Wearpos.Ring.slot])
                }
            }
        } finally {
            QuestRequirements.install(oldPolicy)
        }
    }

    @Test
    fun GameTestState.`a route without a fare cannot sail for free`() =
        runGameTest(CharterShipScript::class) {
            prepare(1600)
            selectDestination("Musa Point")
            confirm()
            advance(ticks = 7)
            assertEquals(1600, player.inv.count("obj.coins"))
            assertEquals(27, player.inv.count("obj.kebab"))
            assertEquals(PORT_SARIM, player.coords)
            assertEquals(0, player.vars["varbit.chartering_previous_destination"])
        }

    private fun GameTestScope.prepare(coins: Int) {
        allocZoneCollision(PORT_SARIM)
        allocZoneCollision(BRIMHAVEN)
        player.teleport(PORT_SARIM)
        player.clearAllInvs()
        player.fillInv(InvObj("obj.kebab"))
        player.inv.set(0, InvObj("obj.coins", coins))
        player.withProtectedAccess { vars["varbit.chartering_previous_destination"] = 0 }
    }

    private fun GameTestScope.selectDestination(name: String) {
        val index = CharteringDestinationsRow.all().indexOfFirst { it.charteringDestinationName == name }
        check(index >= 0)
        player.withProtectedAccess { with(CharterShips) { pickSlot(index * 2) } }
    }

    private fun GameTestScope.confirm() {
        val packed = "component.chatmenu:options".asRSCM(RSCMType.COMPONENT)
        ResumePauseButtonHandler().handle(
            player,
            ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), 1),
        )
    }

    companion object {
        private val PORT_SARIM = CoordGrid(3038, 3192)
        private val BRIMHAVEN = CoordGrid(2760, 3238)
    }
}
