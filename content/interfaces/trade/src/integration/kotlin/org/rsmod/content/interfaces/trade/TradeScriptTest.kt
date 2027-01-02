package org.rsmod.content.interfaces.trade

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import net.rsprot.protocol.game.incoming.misc.user.CloseModal
import net.rsprot.protocol.game.incoming.players.OpPlayer
import net.rsprot.protocol.game.outgoing.interfaces.IfSetText
import net.rsprot.protocol.game.outgoing.inv.UpdateInvFull
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.api.account.AccountManager
import org.rsmod.api.net.rsprot.handlers.CloseModalHandler
import org.rsmod.api.net.rsprot.handlers.OpPlayerHandler
import org.rsmod.api.player.interact.PlayerInteractions
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.typePlayerUidVarp
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.capture.CaptureClient
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.world.WorldType
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

// Transactions share a static slot buffer that is only safe on one thread, like the game loop.
@Execution(ExecutionMode.SAME_THREAD)
class TradeScriptTest {
    @Test
    fun GameTestState.`request is announced then reciprocated into the offer screen`() = trade {
        requestTrade(other, player)
        advance()
        assertTrue(ChatType.TradeSent.id to "Sending trade offer..." in other.messages())
        assertTrue(ChatType.TradeReq.id to "Bob wishes to trade with you." in player.messages())
        assertEquals("Bob", player.capture.filterIsInstance<MessageGame>().single().name)
        assertModalNotOpen(MAIN)

        requestTrade(player, other)
        advance()
        for (trader in listOf(player, other)) {
            assertModalOpen(MAIN, trader)
            assertModalOpen(SIDE, trader)
        }
    }

    @Test
    fun GameTestState.`requests in the same tick open one trade`() = trade {
        requestTrade(player, other)
        requestTrade(other, player)
        advance()
        assertModalOpen(MAIN)
        assertModalOpen(MAIN, other)
    }

    @Test
    fun GameTestState.`a request for someone else is not accepted`() = trade {
        val third = trader("Carol", player.coords.translateZ(1))
        requestTrade(player, third)
        advance()
        requestTrade(other, player)
        advance()
        assertModalNotOpen(MAIN)
        assertModalNotOpen(MAIN, other)
    }

    @Test
    fun GameTestState.`a trading player is busy`() = trade {
        open()
        val third = trader("Carol", player.coords.translateZ(1))
        requestTrade(third, player)
        advance()
        assertMessageSent("Other player is busy at the moment.", third)
        assertEquals(emptyList<Any>(), player.messages())
        assertModalOpen(MAIN)
        assertModalOpen(MAIN, other)
    }

    @ParameterizedTest
    @ValueSource(
        ints =
            [
                PlayerGamemode.IRONMAN,
                PlayerGamemode.ULTIMATE_IRONMAN,
                PlayerGamemode.HARDCORE_IRONMAN,
            ]
    )
    fun `ironmen neither send nor receive requests`(mode: Int, state: GameTestState) =
        state.trade {
            other.gamemode = mode
            player.tradeRequest = other.uid
            requestTrade(other, player)
            advance()
            assertMessageSent("You are an Ironman. You stand alone.", other)
            assertEquals(emptyList<Any>(), player.messages())

            requestTrade(player, other)
            advance()
            assertTrue(player.messages().single().second.startsWith("Bob is an Ironman."))
            assertModalNotOpen(MAIN)
            assertModalNotOpen(MAIN, other)
        }

    @ParameterizedTest
    @ValueSource(
        ints =
            [
                PlayerGamemode.GROUP_IRONMAN,
                PlayerGamemode.HARDCORE_GROUP_IRONMAN,
                PlayerGamemode.UNRANKED_GROUP_IRONMAN,
            ]
    )
    fun `group ironmen cannot trade without a verified group`(mode: Int, state: GameTestState) =
        state.trade {
            for (partnerMode in listOf(PlayerGamemode.NORMAL, mode)) {
                player.gamemode = partnerMode
                other.gamemode = mode
                requestTrade(other, player)
                advance()
                assertMessageSent("You are a Group Ironman. You can only trade members of your group.", other)
                assertEquals(emptyList<Any>(), player.messages())

                requestTrade(player, other)
                advance()
                assertEquals(emptyList<Any>(), other.messages())
                assertModalNotOpen(MAIN)
                assertModalNotOpen(MAIN, other)
            }
        }

    @Test
    fun GameTestState.`players on different world types cannot trade`() = trade {
        other.worldType = WorldType.GRIDMASTER
        requestTrade(player, other)
        advance()
        assertMessageSent("Other player is playing a different game mode.")
        assertEquals(emptyList<Any>(), other.messages())
    }

    @ParameterizedTest
    @CsvSource("Op1,1", "Op2,5", "Op3,10", "Op4,20")
    fun `offer and remove ops move their amount`(
        op: IfButtonOp,
        amount: Int,
        state: GameTestState,
    ) = state.trade {
        repeat(20) { player.inv.set(it + 4, InvObj(DAGGER))}
        player.inv.set(3, InvObj(COINS, 20))
        open()

        offer(player, 3, op)
        offer(player, 4, op)
        advance()
        assertEquals(amount, player.tradeOffer.count(COINS))
        assertEquals(amount, player.tradeOffer.count(DAGGER))
        assertEquals(20 - amount, player.inv.count(COINS))
        assertEquals(20 - amount, player.inv.count(DAGGER))

        offer(player, player.inv.objs.indexOfFirst { it?.id == InvObj(COINS).id }, IfButtonOp.Op4)
        offer(player, player.inv.objs.indexOfFirst { it?.id == InvObj(DAGGER).id }, IfButtonOp.Op4)
        advance()
        assertTrue(player.inv.isEmpty())

        remove(player, player.offerSlot(COINS), op)
        remove(player, player.offerSlot(DAGGER), op)
        advance()
        assertEquals(amount, player.inv.count(COINS))
        assertEquals(amount, player.inv.count(DAGGER))
        assertEquals(20 - amount, player.tradeOffer.count(COINS))
        assertEquals(20 - amount, player.tradeOffer.count(DAGGER))
    }

    @ParameterizedTest
    @CsvSource("0,0", "7,7", "20,20", "2147483647,20")
    fun `x amounts are capped to what is held`(entered: Int, moved: Int, state: GameTestState) =
        state.trade {
            player.inv.set(0, InvObj(COINS, 20))
            open()
            offer(player, 0, IfButtonOp.Op5)
            advance()
            player.resumeCountDialog(entered)
            advance()
            assertEquals(moved, player.tradeOffer.count(COINS))
            assertEquals(20 - moved, player.inv.count(COINS))

            offer(player, 0, IfButtonOp.Op4)
            advance()
            remove(player, 0, IfButtonOp.Op5)
            advance()
            player.resumeCountDialog(entered)
            advance()
            assertEquals(20 - moved, player.tradeOffer.count(COINS))
            assertEquals(moved, player.inv.count(COINS))
        }

    @Test
    fun GameTestState.`an x amount answered after the trade ended moves nothing`() = trade {
        player.inv.set(0, InvObj(COINS, 20))
        open()
        offer(player, 0, IfButtonOp.Op5)
        advance()
        other.closeModal()
        player.resumeCountDialog(5)
        advance()
        advance()
        assertClosed()
        assertEquals(20, player.inv.count(COINS))
    }

    @Test
    fun GameTestState.`examine moves nothing on either offer`() = trade {
        player.inv.set(0, InvObj(COINS, 20))
        player.inv.set(1, InvObj(DAGGER))
        open()
        offer(player, 0)
        advance()
        offer(player, 1, IfButtonOp.Op10)
        remove(player, 0, IfButtonOp.Op10)
        button(other, "component.trademain:other_offer", 0, IfButtonOp.Op10)
        advance()
        assertEquals(2, player.capture.countOf<RunClientScript>())
        assertEquals(1, other.capture.countOf<RunClientScript>())
        assertEquals(1, player.tradeOffer.count(COINS))
        assertEquals(19, player.inv.count(COINS))
    }

    @Test
    fun GameTestState.`untradeable objs cannot be offered`() = trade {
        val untradeable = firstObjType { !it.tradeable }.internalName
        player.inv.set(0, InvObj(untradeable))
        open()
        offer(player, 0)
        advance()
        assertMessageSent("You cannot trade that item.")
        assertTrue(player.tradeOffer.isEmpty())
        assertEquals(1, player.inv.count(untradeable))
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `a fresh ensouled head is offered as the tradeable head`(
        complete: Boolean,
        state: GameTestState,
    ) = state.trade {
        player.inv.set(0, InvObj(FRESH_HEAD))
        player.inv.set(1, InvObj(FRESH_HEAD))
        player.inv.set(2, InvObj(HEAD))
        open()
        offer(player, 0, IfButtonOp.Op4)
        advance()
        assertEquals(2, player.tradeOffer.count(HEAD))
        assertEquals(1, player.inv.count(HEAD))
        assertEquals(0, player.inv.count(FRESH_HEAD))

        if (complete) {
            confirm()
            acceptConfirm(player)
            acceptConfirm(other)
        } else {
            player.closeModal()
        }
        advance()
        assertClosed()
        assertEquals(if (complete) 1 else 3, player.inv.count(HEAD))
        assertEquals(if (complete) 2 else 0, other.inv.count(HEAD))
        assertConserved(HEAD, 3)
        assertConserved(FRESH_HEAD, 0)
    }

    @Test
    fun GameTestState.`changes show value, free slots and the mirrored offer`() = trade {
        player.inv.set(0, InvObj(COINS, 1500))
        open()
        assertTrue("Bob has 28 free inventory slots." in player.texts())

        offer(player, 0, IfButtonOp.Op4)
        advance()
        assertTrue("You offer:<br>(Value: <col=ffffff>1,500</col> coins)" in player.texts())
        assertTrue("Alice offers:<br>(Value: <col=ffffff>1,500</col> coins)" in other.texts())
        val mirrored = other.capture.filterIsInstance<UpdateInvFull>().single()
        assertTrue(mirrored.combinedId < -70000)
        assertEquals(1, mirrored.capacity)
        assertFalse(player.offerReduced)

        remove(player, 0)
        advance()
        assertTrue(player.offerReduced)
        assertTrue(other.partnerOfferReduced)
        assertFalse(other.offerReduced)
        assertTrue(listOf<Any>(0, 0) in player.slotChanges())
        assertTrue(listOf<Any>(1, 0) in other.slotChanges())
    }

    @Test
    fun GameTestState.`waiting status is shown and any change resets both accepts`() = trade {
        player.inv.set(0, InvObj(COINS, 20))
        other.inv.set(0, InvObj(COINS, 20))
        open()
        for (changer in listOf(player, other)) {
            accept(player)
            advance()
            assertTrue("Waiting for other player..." in player.texts())
            assertTrue("Other player has accepted." in other.texts())

            offer(changer, 0)
            advance()
            assertFalse(player.tradeAccepted)
            accept(other)
            advance()
            assertTrue(other.tradeAccepted)
            assertModalOpen(MAIN)

            remove(changer, 0)
            advance()
            assertFalse(other.tradeAccepted)
            accept(player)
            advance()
            assertModalOpen(MAIN)
            offer(changer, 0)
            remove(changer, 0)
            advance()
            assertFalse(player.tradeAccepted)
        }
    }

    @Test
    fun GameTestState.`a change locks the partner's accept for five ticks`() = trade {
        other.delayDisabled = false
        player.inv.set(0, InvObj(COINS, 20))
        open()
        offer(player, 0)
        accept(player)
        advance()
        assertTrue(player.tradeAccepted)

        repeat(4) {
            assertTrue(other.acceptDelay > 0)
            accept(other)
            advance()
            assertFalse(other.tradeAccepted)
        }
        advance()
        assertEquals(0, other.acceptDelay)
        accept(other)
        advance()
        assertModalOpen(CONFIRM)
        assertModalOpen(CONFIRM, other)
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `accept and remove in one tick never confirms the old offer`(
        removeFirst: Boolean,
        state: GameTestState,
    ) = state.trade {
        player.inv.set(0, InvObj(COINS, 20))
        open()
        offer(player, 0, IfButtonOp.Op4)
        advance()
        accept(player)
        advance()
        remove(player, 0)
        accept(other)
        val order = if (removeFirst) listOf(player, other) else listOf(other, player)
        order.forEach { it.processInput() }
        advance()
        assertConserved(COINS, 20)
        val confirming = player.ui.containsModal(CONFIRM)
        assertEquals(!removeFirst, confirming)
        assertEquals(confirming, other.ui.containsModal(CONFIRM))
        assertEquals(if (confirming) 20 else 19, player.tradeOffer.count(COINS))
    }

    @Test
    fun GameTestState.`a full trade swaps stackable, noted and single objs once`() = trade {
        val note = InvObj("obj.cert_bronze_dagger", 50)
        player.inv.set(0, InvObj(COINS, 100))
        player.inv.set(1, note)
        other.inv.set(0, InvObj(DAGGER))
        other.inv.set(1, InvObj(COINS, 5))
        open()
        offer(player, 0, IfButtonOp.Op3)
        offer(player, 1, IfButtonOp.Op4)
        offer(other, 0)
        advance()
        confirm()

        assertTrue("Trading with:<br>Bob" in player.texts())
        assertTrue("Are you sure you want to make this trade?" in player.texts())
        acceptConfirm(player)
        advance()
        assertTrue("Waiting for other player..." in player.texts())
        assertTrue("Other player has accepted." in other.texts())
        assertEquals(50, player.tradeOffer.count("obj.cert_bronze_dagger"))

        acceptConfirm(other)
        advance()
        assertTrue(ChatType.Trade.id to "Accepted trade." in player.messages())
        assertTrue(ChatType.Trade.id to "Accepted trade." in other.messages())
        assertClosed()
        assertEquals(90, player.inv.count(COINS))
        assertEquals(1, player.inv.count(DAGGER))
        assertEquals(15, other.inv.count(COINS))
        assertEquals(50, other.inv.count("obj.cert_bronze_dagger"))
        assertEquals(2, player.inv.occupiedSpace())
        assertEquals(2, other.inv.occupiedSpace())
    }

    @Test
    fun GameTestState.`both accepting each screen in the same tick trades once`() = trade {
        player.inv.set(0, InvObj(COINS, 100))
        open()
        offer(player, 0, IfButtonOp.Op4)
        advance()
        confirm()
        repeat(2) {
            acceptConfirm(player)
            acceptConfirm(other)
        }
        advance()
        assertClosed()
        assertTrue(player.inv.isEmpty())
        assertEquals(100, other.inv.count(COINS))
        assertConserved(COINS, 100)
    }

    @Test
    fun GameTestState.`full inventories can swap one for one`() = trade {
        player.fillInv(InvObj(DAGGER))
        other.fillInv(InvObj(SWORD))
        open()
        offer(player, 0, IfButtonOp.Op4)
        offer(other, 0, IfButtonOp.Op4)
        advance()
        confirm()
        acceptConfirm(player)
        acceptConfirm(other)
        advance()
        assertEquals(28, player.inv.count(SWORD))
        assertEquals(28, other.inv.count(DAGGER))
        assertClosed()
    }

    @Test
    fun GameTestState.`offers that do not fit cannot be accepted by either side`() = trade {
        player.inv.set(0, InvObj(DAGGER))
        other.fillInv(InvObj(SWORD))
        open()
        offer(player, 0)
        advance()
        assertNotAcceptable()
    }

    @Test
    fun GameTestState.`offers overflowing a stack cannot be accepted by either side`() = trade {
        player.inv.set(0, InvObj(COINS, 1))
        other.inv.set(0, InvObj(COINS, Int.MAX_VALUE))
        open()
        offer(player, 0)
        advance()
        assertNotAcceptable()
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `an exchange that stopped fitting returns both offers`(
        overflow: Boolean,
        state: GameTestState,
    ) = state.trade {
        player.inv.set(0, InvObj(COINS, 10))
        player.inv.set(1, InvObj(DAGGER))
        other.inv.set(0, InvObj(SWORD))
        open()
        offer(player, 0, IfButtonOp.Op4)
        offer(player, 1)
        offer(other, 0)
        advance()
        confirm()
        if (overflow) {
            other.inv.set(5, InvObj(COINS, Int.MAX_VALUE))
        } else {
            (1 until other.inv.size).forEach { other.inv.set(it, InvObj("obj.logs"))}
        }
        acceptConfirm(player)
        acceptConfirm(other)
        advance()

        assertClosed()
        assertEquals(10, player.inv.count(COINS))
        assertEquals(1, player.inv.count(DAGGER))
        assertEquals(1, other.inv.count(SWORD))
        assertEquals(0, player.inv.count(SWORD))
        assertEquals(0, other.inv.count(DAGGER))
        assertEquals(if (overflow) Int.MAX_VALUE else 0, other.inv.count(COINS))
    }

    @Test
    fun GameTestState.`an offer that no longer fits is kept and reclaimed once`() = trade {
        player.inv.set(0, InvObj(DAGGER))
        player.inv.set(1, InvObj(COINS, 5))
        open()
        offer(player, 0)
        offer(player, 1, IfButtonOp.Op4)
        advance()
        player.fillInv(InvObj(SWORD))
        player.inv.set(27, null)
        player.closeModal()
        advance()
        assertTrue(player.ui.modals.isEmpty())
        assertEquals(1, player.inv.count(DAGGER) + player.inv.count(COINS) / 5)
        assertEquals(1, player.tradeOffer.occupiedSpace())
        assertMessageSent(NO_SPACE)

        requestTrade(player, other)
        advance()
        assertMessageSent(NO_SPACE)
        assertEquals(emptyList<Any>(), other.messages())

        player.inv.set(0, null)
        repeat(2) { eventBus.publish(SessionStateEvent.Login(player)) }
        assertTrue(player.tradeOffer.isEmpty())
        assertEquals(1, player.inv.count(DAGGER))
        assertEquals(5, player.inv.count(COINS))
        assertEquals(26, player.inv.count(SWORD))
    }

    @Test
    fun GameTestState.`an outstanding request does not open a trade over kept items`() = trade {
        requestTrade(other, player)
        advance()
        other.fillInv(InvObj(SWORD))
        other.inv.set(27, null)
        other.tradeOffer.set(0, InvObj(DAGGER))
        other.tradeOffer.set(1, InvObj(DAGGER))
        requestTrade(player, other)
        advance()
        assertMessageSent("Other player doesn't have enough inventory space for this trade.")
        assertMessageSent(NO_SPACE, other)
        for (trader in listOf(player, other)) {
            assertModalNotOpen(MAIN, trader)
            assertEquals(0, trader.tradeStage)
        }
        assertEquals(1, other.inv.count(DAGGER))
        assertEquals(1, other.tradeOffer.count(DAGGER))

        other.inv.set(0, null)
        requestTrade(player, other)
        advance()
        assertModalOpen(MAIN)
        assertModalOpen(MAIN, other)
        assertTrue(other.tradeOffer.isEmpty())
        assertEquals(2, other.inv.count(DAGGER))
        assertEquals(26, other.inv.count(SWORD))
    }

    @Test
    fun GameTestState.`no trade starts while too many are waiting to be saved`() =
        runInjectedGameTest(AccountManager::class, null, TradeScript::class) { accounts ->
            setUpTraders()
            requestTrade(other, player)
            advance()
            while (!accounts.isSaverRejectingExchanges()) {
                accounts.saveExchange(player, other)
            }
            requestTrade(player, other)
            advance()
            assertMessageSent(UNAVAILABLE)
            assertModalNotOpen(MAIN)
            assertModalNotOpen(MAIN, other)
        }

    @Test
    fun GameTestState.`a confirmed trade is cancelled if too many are waiting to be saved`() =
        runInjectedGameTest(AccountManager::class, null, TradeScript::class) { accounts ->
            setUpTraders()
            player.characterId = other.characterId + 1
            player.inv.set(0, InvObj(COINS, 100))
            other.inv.set(0, InvObj(DAGGER))
            open()
            offer(player, 0, IfButtonOp.Op4)
            offer(other, 0)
            advance()
            confirm()
            acceptConfirm(player)
            advance()
            assertFalse(accounts.isSaverRejectingExchanges())
            repeat(MAX_UNSAVED_TRADES) { accounts.saveExchange(player, other) }
            assertTrue(accounts.isSaverRejectingExchanges())

            acceptConfirm(other)
            advance()
            assertMessageSent(UNAVAILABLE)
            assertMessageSent(UNAVAILABLE, other)
            assertClosed()
            assertEquals(100, player.inv.count(COINS))
            assertEquals(1, other.inv.count(DAGGER))
            assertEquals(1, player.inv.occupiedSpace())
            assertEquals(1, other.inv.occupiedSpace())
        }

    @ParameterizedTest
    @CsvSource(
        "Offer,Decline",
        "Offer,Close",
        "Offer,Walk",
        "Offer,Logout",
        "Offer,Disconnect",
        "Confirm,Decline",
        "Confirm,Close",
        "Confirm,Walk",
        "Confirm,Logout",
        "Confirm,Disconnect",
    )
    fun `leaving either screen returns every obj once`(
        stage: String,
        exit: Exit,
        state: GameTestState,
    ) = state.trade {
        player.inv.set(0, InvObj(COINS, 100))
        player.inv.set(1, InvObj(DAGGER))
        other.inv.set(0, InvObj(COINS, 7))
        other.inv.set(1, InvObj(SWORD))
        open()
        offer(player, 0, IfButtonOp.Op2)
        offer(player, 1)
        offer(other, 0, IfButtonOp.Op4)
        offer(other, 1)
        advance()
        if (stage == "Confirm") {
            confirm()
            acceptConfirm(other)
        } else {
            accept(other)
        }
        advance()

        exit(player, exit)
        exit(other, exit)
        advance()
        assertClosed()
        assertEquals(100, player.inv.count(COINS))
        assertEquals(1, player.inv.count(DAGGER))
        assertEquals(7, other.inv.count(COINS))
        assertEquals(1, other.inv.count(SWORD))
        assertEquals(2, player.inv.occupiedSpace())
        assertEquals(2, other.inv.occupiedSpace())
    }

    @ParameterizedTest
    @CsvSource(
        "Offer,Logout,true",
        "Offer,Disconnect,true",
        "Offer,Disconnect,false",
        "Confirm,Logout,true",
        "Confirm,Disconnect,true",
        "Confirm,Disconnect,false",
    )
    fun `one side leaving cancels the trade even as the partner accepts`(
        stage: String,
        exit: Exit,
        partnerAccepts: Boolean,
        state: GameTestState,
    ) = state.trade {
        player.inv.set(0, InvObj(COINS, 100))
        other.inv.set(0, InvObj(DAGGER))
        open()
        offer(player, 0, IfButtonOp.Op4)
        offer(other, 0)
        advance()
        if (stage == "Confirm") {
            confirm()
            acceptConfirm(player)
        } else {
            accept(player)
        }
        advance()
        exit(player, exit)
        if (partnerAccepts) {
            if (stage == "Confirm") acceptConfirm(other) else accept(other)
        }
        advance()
        assertClosed()
        assertEquals(100, player.inv.count(COINS))
        assertEquals(1, other.inv.count(DAGGER))
        assertEquals(1, player.inv.occupiedSpace())
        assertEquals(1, other.inv.occupiedSpace())
        assertTrue(ChatType.Trade.id to "Other player declined trade." in other.messages())
    }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `ending a trade clears the chat partner for both`(
        complete: Boolean,
        state: GameTestState,
    ) = state.trade {
        open()
        confirm()
        if (complete) {
            acceptConfirm(player)
            acceptConfirm(other)
        } else {
            player.closeModal()
        }
        advance()
        assertClosed()
        for (trader in listOf(player, other)) {
            val partners = trader.capture.filterIsInstance<RunClientScript>().filter { it.id == PARTNER_SET }
            assertEquals(listOf<Any>(""), partners.last().values)
        }
    }

    @Test
    fun GameTestState.`the player left behind is told and can trade again`() = trade {
        player.inv.set(0, InvObj(COINS, 100))
        open()
        offer(player, 0)
        advance()
        player.closeModal()
        advance()
        assertTrue(ChatType.Trade.id to "Other player declined trade." in other.messages())
        assertFalse(ChatType.Trade.id to "Other player declined trade." in player.messages())

        open()
        assertTrue(player.tradeOffer.isEmpty())
        assertFalse(other.partnerOfferReduced)
    }

    @Test
    fun GameTestState.`an offer saved mid-trade is returned on login`() = trade {
        player.tradeOffer.set(4, InvObj(COINS, 9))
        eventBus.publish(SessionStateEvent.Login(player))
        assertTrue(player.tradeOffer.isEmpty())
        assertEquals(9, player.inv.count(COINS))
    }

    enum class Exit {
        Decline,
        Close,
        Walk,
        Logout,
        Disconnect,
    }

    private fun GameTestState.trade(body: GameTestScope.() -> Unit) =
        runGameTest(TradeScript::class) {
            setUpTraders()
            body()
        }

    private fun GameTestScope.setUpTraders() {
        player.displayName = "Alice"
        player.observerUUID = 1L
        player.placeAt(CoordGrid(0, 50, 50, 21, 18))
        player.delayDisabled = true
        trader("Bob", player.coords.translateX(1))
        advance()
    }

    private fun GameTestScope.trader(name: String, coords: CoordGrid): Player {
        allocZoneCollision(coords)
        val trader = registerPlayer(coords)
        trader.displayName = name
        trader.delayDisabled = true
        return trader
    }

    private val GameTestScope.other: Player
        get() = players.first { it.displayName == "Bob" }

    private val Player.capture: CaptureClient
        get() = client as CaptureClient

    private var Player.delayDisabled by boolVarBit("varbit.trade_delay_disabled")
    private var Player.tradeRequest by typePlayerUidVarp("varp.trade_request")
    private val Player.tradePartner by typePlayerUidVarp("varp.trade_partner")
    private val Player.tradeStage by intVarBit("varbit.trade_stage")
    private val Player.tradeAccepted by boolVarBit("varbit.trade_accepted")
    private val Player.acceptDelay by intVarBit("varbit.trade_accept_delay")
    private val Player.offerReduced by boolVarBit("varbit.trade_this_player_removed")
    private val Player.partnerOfferReduced by boolVarBit("varbit.trade_other_player_removed")

    private val Player.tradeOffer: Inventory
        get() = invMap.getOrPut("inv.tradeoffer")

    private fun GameTestScope.open() {
        requestTrade(player, other)
        advance()
        requestTrade(other, player)
        advance()
        assertModalOpen(MAIN)
        assertModalOpen(MAIN, other)
    }

    private fun GameTestScope.confirm() {
        accept(player)
        accept(other)
        advance()
        assertModalOpen(CONFIRM)
        assertModalOpen(CONFIRM, other)
        assertModalNotOpen(SIDE)
        assertModalNotOpen(SIDE, other)
    }

    private fun GameTestScope.requestTrade(trader: Player, target: Player) {
        val interactions = PlayerInteractions(eventBus)
        val handler = OpPlayerHandler(eventBus, players, interactions)
        trader.capture.queue(handler, OpPlayer(target.slotId, controlKey = false, op = 4))
    }

    private fun Player.closeModal() = capture.queue(CloseModalHandler(), CloseModal)

    private fun Player.processInput() {
        client.read(this)
        capture.clearIncoming()
    }

    private fun GameTestScope.button(trader: Player, component: String, sub: Int?, op: IfButtonOp = IfButtonOp.Op1) =
        trader.ifButton(ServerCacheManager.fromComponent(component), sub, op)

    private fun GameTestScope.offer(trader: Player, slot: Int, op: IfButtonOp = IfButtonOp.Op1) =
        button(trader, "component.tradeside:side_layer", slot, op)

    private fun GameTestScope.remove(trader: Player, slot: Int, op: IfButtonOp = IfButtonOp.Op1) =
        button(trader, "component.trademain:your_offer", slot, op)

    private fun GameTestScope.accept(trader: Player) = button(trader, "component.trademain:accept", null)

    private fun GameTestScope.acceptConfirm(trader: Player) = button(trader, "component.tradeconfirm:trade2accept", null)

    private fun GameTestScope.exit(trader: Player, exit: Exit) {
        when (exit) {
            Exit.Decline -> {
                button(trader, "component.trademain:decline", null)
                button(trader, "component.tradeconfirm:trade2decline", null)
            }
            Exit.Close -> trader.closeModal()
            Exit.Walk -> trader.moveGameClick(trader.coords.translateZ(2))
            Exit.Logout -> trader.manualLogout = true
            Exit.Disconnect -> trader.clientDisconnected.set(true)
        }
    }

    private fun Player.offerSlot(obj: String): Int =
        tradeOffer.objs.indexOfFirst { it?.id == InvObj(obj).id }

    private fun Player.messages(): List<Pair<Int, String>> =
        capture.mapOf<MessageGame, _> { it.type to it.message }

    private fun Player.texts(): List<String> = capture.mapOf(IfSetText::text)

    private fun Player.slotChanges(): List<List<Any>> =
        capture.filterIsInstance<RunClientScript>().filter { it.id == SLOT_CHANGED }.map { it.values }

    private fun GameTestScope.assertNotAcceptable() {
        accept(player)
        accept(other)
        advance()
        assertMessageSent("Other player doesn't have enough inventory space for this trade.")
        assertMessageSent("You don't have enough inventory space for this trade.", other)
        assertFalse(player.tradeAccepted)
        assertFalse(other.tradeAccepted)
        assertModalOpen(MAIN)
        assertModalOpen(MAIN, other)
    }

    private fun GameTestScope.assertClosed() {
        for (trader in listOf(player, other)) {
            assertTrue(trader.ui.modals.isEmpty())
            assertTrue(trader.tradeOffer.isEmpty())
            assertEquals(0, trader.tradeStage)
            assertNull(trader.tradePartner?.resolve(players))
        }
    }

    private fun GameTestScope.assertConserved(obj: String, count: Int) {
        val held = listOf(player, other).sumOf { it.inv.count(obj) + it.tradeOffer.count(obj) }
        assertEquals(count, held)
    }

    private companion object {
        const val MAIN = "interface.trademain"
        const val SIDE = "interface.tradeside"
        const val CONFIRM = "interface.tradeconfirm"

        const val COINS = "obj.coins"
        const val DAGGER = "obj.bronze_dagger"
        const val SWORD = "obj.bronze_sword"
        const val HEAD = "obj.arceuus_corpse_bear"
        const val FRESH_HEAD = "obj.arceuus_corpse_bear_initial"

        const val NO_SPACE = "You don't have enough inventory space to take back all of your trade offer."
        const val UNAVAILABLE = "Trading is temporarily unavailable. Please try again later."
        const val MAX_UNSAVED_TRADES = 100

        val PARTNER_SET = "clientscript.[clientscript,trade_partner_set]".asRSCM(RSCMType.CLIENTSCRIPT)
        val SLOT_CHANGED = "clientscript.[clientscript,trade_slot_changed]".asRSCM(RSCMType.CLIENTSCRIPT)
    }
}
