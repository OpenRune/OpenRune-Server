package org.rsmod.content.minigames.fightcaves

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import io.mockk.every
import io.mockk.mockk
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.death.plugin.NpcDeathScript
import org.rsmod.api.hit.plugin.NpcHitScript
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.slayer.SlayerTaskRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.slayer.SlayerNpcKillHook
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class FightCavesSlayerTest {
    @Test
    fun GameTestState.`a wave kill counts towards a regular tzhaar task`() =
        killTzKih("dbrow.slayer_target_tzhaar", count = 50, expectedCount = 49)

    @Test
    fun GameTestState.`a wave kill gives xp without completing the jad task`() =
        killTzKih("dbrow.slayer_target_jad", count = 1, expectedCount = 1)

    private fun GameTestState.killTzKih(task: String, count: Int, expectedCount: Int) =
        runInjectedGameTest(
            Deps::class,
            TestBindings(),
            NpcDeathScript::class,
            NpcHitScript::class,
            FightCavesScript::class,
        ) { deps ->
            val instance = InstanceId(1)
            val session = mockk<InstanceSession> { every { id } returns instance }
            player.placeAt(TILE)
            VarPlayerIntMapSetter.set(player, "varp.slayer_target", SlayerTaskRow.getRow(task).id)
            VarPlayerIntMapSetter.set(player, "varp.slayer_count", count)
            deps.controller.begin(player, session)
            val tzKih = spawnNpc(TILE.translate(3, 3), FightCaveNpc.TZ_KIH.type)
            deps.instances.attachNpc(instance, tzKih)
            val xpBefore = player.statMap.getXP("stat.slayer")

            tzKih.queueHit(player, delay = 1, HitType.Melee, damage = 100, NpcHitModifier {})
            advance(10)

            assertEquals(10, player.statMap.getXP("stat.slayer") - xpBefore)
            assertEquals(expectedCount, player.vars["varp.slayer_count"])
        }

    private class TestBindings : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDeathKillHook::class.java)
                .addBinding()
                .to(SlayerNpcKillHook::class.java)
        }
    }

    private class Deps
    @Inject
    constructor(val controller: FightCavesController, val instances: InstanceManager)

    private companion object {
        val TILE = CoordGrid(2438, 5168, 0)
    }
}
