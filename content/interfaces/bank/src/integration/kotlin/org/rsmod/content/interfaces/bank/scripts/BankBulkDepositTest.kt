package org.rsmod.content.interfaces.bank.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.util.Dummyitem
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.api.config.refs.params
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.factory.itemType
import org.rsmod.content.interfaces.bank.BankTab
import org.rsmod.content.interfaces.bank.bankCapacity
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class BankBulkDepositTest {
    @ParameterizedTest
    @CsvSource("false,0", "false,1", "true,0", "true,1")
    fun `bulk deposit past a full stack preserves tab boundaries`(
        worn: Boolean,
        fullStackSlot: Int,
        state: GameTestState,
    ) = state.runGameTest(BankInvScript::class) {
        val stackable = itemType("obj.coins")
        val other = itemType("obj.bronze_sword")
        val deposit = itemType("obj.bronze_dagger")
        val bank = openBank(player)
        bank[0] = InvObj(stackable, Int.MAX_VALUE)
        bank[1] = InvObj(other, 10)
        player.bankTabSize1 = 1
        player.bankTabSizeMain = 1
        player.selectedTab = BankTab.Tab1
        val source = if (worn) player.worn else player.inv
        source[fullStackSlot] = InvObj(stackable, 5)
        source[1 - fullStackSlot] = InvObj(deposit)

        val component =
            ServerCacheManager.fromComponent(
                if (worn) "component.bankmain:depositworn" else "component.bankmain:depositinv"
            )
        player.ifButton(component)
        player.ifButton(component)
        advance()

        assertEquals(InvObj(stackable, Int.MAX_VALUE), bank[0])
        assertEquals(InvObj(deposit), bank[1])
        assertEquals(InvObj(other, 10), bank[2])
        assertEquals(InvObj(stackable, 5), source[fullStackSlot])
        assertNull(source[1 - fullStackSlot])
        assertEquals(2, player.bankTabSize1)
        assertEquals(1, player.bankTabSizeMain)
        assertEquals(
            listOf(InvObj(stackable, Int.MAX_VALUE), InvObj(deposit)),
            bank.toList().take(player.bankTabSize1),
        )
        assertEquals(
            listOf(InvObj(other, 10)),
            bank.toList().drop(player.bankTabSize1).take(player.bankTabSizeMain),
        )
        assertEquals(3, bank.occupiedSpace())
        assertEquals(1, source.occupiedSpace())
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `bulk deposit into an existing stack reuses an interior hole`(
        worn: Boolean,
        state: GameTestState,
    ) = state.runGameTest(BankInvScript::class) {
            val bank = openBank(player)
            bank[0] = InvObj("obj.coins", 10)
            bank[2] = InvObj("obj.bronze_dagger", 20)
            bank[3] = InvObj("obj.bronze_sword", 30)
            player.bankTabSize1 = 3
            player.bankTabSizeMain = 1
            player.selectedTab = BankTab.Tab1
            val source = if (worn) player.worn else player.inv
            source[3] = InvObj("obj.coins", 5)

            player.ifButton(if (worn) ServerCacheManager.fromComponent("component.bankmain:depositworn") else ServerCacheManager.fromComponent("component.bankmain:depositinv"))
            advance()

            assertEquals(
                listOf(InvObj("obj.coins", 15), null, InvObj("obj.bronze_dagger", 20)),
                bank.toList().take(player.bankTabSize1),
            )
            assertEquals(
                listOf(InvObj("obj.bronze_sword", 30)),
                bank.toList().drop(player.bankTabSize1).take(player.bankTabSizeMain),
            )
            assertEquals(3, player.bankTabSize1)
            assertEquals(1, player.bankTabSizeMain)
            assertTrue(source.isEmpty())
            assertEquals(3, bank.occupiedSpace())
        }

    @ParameterizedTest
    @CsvSource("false,0", "false,1", "false,2", "true,0", "true,1", "true,2")
    fun `bulk deposit keeps partial deposits within available tab space`(
        worn: Boolean,
        freeSlots: Int,
        state: GameTestState,
    ) = state.runGameTest(BankInvScript::class) {
        val bank = openBank(player)
        bank[0] = InvObj("obj.coins", Int.MAX_VALUE - 2)
        bank[1] = InvObj("obj.bronze_sword", 10)
        player.bankTabSize1 = 1
        player.bankTabSizeMain = 1
        player.bankCapacity = 2 + freeSlots
        player.selectedTab = BankTab.Tab1
        val source = if (worn) player.worn else player.inv
        source[0] = InvObj("obj.bronze_dagger")
        source[1] = InvObj("obj.coins", 5)
        source[2] = InvObj("obj.airrune", 7)

        player.ifButton(
            ServerCacheManager.fromComponent(
                if (worn) "component.bankmain:depositworn" else "component.bankmain:depositinv"
            )
        )
        advance()

        val expectedTab = buildList {
            add(InvObj("obj.coins", Int.MAX_VALUE))
            if (freeSlots > 0) add(InvObj("obj.bronze_dagger"))
            if (freeSlots > 1) add(InvObj("obj.airrune", 7))
        }
        assertEquals(expectedTab, bank.toList().take(player.bankTabSize1))
        assertEquals(
            listOf(InvObj("obj.bronze_sword", 10)),
            bank.toList().drop(player.bankTabSize1).take(player.bankTabSizeMain),
        )
        assertEquals(1 + freeSlots, player.bankTabSize1)
        assertEquals(1, player.bankTabSizeMain)
        assertEquals(InvObj("obj.coins", 3), source[1])
        assertEquals(if (freeSlots == 0) InvObj("obj.bronze_dagger") else null, source[0])
        assertEquals(if (freeSlots < 2) InvObj("obj.airrune", 7) else null, source[2])
        assertEquals(2 + freeSlots, bank.occupiedSpace())
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `bulk deposit closes unused reservation before the following tab`(
        worn: Boolean,
        state: GameTestState,
    ) = state.runGameTest(BankInvScript::class) {
        val restricted = firstObjType {
            it.resolvedDummyitem == Dummyitem.GraphicOnly && it.param(params.no_bank) == 0
        }
        val bank = openBank(player)
        bank[0] = InvObj("obj.coins", 10)
        bank[1] = InvObj("obj.bronze_sword")
        player.bankTabSize1 = 1
        player.bankTabSizeMain = 1
        player.selectedTab = BankTab.Tab1
        val source = if (worn) player.worn else player.inv
        source[0] = InvObj(restricted)
        source[1] = InvObj("obj.bronze_dagger")

        player.ifButton(
            ServerCacheManager.fromComponent(
                if (worn) "component.bankmain:depositworn" else "component.bankmain:depositinv"
            )
        )
        advance()

        assertEquals(
            listOf(InvObj("obj.coins", 10), InvObj("obj.bronze_dagger")),
            bank.toList().take(player.bankTabSize1),
        )
        assertEquals(
            listOf(InvObj("obj.bronze_sword")),
            bank.toList().drop(player.bankTabSize1).take(player.bankTabSizeMain),
        )
        assertEquals(2, player.bankTabSize1)
        assertEquals(1, player.bankTabSizeMain)
        assertEquals(InvObj(restricted), source[0])
        assertNull(source[1])
        assertEquals(3, bank.occupiedSpace())
        assertEquals(1, source.occupiedSpace())
    }

    @ParameterizedTest
    @CsvSource("false,false", "false,true", "true,false", "true,true")
    fun `bulk deposit preserves unbankable items in a selected tab with a hole`(
        worn: Boolean,
        includeBankable: Boolean,
        state: GameTestState,
    ) = state.runGameTest(BankInvScript::class) {
        val unbankable = firstObjType { it.param(params.no_bank) != 0 }
        val bank = openBank(player)
        bank[0] = InvObj("obj.coins", 10)
        bank[2] = InvObj("obj.bronze_sword")
        bank[3] = InvObj("obj.bronze_dagger")
        player.bankTabSize1 = 3
        player.bankTabSizeMain = 1
        player.selectedTab = BankTab.Tab1
        val source = if (worn) player.worn else player.inv
        source[0] = InvObj(unbankable)
        if (includeBankable) source[1] = InvObj("obj.airrune", 7)

        player.ifButton(
            ServerCacheManager.fromComponent(
                if (worn) "component.bankmain:depositworn" else "component.bankmain:depositinv"
            )
        )
        advance()

        assertEquals(
            listOf(
                InvObj("obj.coins", 10),
                if (includeBankable) InvObj("obj.airrune", 7) else null,
                InvObj("obj.bronze_sword"),
            ),
            bank.toList().take(player.bankTabSize1),
        )
        assertEquals(
            listOf(InvObj("obj.bronze_dagger")),
            bank.toList().drop(player.bankTabSize1).take(player.bankTabSizeMain),
        )
        assertEquals(3, player.bankTabSize1)
        assertEquals(1, player.bankTabSizeMain)
        assertEquals(InvObj(unbankable), source[0])
        assertNull(source[1])
        assertEquals(1, source.occupiedSpace())
        assertEquals(if (includeBankable) 4 else 3, bank.occupiedSpace())
    }
}
