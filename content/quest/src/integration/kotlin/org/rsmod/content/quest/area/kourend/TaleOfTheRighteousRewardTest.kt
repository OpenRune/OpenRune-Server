package org.rsmod.content.quest.area.kourend

import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.quest.area.kourend.taleoftherighteous.TaleOfTheRighteousQuest
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class TaleOfTheRighteousRewardTest {
    @Test
    fun GameTestState.`a reward that found no room is handed out once later on`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearAllInvs()
            for (slot in player.inv.indices) player.inv.set(slot, InvObj("obj.bucket_empty"))
            player.setVarBit(STAGE, 16)

            player.withProtectedAccess { deps.quest.complete(this) {} }
            advance()
            assertEquals(17, player.vars[STAGE])
            assertReward(coins = 0, pages = 0)

            player.inv.set(0, null)
            claim(deps)
            assertReward(coins = 0, pages = 1)

            player.inv.set(1, null)
            repeat(2) { claim(deps) }
            assertReward(coins = 8000, pages = 1)
        }

    @Test
    fun GameTestState.`a page in the bank is not handed out again`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearAllInvs()
            player.setVarBit(STAGE, 17)
            player.invMap.getOrPut("inv.bank").set(0, InvObj(PAGE))

            repeat(2) { claim(deps) }
            assertReward(coins = 8000, pages = 0)
        }

    private fun GameTestScope.claim(deps: Deps) {
        player.ifClose()
        player.withProtectedAccess { deps.quest.claimReward(this) }
        advance()
    }

    private fun GameTestScope.assertReward(coins: Int, pages: Int) {
        assertEquals(coins, player.inv.count("obj.coins"))
        assertEquals(pages, player.inv.count(PAGE))
    }

    private class Deps @Inject constructor(val quest: TaleOfTheRighteousQuest)

    private companion object {
        const val STAGE = "varbit.shayzienquest"
        const val PAGE = "obj.veos_memoirs_shay_page"
    }
}
