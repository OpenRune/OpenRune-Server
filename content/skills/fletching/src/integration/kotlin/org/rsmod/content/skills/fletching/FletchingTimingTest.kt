package org.rsmod.content.skills.fletching

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.validButtons
import org.rsmod.game.inv.InvObj

/** Craft timing through the real game loop and queue processor. */
@Execution(ExecutionMode.SAME_THREAD)
class FletchingTimingTest {
    @Test
    fun GameTestState.`arrow shafts come two ticks after the pick then every three`() =
        runGameTest(FletchingScript::class) {
            cut(logs = "obj.logs", count = 4, button = 0)
            assertEquals(listOf(2, 5, 8, 11), craftTicks("obj.arrow_shaft", crafts = 4))
        }

    @Test
    fun GameTestState.`maple longbows come two ticks after the pick then every three`() =
        runGameTest(FletchingScript::class) {
            cut(logs = "obj.maple_logs", count = 3, button = 2)
            assertEquals(listOf(2, 5, 8), craftTicks("obj.unstrung_maple_longbow", crafts = 3))
        }

    @Test
    fun GameTestState.`a held fletching knife takes a tick off every bow after the first`() =
        runGameTest(FletchingScript::class) {
            cut(logs = "obj.maple_logs", count = 3, button = 2, fletchingKnife = Held)
            assertEquals(listOf(2, 4, 6), craftTicks("obj.unstrung_maple_longbow", crafts = 3))
        }

    @Test
    fun GameTestState.`a worn fletching knife speeds up bows too`() =
        runGameTest(FletchingScript::class) {
            cut(logs = "obj.maple_logs", count = 3, button = 2, fletchingKnife = Worn)
            assertEquals(listOf(2, 4, 6), craftTicks("obj.unstrung_maple_longbow", crafts = 3))
        }

    @Test
    fun GameTestState.`the fletching knife leaves the second arrow shaft log at normal speed`() =
        runGameTest(FletchingScript::class) {
            cut(logs = "obj.logs", count = 4, button = 0, fletchingKnife = Held)
            assertEquals(listOf(2, 5, 7, 9), craftTicks("obj.arrow_shaft", crafts = 4))
        }

    @Test
    fun GameTestState.`the fletching knife does not speed up a blowpipe`() =
        runGameTest(FletchingScript::class) {
            player.clearAllInvs()
            setFletching()
            player.inv[0] = InvObj(KNIFE)
            player.inv[1] = InvObj("obj.fletching_knife")
            repeat(4) { player.inv[2 + it] = InvObj("obj.camphor_logs") }
            player.inv[10] = InvObj("obj.squid_beak")
            player.inv[11] = InvObj("obj.squid_beak")
            use(0, 2)
            select(button = 0, amount = 2)
            val first = craftTicks("obj.camphor_blowpipe_empty", crafts = 2)
            assertEquals(3, first[1] - first[0])
        }

    @Test
    fun GameTestState.`a fletching knife alone cannot carve a blowpipe`() =
        runGameTest(FletchingScript::class) {
            player.clearAllInvs()
            setFletching()
            player.inv[0] = InvObj("obj.fletching_knife")
            repeat(2) { player.inv[1 + it] = InvObj("obj.camphor_logs") }
            player.inv[3] = InvObj("obj.squid_beak")
            val event = HeldUEvents.Type(item(player.inv[0]!!.id), 0, item(player.inv[1]!!.id), 1)
            player.withProtectedAccess { eventBus.publish(this, event) }
            select(button = 0, amount = 1)
            advance(ticks = 6)
            assertEquals(2, player.inv.count("obj.camphor_logs"))
            assertEquals(0, player.inv.count("obj.camphor_blowpipe_empty"))
        }

    private fun GameTestScope.cut(
        logs: String,
        count: Int,
        button: Int,
        fletchingKnife: KnifeSpot? = null,
    ) {
        player.clearAllInvs()
        setFletching()
        player.inv[0] = InvObj(KNIFE)
        repeat(count) { player.inv[1 + it] = InvObj(logs) }
        when (fletchingKnife) {
            Held -> player.inv[27] = InvObj("obj.fletching_knife")
            Worn -> player.worn[Wearpos.LeftHand.slot] = InvObj("obj.fletching_knife")
            null -> {}
        }
        use(0, 1)
        select(button, count)
    }

    private fun GameTestScope.setFletching() {
        player.setBaseLevel("stat.fletching", 99)
        player.setCurrentLevel("stat.fletching", 99)
    }

    private fun GameTestScope.use(first: Int, second: Int) {
        val a = checkNotNull(player.inv[first])
        val b = checkNotNull(player.inv[second])
        val event = HeldUEvents.Type(item(a.id), first, item(b.id), second)
        player.withProtectedAccess { eventBus.publish(this, event) }
        assertModalOpen("interface.skillmulti")
    }

    private fun GameTestScope.select(button: Int, amount: Int) {
        val packed = validButtons[button].asRSCM(RSCMType.COMPONENT)
        ResumePauseButtonHandler()
            .handle(player, ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), amount))
    }

    /** The ticks after the pick on which each of the first [crafts] crafts landed. */
    private fun GameTestScope.craftTicks(output: String, crafts: Int): List<Int> {
        val ticks = mutableListOf<Int>()
        var made = player.inv.count(output)
        for (tick in 1..crafts * 4 + 4) {
            advance(ticks = 1)
            val now = player.inv.count(output)
            if (now != made) {
                ticks += tick
                made = now
            }
            if (ticks.size == crafts) {
                break
            }
        }
        return ticks
    }

    private fun item(id: Int) = checkNotNull(ServerCacheManager.getItem(id))

    private sealed interface KnifeSpot

    private data object Held : KnifeSpot

    private data object Worn : KnifeSpot

    private companion object {
        const val KNIFE = "obj.knife"
    }
}
