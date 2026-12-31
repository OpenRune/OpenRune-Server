@file:OptIn(dev.openrune.types.util.UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.input.ResumePCountDialogInput
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.sailing.charting.Charting
import org.rsmod.content.skills.sailing.charting.ChartingSea
import org.rsmod.content.skills.sailing.charting.Gerardus
import org.rsmod.content.skills.sailing.charting.Trinket
import org.rsmod.content.skills.sailing.scripts.GerardusScript
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class GerardusTest {
    @Test
    fun GameTestState.`every trinket's ocean, item and paint exist`() = runGameTest {
        for (trinket in Trinket.entries) {
            val oceans = Charting.seas.values.filter { it.type == ChartingSea.OCEAN }
            assertTrue(oceans.any { it.name == trinket.ocean }) { "${trinket.ocean} in ${oceans.map { it.name }}" }
            assertTrue(trinket.obj.asRSCM(RSCMType.OBJ) > 0)
            assertTrue(trinket.paint.asRSCM(RSCMType.OBJ) > 0)
        }
        assertTrue(Gerardus.NPC.asRSCM(RSCMType.NPC) > 0)
    }

    @Test
    fun GameTestState.`Gerardus wants the log, then hands over a trinket for each charted ocean once`() = runGerardusTest {
        val gerardus = spawn(Gerardus.NPC)
        player.opNpc1(gerardus)
        talkThrough(1)
        assertTrue(Trinket.entries.none { it.isGiven(player) })

        player.inv[0] = InvObj(LOG, 1)
        chart(Trinket.Unquiet)
        chart(Trinket.Ardent)
        player.opNpc1(gerardus)
        talkThrough(1)
        assertTrue(Trinket.Unquiet.isGiven(player))
        assertTrue(Trinket.Ardent.isGiven(player))
        assertFalse(Trinket.Northern.isGiven(player))
        assertEquals(1, count(Trinket.Unquiet.obj))
        assertEquals(1, count(Trinket.Ardent.obj))

        // Nothing new; then a lost one comes back from his spares, one each time.
        player.opNpc1(gerardus)
        talkThrough(1)
        assertEquals(1, count(Trinket.Unquiet.obj))
        player.clearInv()
        player.opNpc1(gerardus)
        talkThrough(2)
        assertEquals(1, count(Trinket.Unquiet.obj) + count(Trinket.Ardent.obj))
        player.opNpc1(gerardus)
        talkThrough(2)
        assertEquals(1, count(Trinket.Unquiet.obj))
        assertEquals(1, count(Trinket.Ardent.obj))
    }

    @Test
    fun GameTestState.`the bedsheet buys the High Priest's paint, then as much as asked for`() = runGerardusTest {
        val priest = spawn("npc.high_priest_of_entrana")
        player.opNpc1(priest)
        talkThrough()
        assertEquals(0, count(Trinket.Ardent.paint))

        Trinket.Ardent.markGiven(player)
        player.inv[0] = InvObj(Trinket.Ardent.obj.asRSCM(RSCMType.OBJ), 1)
        player.opNpc1(priest)
        talkThrough()
        assertTrue(Trinket.Ardent.isUsed(player))
        assertEquals(0, count(Trinket.Ardent.obj))
        assertEquals(1, count(Trinket.Ardent.paint))

        player.opNpc1(priest)
        talkThrough(1, count = 3)
        assertEquals(4, count(Trinket.Ardent.paint))

        // Used for paint: Gerardus has no spare to give.
        val gerardus = spawn(Gerardus.NPC, dx = -1)
        player.opNpc1(gerardus)
        talkThrough(2)
        assertEquals(0, count(Trinket.Ardent.obj))
    }

    @Test
    fun GameTestState.`Larrissa and the Elite Void Knight swap theirs too`() = runGerardusTest {
        player.inv[0] = InvObj(Trinket.Northern.obj.asRSCM(RSCMType.OBJ), 1)
        player.inv[1] = InvObj(Trinket.Shrouded.obj.asRSCM(RSCMType.OBJ), 1)
        player.opNpc1(spawn("npc.horror_girlfriend_postquest"))
        talkThrough()
        player.opNpc1(spawn("npc.pest_voidknight_elite", dx = -1))
        talkThrough()
        assertTrue(Trinket.Northern.isUsed(player))
        assertTrue(Trinket.Shrouded.isUsed(player))
        assertEquals(1, count(Trinket.Northern.paint))
        assertEquals(1, count(Trinket.Shrouded.paint))
    }

    @Test
    fun GameTestState.`the old chest stays locked until the key, and the hole needs a rope`() = runGerardusTest {
        val chest = placeMapLoc(player.coords.translate(2, 0), "loc.gerardus_charred_chest_closed")
        player.opLoc1(chest)
        assertTrue("The chest is locked." in collect(8))

        Trinket.Unquiet.markUsed(player)
        player.opLoc1(chest)
        assertTrue("You take some paint from the chest." in collect(8))
        assertEquals(1, count(Trinket.Unquiet.paint))

        val hole = placeMapLoc(player.coords.translate(-4, 0), "loc.sailing_islands_dragon_island_dungeon_entrance_multiloc")
        player.opLoc1(hole)
        talkThrough()
        assertEquals(0, player.vars["varbit.dragon_island_dungeon_entrance_roped"])
        player.inv[5] = InvObj("obj.rope".asRSCM(RSCMType.OBJ), 1)
        player.opLoc1(hole)
        talkThrough(1)
        assertEquals(1, player.vars["varbit.dragon_island_dungeon_entrance_roped"])
        assertEquals(0, count("obj.rope"))
        player.opLoc1(hole)
        advanceUntil({ player.coords == CoordGrid(2683, 8877, 0) }, timeoutTicks = 10)
    }

    private fun GameTestScope.spawn(npc: String, dx: Int = 1): Npc =
        spawnNpc(player.coords.translate(dx, 0), checkNotNull(ServerCacheManager.getNpc(npc.asRSCM(RSCMType.NPC))))

    private fun GameTestScope.chart(trinket: Trinket) {
        val ocean = Charting.seas.values.first { it.type == ChartingSea.OCEAN && it.name == trinket.ocean }
        Charting.oceanSpots(ocean).forEach { Charting.mark(player, it) }
    }

    private fun GameTestScope.count(obj: String): Int {
        val id = obj.asRSCM(RSCMType.OBJ)
        return player.inv.indices.sumOf { slot -> player.inv[slot]?.takeIf { it.id == id }?.count ?: 0 }
    }

    private fun GameTestScope.collect(ticks: Int): List<String> {
        val messages = ArrayList<String>()
        repeat(ticks) {
            advance(1)
            messages += client.mapOf(MessageGame::message)
        }
        return messages
    }

    /** Plays a dialogue through, picking [options] at each menu and [count] at a count prompt. */
    private fun GameTestScope.talkThrough(vararg options: Int, count: Int = 0): List<String> {
        var next = 0
        val messages = ArrayList<String>()
        repeat(5) {
            if (player.activeCoroutine != null) return@repeat
            advance(1)
            messages += client.mapOf(MessageGame::message)
        }
        repeat(80) {
            val coroutine = player.activeCoroutine ?: return messages
            val input =
                when {
                    coroutine.isAwaiting(ResumePCountDialogInput::class) -> ResumePCountDialogInput(count)
                    player.ui.containsModal("interface.chatmenu") ->
                        ResumePauseButtonInput("component.chatmenu:options", options[next++])
                    player.ui.containsModal("interface.chat_left") -> ResumePauseButtonInput("component.chat_left:continue", -1)
                    player.ui.containsModal("interface.chat_right") -> ResumePauseButtonInput("component.chat_right:continue", -1)
                    player.ui.containsModal("interface.messagebox") -> ResumePauseButtonInput("component.messagebox:continue", -1)
                    player.ui.containsModal("interface.objectbox") -> ResumePauseButtonInput("component.objectbox:universe", -1)
                    player.ui.containsModal("interface.objectbox_double") ->
                        ResumePauseButtonInput("component.objectbox_double:pausebutton", -1)
                    else -> null
                }
            input?.let { coroutine.resumeWith(it) }
            advance(1)
            messages += client.mapOf(MessageGame::message)
        }
        return messages
    }

    private fun GameTestState.runGerardusTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(SailingBoats::class, null, SailingScript::class, GerardusScript::class) {
            player.placeAt(CoordGrid(3222, 3222, 0))
            allocZoneCollision(player.coords)
            allocZoneCollision(CoordGrid(2683, 8877, 0))
            player.clearInv()
            body()
        }

    private companion object {
        val LOG = "obj.sailing_log".asRSCM(RSCMType.OBJ)
    }
}
