package org.rsmod.content.skills.prayer.items.bonecrusher

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class BonecrusherChargingTest {
    @Test
    fun GameTestState.`2401 tokens survive charging and uncharging either item`() =
        runGameTest(BonecrusherScript::class, BonecrusherNecklaceScript::class) {
            for (item in ITEMS) {
                seed(item, charges = 0, tokens = 2401)
                charge()
                assertEquals(60025, player.vars[CHARGES])
                assertEquals(0, player.inv.count(TOKENS))

                uncharge(item)
                assertEquals(2401, player.inv.count(TOKENS))
                assertEquals(0, player.vars[CHARGES])
            }
        }

    @Test
    fun GameTestState.`only whole tokens fitting the remaining capacity are consumed`() =
        runGameTest(BonecrusherScript::class, BonecrusherNecklaceScript::class) {
            for (item in ITEMS) {
                seed(item, charges = Int.MAX_VALUE - 26, tokens = 3)
                charge()
                charge()
                assertEquals(Int.MAX_VALUE - 1, player.vars[CHARGES])
                assertEquals(2, player.inv.count(TOKENS))
            }
        }

    @Test
    fun GameTestState.`an exactly fitting token reaches the charge limit`() =
        runGameTest(BonecrusherScript::class, BonecrusherNecklaceScript::class) {
            for (item in ITEMS) {
                seed(item, charges = Int.MAX_VALUE - 25, tokens = 2)
                charge()
                charge()
                assertEquals(Int.MAX_VALUE, player.vars[CHARGES])
                assertEquals(1, player.inv.count(TOKENS))
            }
        }

    @Test
    fun GameTestState.`maximum token stack cannot overflow or lose excess tokens`() =
        runGameTest(BonecrusherScript::class, BonecrusherNecklaceScript::class) {
            for (item in ITEMS) {
                seed(item, charges = 0, tokens = Int.MAX_VALUE)
                charge()
                assertEquals(2147483625, player.vars[CHARGES])
                assertEquals(2061584302, player.inv.count(TOKENS))
                assertEquals(Int.MAX_VALUE.toLong() * 25, conservedCharges())

                uncharge(item)
                assertEquals(Int.MAX_VALUE, player.inv.count(TOKENS))
                assertEquals(0, player.vars[CHARGES])
            }
        }

    @Test
    fun GameTestState.`failed token removal preserves stored charges and inventory`() =
        runGameTest(BonecrusherScript::class) {
            seed("obj.bonecrusher", charges = 17, tokens = 10)
            player.inv[2] = InvObj("obj.coins", 1)
            charge(tokenSlot = 2)
            assertEquals(17, player.vars[CHARGES])
            assertEquals(10, player.inv.count(TOKENS))
            assertEquals(1, player.inv.count("obj.coins"))
        }

    private fun GameTestScope.seed(item: String, charges: Int, tokens: Int) {
        player.ifClose()
        advance()
        player.clearInv()
        player.setVarBit(CHARGES, charges)
        player.inv[0] = InvObj(item, 1)
        player.inv[1] = InvObj(TOKENS, tokens)
    }

    private fun GameTestScope.charge(tokenSlot: Int = 1) {
        val crusher = checkNotNull(ServerCacheManager.getItem(checkNotNull(player.inv[0]).id))
        val token = checkNotNull(ServerCacheManager.getItem(TOKENS.asRSCM(RSCMType.OBJ)))
        player.withProtectedAccess { publish(HeldUEvents.Type(crusher, 0, token, tokenSlot)) }
        advance()
    }

    private fun GameTestScope.uncharge(item: String) {
        player.withProtectedAccess { opHeld4(0) }
        advance()
        if (item == "obj.bonecrusher_necklace") {
            checkNotNull(player.activeCoroutine).resumeWith(
                ResumePauseButtonInput("component.chatmenu:options", 2),
            )
            advance()
        }
        checkNotNull(player.activeCoroutine).resumeWith(
            ResumePauseButtonInput("component.objectbox_double:pausebutton", -1),
        )
        advance()
    }

    private fun GameTestScope.conservedCharges(): Long =
        player.inv.count(TOKENS).toLong() * 25 + player.vars[CHARGES]

    private companion object {
        const val CHARGES = "varbit.charges_bonecrusher_quantity"
        const val TOKENS = "obj.ectotoken"
        val ITEMS = listOf("obj.bonecrusher", "obj.bonecrusher_necklace")
    }
}
