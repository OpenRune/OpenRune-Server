package org.rsmod.content.quest.area.varrock.dragonslayer

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.outgoing.sound.MidiJingle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathKillContext
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.ELVARGS_HEAD
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.STAGE_CRANDOR
import org.rsmod.content.quest.area.varrock.dragonslayer.DragonSlayerQuest.Companion.STAGE_ELVARG_SLAIN
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class ElvargHeadDeliveryTest {
    @Test
    fun GameTestState.`freeing a slot before the cutscene ends grants one head`() =
        checkHeadDelivery(freeSlot = true)

    @Test
    fun GameTestState.`a full inventory is not overwritten by the head grant`() =
        checkHeadDelivery(freeSlot = false)

    private fun GameTestState.checkHeadDelivery(freeSlot: Boolean) =
        runInjectedGameTest(ElvargKillHook::class) { hook ->
            val corner = CoordGrid(2853, 9635, 0)
            player.placeAt(corner.translate(-1, 1))
            val type = checkNotNull(ServerCacheManager.getNpc(Elvarg.ELVARG.asRSCM(RSCMType.NPC)))
            val npc = spawnNpc(corner, type)
            val kill = NpcDeathKillContext(player, npc, lootTrackerEventId = 1)
            VarPlayerIntMapSetter.set(player, PROGRESS, STAGE_CRANDOR)
            val filler = InvObj("obj.bones", 1)
            for (slot in player.inv.indices) player.inv[slot] = filler

            hook.onKill(kill)
            assertEquals(STAGE_CRANDOR, player.vars[PROGRESS])
            advance()
            assertEquals(STAGE_ELVARG_SLAIN, player.vars[PROGRESS])
            advance(10)
            assertTrue(client.hasAny<MidiJingle>())
            advance(9)
            assertEquals(0, player.inv.count(ELVARGS_HEAD))
            if (freeSlot) player.inv[0] = null

            advance()
            val expected = if (freeSlot) 1 else 0
            assertEquals(expected, player.inv.count(ELVARGS_HEAD))
            assertEquals(player.inv.size - expected, player.inv.count("obj.bones"))
            hook.onKill(kill)
            advance(21)
            assertEquals(expected, player.inv.count(ELVARGS_HEAD))
        }

    private companion object {
        const val PROGRESS = "varbit.dragon_slayer_progress"
    }
}
